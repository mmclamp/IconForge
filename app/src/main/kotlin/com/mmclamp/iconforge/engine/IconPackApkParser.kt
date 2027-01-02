package com.mmclamp.iconforge.engine

import java.io.ByteArrayInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/**
 * 已有图标包 APK 解析器（首页「导入图标包」功能）。
 *
 * 图标包 APK 是社区通用格式：drawable PNG 图标 + res/xml/appfilter.xml 适配清单。
 * 只用 JDK 自带的 Zip + 正则抽取属性，不依赖 Android 运行时，
 * 本地 JVM 单测可直接构造 zip 验证。
 *
 * 部分发布版 APK 做了资源路径混淆（res/drawable-x/name.png 被压平成 res/X.png），
 * 此时回退用 resources.arsc 的「资源名 → 文件路径」映射按 appfilter 引用定位图标。
 */
object IconPackApkParser {

    /** 从 drawable 提取的图标：name 为资源名（去扩展名），png 为最高密度的 PNG 字节。 */
    class ParsedIcon(val name: String, val png: ByteArray)

    /** appfilter.xml 里的一条组件适配：drawable 为资源名，导入时映射回包内图标。 */
    class ParsedComponent(
        val packageName: String,
        val activity: String,
        val drawable: String,
    )

    data class Parsed(
        val icons: List<ParsedIcon>,
        val components: List<ParsedComponent>,
    )

    /** drawable 目录密度 → 优先级（同名资源取密度最高的那份）。 */
    private val DENSITY_SCORE = listOf(
        "xxxhdpi" to 5,
        "xxhdpi" to 4,
        "xhdpi" to 3,
        "hdpi" to 2,
        "mdpi" to 1,
    )

