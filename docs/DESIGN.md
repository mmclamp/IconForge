# IconForge 图标工坊 — UI 设计方案

> 本文档是 Figma 设计稿的文字版规格，供无法访问 Figma 时直接照此实现。
> Figma 原稿：https://www.figma.com/design/p1FC1i8QIZ2fIRYUhiazfu
> （3 个页面：Design System / 制作端 Screens / 模板端 Screens，每屏 390×844）
> 配套：[实施方案 PLAN.md](PLAN.md) · [产品规格 SPEC.md](SPEC.md)

## 1. 设计语言

暖白底 + 墨黑字 + 珊瑚橙强调，圆角卡片，图标网格为视觉主角。
整体气质：手作感、温暖、克制；不用动态取色，保持品牌色一致。

### 色板

| Token | 值 | 用途 |
|---|---|---|
| bg | `#FAF6F0` | 页面背景（暖白） |
| surface | `#FFFFFF` | 卡片/输入框底 |
| ink | `#1C1917` | 主文字、深色按钮 |
| muted | `#78716C` | 次要文字 |
| accent | `#FF5C38` | 强调色（珊瑚橙）：主按钮、选中态 |
| accent-soft | `#FFE8E0` | 强调色浅底（胶囊、选中瓦片） |
| line | `#EDE6DC` | 分隔线、卡片描边 |
| success | `#1F9D66` | 成功/已适配状态 |
| dark-card | `#221D1A` | 深色卡片（导出区等） |

### 字体与字阶

- 字体：Noto Sans SC
- 标题 28 / 800；正文 15；辅助 13；标签 11（大写、加字距）

### 圆角与间距

- 圆角：卡片 20，按钮 16，图标瓦片 18，胶囊全圆
- 间距：4pt 栅格，页面左右边距 20，卡片内边距 16–20，网格间距 12

## 2. 组件（Design System 页）

- **主按钮**：accent 底、白字、圆角 16、高 52
- **次按钮**：surface 底、line 描边、ink 字
- **深色按钮**：ink 底、暖白字（用于深色卡片区）
- **状态胶囊**：accent-soft 底 + accent 字（或 success 浅底 + success 字），全圆
- **输入框**：surface 底、line 描边、圆角 16，标签在框上方（11 号大写标签）
- **图标瓦片**：圆角 18 方块，图标居中，下方 11 号名称；选中态 accent 描边 +
  accent-soft 底
- **包卡片**：圆角 20 surface 卡，左侧封面图标预览（4 枚小图标拼贴），
  右侧名称/图标数/版本，右上角状态胶囊
- **底部 Tab / 二级 Tab**：统一遵循 §7「透明玻璃导航与 Q 弹动效」（制作端与模板端同一 UX）
- **导出检查清单**：逐行「✓/! + 项目 + 状态」，通过 success 色，警告 accent 色
- **四步进度**：检查模板 → 注入资源 → 打包对齐 → 签名，横向步骤点 + 连线，
  当前步 accent，完成步 success

## 3. 制作端 4 屏

### 01 我的图标包
- 顶部：大标题「我的图标包」+ 副标题（共 N 个包）
- 包卡片列表（示例数据：暖阳手绘 / 深海极简 / 奶油圆角），
  每卡：封面拼贴、名称、图标数、版本、状态胶囊（已导出/草稿）
- 右下或底部：新建按钮（主按钮样式）
- 空状态：居中图标 + 「还没有图标包」+ 新建按钮

### 02 包编辑器 · 图标
- 顶部：返回 + 包名 + 更多菜单
- 图标网格（4 列瓦片）：图标 + 名称；已适配的瓦片带 success 小点
- 导入入口：网格首格为虚线框「+ 导入」（多选 PNG）
- 点选瓦片：底部弹出操作（查看/改名/删除/去适配）
- 底部：液态玻璃 Tab（图标/适配/外观/导出）

### 03 适配
- 顶部：标题「适配管理」+ 两个并列入口按钮「适配本机应用」（accent-soft +
  accent 描边）与「自定义适配」（surface + line 描边）；**不常驻搜索框**
