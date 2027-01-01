package com.mmclamp.iconforge.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mmclamp.iconforge.data.AppSettings
import com.mmclamp.iconforge.data.ThemeMode
import com.mmclamp.iconforge.data.Adaptation
import com.mmclamp.iconforge.data.Pack
import com.mmclamp.iconforge.data.PackRepository
import com.mmclamp.iconforge.data.SignIdentityStore
import com.mmclamp.iconforge.engine.PackExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 制作端的界面状态。放在 ViewModel 里而不是 Activity 字段上：
 * 屏幕旋转 / 深色模式切换 / 分屏等配置变更重建 Activity 时，正在编辑的包和列表都会保留。
 * 所有磁盘读写都在 Dispatchers.IO 上执行，主线程只负责渲染。
 */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = PackRepository(app)

    private val _packs = MutableStateFlow<List<Pack>>(emptyList())
    private val _loading = MutableStateFlow(false)

    /** 当前打开的包；null 表示在首页。 */
    private val _currentPack = MutableStateFlow<Pack?>(null)

    /** 有桌面入口的已安装应用（适配页候选）。 */
    private val _installedApps = MutableStateFlow<List<AppInfo>>(emptyList())

    /** 导出流程状态。 */
    private val _export = MutableStateFlow<ExportState>(ExportState.Idle)

    /** 底栏样式：true = 液态玻璃，false = Material Design（设置页可切换）。 */
    private val _useLiquidGlass = MutableStateFlow(AppSettings.useLiquidGlass(app))

    /** 主题模式：跟随系统 / 浅色 / 深色（设置页可切换）。 */
    private val _themeMode = MutableStateFlow(AppSettings.themeMode(app))

    val packs: StateFlow<List<Pack>> = _packs.asStateFlow()
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    val currentPack: StateFlow<Pack?> = _currentPack.asStateFlow()
    val installedApps: StateFlow<List<AppInfo>> = _installedApps.asStateFlow()
    val export: StateFlow<ExportState> = _export.asStateFlow()
    val useLiquidGlass: StateFlow<Boolean> = _useLiquidGlass.asStateFlow()
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    /** 切换底栏样式并持久化（设置页调用）。 */
    fun setUseLiquidGlass(value: Boolean) {
        _useLiquidGlass.value = value
        AppSettings.setUseLiquidGlass(getApplication(), value)
    }

    /** 切换主题模式并持久化（设置页调用）。 */
    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        AppSettings.setThemeMode(getApplication(), mode)
    }

    init {
        refresh()
    }

    fun refresh() = runIo {
        _packs.value = repository.listPacks()
    }

    fun createPack(name: String, onDone: (Pack?) -> Unit = {}) = runIo {
        try {
            val p = repository.createPack(name)
            _packs.value = repository.listPacks()
            _currentPack.value = p
            onDone(p)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "新建图标包失败", e)
            onDone(null)
        }
    }

    fun openPack(packId: String) = runIo {
        _currentPack.value = repository.loadPack(packId)
    }

    /** 重新从磁盘读取当前包（编辑操作完成后刷新界面）。 */
    fun reloadCurrentPack() = runIo {
        val id = _currentPack.value?.id ?: return@runIo
        _currentPack.value = repository.loadPack(id)
        _packs.value = repository.listPacks()
    }

    /** 在后台线程里对当前包执行一次修改并持久化，随后刷新界面。 */
    fun updateCurrentPack(block: (Pack) -> Unit) = runIo {
        val id = _currentPack.value?.id ?: return@runIo
        try {
            repository.loadPack(id)?.let { p ->
                block(p)
                repository.savePack(p)
                _currentPack.value = p
                _packs.value = repository.listPacks()
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "保存图标包失败", e)
        }
    }

    /** 关闭编辑器回到首页；包已即时持久化，无需额外保存步骤。 */
    fun closePack() {
        _currentPack.value = null
        _export.value = ExportState.Idle
        refresh()
    }

    // ---- 图标导入与管理 ------------------------------------------------------

    /**
     * SAF 多选导入：读入每个 URI 的 PNG 字节并写进包目录。
     * 显示名取文件名去扩展名；drawable 资源名由显示名转换（引擎校验规则）。
     * 返回成功导入的数量（onDone 在主线程回调）。
     */
    fun importIcons(uris: List<Uri>, onDone: (Int) -> Unit = {}) = runIo {
        val pack = _currentPack.value
        if (pack == null) { post(onDone, 0); return@runIo }
        var ok = 0
        val resolver = getApplication<Application>().contentResolver
        for (uri in uris) {
            try {
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: continue
                if (!isPng(bytes)) continue
                val displayName = queryDisplayName(uri) ?: "icon_${ok + 1}"
                repository.addIcon(pack.id, displayName, bytes)
                ok++
            } catch (e: Exception) {
                Log.w(TAG, "导入图标失败: $uri", e)
            }
        }
        if (ok > 0) {
            _currentPack.value = repository.loadPack(pack.id)
        }
        post(onDone, ok)
    }

    fun renameIcon(iconId: String, newName: String) {
        val pack = _currentPack.value ?: return
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        runIo {
            repository.renameIcon(pack.id, iconId, trimmed)
            _currentPack.value = repository.loadPack(pack.id)
        }
    }

    fun deleteIcon(iconId: String) {
        val pack = _currentPack.value ?: return
        runIo {
            repository.deleteIcon(pack.id, iconId)
            _currentPack.value = repository.loadPack(pack.id)
        }
    }

    /** 删除指定图标包（首页左滑删除调用），并刷新首页列表。 */
    fun deletePack(packId: String) {
        runIo {
            repository.deletePack(packId)
            _packs.value = repository.listPacks()
        }
    }

    /** 图标 PNG 文件（供 UI 解码缩略图）。 */
    fun iconFile(packId: String, iconId: String): File = repository.iconFile(packId, iconId)

    // ---- 遮罩 / 壁纸 / 启动图标 ------------------------------------------------

    /** 设置遮罩 PNG（kind = iconback / iconmask / iconupon），content 返回是否成功。 */
    fun setMask(kind: String, uri: Uri, onDone: (Boolean) -> Unit = {}) {
        val pack = _currentPack.value ?: return postBool(onDone, false)
        runIo {
            val ok = readPng(uri)?.let { repository.setMask(pack.id, kind, it); true } ?: false
            if (ok) _currentPack.value = repository.loadPack(pack.id)
            postBool(onDone, ok)
        }
    }

    fun clearMask(kind: String) {
        val pack = _currentPack.value ?: return
        runIo {
            java.io.File(repository.packDir(pack.id), "masks/$kind.png").delete()
            _currentPack.value = repository.loadPack(pack.id)
        }
    }

    fun addWallpaper(uri: Uri, onDone: (Boolean) -> Unit = {}) {
        val pack = _currentPack.value ?: return postBool(onDone, false)
        runIo {
            val bytes = readPng(uri)
            val index = bytes?.let { repository.addWallpaper(pack.id, it) } ?: -1
            val ok = index >= 0
            if (ok) _currentPack.value = repository.loadPack(pack.id)
            postBool(onDone, ok)
        }
    }

    fun deleteWallpaper(index: Int) {
        val pack = _currentPack.value ?: return
        runIo {
            repository.deleteWallpaper(pack.id, index)
            _currentPack.value = repository.loadPack(pack.id)
        }
    }

    fun maskFile(packId: String, kind: String): File? = repository.maskFile(packId, kind)

    fun wallpaperFile(packId: String, index: Int): File? = repository.wallpaperFile(packId, index)

    fun setLauncherIcon(uri: Uri, onDone: (Boolean) -> Unit = {}) {
        val pack = _currentPack.value ?: return postBool(onDone, false)
        runIo {
            val ok = readPng(uri)?.let { repository.setLauncherIcon(pack.id, it); true } ?: false
            if (ok) _currentPack.value = repository.loadPack(pack.id)
            postBool(onDone, ok)
        }
    }

    fun launcherIconFile(packId: String): File? = repository.launcherIconFile(packId)

    // ---- 适配 ---------------------------------------------------------------

    /** 把已安装应用绑定到当前包的某个图标上（同一应用组件只保留一条）。 */
    fun bindApp(iconId: String, app: AppInfo) {
        val pack = _currentPack.value ?: return
        updateCurrentPack { p ->
            p.adaptations.removeAll {
                it.packageName == app.packageName && it.activity == app.activity
            }
            p.adaptations.add(
                Adaptation(
                    iconId = iconId,
                    packageName = app.packageName,
                    activity = app.activity,
                    appLabel = app.label,
                ),
            )
        }
    }

    fun unbind(adaptation: Adaptation) {
        val pack = _currentPack.value ?: return
        updateCurrentPack { p -> p.adaptations.remove(adaptation) }
    }

    /**
     * 手动绑定未安装应用（自定义包名，适配页「手动添加适配」调用）。
     * activity 留空时按图标包社区惯例默认「包名.MainActivity」；
     * 相对 activity（".xxx"）自动拼接包名，保证导出的 appfilter 组件完整。
     */
    fun bindCustom(iconId: String, packageName: String, activity: String, appLabel: String) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        val rawAct = activity.trim()
        val act = when {
            rawAct.isEmpty() -> "$pkg.MainActivity"
            rawAct.startsWith(".") -> pkg + rawAct
            else -> rawAct
        }
        val label = appLabel.trim().ifBlank { pkg }
        updateCurrentPack { p ->
            p.adaptations.removeAll { it.packageName == pkg && it.activity == act }
            p.adaptations.add(Adaptation(iconId = iconId, packageName = pkg, activity = act, appLabel = label))
        }
    }

    /** 加载有桌面入口的已安装应用列表（首次调用时加载，结果缓存）。 */
    fun ensureAppsLoaded() {
        if (_installedApps.value.isNotEmpty()) return
        runIo { _installedApps.value = loadInstalledApps() }
    }

    private fun loadInstalledApps(): List<AppInfo> {
        val context: Context = getApplication()
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val candidates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, android.content.pm.PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return candidates.mapNotNull { ri ->
            val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
            // 跳过自己，避免"适配自己"造成困扰
            if (pkg == context.packageName) return@mapNotNull null
            AppInfo(
                label = ri.loadLabel(pm).toString(),
                packageName = pkg,
                activity = ri.activityInfo.name,
                icon = loadAppIcon(pm, ri),
            )
        }.sortedBy { it.label.lowercase() }
    }

    /** 取应用图标的小尺寸位图（适配页展示用），失败不影响列表。 */
    private fun loadAppIcon(
        pm: android.content.pm.PackageManager,
        ri: android.content.pm.ResolveInfo,
    ): Bitmap? = try {
        ri.loadIcon(pm).toBitmap(72, 72)
    } catch (e: Exception) {
        Log.w(TAG, "加载应用图标失败: ${ri.activityInfo?.packageName}", e)
        null
    }

    // ---- 导出 ----------------------------------------------------------------

    /** 触发导出：模板 APK 拷出 → 引擎四步（检查/注入/对齐/签名）→ 产出已签名 APK。 */
    fun startExport() {
        val pack = _currentPack.value ?: return
        if (_export.value is ExportState.Running) return
        runIo {
            _export.value = ExportState.Running(0, "准备")
            try {
                val context = getApplication<Application>()
                val template = File(context.cacheDir, "template.apk")
                context.assets.open("template.apk").use { input ->
                    template.outputStream().use { input.copyTo(it) }
                }
                val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
                val out = File(exportsDir, "${pack.name}-v${pack.versionName}.apk")

                val (key, cert) = SignIdentityStore.loadOrCreate(context)

                val request = PackExporter.Request().apply {
                    templateApk = template
                    workDir = File(context.cacheDir, "export_work")
                    outputApk = out
                    appName = pack.name
                    author = pack.author
                    description = pack.description
                    versionName = pack.versionName
                    versionCode = pack.versionCode
                    requestEmail = pack.requestEmail
                    packageName = pack.effectiveApplicationId()
                    scaleFactor = pack.scaleFactor
                    icons = pack.icons.map { item ->
                        PackExporter.IconEntry().apply {
                            drawableName = drawableNameOf(item.name, item.id)
                            displayName = item.name
                            png = repository.iconFile(pack.id, item.id)
                            components = pack.adaptations
                                .filter { it.iconId == item.id }
                                .map { arrayOf(it.packageName, it.activity, it.appLabel) }
                        }
                    }
                    privateKey = key
                    certificate = cert
                    iconBack = repository.maskFile(pack.id, "iconback")
                    iconMask = repository.maskFile(pack.id, "iconmask")
                    iconUpon = repository.maskFile(pack.id, "iconupon")
                    launcherIcon = repository.launcherIconFile(pack.id)
                    wallpapers = (0 until pack.wallpaperCount)
                        .mapNotNull { repository.wallpaperFile(pack.id, it) }
                    progress = PackExporter.Progress { step, label ->
                        _export.value = ExportState.Running(step, label)
                    }
                }
                PackExporter.export(request)
                Log.i(TAG, "导出完成：${out.absolutePath} 指纹=${com.mmclamp.iconforge.engine.SigningIdentity.fingerprint(cert)}")
                _export.value = ExportState.Done(out)
            } catch (e: Exception) {
                Log.e(TAG, "导出失败", e)
                _export.value = ExportState.Error(e.message ?: "未知错误")
            }
        }
    }

    fun resetExport() { _export.value = ExportState.Idle }

    // ---- 工具 -----------------------------------------------------------------

    private fun readPng(uri: Uri): ByteArray? {
        val resolver = getApplication<Application>().contentResolver
        return try {
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            if (isPng(bytes)) bytes else null
        } catch (e: Exception) {
            Log.w(TAG, "读取 PNG 失败: $uri", e)
            null
        }
    }

    private fun post(onDone: (Int) -> Unit, value: Int) {
        viewModelScope.launch { onDone(value) }
    }

    private fun postBool(onDone: (Boolean) -> Unit, value: Boolean) {
        viewModelScope.launch { onDone(value) }
    }

    private fun isPng(bytes: ByteArray): Boolean =
        bytes.size >= 8 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()

    private fun queryDisplayName(uri: Uri): String? {
        val resolver = getApplication<Application>().contentResolver
        return resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            ?.substringBeforeLast('.')
    }

    private fun runIo(block: suspend () -> Unit) {
        viewModelScope.launch {
            _loading.value = true
            try {
                withContext(Dispatchers.IO) { block() }
            } finally {
                _loading.value = false
            }
        }
    }

    private companion object {
        const val TAG = "MainViewModel"

        /**
         * 显示名 → 合法 drawable 资源名（小写字母开头，仅 [a-z0-9_]）。
         * 冲突时追加 iconId 的数字后缀保证唯一。
         */
        fun drawableNameOf(displayName: String, iconId: String): String {
            val base = displayName.trim().lowercase()
                .map { if (it in 'a'..'z' || it in '0'..'9' || it == '_') it else '_' }
                .joinToString("")
                .trimStart('_')
            val head = base.firstOrNull { it in 'a'..'z' }
            val cleaned = if (head == null) "icon_$iconId" else base
            val safe = if (cleaned.first() in 'a'..'z') cleaned else "icon_$cleaned"
            // 追加 id 里的数字，避免同名显示名生成的资源名重复
            val suffix = iconId.takeLastWhile { it.isDigit() }
            return if (suffix.isEmpty() || safe.endsWith(suffix)) safe else "${safe}_$suffix"
        }
    }
}

/** 适配页候选应用。icon 为小尺寸位图（可能为 null，UI 用字母占位）。 */
data class AppInfo(
    val label: String,
    val packageName: String,
    val activity: String,
    val icon: Bitmap? = null,
)

/** 导出流程状态。 */
sealed class ExportState {
    data object Idle : ExportState()
    data class Running(val step: Int, val label: String) : ExportState()
    data class Done(val apk: File) : ExportState()
    data class Error(val message: String) : ExportState()
}

/** 供 UI 直接解码缩略图的便捷入口。 */
fun decodeIconPng(file: File, reqSize: Int): Bitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    while (bounds.outWidth / sample > reqSize * 2) sample *= 2
    return BitmapFactory.decodeFile(
        file.absolutePath,
        BitmapFactory.Options().apply { inSampleSize = sample },
    )
}