    fun parse(apk: ByteArray): Parsed {
        val best = LinkedHashMap<String, Int>()       // 资源名 → 当前最优密度分
        val pngs = HashMap<String, ByteArray>()       // 资源名 → PNG 字节
        var appfilterBytes: ByteArray? = null
        var arscBytes: ByteArray? = null

        ZipInputStream(ByteArrayInputStream(apk)).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                val path = entry.name
                if (!entry.isDirectory) {
                    if (path == "resources.arsc") {
                        arscBytes = zip.readBytes()
                    } else if (path.endsWith("appfilter.xml")) {
                        appfilterBytes = zip.readBytes()
                    } else {
                        parseDrawablePath(path)?.let { name ->
                            val score = densityScore(path)
                            if (score >= (best[name] ?: 0)) {
                                val bytes = zip.readBytes()
                                if (isPng(bytes)) {
                                    best[name] = score
                                    pngs[name] = bytes
                                }
                            }
                        }
                    }
                }
                entry = zip.nextEntry
            }
        }

        // 回退：AGP 资源路径混淆（aapt2 optimize）会把 res/drawable-x/name.png 压平成
        // res/X.png，上面的目录扫描一无所获。此时按 appfilter 引用的 drawable 名，
        // 经 resources.arsc 的「资源名 → 文件路径」映射定位 PNG；只取引用到的名字，
        // 顺带排除打进包里的 appcompat 等无关 drawable。arsc 解析不了时保持原失败。
        if (pngs.isEmpty()) {
            val arsc = arscBytes
            val referenced = appfilterBytes?.let { parseAppfilter(it) }
                ?.mapTo(HashSet()) { it.drawable }
                .orEmpty()
            if (arsc != null && referenced.isNotEmpty()) {
                val wanted = try {
                    ArscEditor.fileEntriesOfType(arsc, "drawable")
                } catch (_: Exception) {
                    emptyMap()
                }
                val byPath = LinkedHashMap<String, MutableList<String>>()  // zip 路径 → 资源名（不同名可能同文件）
                for ((name, path) in wanted) {
                    if (name in referenced && path.startsWith("res/") &&
                        path.endsWith(".png") && !path.endsWith(".9.png")
                    ) {
                        byPath.getOrPut(path) { mutableListOf() }.add(name)
                    }
                }
                ZipInputStream(ByteArrayInputStream(apk)).use { zip ->
                    var entry: ZipEntry? = zip.nextEntry
                    while (entry != null) {
                        val names = if (entry.isDirectory) null else byPath.remove(entry.name)
                        if (names != null) {
                            val bytes = zip.readBytes()
                            if (isPng(bytes)) {
                                for (name in names) pngs[name] = bytes
                            }
                        }
                        entry = zip.nextEntry
                    }
                }
            }
        }

        val icons = pngs.map { (name, png) -> ParsedIcon(name, png) }
        val components = appfilterBytes
            ?.let { parseAppfilter(it) }
            ?.filter { c -> c.drawable in pngs }
            .orEmpty()
        return Parsed(icons, components)
    }

    /**
     * appfilter.xml 有两种形态：
     * - 纯文本（assets/ 下的 XML，社区常见）→ 正则抽属性
     * - 编译后的二进制 AXML（res/xml/，aapt 必然编译）→ 解析字符串池 + item 元素属性
     */
    private fun parseAppfilter(bytes: ByteArray): List<ParsedComponent> {
        val head = bytes.firstOrNull { it != ' '.code.toByte() && it != '\n'.code.toByte() && it != '\r'.code.toByte() && it != '\t'.code.toByte() }
        return if (head == '<'.code.toByte()) {
            parseComponentsText(bytes.toString(Charsets.UTF_8))
        } else {
            parseComponentsAxml(bytes)
        }
    }

    /** `res/drawable-x/xxx.png` 提取资源名；其余路径返回 null（跳过 .9.png 与非 PNG）。 */
    private fun parseDrawablePath(path: String): String? {
        if (!path.startsWith("res/drawable")) return null
        val file = path.substringAfterLast('/')
        if (!file.endsWith(".png") || file.endsWith(".9.png")) return null
        return file.removeSuffix(".png")
    }

    private fun densityScore(path: String): Int {
        val dir = path.removePrefix("res/").substringBefore('/')
        return DENSITY_SCORE.firstOrNull { dir.contains(it.first) }?.second ?: 1
    }

    /** 抽取纯文本 appfilter.xml 的 component/drawable 属性对；属性顺序无关，XML 实体解码。 */
    private fun parseComponentsText(xml: String): List<ParsedComponent> =
        Regex("<item\\b[^>]*>").findAll(xml).mapNotNull { m ->
            val tag = m.value
            val comp = Regex("component\\s*=\\s*\"ComponentInfo\\{([^}]+)\\}\"").find(tag)
                ?.groupValues?.get(1) ?: return@mapNotNull null
            val drawable = Regex("drawable\\s*=\\s*\"([^\"]+)\"").find(tag)
                ?.groupValues?.get(1) ?: return@mapNotNull null
            val pkg = comp.substringBefore('/')
            val act = comp.substringAfter('/', missingDelimiterValue = "")
            if (pkg.isBlank() || act.isBlank()) return@mapNotNull null
            ParsedComponent(unescape(pkg), unescape(act), unescape(drawable))
        }.toList()

    private fun unescape(s: String) = s
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")

    // ---- 编译后的二进制 XML（AXML）----

    /** 字符串池条目：index → 字符串。 */
    private fun axmlStringPool(bytes: ByteArray, poolOffset: Int): Array<String?> {
        val buf = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val headerSize = buf.getShort(poolOffset + 2).toInt() and 0xFFFF
        val stringCount = buf.getInt(poolOffset + 8)
        val flags = buf.getInt(poolOffset + 16)
        val stringsStart = buf.getInt(poolOffset + 20)
        val utf8 = flags and 0x100 != 0
        val out = arrayOfNulls<String>(stringCount)
        for (i in 0 until stringCount) {
            val off = buf.getInt(poolOffset + headerSize + i * 4)
            var p = poolOffset + stringsStart + off
            if (utf8) {
                // 字符数（1~2 字节）、字节数（1~2 字节，高位为延续位）
                var b = bytes[p].toInt() and 0xFF; p++
                var charLen = b and 0x7F
                if (b and 0x80 != 0) { charLen = (charLen shl 7) or (bytes[p].toInt() and 0x7F); p++ }
                b = bytes[p].toInt() and 0xFF; p++
                var byteLen = b and 0x7F
                if (b and 0x80 != 0) { byteLen = (byteLen shl 7) or (bytes[p].toInt() and 0x7F); p++ }
                out[i] = String(bytes, p, byteLen, Charsets.UTF_8)
            } else {
                var v = buf.getShort(p).toInt() and 0xFFFF; p += 2
                var len = v and 0x7FFF
                if (v and 0x8000 != 0) { len = (len shl 16) or (buf.getShort(p).toInt() and 0xFFFF); p += 2 }
                val sb = StringBuilder(len)
                repeat(len) { sb.append(buf.getChar(p + it * 2)) }
                out[i] = sb.toString()
            }
        }
        return out
    }

    /**
     * 遍历 AXML chunk，抽出所有元素的（属性名 → 字符串值），再按 component/drawable 过滤。
     * 只依赖 JDK ByteBuffer，可在 JVM 单测覆盖。
     */
    private fun parseComponentsAxml(bytes: ByteArray): List<ParsedComponent> {
        val buf = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val fileType = buf.getShort(0).toInt() and 0xFFFF
        if (fileType != 0x0003) return emptyList()
        var offset = (buf.getShort(2).toInt() and 0xFFFF) // 文件头之后第一个 chunk
        var strings: Array<String?> = emptyArray()
        val items = mutableListOf<Map<String, String>>()
        val end = bytes.size
        while (offset + 8 <= end) {
            val type = buf.getShort(offset).toInt() and 0xFFFF
            val headerSize = buf.getShort(offset + 2).toInt() and 0xFFFF
            val size = buf.getInt(offset + 4)
            if (size <= 0) break
            when (type) {
                0x0001 -> strings = axmlStringPool(bytes, offset)
                0x0102 -> { // START_ELEMENT
                    val nameIdx = buf.getInt(offset + 20)
                    val elementName = strings.getOrNull(nameIdx) ?: ""
                    val attrStart = buf.getShort(offset + 24).toInt() and 0xFFFF
                    val attrSize = buf.getShort(offset + 26).toInt() and 0xFFFF
                    val attrCount = buf.getShort(offset + 28).toInt() and 0xFFFF
                    val attrs = HashMap<String, String>()
                    for (i in 0 until attrCount) {
                        val a = offset + attrStart + i * attrSize
                        val attrName = strings.getOrNull(buf.getInt(a + 4)) ?: continue
                        val rawIdx = buf.getInt(a + 8)
                        val dataType = bytes[a + 15].toInt() and 0xFF
                        val data = buf.getInt(a + 16)
                        val value = when {
                            rawIdx != -1 -> strings.getOrNull(rawIdx)
                            dataType == 0x03 -> strings.getOrNull(data) // STRING typed value
                            else -> null
                        }
                        if (value != null) attrs[attrName] = value
                    }
                    if (elementName == "item") items += attrs
                }
            }
            offset += size
        }
        return items.mapNotNull { attrs ->
            val comp = attrs["component"] ?: return@mapNotNull null
            val drawable = attrs["drawable"] ?: return@mapNotNull null
            val body = Regex("ComponentInfo\\{([^}]+)\\}").find(comp)?.groupValues?.get(1)
                ?: return@mapNotNull null
            val pkg = body.substringBefore('/')
            val act = body.substringAfter('/', missingDelimiterValue = "")
            if (pkg.isBlank() || act.isBlank()) return@mapNotNull null
            ParsedComponent(pkg, act, drawable)
        }.toList()
    }

    private fun isPng(bytes: ByteArray): Boolean =
        bytes.size >= 8 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
}
