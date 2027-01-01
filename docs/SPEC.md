# IconForge 图标工坊 — 产品规格（clean-room，基于调研结论）

## 产品定义
一款 Android 图标包制作 App：用户在手机上管理图标包（图标、适配、遮罩），
一键导出为可安装、可被第三方启动器识别的图标包 APK。
实现方式与调研样本一致的核心路线：**预编译模板 APK + 二进制资源注入 + 重打包对齐 + 签名**，
但做三点改进：①每个图标包可自定义包名（改写二进制 Manifest/arsc 包名字符串），可共存；
②签名密钥由用户在本机生成/导入，不内嵌私钥；③不加壳、不做盗版校验。

## 模块
- `app/` 制作端，包名 `com.mmclamp.iconforge`，minSdk 26，target/compileSdk 37。
  技术栈更正（2026-12-31）：与 PLAN.md/DESIGN.md/README 对齐，UI 层采用 **Kotlin + Jetpack Compose + Material 3**；
  打包引擎保持**纯 Java**（JVM 可测）。第三方依赖：`com.android.tools.build:apksig`（官方签名库）、
  `top.yukonga.miuix.kmp:miuix-blur`（液态玻璃背景采样与透镜折射，API < 33 自动降级）。
- `template/` 图标包模板，包名 `com.mmclamp.iconforge.template`，minSdk 26，纯 Java + 框架 View，零依赖。
  构建时把 template 的 unsigned release APK 拷进 app 的 `assets/template.apk`（Gradle task 自动完成）。

## 设计语言（Figma 与 App 共用）
- 风格：暖白底 + 墨黑字 + 珊瑚橙强调，圆角卡片，图标网格为视觉主角。
- 色板：bg #FAF6F0，surface #FFFFFF，ink #1C1917，muted #78716C，accent #FF5C38，
  accent-soft #FFE8E0，line #EDE6DC，success #1F9D66，dark-card #221D1A。
- 字阶：标题 28/800，正文 15，辅助 13，标签 11 大写字距。
- 圆角：卡片 20，按钮 16，图标瓦片 18；间距 4pt 栅格，页面边距 20。

## 制作端页面
1. 我的图标包：包卡片列表（封面图标预览、名称、图标数、版本），新建按钮，空状态。
2. 包编辑器（底部 Tab：图标 / 适配 / 外观 / 导出）
   - 图标：网格展示，导入 PNG（可多选），点选查看/删除/改名。
   - 适配：已适配列表（应用名+组件+对应图标），为图标选择已安装应用进行适配，未适配应用提示。
   - 外观：包名、作者、描述、版本名/号、应用包名（applicationId）、启动图标、遮罩 iconback/mask/upon、缩放 factor、申请邮箱。
   - 导出：导出前检查清单（图标数、适配数、包名合法性、签名状态），导出按钮，进度四步（检查模板→注入资源→打包对齐→签名），完成后写入应用内 exports 目录，列表管理（高亮刚导出的、行内分享 / 直接安装 / 删除）。
3. 签名身份：首次导出自动生成 RSA 2048 密钥保存在应用私有目录；设置页可查看指纹、导出/导入 keystore（PKCS12）。
4. 设置页：底栏样式（液态玻璃 / M3）、主题（跟随系统 / 浅色 / 深色）、强调色、开源致谢。
5. 导入：支持导入社区图标包 APK（解析 drawable 与 appfilter.xml 建包）、从已安装的图标包应用导入。

## 数据存储（制作端私有目录）
`packs/<packId>/pack.json`（名称/作者/描述/版本/包名/缩放/邮箱）、
`packs/<packId>/icons/<iconId>.png`、`icons.json`（id/名称）、
`adaptations.json`（iconId/包名/Activity/应用名）、
`masks/icon_{back,mask,upon}.png`、`launcher.png`。
JSON 用 org.json（框架自带）。

