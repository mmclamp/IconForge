# IconForge 图标工坊

一款 Android 图标包制作工具：在手机上管理图标、适配、遮罩与壁纸，一键导出可被第三方启动器识别的图标包 APK。

## 实现路线

不做手机端源码编译，而是「预编译模板 APK + 二进制资源注入 + 重打包对齐 + 签名」：

1. **检查模板**：校验模板 APK 结构；
2. **注入资源**：直接编辑模板的 `resources.arsc` 与二进制 XML，追加 drawable/raw 条目、改字符串与包名，同步生成明文版 `assets/appfilter.xml` / `assets/drawable.xml`；
3. **打包对齐**：自写 ZIP 写入器，`resources.arsc` Stored 并 4 字节对齐，`.so` 4096 对齐，其余 Deflate；
4. **签名**：使用官方 apksig 做 v1 + v2 + v3 签名，密钥由用户在本机生成/导入，不内嵌任何私钥。

与同类工具相比的改进：每个图标包可自定义包名（可共存安装）、签名密钥自持、不加壳、无盗版校验。

## 当前状态

- ✅ UI 设计：[Figma 设计稿](https://www.figma.com/design/p1FC1i8QIZ2fIRYUhiazfu)（设计系统 + 制作端 4 屏 + 模板端 3 屏）
- ✅ 打包引擎：`app/src/main/java/com/mmclamp/iconforge/engine/`，纯 Java、JVM 可测
  - `ArscEditor`：resources.arsc 解析/改字符串/追加条目/改包名
  - `AxmlEditor`：二进制 XML 解析/改属性/追加节点
  - `StringPool`：UTF-8 / UTF-16LE 字符串池读写
  - `ZipAlignWriter`：带对齐填充的 ZIP 写入器
  - `PackExporter`：四步导出流水线
  - `SigningIdentity`：RSA 密钥与自签名证书生成（手工 DER 编码，无 sun.security 依赖）
  - 单元测试 + 完整导出集成测试已验证（JDK 17 + apksig）
- 🚧 Android App 本体（Kotlin + Jetpack Compose + Material 3）：构建骨架已通
  - Gradle 工程（wrapper 8.10.2 / AGP 8.7.3 / Kotlin 2.0.21 / Compose BOM 2024.12.01）
  - 主题（DESIGN.md 色板/字阶）、Pack 数据层（JSON + 私有目录）、导航与首页「我的图标包」、
    包编辑器骨架（图标/适配/外观/导出 Tab）
  - template 模块已产出 unsigned release APK，构建时自动拷入 `app/assets/template.apk`
  - CI：GitHub Actions（构建 + 单测 + artifact，tag 触发 Release）

实施方案见 [docs/PLAN.md](docs/PLAN.md)，UI 设计方案（Figma 文字版）见 [docs/DESIGN.md](docs/DESIGN.md)，产品规格见 [docs/SPEC.md](docs/SPEC.md)。

## 第三方依赖

- [apksig](https://developer.android.com/tools/revisions/apksigner)（Apache 2.0）：APK 签名
- [Haze](https://github.com/chrisbanes/haze) `1.7.3`（Apache 2.0）：液态玻璃底栏的
  背景采样模糊（PLAN.md §10）；API < 12 自动降级为不透明 tint

## 引擎测试

```bash
# 需要 JDK 17、apksig jar、JUnit 4
javac -cp apksig.jar:junit.jar -d out $(find app/src/main/java app/src/test/java -name '*.java')
java -cp out:apksig.jar:junit.jar:hamcrest.jar org.junit.runner.JUnitCore \
  com.mmclamp.iconforge.engine.StringPoolTest \
  com.mmclamp.iconforge.engine.ZipAlignWriterTest \
  com.mmclamp.iconforge.engine.ComponentCleanTest \
  com.mmclamp.iconforge.engine.SigningIdentityTest
# 完整导出集成测试（需要一个模板 APK）：
java -Diconforge.templateApk=/path/to/template.apk -cp out:apksig.jar:junit.jar:hamcrest.jar \
  org.junit.runner.JUnitCore com.mmclamp.iconforge.engine.PackExporterIntegrationTest
```
