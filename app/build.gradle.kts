import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// 签名凭据：keystore.properties 不入库（.gitignore），本地/CI 自行提供
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.isFile) f.inputStream().use { load(it) }
}

android {
    namespace = "com.mmclamp.iconforge"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.mmclamp.iconforge"
        minSdk = 26
        targetSdk = 37
        versionCode = 10
        versionName = "0.6.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // debug 与 release 共存，互不覆盖安装
            applicationIdSuffix = ".debug"
        }
        release {
            // R8 代码压缩 + 资源收缩：strip 掉 material-icons-extended 未用图标等，
            // APK 从 ~14MB 降到 ~6MB（release 混淆属常规发布配置）
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystoreProps.isNotEmpty()) {
                signingConfig = signingConfigs.create("release") {
                    // 相对路径按仓库根解析（CI 里 keystore 放根目录），绝对路径同样适用
                    storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                    storePassword = keystoreProps.getProperty("storePassword")
                    keyAlias = keystoreProps.getProperty("keyAlias")
                    keyPassword = keystoreProps.getProperty("keyPassword")
                }
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    testOptions {
        unitTests {
            // 引擎集成测试默认读取构建出的真实模板：src/main/assets/template.apk
            all { it.systemProperty("iconforge.templateApk", layout.projectDirectory.file("src/main/assets/template.apk").asFile.absolutePath) }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.miuix.blur)
    // 打包引擎签名依赖（官方 apksig）
    implementation(libs.apksig)
    testImplementation(libs.junit)
    // 本地单测里用真实的 org.json（Android SDK 的 org.json 在 JVM 单测中是空壳会抛 not-mocked）
    testImplementation("org.json:json:20231013")
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// 构建前确保 template 模块产出 unsigned release APK 并拷入 assets/template.apk
tasks.named("preBuild") {
    dependsOn(":template:copyTemplateApk")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
