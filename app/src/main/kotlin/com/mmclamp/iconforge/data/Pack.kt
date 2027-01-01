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

data class Pack(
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
    var wallpaperCount: Int = 0,
    var launcherIconName: String? = null,
) {
    /** 应用包名：未设置时按 id 自动生成合法包名。 */
    fun effectiveApplicationId(): String {
        if (applicationId.isNotBlank()) return applicationId
        val safe = id.lowercase().replace(Regex("[^a-z0-9_]"), "")
        return "com.mmclamp.iconforge.pack.$safe"
    }
}

/** pack.json 序列化（org.json，框架自带）。 */
object PackCodec {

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
        put("wallpaperCount", p.wallpaperCount)
        put("launcherIconName", p.launcherIconName ?: "")
        put("icons", JSONArray().apply {
            p.icons.forEach { i ->
                put(JSONObject().apply {
                    put("id", i.id); put("name", i.name)
                })
            }
        })
        put("adaptations", JSONArray().apply {
            p.adaptations.forEach { a ->
                put(JSONObject().apply {
                    put("iconId", a.iconId)
                    put("packageName", a.packageName)
                    put("activity", a.activity)
                    put("appLabel", a.appLabel)
                })
            }
        })
    }

    fun fromJson(o: JSONObject): Pack {
        val icons = mutableListOf<IconItem>()
        val iconArr = o.optJSONArray("icons") ?: JSONArray()
        for (i in 0 until iconArr.length()) {
            val x = iconArr.getJSONObject(i)
            icons.add(IconItem(x.getString("id"), x.getString("name")))
        }
        val adaptations = mutableListOf<Adaptation>()
        val adArr = o.optJSONArray("adaptations") ?: JSONArray()
        for (i in 0 until adArr.length()) {
            val x = adArr.getJSONObject(i)
            adaptations.add(
                Adaptation(
                    iconId = x.getString("iconId"),
                    packageName = x.getString("packageName"),
                    activity = x.getString("activity"),
                    appLabel = x.optString("appLabel"),
                )
            )
        }
        return Pack(
            id = o.getString("id"),
            name = o.optString("name", "图标包"),
            author = o.optString("author"),
            description = o.optString("description"),
            versionName = o.optString("versionName", "1.0"),
            versionCode = o.optInt("versionCode", 1),
            applicationId = o.optString("applicationId"),
            scaleFactor = o.optDouble("scaleFactor", 1.0).toFloat(),
            requestEmail = o.optString("requestEmail"),
            wallpaperCount = o.optInt("wallpaperCount", 0),
            launcherIconName = o.optString("launcherIconName").takeIf { it.isNotBlank() },
            icons = icons,
            adaptations = adaptations,
        )
    }
}
