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
}
