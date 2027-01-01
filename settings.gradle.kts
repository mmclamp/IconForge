pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    // 全局 init.gradle 会注入腾讯镜像 project repo，故用 PREFER_PROJECT 避免冲突
    repositoriesMode.set(RepositoriesMode.PREFER_PROJECT)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "IconForge"
include(":app", ":template")
