package com.mmclamp.iconforge.data

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** 待适配清单随包持久化：加入 → 保存 → 重新加载后仍在（用户反馈过「退出再进来就没了」）。 */
class PackRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun pendingAppsSurviveSaveAndReload() {
        val repo = PackRepository(tmp.root)
        val pack = repo.createPack("测试")
        pack.pendingApps += Adaptation(
            iconId = "",
            packageName = "com.demo.app",
            activity = "com.demo.app.MainActivity",
            appLabel = "演示",
        )
        repo.savePack(pack)

        val reloaded = repo.loadPack(pack.id)!!
        assertEquals(1, reloaded.pendingApps.size)
        assertEquals("com.demo.app", reloaded.pendingApps[0].packageName)
        assertEquals("com.demo.app.MainActivity", reloaded.pendingApps[0].activity)
        assertEquals("演示", reloaded.pendingApps[0].appLabel)
    }

    @Test
    fun packWithoutPendingAppsLoadsEmpty() {
        val repo = PackRepository(tmp.root)
        val pack = repo.createPack("空包")
        val reloaded = repo.loadPack(pack.id)!!
        assertEquals(0, reloaded.pendingApps.size)
    }
}
