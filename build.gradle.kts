// IconForge 根构建脚本：仅声明插件版本，由子模块应用
// 注：AGP 9 内置 Kotlin 支持，无需 org.jetbrains.kotlin.android
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
