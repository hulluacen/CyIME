# HuIME 个性化操作与布局改造记录（Custom Fork Changelog）

> **开源致谢与分支声明**：本项目 **HuIME**（[`hulluacen/CyIME`](https://github.com/hulluacen/CyIME)）基于开源项目 [Cyletix/CyIME](https://github.com/Cyletix/CyIME)（以及上游 [Xime](https://github.com/kingzcheung/xime)）在 **GNU GPL-3.0** 协议下进行个性化改造。  
> 为遵循上游规范与商标要求，本分支使用独立标识：
> - **应用名称**：`HuIME`
> - **独立包名（`applicationId`）**：`com.hulluacen.huime`（源码内部 `namespace` 保留 `com.kingzcheung.xime`，便于后续跟踪合入上游更新）
> - **版本号**：从 `0.1.0` 起步（不沿用官方 `1.16.x` 版本号）
> - **非官方版本声明**：本版本并非 CyIME 官方发布，使用中遇到的问题请在本仓库反馈。

---

## 从原版 CyIME 无损迁移设置（无需重新配置）

由于更改了独立包名，`HuIME`（`com.hulluacen.huime`）与旧版 `CyIME`（`com.cyletix.cyime`）可在同一台手机上**安全共存**，且**完全兼容原版备份文件**：

1. 打开手机上原有的 **CyIME 设置** → **其他设置** → **备份与恢复** → 点击导出本地备份（生成 `CyIME备份-xxxx.zip`）。
2. 直接安装 `HuIME` 安装包，并在系统设置中启用 **HuIME**。
3. 打开 **HuIME 设置** → **其他设置** → **备份与恢复** → 选择刚才导出的 ZIP 备份文件一键恢复。
4. 确认词库、外观主题、工具栏、按键自定义、手势、剪切板记录全部恢复无误后，再按需卸载旧版 CyIME 即可。

---

## 改造功能总览

### 1. 拼音九键（T9）主界面改造
- **7 键底行布局**：从原版 5 键改为 `!@#` | `中/En` | `123` | `空格(带 0)` | `，` | `。` | `回车`。
  - 左下角 `!@#` 右侧放置 **`中/En`**（短按切中英、长按弹出语言列表）与 **`123`**（切数字键盘）。
  - 空格键右侧（原地球仪位置）改为独立的 **`，`** 与 **`。`**（自动随全半角切换；上滑分别为 `、` / `？`，长按弹出常用标点条）。
  - **`0` 合并到空格键**：空格右上角常驻 `0` 角标，空闲态上滑直接输入 `0`，同时保留原有的点按选词/空格与长按移光标/语音功能。
- **右侧功能列改造（纯图标极简风）**：
  - 删除键：隐藏「清空」文字，仅保留退格图标（上滑清空、下滑撤回、横滑连删全保留）。
  - 重输键：隐藏「重输」文字，仅保留刷新图标（点击清空编码照常）。
  - 原「0」位改为 **一键粘贴 / 剪贴板四向复合键**（纯剪贴板图标，v0.1.2 优化）：
    - **点按**：直接粘贴上一次复制的文本（`PASTE`，一步到位）
    - **长按 / 右滑**：打开剪贴板历史面板（`SWITCH_ROUTE "clipboard"`）
    - 上滑：复制（`COPY`）
    - 下滑：剪切（`CUT`）
    - 左滑：全选（`SELECT_ALL`）
    - 滑动时弹出原生气泡提示当前动作。
- **左侧符号栏与全键盘纯图标风格统一（v0.1.2 / v0.2.0）**：
  - 九键空闲态左栏符号、笔画左栏符号及候选展开页左栏符号全部对齐数字键盘 `NumberSymbolKey` 样式：统一采用按键主字号（`KeyboardKeyMetrics.LabelSize` + 按键缩放）与 `AppFonts.keyFontFamily` 按键字体，并新增 **全角中文标点字形墨迹视觉居中补偿（`rememberOpticalCenterOffsetPx`，v0.2.0）**，彻底解决全角 `，`、`。` 偏左、切到数字键盘时视觉重心右跳的问题。
  - 符号页、常用符号/表情页、手写与辅助码面板的删除键全部隐藏「清空」文字，统一为纯图标风格（上滑清空/下滑撤回/横滑连删照旧保留）。
- **展开选词页重构（v0.2.0）**：
  - 右栏重排为 `⌫ 退格 / ↻ 重输(纯图标) / 返回(占下方两格)`，彻底移除与顶部收起箭头撞脸的上下翻页箭头和右下角误触「回车」，与符号页/数字键盘统一右下角一键「返回」；
  - 左右栏宽度对齐九键 `0.72 : 3.56 : 0.72` 网格，适度收紧候选字号（0.88×）与行内距并增加细横分隔线，一屏能更清爽紧凑地浏览更多候选词。
- **同步上游 `CyIME 1.16.14` 引擎大升级（v0.2.0）**：
  - 完整合入上游 `1.16.14` 正式版：自研 ARM 向量化整句重排引擎（内存减半、加载翻倍）、九键分段首选准确率大幅提升（86.9% → 92.9%）、修复邻键纠错下左栏与同音单字分裂、退格删错重打避让、跨句与光标后文感知、数字前文读法、「他/她/它」上下文跟随，以及上游新增的「设计主题」（与本分支「第三方主题」并行共存）。
- **九键比例与边距优化**：
  - 保持原生优雅外边距（`applyGutter = true`）与 `2dp` 键间距呼吸感，同时将 `NineGridFrame` 宽度比例从 `0.80 : 3.40 : 0.80` 优化为 **`0.72 : 3.56 : 0.72`**，适度放大中间 1–9 主键区并收窄两侧栏。

### 2. 中/英文 26 键主界面改造
- **百度式全宽排布与按键加宽（v0.1.1）**：
  - 标准非分体 26 键（中/英文）默认启用加宽键帽策略（两侧留白收至 `3dp`、横向键缝约 `3dp`，实际视觉贴边仍保留约 `4.5dp` 呼吸感），按键整体明显更宽大易按。
  - **第二行 `A–L` 全宽对齐**：取消第二行左右半键缩进，9 个字母键均分整行宽度（`10/9` 格/键），`A` 左边缘与 `Q` 严格对齐、`L` 右边缘与 `P` 严格对齐。
  - **第三行比例优化**：按 `Shift (1.00) : Z–M (7.42) : 退格 (1.58)` 分配宽度，与 `A–L` 错位衔接自然并加大 `Z–M` 键宽；退格键同步改为纯图标样式（隐藏「清空」文字，上滑清空/下滑撤回/横滑连删全保留）。
- **统一 7 键底行**：非分体、非注音对齐的常规中英文 26 键统一采用与九键严格对齐的 7 键底行：`!@#` | `中/abc` | `123` | `空格` | `,` | `.` | `回车`。
- **英文「连打模式 / 单字母独立输入模式」短长按一键切换**：
  - 英文状态下，左下 **`中/abc`** 键显示上小字「中」、下主字「abc」以及底部的**小横杠指示器**。
  - **轻点（< 200ms）**：立刻切换回中文。
  - **稍按一下（200ms 短长按）**：震动反馈并一键切换：
    - **显示小横杠（连打模式）**：开启英文整词补全（`KEY_DIRECT_COMPLETION = true`），连续打字自动拼词并提供候选补全。
    - **隐藏小横杠（单字母直出模式）**：关闭英文补全（`KEY_DIRECT_COMPLETION = false`），并在 `EnglishLiteralInput.kt` 中禁用 `pendingEnglishText` 串联累积，每个字母彻底独立逐字上屏、绝不连着。

### 3. 键盘中间区域左右横滑切换 9 键 ↔ 26 键
- 在中文九键、中文 26 键、英文 26 键的**中间主键区域**（x ∈ 14%–86%，y ∈ 0%–74%）往左或往右横向滑动 ≥ 64dp，即可快速互切 9 键 ↔ 26 键（带轻触震动反馈）。
- 自动记忆最近使用的九键方案（默认 `t9_pinyin`）与 26 键方案（默认 `rime_ice`）。
- 区域天然避开左侧符号栏、右侧删除/剪贴板列与底行空格键，且当用户启用滑行输入、九键拂动、键上手写或整键盘滑动移光标时自动礼让不冲突。
- **长按浮窗防误触保护（v0.1.2）**：通过 `ActiveLongPressPopupGuard` 与 `220ms` 原地停顿时间熔断双重防护，长按九键或 26 键弹出字母/符号浮窗后再左右滑选字时，绝不会误触切键盘。

### 4. 符号页与数字键盘底栏改造（「返回」键统一）
- **符号页**：去掉底栏左侧多余的 `中文/ABC` 与 `123` 按钮，分类条（`常用 / 最近 / 中 / 英 / ...`）自动扩展占满左侧空间；右下角原「回车」改为 **`返回`**，通过 `KeyboardViewModel.returnToPreviousPage()` 严格返回打开符号页前的上一界面。
- **数字键盘**：右列重排为 `删除(纯图标)` / `回车` / `空格`，右下角原「回车」统一改为 **`返回`**（点击直回上一主键盘），底行左侧保留 `!@#` 与 `@`。

### 5. 极简光标编辑面板
- 去除原编辑面板复杂的 16 键切角排布（撤销/重做/剪切/段首/段尾等冗余键），重构为简洁高效的经典双区布局，并优化四周留白与圆盘缩放比例（适配圆角全面屏不遮挡底部按键）：
  - **左侧**：大圆形四向方向盘（上下左右 + 中央圆形「选择」开关）+ 下方左右两颗圆形 `|<`（行首）与 `>|`（行尾）按钮；
  - **右侧**：2×3 大按钮（`全选` / `⌫ 删除`、`复制` / `剪切`、`粘贴` / `剪贴板`），其中「剪贴板」直接跳转剪贴板面板，「剪切」直接剪切当前选中文本（v0.1.1 将原「回车」替换为高频实用的「剪切」）。

### 6. 独立分支标识、第三方主题区、弹窗清理与备份优化
- **新增「第三方主题」分区（v0.1.2）**：在「主题与外观」的「配色方案」与「背景图片」之间新增独立 **「第三方主题」** 栏目，内置 12 套精选自开源社区（`ximeiorg/xime-layouts` 等）的协调亮/暗双套配色（微信主题、Gboard 极简、Gboard 谷歌蓝、搜狗经典、搜狗清爽蓝、经典素灰、清风青蓝、翡翠摩登、经典钢琴、像素暖纸、亚麻砖红、复古撞色），仅改配色不改布局。
- **备份导出命名优化（v0.1.2）**：导出默认文件名全面切换为 `HuIME` 前缀并精确到时分（`HuIME备份-yyyy-MM-dd-HHmm.zip`、`HuIME-按键配置-yyyy-MM-dd-HHmm.json`、`HuIME-Android-yyyy-MM-dd-HHmm.json`），同时保持对老版 `CyIME` 备份包的向下兼容导入。
- **彻底移除「非官方安装包」提示（v0.1.2）**：同时移除设置页大弹窗（`InstallIntegrityWarning.kt`）与输入法冷启动进程级 Toast（`XimeInputMethodService.kt`）。
- **独立分支标识（HuIME）与更新源切换**：
  - 修改 `applicationId` 为 `com.hulluacen.huime`、应用名为 `HuIME`、版本号为 `0.1.0`，同步更新 `AndroidManifest.xml`、四语 `strings.xml`、`AboutScreen.kt`、`FeedbackScreen.kt` 及 `README.md`，并保留 `BackupManager.kt` 对原版备份 ZIP 的兼容。
  - **应用内更新源完全切至本仓库**：`AppUpdateCatalog.kt` 与 `AppUpdater.kt` 改为仅查询 `https://api.github.com/repos/hulluacen/CyIME/releases`（移除上游 `Cyletix/CyIME` 与魔搭 `Cyletix/cyime-model` 的更新检测与下载链接），且仅匹配 `HuIME-*.apk`；移除设置页中的「改下完整版」入口与「轻量版/完整版」提示，彻底消除误提示原版 `1.16.13` 更新的问题。
- **移除「非官方安装包」弹窗**：移除 `InstallIntegrityWarning.kt` 中面向自编译开源修改版的重复弹窗提示。
- **构建与性能优化**：`app/build.gradle.kts` 支持可选单架构编译参数 `-PcyimeAbis=arm64-v8a`（不传时保留官方 4 ABI 默认行为）；本地无 `keystore.properties` 时，`release` 构建自动回退使用 `debug` 签名，支持打出开启 **R8 全量优化的 Release APK**（彻底消除 Debug 构建下弹出与中英文切换的 Compose 卡顿）。

---

## 修改文件清单

| 文件路径 | 修改说明 |
| --- | --- |
| `app/src/main/java/com/kingzcheung/xime/ui/keyboard/T9BaiduLayoutKeys.kt` | **新增**：九键 7 键底行、26 键 7 键底行、英文 `中/abc` 短长按连打切换键、右侧剪贴板四向复合键、中间键区左右滑切 9/26 键手势 |
| `app/src/main/java/com/kingzcheung/xime/ui/keyboard/KeyboardFrames.kt` | 调整 `NineGridFrame` 宽度比为 `0.72 : 3.56 : 0.72` |
| `app/src/main/java/com/kingzcheung/xime/ui/keyboard/T9KeyboardLayout.kt` | 接入九键 7 键底行与右侧纯图标删除/重输/剪贴板复合键，保持原生优雅边距与键间距 |
| `app/src/main/java/com/kingzcheung/xime/ui/keyboard/KeyboardLayout.kt` | 中英文常规 26 键底行接入统一 7 键底行 |
| `app/src/main/java/com/kingzcheung/xime/ui/keyboard/KeyboardLayoutScreen.kt` | 为 9 键与 26 键（中/英）接入中间键区左右横滑切换手势 |
| `app/src/main/java/com/kingzcheung/xime/ui/keyboard/SymbolKeyboardLayout.kt` | 符号页底栏去除左侧 `中文/ABC`、`123`，右下角回车改为「返回」 |
| `app/src/main/java/com/kingzcheung/xime/ui/keyboard/NumberKeyboardLayout.kt` | 数字键盘右列重排为 `删除/回车/空格`，右下角统一改为「返回」 |
| `app/src/main/java/com/kingzcheung/xime/ui/keyboard/EditKeyboardLayout.kt` | 重构为极简经典编辑盘并优化留白比例防圆角遮挡 |
| `app/src/main/java/com/kingzcheung/xime/security/InstallIntegrityWarning.kt` | 移除开源自编译版进入设置时的「非官方安装包」弹窗 |
| `app/src/main/java/com/kingzcheung/xime/ui/keyboard/KeyboardView.kt` | 符号页 `onBack` 改为调用 `viewModel.returnToPreviousPage()`；编辑面板新增 `"clipboard"` 跳转 |
| `app/src/main/java/com/kingzcheung/xime/viewmodel/KeyboardViewModel.kt` | 新增 `returnToPreviousPage()`，精确返回进入符号页前的上一界面 |
| `app/src/main/java/com/kingzcheung/xime/service/EnglishLiteralInput.kt` | 关闭英文补全（单字母模式）时不累积 `pendingEnglishText`，实现彻底独立逐字输入 |
| `app/src/main/java/com/kingzcheung/xime/ui/settings/AboutScreen.kt` | 更新「关于」页展示为 HuIME 独立分支信息与仓库链接 |
| `app/src/main/java/com/kingzcheung/xime/ui/settings/FeedbackScreen.kt` | 将问题反馈 GitHub Issues 链接切至 `hulluacen/CyIME` |
| `app/src/main/java/com/kingzcheung/xime/ui/settings/AppUpdateSettings.kt` | 移除「改下完整版」入口与「轻量版/完整版」文案，更新提示标题改为 `HuIME` |
| `app/src/main/java/com/kingzcheung/xime/update/AppUpdateCatalog.kt` | 将更新检查 API、发布页与下载链接全部切至 `hulluacen/CyIME`，仅匹配 `HuIME-*.apk`，禁用 `otherEdition` |
| `app/src/main/java/com/kingzcheung/xime/update/AppUpdater.kt` | 仅从本仓库 GitHub Releases 检查更新，移除上游魔搭更新源 |
| `app/src/main/java/com/kingzcheung/xime/security/InstallIntegrity.kt` | 将默认发布页链接指向 `hulluacen/CyIME/releases` |
| `app/src/main/AndroidManifest.xml` | 输入法服务标签改为 `HuIME`，`DEV_LEARNING` action 改为 `${applicationId}.DEV_LEARNING` |
| `app/src/main/res/values*/strings.xml` | 简中/繁中/英文/日文应用名称与设置标题更新为 `HuIME` |
| `app/build.gradle.kts` | 切换独立包名 `com.hulluacen.huime`、应用名 `HuIME`、版本号 `0.1.0`；新增 `-PcyimeAbis` 单架构开关与 `release` 本地签名回退 |
| `README.md` / `CUSTOM-CHANGES.md` | 增加 GPL-3.0 独立分支声明、完整改造记录与旧版备份迁移说明 |
| `app/src/test/java/com/kingzcheung/xime/ui/render/T9BaiduLayoutKeysTest.kt` | **新增**：九键 7 键/四向剪贴板/左右滑切布局、英文 26 键短长按连打切换、符号/数字返回与编辑面板的 Robolectric 自动化测试 |

### 7. 上游 1.16.14 同步、百度风格大格子选词页与 26 键数字行/符号重排（v0.2.0 ~ v0.2.1）
- **合并上游 `Cyletix/CyIME 1.16.14`（v0.2.0）**：接入自研 ARM 向量化整句重排引擎、九键分段整句准确率大幅提升、左栏与同音字一致性修复、退格重打降权、跨句上下文及上游「设计主题」（与「第三方主题」并存）。
- **九键左侧符号栏光学居中（v0.2.0）**：基于字形墨水包围盒校正全角中文标点（`，。？！` 等）的横向偏移，使九键/笔画左栏与数字键盘 `+ - * /` 完全对齐在中轴线上。
- **百度风格大格子展开选词页（v0.2.1）**：
  - 候选网格与顶部候选栏采用 **1:1 统一大字号**（取消 `0.88x` 缩小与 20sp 上限），彻底消除「上大下小」割裂感；
  - 取消挤压选字宽度的右侧栏，左侧为带横线分隔的音节栏，右侧 84% 宽度全部给宽阔大格子选字网格（行高 52–64dp、每屏 3.5–4 行、满高横竖网格线）；
  - 底部统一为一整行百度风格操作栏：**`单字/全部` | `▲` | `▼` | `⌫` | `返回`**。
- **百度风格 26 键顶部数字行与对应键位符号（v0.2.1）**：
  - 默认开启 26 键顶部 **`1 2 3 4 5 6 7 8 9 0`** 独立数字行，并默认关闭键帽底部下角标（告别「又上又下」杂乱感，仅保留清晰上方角标）；
  - 数字行上滑符号对齐百度：`! @ # ¥ % …… — * ( )`（长按 `4/6/7` 仍保留 `$ ^ &`）；
  - 字母键上方符号/快捷动作 1:1 对齐百度英文截图：`q~p` 为 `< > [ ] { } + - / =`，`a~l` 为 `: ; " ' ? ! _ ` ~`（中文 26 键自动对应全角），`z~m` 上滑为 **`全选 / 剪切 / 复制 / 粘贴 / Home / End / 撤回`** 真实编辑动作。
- **英文 26 键无工具栏五排等高拉伸（v0.2.2）**：
  - 英文 26 键空闲与单字母输入时自动**隐藏顶部工具栏**，由与字母行等高（`weight = 1.0f`）且带浅色功能键底色的 **`1 2 3 4 5 6 7 8 9 0`** 数字行原地顶替工具栏高度，五排键帽整体等比例拉长，彻底告别「小瘸子」压扁感；
  - 英文连打模式出现候选词、验证码或剪贴板卡片时，顶部第 1 排原地切为候选条（下方四排字母键 0 像素跳动），上屏回归空闲后瞬间切回 `1–0`；
  - **中文 26 键、14 键与九键严格保留顶部工具栏与四排宽大按键**（`number_row` 默认回落关闭），绝不遮挡工具栏也不挤压中文按键高度。

### 8. 14 键交互统一与 CJIME 精选体验/性能优化（v0.2.3）
- **14 键体验与九键全面统一**：
  - 14 键/合并键默认显示下方符号角标（与 26 键解耦，26 键继续保持清爽只显上方角标）；
  - 14 键双字母合并键默认放行长按选字母气泡（如长按 `qw` 弹 `q / w / Q / W` 滑动选字母，并带防误切键盘保护锁），默认关闭 14 键左右滑选字母避免抢手势（若手动开启则自动礼让横滑切布局）；
  - 中间键区横滑切换升级为 **「智能记住 9/14 键 ↔ 26 键」**（用 9 键时切 `9 ↔ 26`，用 14 键时切 `14 ↔ 26`）。
- **精选自 CJIME 的 5 项高价值细节与性能优化**：
  - 疑问句尾打完「吗」自动把 `？` 排在联想第 1 位，打完「呢」在第 2 位补 `？`；
  - 展开选词页切换左栏音节时冻结列表行序，防止音节上下跳位；
  - 九键左栏恰好 3 个音节时与右侧三排数字键等高居中对齐（字号保持 4 槽稳定）；
  - 英文连打模式过滤超长复合短语与冷门生僻尾部补全词，始终保留精确原词与已学/个人记忆词；
  - 优化 `app/src/main/jni/cmake/LuaCollector.patch`，去除 `LuaTranslation` 析构期周期性全量 Lua GC 停顿，仅保留平稳增量回收 `gc_step(8)`，降低长句连打偶发帧率尖刺。

### 9. 14 键升级迁移修复与英文 26 键彻底关闭下滑（v0.2.4）
- **14 键横滑切换 26 键升级迁移修复**：新增一次性升级迁移标记 `huime_merged_letter_swipe_off_v1`，覆盖安装升级时自动清理旧版 SharedPreferences 中遗留的 `key_slide_merged = CORNER+KEY_LETTERS`（原版默认开启的 14 键左右滑选字母），避免其导致 14 键横滑切 26 键自动礼让失效；迁移后若用户主动在设置中手动重开则正常保留。
- **英文 26 键彻底关闭下滑手势**：英文 26 键（字母区 `q–p / a–l / z–m` 与顶部 `1–0` 数字行）直接取消下滑输入角标功能（不再仅隐藏文字），彻底消除快打误触隐藏下角标符号；上滑符号（`! @ # ¥ % …… — * ( )`、`< > [ ] { } + - / =`、`: ; " ' ? ! _ ` ~`）与第三行上滑编辑动作（`全选/剪切/复制/粘贴/Home/End/撤回`）全部完整保留。

### 10. 全键盘几何统一、深浅色主题一致性与品牌完善（v0.2.5）
- **全键盘 `1 : 4` 五等分高度体系**：新增 `unifiedCandidateBarHeightDp`，将中文工具栏/候选栏、英文顶部 `1–0` 数字行与英文连打候选栏统一锁定为 `(panelHeight - 8dp) / 5`（展开选词页底栏同步对齐），移除英文独有 `4dp` 顶偏移，切换中英文、9/14/26 键及出候选词时下方 4 排按键 **0.00dp 跳动**。
- **9 键 / 14 键 / 中英 26 键 / 数字 / 符号 / 编辑盘横轴对齐**：统一 `KeyVisualPolicy.T9` 与 `Qwerty` 加宽后的外边距（`3dp`）与横向键缝（`3.0dp`），14 键、9 键、数字、符号同步启用加宽策略，编辑盘收紧外边距（`6dp`），任意面板切换时外框不缩胀、底行 7 键像素级重合。
- **Shift 无超时三态循环 + 左上角圆点标记**：取消 `300ms` 双击超时，在单次大写下未输入字母时按第 2 下直接锁定一直大写（`OFF → SINGLE → CAPS → OFF`），锁定全大写时在 Shift 键帽左上角显示醒目小圆点指示灯。
- **中文 26 键同步彻底关闭下滑**：中/英文 26 键字母区与顶部数字行均只保留上滑符号与编辑动作，仅 14 键/合并键保留下滑符号。
- **高反差主题设置页对比度修复与质感统一**：`Theme.kt` 增加 WCAG `≥ 4.5` 对比度保护，修复「复古撞色」亮/暗模式设置页反色文字隐形问题；英文顶部 `1–0` 行改用 `lerp(keyBg, specialKeyBg, 0.30f)` 柔和过渡色；自绘的英文 `中/abc` 与九键剪贴板键接入 `ThemeLook` 阴影与 `pressableKeyFill`。
- **README 精简与 HuIME 独立更新日志/反馈文案**：按简洁风格重写 `README.md`；`prepareReleaseNotes` 改为仅打包 `docs/huime-releases/*.md`（去除上游 `CyIME 1.16.x`）；全面清理更新内容、问题反馈、隐私策略、引导页与分享图中的残留 `CyIME` 字样。
