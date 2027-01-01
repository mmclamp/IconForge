package com.mmclamp.iconforge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mmclamp.iconforge.data.Pack
import com.mmclamp.iconforge.data.PackRepository
import com.mmclamp.iconforge.ui.PackEditorScreen
import com.mmclamp.iconforge.ui.PackListScreen
import com.mmclamp.iconforge.ui.theme.IconForgeTheme

/**
 * 制作端入口。导航采用简单状态切换（首页 ↔ 包编辑器），
 * 页面结构对应 DESIGN.md 制作端 4 屏。
 */
class MainActivity : ComponentActivity() {

    private lateinit var repository: PackRepository

    private var currentPack: Pack? by mutableStateOf(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = PackRepository(this)
        setContent {
            IconForgeTheme {
                val pack = currentPack
                if (pack == null) {
                    PackListScreen(
                        repository = repository,
                        onOpenPack = { p -> currentPack = repository.loadPack(p.id) ?: p },
                        onCreated = { p -> currentPack = p },
                    )
                } else {
                    PackEditorScreen(
                        repository = repository,
                        pack = pack,
                        onBack = {
                            currentPack = null
                        },
                        onPackUpdated = { p -> currentPack = p },
                    )
                }
            }
        }
    }
}
