package com.mmclamp.iconforge.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class IconPackApkParserTest {

    private val pngA = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1)
    private val pngB = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 2)

    private fun zipOf(entries: List<Pair<String, ByteArray>>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun `extracts icons with highest density wins`() {
        val apk = zipOf(
            listOf(
                "res/drawable-mdpi/camera.png" to pngA,
                "res/drawable-xxxhdpi/camera.png" to pngB,
                "res/drawable/blank.9.png" to pngA,                     // .9.png 跳过
                "res/layout/activity_main.xml" to "<x/>".toByteArray(), // 非 drawable 跳过
                "AndroidManifest.xml" to byteArrayOf(1, 2),             // 非 PNG 跳过
            ),
        )
        val parsed = IconPackApkParser.parse(apk)
        assertEquals(1, parsed.icons.size)
        assertEquals("camera", parsed.icons[0].name)
        assertTrue(parsed.icons[0].png.contentEquals(pngB)) // xxxhdpi 胜出
    }

    @Test
    fun `parses appfilter components and drops missing drawables`() {
        val appfilter = """
            <resources>
              <item component="ComponentInfo{com.a.test/com.a.test.MainActivity}" drawable="camera"/>
              <item drawable="calendar" component="ComponentInfo{com.b.test/com.b.test.CalendarActivity}"/>
              <item component="ComponentInfo{com.c.test/com.c.test.Main}" drawable="ghost"/>
              <item component="ComponentInfo{onlypkg}" drawable="camera"/>
            </resources>
        """.trimIndent()
        val apk = zipOf(
            listOf(
                "res/drawable-xxhdpi/camera.png" to pngA,
                "res/xml/appfilter.xml" to appfilter.toByteArray(),
            ),
        )
        val parsed = IconPackApkParser.parse(apk)
        assertEquals(1, parsed.icons.size)
        // ghost 无对应图标、component 缺 activity 的条目被丢弃；属性顺序无关
        assertEquals(1, parsed.components.size)
        assertEquals("com.a.test", parsed.components[0].packageName)
        assertEquals("com.a.test.MainActivity", parsed.components[0].activity)
        assertEquals("camera", parsed.components[0].drawable)
    }

    @Test
    fun `non apk garbage yields empty result`() {
        val parsed = IconPackApkParser.parse("not a zip".toByteArray())
        assertEquals(0, parsed.icons.size)
        assertEquals(0, parsed.components.size)
    }

    // ---- 资源路径混淆回退（aapt2 optimize 压平 res/drawable-x/name.png → res/X.png）----

    /** 最小单包 arsc：drawable 类型若干「资源名 → 文件路径」条目（默认配置）。 */
    private fun arscOf(drawables: List<Pair<String, String>>): ByteArray {
        val typePool = StringPool().apply { strings.add("drawable") }.toBytes()
        val keyPool = StringPool().apply { drawables.forEach { strings.add(it.first) } }.toBytes()
        val globalPool = StringPool().apply { drawables.forEach { strings.add(it.second) } }.toBytes()
        val n = drawables.size

        val spec = ByteArrayOutputStream().let { o ->
            Bin.w16(o, 0x0202)
            Bin.w16(o, 16)
            Bin.w32(o, 16 + n * 4)
            o.write(1)
            o.write(0)
            Bin.w16(o, 0)
            Bin.w32(o, n)
            repeat(n) { Bin.w32(o, 0) }
            o.toByteArray()
        }
        val headerSize = 24                      // 20 头 + config.size u32，其余全零 = 默认配置
        val entriesStart = headerSize + n * 4
        val typeChunk = ByteArrayOutputStream().let { o ->
            Bin.w16(o, 0x0201)
            Bin.w16(o, headerSize)
            Bin.w32(o, entriesStart + n * 16)
            o.write(1)
            o.write(0)
            Bin.w16(o, 0)
            Bin.w32(o, n)
            Bin.w32(o, entriesStart)
            Bin.w32(o, 4)
            repeat(n) { Bin.w32(o, it * 16) }
            repeat(n) { i ->
                Bin.w16(o, 8)
                Bin.w16(o, 0)
                Bin.w32(o, i)                    // key index
                Bin.w16(o, 8)
                o.write(0)
                o.write(3)                       // dataType = STRING
                Bin.w32(o, i)                    // global pool index
            }
            o.toByteArray()
        }

        val typeStrings = 284
        val keyStrings = typeStrings + typePool.size
        val pkgSize = keyStrings + keyPool.size + spec.size + typeChunk.size
        val pkg = ByteArray(284).also { b ->
            Bin.put16(b, 0, 0x0200)
            Bin.put16(b, 2, 284)
            Bin.put32(b, 4, pkgSize)
            Bin.put32(b, 8, 0x7f)
            val name = "com.test.pack".toByteArray(Charsets.UTF_16LE)
            System.arraycopy(name, 0, b, 12, name.size)
            Bin.put32(b, 268, typeStrings)
            Bin.put32(b, 272, 1)                 // lastPublicType
            Bin.put32(b, 276, keyStrings)
            Bin.put32(b, 280, n)                 // lastPublicKey
        }

        return ByteArrayOutputStream().let { o ->
            Bin.w16(o, 0x0002)
            Bin.w16(o, 12)
            Bin.w32(o, 12 + globalPool.size + pkgSize)
            Bin.w32(o, 1)
            o.write(globalPool)
            o.write(pkg)
            o.write(typePool)
            o.write(keyPool)
            o.write(spec)
            o.write(typeChunk)
            o.toByteArray()
        }
    }

    @Test
    fun `path-obfuscated apk resolves icons via arsc mapping`() {
        val arsc = arscOf(
            listOf(
                "whatsapp" to "res/-D.png",
                "calendar" to "res/0d.png",
                "ninepatch" to "res/0E.9.png",   // .9.png 不导入
                "vector" to "res/0F.xml",        // 非 PNG 不导入
            ),
        )
        val appfilter = """
            <resources>
              <item component="ComponentInfo{com.a/com.a.MainActivity}" drawable="whatsapp"/>
              <item component="ComponentInfo{com.b/com.b.Main}" drawable="calendar"/>
              <item component="ComponentInfo{com.c/com.c.Main}" drawable="ninepatch"/>
              <item component="ComponentInfo{com.d/com.d.Main}" drawable="ghost"/>
            </resources>
        """.trimIndent()
        val apk = zipOf(
            listOf(
                "res/-D.png" to pngA,            // 混淆后的扁平路径，无 drawable 目录
                "res/0d.png" to pngB,
                "res/0E.9.png" to pngA,
                "res/z9.png" to pngA,            // appfilter 未引用的杂 PNG 不导入
                "res/xml/appfilter.xml" to appfilter.toByteArray(),
                "resources.arsc" to arsc,
            ),
        )
        val parsed = IconPackApkParser.parse(apk)
        assertEquals(setOf("whatsapp", "calendar"), parsed.icons.map { it.name }.toSet())
        assertTrue(parsed.icons.first { it.name == "whatsapp" }.png.contentEquals(pngA))
        assertTrue(parsed.icons.first { it.name == "calendar" }.png.contentEquals(pngB))
        // ninepatch / ghost 无可用图标，适配条目被丢弃
        assertEquals(2, parsed.components.size)
    }

    @Test
    fun `obfuscated apk with unusable arsc yields empty`() {
        val appfilter = """
            <resources>
              <item component="ComponentInfo{com.a/com.a.Main}" drawable="x"/>
            </resources>
        """.trimIndent()
        val apk = zipOf(
            listOf(
                "res/Q1.png" to pngA,
                "res/xml/appfilter.xml" to appfilter.toByteArray(),
                "resources.arsc" to "garbage".toByteArray(),
            ),
        )
        val parsed = IconPackApkParser.parse(apk)
        assertEquals(0, parsed.icons.size)
        assertEquals(0, parsed.components.size)
    }
}
