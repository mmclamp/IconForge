package com.mmclamp.iconforge.data

import org.json.JSONArray
import org.json.JSONObject

/** 图标包数据模型（SPEC.md「数据存储」一节）。 */
data class IconItem(
    val id: String,
    val name: String,
)

data class Adaptation(
    val iconId: String,
    val packageName: String,
    val activity: String,
    val appLabel: String,
)

class Pack(
    val id: String,
    var name: String = "新图标包",
    var author: String = "",
    var description: String = "",
    var versionName: String = "1.0",
    var versionCode: Int = 1,
    var applicationId: String = "",
    var scaleFactor: Float = 1.0f,
    var requestEmail: String = "",
    var icons: MutableList<IconItem> = mutableListOf(),
    var adaptations: MutableList<Adaptation> = mutableListOf(),
    /** 待适配应用（iconId 为空串）：已加入候选、尚未绑定图标的清单，随包持久化。 */
    var pendingApps: MutableList<Adaptation> = mutableListOf(),
    var launcherIconName: String? = null,
) {
    /** 应用包名：未设置时按 id 自动生成合法包名。 */
    fun effectiveApplicationId(): String {
        if (applicationId.isNotBlank()) return applicationId
        val safe = id.lowercase().replace(Regex("[^a-z0-9_]"), "")
        return "$AUTO_PACKAGE_PREFIX$safe"
    }

    companion object {
        /** 自动生成包名的前缀（生产方固定命名空间）。 */
        const val AUTO_PACKAGE_PREFIX = "com.mmclamp.iconforge.pack."
    }
}

/**
 * JSON 序列化（org.json，框架自带）。按 SPEC.md「数据存储」分三个文件、各自单一数据源：
 *   pack.json         仅元数据（含待适配清单 pendingApps）
 *   icons.json        图标清单
 *   adaptations.json  适配清单
 */
object PackCodec {

    const val FILE_META = "pack.json"
    const val FILE_ICONS = "icons.json"
    const val FILE_ADAPTATIONS = "adaptations.json"

    fun toJson(p: Pack): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("author", p.author)
        put("description", p.description)
        put("versionName", p.versionName)
        put("versionCode", p.versionCode)
        put("applicationId", p.applicationId)
        put("scaleFactor", p.scaleFactor.toDouble())
        put("requestEmail", p.requestEmail)
        put("pendingApps", adaptationsToJson(p.pendingApps))
        put("launcherIconName", p.launcherIconName ?: "")
    }

    fun fromJson(o: JSONObject): Pack = Pack(
        id = o.getString("id"),
        name = o.optString("name", "图标包"),
        author = o.optString("author"),
        description = o.optString("description"),
        versionName = o.optString("versionName", "1.0"),
        versionCode = o.optInt("versionCode", 1),
        applicationId = o.optString("applicationId"),
        scaleFactor = o.optDouble("scaleFactor", 1.0).toFloat(),
        requestEmail = o.optString("requestEmail"),
        pendingApps = adaptationsFromJson(o.optJSONArray("pendingApps")).toMutableList(),
        launcherIconName = o.optString("launcherIconName").takeIf { it.isNotBlank() },
    )

    fun iconsToJson(icons: List<IconItem>): JSONArray = JSONArray().apply {
        icons.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) }
    }

    fun iconsFromJson(arr: JSONArray?): List<IconItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val x = arr.getJSONObject(i)
            IconItem(id = x.getString("id"), name = x.getString("name"))
        }
    }

    fun adaptationsToJson(list: List<Adaptation>): JSONArray = JSONArray().apply {
        list.forEach { a ->
            put(
                JSONObject()
                    .put("iconId", a.iconId)
                    .put("packageName", a.packageName)
                    .put("activity", a.activity)
                    .put("appLabel", a.appLabel),
            )
        }
    }

    fun adaptationsFromJson(arr: JSONArray?): List<Adaptation> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val x = arr.getJSONObject(i)
            Adaptation(
                iconId = x.getString("iconId"),
                packageName = x.getString("packageName"),
                activity = x.getString("activity"),
                appLabel = x.optString("appLabel"),
            )
        }
    }
}
