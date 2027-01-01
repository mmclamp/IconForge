<div align="center">

# IconForge · 图标工坊

**在手机上制作 Android 图标包 —— 管理、适配、一键导出已签名的图标包 APK**

[![CI](https://github.com/mmclamp/IconForge/actions/workflows/ci.yml/badge.svg)](https://github.com/mmclamp/IconForge/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/mmclamp/IconForge)](https://github.com/mmclamp/IconForge/releases)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)
![Platform](https://img.shields.io/badge/platform-Android-3DDC84)
![API](https://img.shields.io/badge/API-26%2B-3DDC84)

制作端（Kotlin + Jetpack Compose）· 模板端（零依赖纯框架 View）

</div>

---

## ✨ 功能特性

**制作与适配**

- 图标管理：批量导入 PNG、重命名、删除，网格预览
- 应用适配：将图标绑定到已安装应用（生成 `appfilter.xml`），支持为未安装应用自定义包名适配
- 图标遮罩：`iconback` / `iconmask` / `iconupon` / 启动器图标
- 社区图标包导入：选择他人发布的图标包 APK，自动解析 drawable 资源与 `appfilter.xml`（按最高密度去重、组件顺序无关）

**导出与管理**

- 一键导出：产出已签名（v1 + v2 + v3）的图标包 APK，可被第三方启动器直接识别
- 导出管理：列表展示（大小 / 时间），行内分享、直接安装、删除
- 隐私友好：签名密钥由用户在本机生成并持久复用，制作端不联网

**界面**

- 液态玻璃底栏：背景实时采样 + 透镜折射 + 高光描边（AGSL RuntimeShader，低版本自动降级为不透明胶囊）
- 液态动效：底栏跟手拖动、指示器 Q 弹落位、FAB 按压压扁回弹，设置页可切换回 Material 3 模式（保留波纹）
- 模板应用：图标网格预览 / 搜索 / 关于与适配申请，液态底栏、明暗模式切换（🌛 / ☀️）

**与其他工具相比**

- 每个图标包可自定义包名 → 多包共存安装
- 签名密钥自持，产物不加壳、无盗版校验

## 🔧 实现原理

不在手机上做源码编译，而是「预编译模板 APK + 二进制资源注入 + 重打包对齐 + 签名」四步流水线：

1. **检查模板**：校验模板 APK 结构（必需条目齐全）
2. **注入资源**：直接编辑二进制 `resources.arsc` 与二进制 XML —— 追加 drawable/raw 条目、改字符串与包名，同步生成明文版 `assets/appfilter.xml` / `assets/drawable.xml`
3. **打包对齐**：自写 ZIP 写入器，`resources.arsc` Stored 并 4 字节对齐，`.so` 4096 对齐，其余 Deflate
4. **签名**：官方 [apksig](https://developer.android.com/tools/revisions/apksigner) 做 v1 + v2 + v3 签名

引擎位于 `app/src/main/java/.../engine/`，纯 Java、JVM 可测：

| 模块 | 职责 |
| --- | --- |
| `ArscEditor` | resources.arsc 解析 / 改字符串 / 追加条目 / 改包名 |
| `AxmlEditor` | 二进制 XML 解析 / 改属性 / 追加节点 |
| `StringPool` | UTF-8 / UTF-16LE 字符串池读写 |
| `ZipAlignWriter` | 带对齐填充的 ZIP 写入器 |
| `PackExporter` | 四步导出流水线 |
| `SigningIdentity` | RSA-2048 密钥与自签名证书生成（手工 DER 编码，无 `sun.security` 依赖） |
| `IconPackApkParser` | 社区图标包 APK 解析（导入） |

## 📦 下载

前往 [Releases](https://github.com/mmclamp/IconForge/releases) 下载最新 APK，安装后即可使用。

导出的图标包 APK 在应用内即可直接安装（首次需允许「安装未知应用」），或通过分享发送给他人。

## 🛠 构建

要求：JDK 17、Android SDK（compileSdk 37）。

```bash
# 构建调试 APK
./gradlew :app:assembleDebug

# 全量单元测试（引擎 JVM 测试 + 应用 JVM 测试）
./gradlew testDebugUnitTest
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

## 🧭 项目结构

```
app/src/main/java/com/mmclamp/iconforge/engine/   导出引擎（纯 Java，JVM 可测）
app/src/main/kotlin/com/mmclamp/iconforge/
├── data/        包数据层（JSON + 私有目录存储）
├── ui/          界面（液态玻璃底栏、包编辑器、导出管理）
│   └── liquid/  玻璃效果扩展（透镜折射 / 鲜活性）
└── engine/      图标包 APK 解析（Kotlin）
template/                                        模板应用（打进导出产物，MIT 单独许可）
└── src/main/java/.../template/  纯框架 View，零第三方依赖
docs/                                            设计（DESIGN）/ 计划（PLAN）/ 规格（SPEC）
```

## 📚 文档

- [docs/DESIGN.md](docs/DESIGN.md) — UI 设计方案（含 [Figma 设计稿](https://www.figma.com/design/p1FC1i8QIZ2fIRYUhiazfu)）
- [docs/PLAN.md](docs/PLAN.md) — 实施计划
- [docs/SPEC.md](docs/SPEC.md) — 产品规格

## 🙏 第三方依赖

- [apksig](https://developer.android.com/tools/revisions/apksigner)（Apache 2.0）— APK 签名
- [miuix-blur](https://github.com/miuix-kotlin-multiplatform/miuix)（Apache 2.0）— 液态玻璃背景采样 / 透镜折射（AGSL RuntimeShader，API < 33 自动降级）

其余界面均为 Jetpack Compose / 框架 View 实现，模板端零第三方依赖。

## 📄 许可证

- 本项目（制作端与引擎）采用 [GPL-3.0](LICENSE) 许可 © 2026 mmclamp
- `template/` 模板模块采用 [MIT](template/LICENSE) 独立许可——通过 IconForge 导出的图标包 APK 不承担 GPL 义务，图标内容版权归图标作者所有