- 二级 Tab（§7 透明玻璃胶囊）：「已适配 (N)」/「待适配 (M)」
- 「适配本机应用」弹窗：搜索应用名/包名 + 多选勾选 + **全选/取消全选**
  （作用于当前筛选结果）→「加入待适配 (N)」，确认后自动切到待适配 Tab
- 已适配列表：行 = 应用图标 + 应用名 + 包名 + 绑定图标名，点击改绑图标，
  右侧「解除」；「自定义适配」用于未安装应用的自定义包名绑定
- 待适配列表：点击条目弹出图标选择网格，绑定后自动移入已适配

### 04 外观与导出
- 外观表单：名称/作者/描述/版本名/版本号/应用包名/申请邮箱（输入框组）
- 启动图标、遮罩（iconback/iconmask/iconupon）三格上传位
- 缩放 factor 滑杆
- 深色导出卡（dark-card）：导出检查清单 + 四步进度 + 主按钮「导出图标包」
- 签名状态行：指纹缩略 + 「管理」入口

## 4. 模板端 2 屏（生成包内）

### T1 图标包主页
- 顶部：包名（app_name）+ 作者/版本/图标数/适配数统计 + 搜索框（应用名/图标名/包名）
- 图标网格（3 列卡片）：上半区独立 64dp 图标，下半区「应用名（13sp Bold ink）+
  图标名（11sp muted）」两行；应用名取自 assets/appfilter.xml 注释或已安装应用标签，
  未绑定时仅显示图标名；禁止裸资源名与图标混排
- 点按已绑定图标：打开对应应用（多应用列出选择）；未绑定提示图标名
- 底部：悬浮透明玻璃 Tab（图标/关于），见 §7

### T2 关于与申请
- 包信息卡：名称/作者/版本/描述
- 申请区：未适配应用列表（勾选）+ 申请邮箱 + 「发送申请」主按钮

## 5. 实现映射（Compose）

- 色板 → 自定义 `ColorScheme`（light），不启用 dynamicColor；
  token 名与上表一致，集中定义在 theme 文件
- 字阶 → `Typography` 对应 displaySmall/titleLarge/bodyMedium/labelSmall
- 组件抽取：`PackCard`、`IconTile`、`StatusPill`、`LabeledTextField`、
  `ExportChecklist`、`StepProgress`、`LiquidGlassBottomBar`、`LiquidGlassSubTabBar`
  （统一由 `LiquidGlassSegmentedTabs` 绘制，参数见 §7）
- 图标网格 `LazyVerticalGrid`（4 列），列表 `LazyColumn`
- 页面切换与底栏指示器联动（Pager），动效参数见 §7 / PLAN.md 第 10 节
- 模板端（零依赖纯 Java/View）与制作端共用同一套色板与 §7 玻璃导航 UX：
  `template/.../NavBar.java` + `nav_ic_*.xml`，用半透明高光胶囊 +
  `OvershootInterpolator` 实现等价观感与手感，不引入外部模糊库

## 6. 备注

- 设计稿 8 个画板均已截图检查；最后一轮小修复（截断/对齐）因 Figma
  Starter 计划 MCP 额度耗尽未再截图复验，实现时以本文档数值为准。
- 示例数据（包名、图标数等）仅为设计占位，勿写死进代码。

## 7. 项目级 UX 规范：透明玻璃导航与 Q 弹动效

制作端底部导航、适配页二级 Tab、模板端底部导航统一采用这一套方案；
后续新增同级导航或分段控件必须复用，不得另起一套样式。

### 7.1 几何与层级

| 项 | 制作端底栏 | 适配页二级 Tab | 模板端底栏 |
|---|---|---|---|
| 胶囊高 | 64dp | 52dp | 64dp |
| 槽位高 | 56dp | 44dp | 56dp |
| 左右外边距 | 28dp | 20dp | 28dp |
| 底部留白 | navBars inset + 8dp | — | navBars inset + 8dp |
| 内边距 / 圆角 | 4dp / 32dp 全圆 | 4dp / 32dp 全圆 | 4dp / 32dp 全圆 |
| 投影 | radius 10dp，alpha 0.10（浅）/ 0.20（深） | 同左 | elevation 8dp |
| 指示器 | 第二块玻璃：高 = 槽位高，宽 = 单槽宽，胶囊形 | 同左 | 同左 |

