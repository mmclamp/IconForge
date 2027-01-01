package com.mmclamp.iconforge.data

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * 图标包存储：应用私有目录 packs/<packId>/，JSON + PNG 文件，无数据库依赖（SPEC.md）。
 * 结构：
 *   packs/<packId>/pack.json          包元数据
 *   packs/<packId>/icons.json         图标清单
 *   packs/<packId>/icons/<iconId>.png 图标文件
 *   packs/<packId>/adaptations.json   适配清单
 *   packs/<packId>/masks/             遮罩 icon_{back,mask,upon}.png
 *   packs/<packId>/wallpapers/        壁纸 wallpaper{0..4}.png
 *   packs/<packId>/launcher.png       启动图标
 *
 * 所有方法都是阻塞 IO，调用方（ViewModel）负责切到后台线程；方法内部用锁保证串行访问，
 * JSON 一律先写临时文件再原子重命名，避免写入中断留下半截文件。
 */
class PackRepository(private val root: File) {

    constructor(context: Context) : this(File(context.filesDir, "packs"))

    private val lock = Any()

    fun packsRoot(): File = root

    fun listPacks(): List<Pack> = synchronized(lock) {
        val out = mutableListOf<Pack>()
        val dirs = root.listFiles()?.filter { it.isDirectory }.orEmpty()
        // 最近创建/修改的在前
        dirs.sortedByDescending { File(it, PackCodec.FILE_META).lastModified() }.forEach { d ->
            try {
                out += readPack(d)
            } catch (e: Exception) {
                // 单个包损坏不应拖垮整个列表，但必须留下痕迹而不是静默消失
                Log.w(TAG, "图标包 ${d.name} 无法读取，已跳过", e)
            }
        }
        out
    }

    fun packDir(packId: String): File = File(root, packId)

    fun createPack(name: String): Pack = synchronized(lock) {
        val id = newPackId()
        val d = packDir(id)
        if (!d.mkdirs()) throw IOException("无法创建目录：${d.name}")
        File(d, "icons").mkdirs()
        File(d, "masks").mkdirs()
        File(d, "wallpapers").mkdirs()
        val p = Pack(id = id, name = name)
        savePack(p)
        p
    }

    fun savePack(p: Pack) = synchronized(lock) {
        val d = packDir(p.id)
        if (!d.isDirectory && !d.mkdirs()) throw IOException("无法创建目录：${d.name}")
        atomicWrite(File(d, PackCodec.FILE_META), PackCodec.toJson(p).toString(2))
        atomicWrite(File(d, PackCodec.FILE_ICONS), PackCodec.iconsToJson(p.icons).toString(2))
        atomicWrite(File(d, PackCodec.FILE_ADAPTATIONS), PackCodec.adaptationsToJson(p.adaptations).toString(2))
    }

    fun loadPack(packId: String): Pack? = synchronized(lock) {
        val d = packDir(packId)
        if (!File(d, PackCodec.FILE_META).isFile) return null
        try {
            readPack(d)
        } catch (e: Exception) {
            Log.w(TAG, "图标包 $packId 无法读取", e)
            null
        }
    }

    fun deletePack(packId: String): Boolean = synchronized(lock) {
        packDir(packId).deleteRecursively()
    }

    fun addIcon(packId: String, name: String, png: ByteArray): IconItem = synchronized(lock) {
        val p = loadPackLocked(packId)
        val iconId = newIconId(p)
        atomicWrite(File(iconDir(packId), "$iconId.png"), png)
        p.icons.add(IconItem(iconId, name))
        savePack(p)
        p.icons.last()
    }

    fun renameIcon(packId: String, iconId: String, newName: String) = synchronized(lock) {
        val p = loadPackLocked(packId)
        p.icons.replaceAll { if (it.id == iconId) it.copy(name = newName) else it }
        savePack(p)
    }

    /** 删除图标及其所有适配关系；返回被删掉的适配数量。 */
    fun deleteIcon(packId: String, iconId: String): Int = synchronized(lock) {
        val p = loadPackLocked(packId)
        val before = p.adaptations.size
        File(iconDir(packId), "$iconId.png").delete()
        p.icons.removeAll { it.id == iconId }
        p.adaptations.removeAll { it.iconId == iconId }
        savePack(p)
        before - p.adaptations.size
    }

    fun iconFile(packId: String, iconId: String): File = File(iconDir(packId), "$iconId.png")

    private fun iconDir(packId: String): File = File(packDir(packId), "icons")

    // ---- 遮罩 / 壁纸 / 启动图标 ------------------------------------------------