## 模板端页面与占位资源
- Splash→Main（底部 Tab：图标 / 关于）；图标页读 assets/drawable.xml 网格展示（getIdentifier 按名取 drawable，包名用 getPackageName() 动态获取）；
  关于页显示 app_name/author/version/description 与申请邮箱，未适配应用列表+邮件申请。
- Manifest 声明主流启动器图标包 Intent（Nova/TeslaCoil、ADW、Apex、Smart、GO、Sony、LG、Next、TSF、Turbo、Solo、Atom、LauncherPro 等）与 `org.adw.launcher.THEMES` 等，Activity 类名用相对名。
- 占位：res/xml/appfilter.xml（scale + 占位 item）、res/xml/drawable.xml（占位 item）、
  assets/appfilter.xml、assets/drawable.xml 明文占位、drawable-nodpi/placeholder.png、
  mipmap/ic_launcher.png、字符串 app_name/author/version/description/
  main_title/request_email/template_flag=iconforge。
- 不声明 INTERNET；仅 QUERY_ALL_PACKAGES（申请页扫描应用需要，targetSdk 37 需声明 queries 或该权限，模板用 QUERY_ALL_PACKAGES 并在 README 说明）。

## 打包引擎（app 内，纯 Java，可 JVM 单测）
输入：模板 APK 字节、Pack 数据、图标/遮罩文件、签名密钥。
步骤：
1. 解压模板到临时目录（java.util.zip）。
2. ArscEditor：解析 resources.arsc；改字符串（app_name 等）；追加 drawable/raw 条目
   （全局字符串池追加 name+path，克隆默认配置首个 entry，递增计数）；改包名
   （ResTable_package name 字段 + 全局字符串池中含旧包名的字符串替换）。
3. AxmlEditor：解析二进制 XML；改 Manifest package/versionCode/versionName；
   向 appfilter/drawable 根节点追加 item/category/iconback/iconmask/iconupon/calendar 节点
   （克隆占位子节点改标签与属性，字符串池追加）；删除占位节点；改 scale factor（float 位模式）。
4. 生成明文 assets/appfilter.xml、assets/drawable.xml（与二进制版内容一致）。
5. 注入文件：图标→res/drawable-nodpi/<name>.png，遮罩→res/raw/imgN.png，
   启动图标覆盖 mipmap/ic_launcher.png；删除旧 META-INF 签名。
6. ZipAlignWriter：自写 ZIP 写入器，resources.arsc 与 .so 用 Stored 并以 extra field 填充
   对齐到 4 字节（.so 4096），其余 Deflate。
7. apksig 签名 v1+v2+v3，minSdk 26。
输出：签名 APK 文件；写入制作端私有 exports 目录，支持行内分享与调起系统安装器直接安装。

drawable 命名：图标名转安全名（小写字母数字下划线，中文用 icon_<id> 兜底），重名加后缀。
组件清洗：仅保留 [0-9A-Za-z._$/{}]。

## 仓库与 CI
- GitHub 仓库 `mmclamp/IconForge`（先私有，可改公开）。
- GitHub Actions：push/PR 时 JDK17 构建 app+template、跑 JVM 单测、上传 APK artifact；
  tag v* 时建 Release 附 APK。
- README：产品介绍、截图位（Figma 链接）、架构图（文字）、构建方法、与调研样本的异同、安全说明（密钥自持）。

## 验收（闭环）
1. Figma 文件含设计系统+制作端 4 页+模板端 3 页，可打开查看。
2. `./gradlew :app:assembleRelease` 成功，APK 可安装（至少 aapt 校验+签名校验通过）。
3. 桌面 JVM 用引擎+真实 template.apk+示例图标导出一个图标包 APK：
   apksigner verify 通过、aapt dump 包名/版本正确、appfilter/arsc 条目可解析。
4. GitHub 仓库已推送，Actions 构建绿，Release/artifact 有 APK。
