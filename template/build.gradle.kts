plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.mmclamp.iconforge.template"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.mmclamp.iconforge.template"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// 把 unsigned release APK 拷入制作端 assets/template.apk
// （SPEC.md：构建时自动完成，制作端导出引擎以此为输入）
val copyTemplateApk = tasks.register<Copy>("copyTemplateApk") {
    dependsOn("assembleRelease")
    from(layout.buildDirectory.file("outputs/apk/release/template-release-unsigned.apk"))
    into(rootProject.projectDir.resolve("app/src/main/assets"))
    rename { "template.apk" }
}