    /** 遮罩 kind：iconback / iconmask / iconupon。 */
    fun setMask(packId: String, kind: String, png: ByteArray) = synchronized(lock) {
        require(kind in MASK_KINDS) { "未知遮罩类型：$kind" }
        val p = loadPackLocked(packId)
        atomicWrite(File(File(packDir(packId), "masks"), "$kind.png"), png)
        savePack(p)
    }

    fun maskFile(packId: String, kind: String): File? {
        val f = File(File(packDir(packId), "masks"), "$kind.png")
        return if (f.isFile) f else null
    }

    /** 最多 5 张壁纸；返回新壁纸索引，已满时返回 -1。 */
    fun addWallpaper(packId: String, png: ByteArray): Int = synchronized(lock) {
        val p = loadPackLocked(packId)
        if (p.wallpaperCount >= MAX_WALLPAPERS) {
            -1
        } else {
            val index = p.wallpaperCount
            atomicWrite(File(File(packDir(packId), "wallpapers"), "wallpaper$index.png"), png)
            p.wallpaperCount = index + 1
            savePack(p)
            index
        }
    }

    fun deleteWallpaper(packId: String, index: Int) = synchronized(lock) {
        val p = loadPackLocked(packId)
        if (index in 0 until p.wallpaperCount) {
            // 后面的往前挪，保持编号连续（引擎按 wallpaper0..N-1 注入）
            for (i in index until p.wallpaperCount - 1) {
                File(File(packDir(packId), "wallpapers"), "wallpaper$i.png")
                    .let { if (it.isFile) it.delete() }
                File(File(packDir(packId), "wallpapers"), "wallpaper${i + 1}.png")
                    .renameTo(File(File(packDir(packId), "wallpapers"), "wallpaper$i.png"))
            }
            p.wallpaperCount -= 1
            savePack(p)
        }
    }

    fun wallpaperFile(packId: String, index: Int): File? {
        val f = File(File(packDir(packId), "wallpapers"), "wallpaper$index.png")
        return if (f.isFile) f else null
    }

    fun setLauncherIcon(packId: String, png: ByteArray) = synchronized(lock) {
        val p = loadPackLocked(packId)
        atomicWrite(File(packDir(packId), "launcher.png"), png)
        p.launcherIconName = "launcher.png"
        savePack(p)
    }

    fun launcherIconFile(packId: String): File? {
        val f = File(packDir(packId), "launcher.png")
        return if (f.isFile) f else null
    }

    // ---- 内部：调用方须已持有 lock（synchronized 可重入，可直接调 public 方法）----

    private fun loadPackLocked(packId: String): Pack =
        loadPack(packId) ?: throw IllegalStateException("包不存在: $packId")

    /** 从磁盘完整读出一个包：元数据 + 图标清单 + 适配清单。 */
    private fun readPack(d: File): Pack {
        val p = PackCodec.fromJson(JSONObject(File(d, PackCodec.FILE_META).readText()))
        p.icons = PackCodec.iconsFromJson(readArray(File(d, PackCodec.FILE_ICONS))).toMutableList()
        p.adaptations = PackCodec.adaptationsFromJson(readArray(File(d, PackCodec.FILE_ADAPTATIONS))).toMutableList()
        return p
    }

    private fun readArray(f: File): JSONArray? =
        if (f.isFile) JSONArray(f.readText()) else null

    /** 先写 .tmp 再 rename：rename 在同一文件系统上是原子的，中途崩溃不会留下半截 JSON。 */
    private fun atomicWrite(target: File, data: ByteArray) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        try {
            tmp.writeBytes(data)
            if (!tmp.renameTo(target)) {
                // 极端文件系统不支持覆盖重命名：退化为先删再改名
                target.delete()
                if (!tmp.renameTo(target)) throw IOException("无法写入：${target.name}")
            }
        } finally {
            tmp.delete()
        }
    }

    private fun atomicWrite(target: File, text: String) = atomicWrite(target, text.toByteArray(Charsets.UTF_8))

    private fun newPackId(): String {
        // 时间戳 + 随机后缀：同一毫秒内连续创建也不会撞名
        val rnd = (System.nanoTime().toInt() and 0xFFFF).toString(36)
        return "pack_" + System.currentTimeMillis().toString(36) + rnd
    }

    private fun newIconId(p: Pack): String {
        val used = p.icons.map { it.id }.toHashSet()
        var n = 1
        while ("icon_$n" in used || File(iconDir(p.id), "icon_$n.png").exists()) n++
        return "icon_$n"
    }

    private companion object {
        const val TAG = "PackRepository"

        /** 遮罩类型（引擎固定注入 img1 对应三张图）。 */
        val MASK_KINDS = listOf("iconback", "iconmask", "iconupon")

        /** 引擎单包壁纸上限。 */
        const val MAX_WALLPAPERS = 5
    }
}
