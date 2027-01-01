package com.mmclamp.iconforge.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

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
 */
class PackRepository(private val root: File) {

    constructor(context: Context) : this(File(context.filesDir, "packs"))

    fun packsRoot(): File = root

    fun listPacks(): List<Pack> {
        val out = mutableListOf<Pack>()
        val dir = root
        if (!dir.exists()) return out
        dir.listFiles()?.filter { it.isDirectory }?.sortedBy { it.lastModified() }?.forEach { d ->
            val meta = File(d, "pack.json")
            if (meta.exists()) {
                runCatching {
                    out.add(PackCodec.fromJson(JSONObject(meta.readText())))
                }
            }
        }
        return out.asReversed() // 最近创建在前
    }

    fun packDir(packId: String): File = File(root, packId)

    fun createPack(name: String): Pack {
        val id = newPackId()
        val d = packDir(id)
        d.mkdirs()
        File(d, "icons").mkdirs()
        File(d, "masks").mkdirs()
        File(d, "wallpapers").mkdirs()
        val p = Pack(id = id, name = name)
        savePack(p)
        return p
    }

    fun savePack(p: Pack) {
        val d = packDir(p.id)
        d.mkdirs()
        File(d, "pack.json").writeText(PackCodec.toJson(p).toString(2))
        File(d, "icons.json").writeText(JSONArray().apply {
            p.icons.forEach { i ->
                put(JSONObject().apply { put("id", i.id); put("name", i.name) })
            }
        }.toString(2))
        File(d, "adaptations.json").writeText(JSONArray().apply {
            p.adaptations.forEach { a ->
                put(JSONObject().apply {
                    put("iconId", a.iconId); put("packageName", a.packageName)
                    put("activity", a.activity); put("appLabel", a.appLabel)
                })
            }
        }.toString(2))
    }

    fun loadPack(packId: String): Pack? {
        val meta = File(packDir(packId), "pack.json")
        if (!meta.exists()) return null
        return runCatching { PackCodec.fromJson(JSONObject(meta.readText())) }.getOrNull()
    }

    fun deletePack(packId: String) {
        packDir(packId).deleteRecursively()
    }

    fun addIcon(packId: String, name: String, png: ByteArray): IconItem {
        val p = loadPack(packId) ?: throw IllegalStateException("包不存在: $packId")
        val iconId = newIconId(p)
        File(iconDir(packId), "$iconId.png").writeBytes(png)
        p.icons.add(IconItem(iconId, name))
        savePack(p)
        return p.icons.last()
    }

    fun renameIcon(packId: String, iconId: String, newName: String) {
        val p = loadPack(packId) ?: return
        p.icons.replaceAll { if (it.id == iconId) it.copy(name = newName) else it }
        savePack(p)
    }

    fun deleteIcon(packId: String, iconId: String) {
        val p = loadPack(packId) ?: return
        File(iconDir(packId), "$iconId.png").delete()
        p.icons.removeAll { it.id == iconId }
        p.adaptations.removeAll { it.iconId == iconId }
        savePack(p)
    }

    fun iconFile(packId: String, iconId: String): File =
        File(iconDir(packId), "$iconId.png")

    private fun iconDir(packId: String): File = File(packDir(packId), "icons")

    private fun newPackId(): String =
        "pack_" + System.currentTimeMillis().toString(36)

    private fun newIconId(p: Pack): String {
        var n = p.icons.size + 1
        var id = "icon_$n"
        while (File(iconDir(p.id), "$id.png").exists()) {
            n++
            id = "icon_$n"
        }
        return id
    }
}