> 踩坑约定：`drawBackdrop` 必须采样由 `layerBackdrop` 记录的**兄弟内容层**。
> 把玻璃容器放进 `layerBackdrop` 内部会采不到背景，玻璃胶囊直接不可见；
> 因此适配页为二级 Tab 单独建一层 `rememberLayerBackdrop` 并悬浮在内容层之上。

### 7.2 玻璃材质链

- **制作端（Compose / miuix-blur）**：vibrancy（饱和度 1.5）→ blur(4dp) →
  lens（底栏折射高度 24dp / 折射量 24dp；二级 Tab 10dp / 14dp +
  depthEffect + chromaticAberration 0.5）→ surface 40% 不透明 →
  双光源白色 12% 边缘高光描边。指示器为第二块玻璃，折射背后内容。
- **模板端（零依赖纯 Java/View）**：保持同一悬浮胶囊 + 第二块指示器的观感与手感，
  用半透明白胶囊（亮 40% / 暗 25%）+ 高光描边（亮 12% / 暗 24%）+
  elevation 8dp 投影 + 指示器（亮 黑 10% / 暗 白 20%）等价实现，
  随右上角 🌛/☀️ 明暗切换联动（`Ui` 色板，SharedPreferences 持久化），
  **不引入 miuix-blur 等外部依赖**
  （`template/.../NavBar.java` + `res/drawable/nav_ic_*.xml`）。

### 7.3 交互物理（Q 弹）

- 指示器跟随（v2 贴手手感）：按住底栏拖动时 snapTo 直接贴手
  （pill 中心正对手指、槽位中点翻选、边缘 7dp 指数橡皮筋），起手 REACH
  弹簧够向按下处、松手 GLIDE 落位；内容区 Pager 滑动时按 Pager 连续进度
  1:1 跟随；拖动过程只做高亮预览，页面内容松手才切换
- 模板端 `OvershootInterpolator(2f)`：指示器滑动 280ms + 拉伸 morph 300ms、
  选中缩放 260ms；按下压扁至 0.92（90ms）松手过冲回弹
- 选中内容缩放：`spring(dampingRatio = 0.6f, stiffness = 380f)` 至 1.15x
- FAB 液态按压：按下压扁至 0.92、松手 MediumBouncy 过冲回弹；仅液态玻璃
  模式生效，M3 模式保留 Material 默认波纹（`ui/FabLiquid.kt`）
- 触感反馈：`HapticFeedbackType.TextHandleMove`（模板端 API 27+ 同常量，
  更低版本退回 `KEYBOARD_TAP`）
- 模板端切页延迟 180ms 再 `startActivity` 并 `finish()` 当前页（目标页全新
  构建；复用栈底 Activity 会让导航选中态过期，再点原 Tab 被
  `idx==activeIndex` 吞掉），转场为交叉溶解：新页 0.96→1 缩放淡入、旧页
  保持不透明垫底（`res/anim/page_enter.xml` / `page_hold.xml`），淡出旧页
  会露出黑底造成亮色主题下「一闪一闪」

### 7.4 色彩、降级与无障碍

- 选中 accent `#FF5C38`，未选中 muted `#78716C`（白底 4.8:1，满足 4.5:1）
- 图标 20dp + 文字 10sp；每项有 contentDescription / `Role.Tab` + `selected` 语义
- API < 33 或无 RuntimeShader 自动降级为不透明胶囊 + accent 15% 指示器
- 深浅色走语义色，不写死系统色值

### 7.5 状态保持（制作端）

- Tab 切换经 `AnimatedContent` 会移除旧组合；含表单输入的 Tab 必须用
  `rememberSaveableStateHolder()` + `SaveableStateProvider(tab)` 保留草稿，
  否则切回时未保存内容会按 `pack` 旧值重置（外观页曾出现此问题）
- 跨 Tab 的业务列表状态（如待适配应用）放 `MainViewModel` 的 StateFlow，
  不放在单个 Tab 的局部 `remember` 中
