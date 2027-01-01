package com.mmclamp.iconforge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mmclamp.iconforge.data.ThemeMode
import com.mmclamp.iconforge.ui.CreditsScreen
import com.mmclamp.iconforge.ui.MainViewModel
import com.mmclamp.iconforge.ui.PackEditorScreen
import com.mmclamp.iconforge.ui.PackListScreen
import com.mmclamp.iconforge.ui.SettingsScreen
import com.mmclamp.iconforge.ui.theme.IconForgeTheme

/**
 * 制作端入口。导航采用简单状态切换（首页 ↔ 包编辑器），
 * 页面结构对应 DESIGN.md 制作端 4 屏。界面状态由 [MainViewModel] 持有，
 * 配置变更（旋转/分屏/深色模式）时重建 Activity 不会丢失正在编辑的包。
 */
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            // 主题模式与强调色在 Theme 外层读取，切换时整个界面立即重建配色
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val accentKey by viewModel.accentKey.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            IconForgeTheme(darkTheme = darkTheme, accentKey = accentKey) {
                val pack by viewModel.currentPack.collectAsStateWithLifecycle()
                // 设置页导航状态（旋转后保留）
                var showSettings by rememberSaveable { mutableStateOf(false) }
                var showCredits by rememberSaveable { mutableStateOf(false) }

                // 返回键：致谢页 → 设置页 → 编辑器 → 首页
                BackHandler(enabled = pack != null || showSettings || showCredits) {
                    when {
                        showCredits -> showCredits = false
                        showSettings -> showSettings = false
                        else -> viewModel.closePack()
                    }
                }

                if (showCredits) {
                    CreditsScreen(onBack = { showCredits = false })
                } else if (showSettings) {
                    val useLiquidGlass by viewModel.useLiquidGlass.collectAsStateWithLifecycle()
                    SettingsScreen(
                        useLiquidGlass = useLiquidGlass,
                        onSetUseLiquidGlass = viewModel::setUseLiquidGlass,
                        themeMode = themeMode,
                        onSetThemeMode = viewModel::setThemeMode,
                        accentKey = accentKey,
                        onSetAccentKey = viewModel::setAccentKey,
                        onOpenCredits = { showCredits = true },
                        onBack = { showSettings = false },
                    )
                } else if (pack == null) {
                    val packs by viewModel.packs.collectAsStateWithLifecycle()
                    val loading by viewModel.loading.collectAsStateWithLifecycle()
                    val installedPacks by viewModel.installedIconPacks.collectAsStateWithLifecycle()
                    val packsLoading by viewModel.iconPacksLoading.collectAsStateWithLifecycle()
                    val liquid by viewModel.useLiquidGlass.collectAsStateWithLifecycle()
                    PackListScreen(
                        packs = packs,
                        loading = loading,
                        liquid = liquid,
                        iconFile = viewModel::iconFile,
                        onOpenPack = { id -> viewModel.openPack(id) },
                        onCreate = { name -> viewModel.createPack(name) },
                        onImportPackApk = { uri, onDone -> viewModel.importPackApk(uri, onDone) },
                        installedIconPacks = installedPacks,
                        iconPacksLoading = packsLoading,
                        onLoadInstalledIconPacks = viewModel::ensureIconPacksLoaded,
                        onImportInstalledIconPack = { app, onDone ->
                            viewModel.importInstalledIconPack(app, onDone)
                        },
                        onOpenSettings = { showSettings = true },
                        onDeletePack = viewModel::deletePack,
                    )
                } else {
                    PackEditorScreen(
                        pack = pack!!,
                        viewModel = viewModel,
                        onBack = { viewModel.closePack() },
                    )
                }
            }
        }
    }
}
