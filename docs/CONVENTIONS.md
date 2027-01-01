# 开发规范

本文档约定 IconForge 的开发流程与代码约束，所有改动提交前须满足。

## 1. 项目结构

| 模块 | 说明 | 许可证 |
|---|---|---|
| `app/` | 制作端主应用（Kotlin + Jetpack Compose，Material 3） | GPL-3.0 |
| `template/` | 导出图标包内嵌的模板应用（纯 Java，零第三方依赖） | MIT（独立授权） |

- 模板模块保持零依赖：只用 `android.*` 框架 API，不引入 AndroidX / AppCompat。
- 主应用界面一律 Jetpack Compose；打包、签名等非 UI 逻辑放 `engine/`。

## 2. 构建与验证

- 构建命令：`./gradlew :app:assembleDebug :app:testDebugUnitTest`
- 单测与真机验证都通过后才可提交。AGSL/RuntimeShader 属运行时编译，构建通过不代表可用，
  必须在真机渲染确认（覆盖 shader 所在页面的每个分支，如色散开/关两态）。
- 真机验证最小集合：受影响页面打开无崩溃、核心交互可用、logcat 无 FATAL 与 shader 编译错误。
- 改模板模块时另跑 `./gradlew :template:assembleDebug` 并真机验证模板应用。

## 3. AGSL / RuntimeShader 约束

- shader 源码字符串内禁止 Kotlin 风格尾逗号（参数表以 `,` 结束会直接编译失败）。
- 字面量避免科学计数法（`1e-6`），写成十进制（`0.000001`）。
- uniform 命名统一 `u` 前缀；每个 `RuntimeShaderEffect` 必须带唯一 key 便于缓存。
- 明暗两种状态都要真机过一遍。

## 4. UI 与交互

- 用户可见文案一律中文、只描述功能、不带出处。
- 明暗模式依平台惯例：默认跟随系统，应用内切换作为手动覆盖并持久化。
  主应用经 `ThemeMode`（跟随系统/浅色/深色）；模板经 `Ui.night()`（无手动记录时回退系统）。
- 弹簧动画沿用既有手感参数；底栏 / FAB 相关改动须真机拖动验证。
- 模板零依赖：明暗用框架 Material 双主题切换，不引 DayNight。

## 5. 版本与提交

- 语义化版本 `MAJOR.MINOR.PATCH`，发布打 tag `vX.Y.Z`；发布前跑全量构建与真机冒烟。
- 提交大颗粒化：一个功能批次一个 commit，message 用英文 conventional 风格。
- 推送用 `--force-with-lease`，不用裸 `--force`；GitHub 访问按需开关代理。

## 6. 许可证与合规（红线）

1. 主项目 GPL-3.0，`template/` MIT 双许可。引入依赖或引用代码前先确认许可证兼容
   （接受 Apache-2.0 / MIT / BSD；引入 copyleft 依赖须先评估传染范围）。
2. 禁止复制第三方代码；需要借鉴实现时 clean-room 重写为自有表达，不得保留原文件
   的结构性注释与归属声明（数学公式不受版权保护，表达受——重写即换表达）。
3. 新增依赖必须同步登记到 CreditsScreen 的 `CREDITS` 列表（名称 / 用途 / 许可证 / 主页）。
4. 任何用户可见文案、注释、文档、构建配置不得出现「参考 / 借鉴某项目」类归属表述，只描述功能；
   改编自 Apache-2.0 的代码要么保留其要求的声明，要么整体重写后移除。
5. 不提交任何密钥、签名文件、密码；发布签名材料只存本机。
6. `template/LICENSE`（MIT 声明）不得删除——MIT 要求分发副本携带版权与许可声明，
   模板关于页的声明行同步保留。

## 7. 本地专属文件

- `CLAUDE.md` 与 `CHANGELOG.local.md` 仅存本机（`.git/info/exclude` 忽略），绝不提交上传。
- 每批改动完成后在 `CHANGELOG.local.md` 顶部记录一条（日期 / 摘要 / commit）。
