# IconForge 图标工坊 — 实施方案

> 版本：v1（2026-12-31）
> 配套文档：[产品规格 SPEC.md](SPEC.md) · [Figma 设计稿](https://www.figma.com/design/p1FC1i8QIZ2fIRYUhiazfu)

## 1. 背景与目标

市面上的图标包制作工具（调研样本：Icon Pack Creator 1.0.38）能在手机上把用户图标
打包成可安装的图标包 APK，其核心路线是「预编译模板 + 二进制资源注入」，体积小、
无需手机端编译工具链。但样本有三个明显问题：

1. 生成包共用模板包名，多个图标包无法共存、会互相覆盖；
2. 签名私钥内嵌在应用资源中，任何人逆向后都能冒用同一签名；
3. 生成包带 DEX 壳和盗版校验，代码不透明。

**目标**：用同一条成熟路线做一款干净的开源实现，修掉以上三点：
每个图标包可自定义包名、签名密钥由用户在本机生成/导入、不加壳无校验。

## 2. 总体方案

不做手机端源码编译。制作端 App 内置一个预编译的图标包模板 APK，导出时：

```
检查模板 → 注入资源 → 打包对齐 → 签名 → 写出 APK
```

- **注入资源**：直接编辑模板的 `resources.arsc`（改字符串、追加 drawable/raw
  条目、改包名）与二进制 XML（Manifest 版本信息、appfilter/drawable 节点），
  并同步生成明文版 `assets/appfilter.xml` / `assets/drawable.xml` 兼容不同启动器；
- **打包对齐**：自写 ZIP 写入器，`resources.arsc` 用 Stored 并 4 字节对齐，
  `.so` 4096 对齐，其余 Deflate；
- **签名**：官方 apksig 做 v1 + v2 + v3 签名（minSdk 26），密钥用户自持。

这条路线的好处：制作端体积小（无 aapt/apktool/Gradle）、导出快（纯文件操作）、
生成包结构标准（启动器按 appfilter + drawable 名识别）。

## 3. 模块划分

| 模块 | 说明 | 状态 |
|---|---|---|
| `engine/` 打包引擎 | 纯 Java、JVM 可测：ArscEditor / AxmlEditor / StringPool / ZipAlignWriter / PackExporter / SigningIdentity / IconPackApkParser | ✅ 已完成，单测 + 集成测试通过 |
| UI 设计 | Figma：设计系统 + 制作端 4 屏 + 模板端 2 屏 | ✅ 已完成 |
| `app/` 制作端 | Kotlin + Jetpack Compose + Material 3，包名 `com.mmclamp.iconforge`，minSdk 26 / targetSdk 37 | ✅ 已完成（真机验证通过） |
| `template/` 图标包模板 | 轻量模板 App，构建时把其 APK 拷入制作端 `assets/template.apk` | ✅ 已完成（真机验证通过） |
| CI | GitHub Actions：构建 + 单测 + artifact，tag 触发 Release | ✅ 已配置（ci.yml） |

## 4. 制作端功能方案

页面结构（与 Figma 设计稿一一对应）：

1. **我的图标包**：包卡片列表（封面预览、名称、图标数、版本）、新建、空状态；
2. **包编辑器**（底部 Tab：图标 / 适配 / 外观 / 导出）
   - 图标：网格展示、多选导入 PNG、改名/删除；
   - 适配：为图标绑定已安装应用的组件（包名 + Activity），未适配应用提示；
   - 外观：名称/作者/描述/版本/应用包名/启动图标/遮罩（iconback、iconmask、
     iconupon）/缩放 factor/申请邮箱；
   - 导出：导出前检查清单、四步进度、写入应用内 exports 目录、导出后列表内可直接安装/分享；
3. **签名身份**：首次导出自动生成 RSA 2048 密钥存应用私有目录；可查看指纹、
   导出/导入 PKCS12 keystore。

数据存储（应用私有目录，JSON + PNG 文件，无数据库依赖）：
`packs/<packId>/pack.json`、`icons/`、`icons.json`、`adaptations.json`、
`masks/`、`launcher.png`。细节见 SPEC.md。

## 5. 模板端方案

- 页面：图标（读 `assets/drawable.xml` 网格展示）/ 关于与申请（包信息 +
  未适配应用邮件申请）；
- Manifest 声明主流启动器的图标包 Intent（Nova、ADW、Apex、Smart、GO、
  Sony、LG、Next、TSF、Turbo、Solo、Atom、LauncherPro 等）；
- 占位资源：二进制 + 明文双份 appfilter/drawable、placeholder 图、
  启动图标、字符串资源（app_name/author/version/description/main_title/
  request_email/template_flag）；
- 权限最小化：不声明 INTERNET，仅申请页扫描应用所需的 QUERY_ALL_PACKAGES；
- 运行时按 `getPackageName()` 动态解析资源，配合引擎改包名实现多包共存。

## 6. 引擎方案（已落地）

引擎 API：`PackExporter.export(Request)`，四步进度回调
（检查模板 → 注入资源 → 打包对齐 → 签名）。关键设计：

- **arsc 编辑**：单 package 解析；新增条目资源名进 keyStrings 池、路径进全局池；
  改字符串追加新值并重指向，避免共享槽连带修改；改包名同步 Manifest 相对类名
  展开、provider authorities 与 targetPackage；
- **AXML 编辑**：字符串池只追加不重排；克隆占位子节点追加 item/category/
  遮罩/calendar 节点；scale factor 用 float 位模式写入；
- **组件清洗**：组件字符串仅保留 `[0-9A-Za-z._$/{}]`；
- **drawable 命名**：`^[a-z][a-z0-9_]*$` 严格校验，中文名兜底生成安全名；
- **安全**：zip-slip 防护；不内嵌任何私钥；失败抛中文异常并保留工作目录便于排查。

已知限制：新 arsc 条目只进默认配置（靠资源回退解析）；不支持 sparse/compact
条目克隆；ZIP 不支持 ZIP64；启动图标单图覆盖所有密度。详见引擎源码注释。

## 7. 里程碑

1. ✅ 调研样本打包实现，形成研究报告；
2. ✅ Figma 设计系统 + 制作端/模板端共 7 屏；
3. ✅ 打包引擎 + 单测 + 真实模板集成测试（改包名、中文名、双份 appfilter、
   对齐、v1+v2+v3 签名全链路）；
4. ✅ 制作端 App（Compose）+ 模板模块，本地构建出可安装 APK；
5. ✅ GitHub Actions CI + Release；
6. 🚧 真机验证：导出→安装已在真机全链路跑通（v0.5.3），主流启动器识别与应用待逐个验证；
7. ⏳ 迭代：动态日历图标、OnePlus 动态时钟/天气、多遮罩、自动分类。

## 8. 验收标准

1. Figma 设计稿可打开，含设计系统 + 7 屏；
2. 制作端 APK 构建成功、可安装；
3. 用引擎 + 真实模板导出示例图标包：`apksigner verify` 通过、包名/版本正确、
   appfilter/arsc 条目可解析；
4. 仓库 CI 绿，Release/artifact 有 APK；
5. 生成包能在至少一个主流启动器上被识别并应用图标。

## 9. 风险与对策

- **启动器兼容性**：appfilter 格式各启动器有差异 → 双份（二进制 + 明文）同步
  生成，Manifest 覆盖主流 Intent，真机逐个验证；
- **arsc 编辑边界**：复杂模板（多配置、sparse 条目）可能失败 → 模板自产自控，
  结构固定，引擎对不支持的情况明确报错而非生成坏包；
- **签名与升级**：用户丢失密钥则生成包无法覆盖升级 → 导出/导入 keystore +
  首次生成时提示备份；
- **包名冲突**：自定义包名可能与已有应用冲突 → 导出前检查清单做合法性与
  已安装冲突提示。

## 10. 底部导航：iOS 液态玻璃悬浮栏

制作端包编辑器的底部 Tab（图标 / 适配 / 外观 / 导出）、适配页二级 Tab
（已适配 / 待适配）与模板端底部 Tab（图标 / 关于）统一采用
iOS 风格的悬浮玻璃胶囊导航栏。
项目级 UX 规范以 DESIGN.md 第 7 节为准；研究记录见仓库外研究报告，
此处只记落地方案。

### 结构与动效模式

- **悬浮胶囊**：全圆角、高 64dp、内边距 4dp、左右边距 28dp，
  底部边距 = 导航栏 inset + 8dp；投影 radius 10dp。
- **背景采样**：页面内容录制为图层（layerBackdrop），底栏绘制时把背后
  内容采样进胶囊形状，而非窗口模糊。
- **玻璃效果链**（顺序不可换）：饱和度 1.5（vibrancy）→ 4dp 模糊 →
  AGSL 圆角矩形 SDF 边缘折射（lens，24dp）→ 40% 不透明表面色 →
  边缘高光描边（双光源，白色 12%）。
- **指示器为第二块玻璃**：高 56dp、宽 = 单 Tab 宽；强调色 16% 玻璃面 +
  高光描边，滑到哪个 Tab 其图标文字变强调色（本产品默认珊瑚橙 #FF5C38，
  强调色可在设置页更换）。
- **交互物理（v2）**：拖动时指示器由内部弹簧接管，
  snapTo 直接贴手（pill 中心正对手指）、槽位中点翻选、边缘 7dp 指数橡皮筋；
  五段弹簧：REACH(起手够向按下处) / FOLLOW(已弃用，改直连) / GLIDE(松手落位) /
  LIFT(按下压扁回弹) / SET_DOWN(落定)；页面内容松手才切换，拖动过程只做高亮预览。
- **页面切换联动**：内容区 Pager 滑动时指示器位置随页面进度连续移动；
  底栏点击/拖动松手则页面跟随落位。
- **FAB 液态按压**：全部 FAB 按下压扁至 0.92、松手 MediumBouncy 回弹，
  仅液态玻璃模式生效；M3 模式保留 Material 默认波纹。

### 依赖与降级

- 制作端依赖 miuix-blur（版本锁定并在 README 注明出处与许可证）；
  模板端保持零依赖纯框架 View，用 40% 白胶囊 + 高光描边 + 投影 +
  `OvershootInterpolator` 弹簧实现等价观感与手感，见 DESIGN.md §7.2–7.3。
- AGSL RuntimeShader 需 Android 13+；不支持时降级为不透明胶囊 +
  强调色 15% 指示器色块（图标反色靠反向平移的 Tab 副本）。
- 设置中提供开关（液态玻璃 / 普通底栏），低端机默认关模糊保性能。
- 无障碍：Tab 语义（Role.Tab、selected）、键盘激活、RTL 镜像处理齐全。
