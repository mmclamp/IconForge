# IconForge R8 规则

# 打包引擎签名依赖 apksig：导出链路核心，保守全保留（含 v1/v2/v3 签名器与 zip 操作）
-keep class com.android.apksig.** { *; }
-keep class com.android.apksig.internal.** { *; }

# miuix-blur 的 Vivo 兼容 RuntimeShader：OriginOS 框架会反射调用 @Keep 类的 OEM 方法，
# 库已带 @Keep，这里显式兜底防止误删
-keep class top.yukonga.miuix.kmp.material.VivoRuntimeShader { *; }

# Compose / AndroidX 各库自带 consumer proguard 规则，无需额外 keep
