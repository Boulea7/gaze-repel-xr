# 眼神退退退 / Gaze Repel — 产品与技术规格（SPEC v0.1）

- 版本：v0.1 实现基线 · 日期：2026-12-04
- 仓库：`/Users/ln/Developer/Personal/gaze-repel-xr`（公开；包名 `io.github.boulea7.gazerepel`）
- 平台：PICO Space Pro / PICO OS 6；PICO Spatial SDK BOM 6.3.4 + Spatial Compose（Kotlin 2.1.20，minSdk 32 / compileSdk 35 / targetSdk 35，仅 arm64-v8a）
- API 用法以只读参考 `/Users/ln/Developer/Personal/wordspace-xr/docs/dev/SPATIAL_API_NOTES.md` 中已编译验证的结论为准；素材只取自 `/Users/ln/Developer/Personal/pico-asset-library` 的 CC0 文件。

## 1. 一句话

注视圆润可爱的「烦恼团子」约 0.6 秒蓄力、捏合释放「退退退」把它弹飞的 60–90 秒一局眼手解压小游戏：白色液态玻璃空间窗口里，马卡龙色原创团子成波飘来，注视连串可叠连击，满屏可放大招清屏，结算卡可存相册，另有独立第二窗口承载本地排行榜与成就墙，全程离线可玩。

## 2. 目标用户与场景

- **目标用户**：拥有 PICO Space Pro、喜欢轻松短局与可爱美术的玩家；办公/学习间隙想用眼手交互解压的人；也覆盖眼动不可用或偏好手柄的用户（手柄射线 + 扳机完整兜底）。
- **使用场景**：家中客厅/书房，戴头显站或坐，单局 60/75/90 秒，一次玩 1–3 局；手臂自然活动范围在胸前至前方。结束后保存分享卡到相册，或打开第二窗口查看排行榜、成就与称号。
- **情绪与体验目标**：30 秒内看懂玩法；每次击退都有音/触/粒子正反馈；结算称号有梗、可分享；整体克制不吵，团子可爱、失败温和，不制造焦虑。

## 3. 对标与差异化

| 方向 | 代表形态 | 其局限 | 本作差异化 |
| --- | --- | --- | --- |
| VR 射击/塔防 | 手柄瞄准、消灭敌人 | 暴力、依赖手柄、强度高 | 注视蓄力 + 捏合「击退」而非消灭；眼动是核心输入；低强度解压 |
| 眼动交互演示 | GazeDrop 等 Spatial 样例 | 工具/演示属性，无完整游戏循环 | 完整 60–90 秒局循环 + 分数/连击/大招/称号/成就元进度 |
| 手机解压小游戏 | 触屏点按 | 平面触屏，无空间输入 | 空间注视 + 捏合的蓄力环与连击链；60dp 眼手热区 |
| Vibe Lab 休闲上架作 | 2D 移植或模板演示 | 多窗口/多语言/无障碍常缺失 | 原生 Spatial Compose；主窗口 + 独立第二窗口状态共享；白玻璃 + 原创马卡龙形象 + 全 CC0 音效 |

四个记忆点：**看住就蓄力（0.6s 环满）**、**视线连串成连击**、**双窗口（游戏 + 榜/成就）**、**纯离线 + MediaStore 分享**。

## 4. 核心体验流程（按注视 + 捏合）

### 4.1 难度参数（一局时长 60–90 秒）

| 难度 | 时长 | 波次间隔 | 团子速度 | 同屏上限 | 漏接扣精神 | 定位 |
| --- | --- | --- | --- | --- | --- | --- |
| 轻松 Easy | 60s | 16s/波，每波 3–4 只 | 0.75× | 10 | 10 | 新手/放松 |
| 标准 Normal | 75s | 12s/波，每波 4–5 只 | 1.00× | 14 | 15 | 默认 |
| 挑战 Hard | 90s | 9s/波，每波 5–7 只 | 1.25×（含快速小只变体） | 18 | 20 | 高分/连击挑战 |

波次由确定性 `WaveDirector`（种子 = 局种子 + 难度）生成：每波团子从远方消失点（Canvas 中上部）分 2–3 个延迟出现，沿缓动路径飘向近身线（屏幕下缘/近点），深度 `depth 0→1` 驱动缩放 `0.35→1.0` 与透明度。

### 4.2 界面状态机

`HOME 主菜单` → 选难度（菜单内分段）→ `COUNTDOWN 3-2-1` → `PLAYING` ⇄ `PAUSED` → `SETTLED 结算卡` →（`SHARE_SAVED` Toast / 打开 `HALL` 第二窗口）→ 再来一局或回 `HOME`。
`SETTINGS` 为右侧 Subwindow，可在 HOME/PAUSED/SETTLED 打开；`HALL` 为独立第二窗口，可从主菜单、结算卡、HUD 入口打开。系统 Back / 手柄 Y-B 按「设置层 → 暂停层 → 主菜单 → 退出」层级消费（沿用 `LaunchActivity` 的 `OnBackInvokedCallback` 链路并扩展游戏状态）。

### 4.3 分步流程与每步界面状态

1. **启动 / 主菜单（HOME）**：主窗口白色玻璃卡显示品牌字标「眼神退退退 / Gaze Repel」、一句话玩法、三档难度分段（选中态为白色浮起胶囊 + 强调圆点，不仅靠颜色）、主按钮「开始一局」（≥60dp）、次按钮「排行榜与成就」（打开第二窗口）、「设置」入口与中/EN 切换。底部 Augment 胶囊显示当前语言与就绪状态。
2. **选难度并开始**：注视难度段（hover 高亮）→ 捏合选中；注视「开始一局」→ 捏合，触觉确认 + 轻提示音；界面切换到游戏舞台，菜单卡淡出。
3. **倒计时（COUNTDOWN）**：舞台中央 3/2/1 大数字（玻璃圆牌，动效克制），HUD 顶栏就位：剩余时间（mm:ss）、分数、连击、精神值条、大招能量条；右上暂停按钮。
4. **波次飘来（PLAYING）**：团子成波出现、摇摆漂浮；HUD 不遮挡中央航道；同屏数量受上限约束，超出时延迟下一波。
5. **注视锁定**：视线/射线落在某团子命中盒上约 120ms 去抖后，该团子显示目标环与 PICO hover 反馈，HUD 目标行显示类型名（如「加班团子」/「Overtime」）；锁定本身**不震动**（零 hover 震动红线，避免扫视疲劳）。
6. **蓄力**：持续注视同一团子，目标环沿圆周 0→100% 约 **600ms** 填满（线性 + 轻微缓动），团子轻微放大挤压；满蓄瞬间环变强调色、播放轻柔钟声、一次 12ms 轻触觉。视线移开或目标切换：环在 180ms 内衰减，蓄力不跨团子保留。
7. **捏合释放击退**：捏合（裸手）/ 扳机（手柄）/ Space 或 Enter（键盘）提交当前目标：团子沿径向向远处弹射（旋转 + 缩放 + 拖尾粒子，约 450ms 缓出），播放 boing 音与 18ms 击退触觉；分数即时跳动，连击 +1，HUD 连击数弹跳并显示「连击 ×N」。蓄力比例决定力度与得分（见 4.4），未满也可释放。
8. **连击链**：3000ms 连击窗口内击退下一只即延续；每 5 连击（5/10/15/20…）播放里程碑音、双段触觉与克制的弹幕称号（「手感来了」「一串到底」）；超时或漏接则连击清零。
9. **漏接 / 精神值**：团子到达近身线时做一次「贴脸」可爱表现（委屈表情 + 轻低音）后消散，扣对应难度精神值、中断连击；精神值条下降并变红（同时有数值与图标，不仅靠色）。精神值 ≤0 立即进入结算（结束原因 `CALM_DEPLETED`）。
10. **大招清屏**：击退与连击积累大招能量（每次击退 +10，连击每级额外 +2，上限 100）；能量满时底部「退！退！退！」大招按钮点亮并呼吸提示；同屏团子达到满屏阈值（Easy 8 / Normal 10 / Hard 12）时按钮强提示。激活方式三等价：注视按钮 + 捏合、手柄射线指向 + 扳机、键盘 `E`/`F`（或按钮聚焦后 Enter）。释放后白色冲击波环扩散、全场团子集体弹飞、粒子与 whoosh、60ms 强触觉；所有团子按普通击退计分并计入击退数，能量清零，大招次数 +1（成就统计）。双手同时捏合仅在真机验证全局双手事件可用时作为增强触发，否则不实现、不阻塞验收。
11. **暂停（PAUSED）**：暂停按钮或 Back 进入覆盖玻璃卡：继续 / 重新开始 / 设置 / 返回主菜单；游戏帧循环与音效暂停，计时冻结。
12. **结算卡（SETTLED）**：时间到（`TIME_UP`）或精神归零后弹出结算玻璃卡：本局称号（梗，见 4.4）、击退数、最高连击、分数、满蓄完美数、漏接数、用时、大招次数；新解锁成就逐条提示；按钮：「保存分享图」「再来一局」「查看排行榜」（打开第二窗口并定位当前难度榜）「返回主页」。
13. **保存分享图**：点击后渲染 1080×1350 分享卡（白玻璃底 + 马卡龙团子插画 + 本局数据 + 称号 + 作品名「眼神退退退 Gaze Repel」，不含任何个人信息），经 MediaStore 写入 `Pictures/GazeRepel`；成功 Toast「已保存到相册」并解锁分享成就；失败显示提示且不崩溃。全程无网络。
14. **第二窗口（HALL）**：独立窗口展示排行榜与成就墙（见 §5、§7）；结算后新纪录立即可见。

### 4.4 数值与判定规则（纯 Kotlin 可单测）

- 蓄力 `charge ∈ [0,1]`：锁定去抖 120ms；满蓄时长 600ms；离开衰减 180ms。
- 单次击退得分：`score = round(100 × (0.6 + 0.9×charge)) + combo×10`；满蓄（charge ≥ 0.99）额外 +50 并计 `perfectCount`。
- 连击：每次击退 `combo += 1`，并刷新 `comboExpiry = now + 3000ms`；`step` 时若 `now > comboExpiry` 先清零；`maxCombo` 取峰值。
- 连击里程碑奖励：combo 达 5/10/15/20/30 分别 +100/250/500/1000。
- 精神值初始 100；漏接扣减见 4.1；结束条件：剩余时间 ≤0（`TIME_UP`）或精神 ≤0（`CALM_DEPLETED`）。
- 称号按优先级取首个命中（中英双语 titleId）：`worries_close`（精神归零提前结束：「烦恼贴脸了」）＞ `combo_god`（最高连击 ≥20：「连击之神」）＞ `repel_master`（击退 ≥40 或最高连击 ≥15：「退退退大师」）＞ `overtime_nemesis`（击退加班团子 ≥12：「加班克星」）＞ `dnd`（击退未读团子 ≥12：「消息免打扰」）＞ `vacuum`（大招 ≥2 且击退 ≥30：「烦恼清空机」）＞ `mentally_well`（时间到且结算精神 ≥70：「精神状态良好」）＞ `zen`（时间到且击退 <10：「佛系退散」）。每局必出一个称号。
- 成就（12 个）：首次击退；累计击退 100 / 500；单局最高连击 5 / 10 / 20；单局满蓄击退 ≥10；首次大招；累计大招 3；三难度各完成一局（TIME_UP）；保存首张分享图；获得「精神状态良好」称号。

## 5. 窗口结构（满足 Space Program 多窗口要求）

| 窗口 | 机制 / id | 尺寸与形态 | 内容 | 打开 / 关闭 |
| --- | --- | --- | --- | --- |
| 主窗口 | `DefaultWindowContainer`，对应 Manifest meta `pico.spatial.windowcontainer.id=MainPlanarWindow` | 1120×680 dp，Planar | 主菜单、游戏 Canvas 舞台 + HUD、暂停/结算覆盖层、设置入口、底部控制胶囊、Augment 状态条 | 启动即开；`LaunchActivity` 承载 |
| 排行榜与成就墙（独立第二窗口） | DSL `WindowContainer(id="GazeRepelHall")`，Planar，`resizeType=Automatic`，`defaultSize=960×720dp`，`worldScale=Dynamic`，`enableMaterialBackground=true` | 独立 OS 级空间窗口 | 顶部分段「排行榜 / 成就」；排行榜按 Easy/Normal/Hard 分段，各 Top10（名次、称号、分数、击退、最高连击、日期），空态引导开一局；成就墙网格（自绘矢量/ PicoIcons，未解锁灰阶 + 矢量锁，不用 emoji）；底部累计统计（总局数/累计击退/大招/分享） | 主窗口按钮经 `LocalSpatialNavigator.current.openWindowContainer("GazeRepelHall","GazeRepelHall", Bundle())` 打开；Bundle 传 `tab`、`difficulty`；窗口内按钮 `closeWindowContainer(...)` 关闭；声明即注册、必须运行时打开（API 注意事项 #8） |
| 设置侧栏 | 组合内 `Subwindow(placement=Right, focusable=true)`，宽 360dp | 主窗口内右侧轻面板 | 语言、默认难度、减少透明度、大字号、减弱动态、音效开关/音量、触觉开关、关于与素材许可 | Compose 状态开关；内容关闭按钮 + Back 回调均可 dismiss（CE-011） |
| 底部状态胶囊 | `Augment(anchor=Bottom, …)` | 悬浮 pill | 菜单态：语言切换/设置；对局态：当前目标提示与大招就绪状态 | 随主窗口组合；不使用顶部锚定 |

**状态共享**：所有容器同进程同 Application，使用进程级单例 `GameApp`（内含 Compose state 的 `GameController` 与 `GameRepository`）；主窗口结算写入仓库后，第二窗口读取同一状态并在下次组合/刷新时显示新纪录。不在单例持有 Activity/Context，持久化用 `applicationContext`。`vibelab.yaml` 的 `spatial.containers` 更新为 `MainPlanarWindow` 与 `GazeRepelHall` 两条 planar 记录；现有脚手架的 `HelloSpaceCompanion` 占位 id 与 Hello 路由代码在实现切片 2–6 中整体替换为本规格结构（保留已验证的窗口/触觉/音频/玻璃模式）。

## 6. 技术架构与输入实现

- **包结构**（`io.github.boulea7.gazerepel` 下）：`game/`（纯 Kotlin：`GameEngine`、`WaveDirector`、`Models`、`Scoring`、`TitleEvaluator`、`Achievements`，不依赖 Android/Compose）；`ui/game/`（`GameScreen`、`GameCanvas`、`BlobArt`、`ChargeRing`、`Hud`、`PauseOverlay`、`SettlementCard`）；`ui/home/`；`ui/hall/`（第二窗口）；`ui/settings/`；`data/`（`GameRepository`、`JsonCodec`、`SettingsStore`、`ShareCardRenderer`、`MediaStoreSaver`）；`audio/`（`GameAudioPlayer`）；`spatial/`（沿用 `SpatialHapticFeedback`、`SpatialAudioCuePlayer`）；`i18n/`（`GazeCopy`）；`tokens/`（扩展 `SpatialTokens` 马卡龙色板与字号倍率）。
- **渲染**：一个 `GameCanvas`（`DrawScope`）绘制团子扁平形象、蓄力环、粒子、冲击波与伪纵深；实体运行态由 engine 每帧产出。每个存活团子另叠一个 ≥60×60dp 透明命中盒（视觉外扩）作为 Compose 节点，承载 `spatialHoverEffect()` + `clickable(role=Role.Button)` 与 semantics；命中盒位置由同一帧状态换算。若节点数/重组压力不达标，退化为单 Canvas + `pointerInput` 手动命中测试（`com.pico.spatial.ui.foundation.spatialhittest`），但语义节点与键盘准星保留。
- **注视 + 捏合主路径**：PICO 设计控件与 `spatialHoverEffect` 已接入系统空间输入管线——注视/射线驱动 hover 焦点，裸手捏合或手柄扳机触发 click（SPATIAL_API_NOTES §6.1/§6.3）。命中盒 hover/focus 写入 `targetedId`，`GameEngine.step` 按帧推进该实体 charge；提交动作统一调用 `controller.repel(targetedId)`。所有平台调用保留 try/catch no-op 防御。
- **权限口径**：首版不声明/不申请 `com.picovr.permission.EYE_TRACKING`、`HAND_TRACKING`、`SPATIAL_DATA`，不直接调用 SensePack/Tracking 原始数据 API；眼动与手势由 PICO 系统映射为空间焦点与点击。Manifest 仅保留 `android.hardware.vr.headtracking required="false"` 与 `pico.spatial.use_experimental_api=1`。`spatial.ui.sense/tracking` 依赖可保留但首版无调用。
- **手柄等价**：控制器射线与注视共用 hover/focus 管线，扳机即提交；手柄 Y/B 走 Back 层级；无眼动时完整可玩（上架 `features.controller_support` 必选并真机验证）。
- **键盘 / 自动化等价**：`Modifier.onKeyEvent` 维护虚拟准星 `keyboardTargetId`（与 gaze target 同槽）：方向键/Tab 在存活团子间循环，Space/Enter 提交蓄力击退，`E`/`F` 放大招，Esc/Back 走返回层级；所有菜单控件可 Tab 聚焦。该口同时供 30 分钟稳定性脚本与 JVM/插桩测试驱动。
- **帧循环与资源**：`LaunchedEffect` + `withFrameNanos` 驱动固定步长 `engine.step(dtMs)`（dt 钳制 ≤50ms 防后台跳变）；PAUSED/覆盖层/窗口不可见时停步；粒子 ≤120、同屏团子受难度上限约束；`SoundPool`、分享 Bitmap、协程在 `DisposableEffect.onDispose`/生命周期释放。

## 7. 数据模型与持久化

**运行时模型**（`game/Models.kt`）：

```kotlin
enum class Difficulty { EASY, NORMAL, HARD }            // 参数见 4.1
enum class BlobType { OVERTIME, UNREAD, DEADLINE, ALARM, MONDAY } // 加班/未读消息/催更/闹钟/周一例会
data class Blob(val id: Long, val type: BlobType, val wave: Int,
    val depth: Float, val speed: Float, val wobblePhase: Float,
    val state: BlobState, val charge: Float)             // DRIFTING/TARGETED/REPELLED/ESCAPED
data class RoundStats(val score: Int, val repelled: Int, val maxCombo: Int,
    val perfectCount: Int, val escaped: Int, val ultimateCount: Int,
    val calm: Int, val durationMs: Long, val endedReason: EndReason)
data class RoundResult(val sessionId: String, val difficulty: Difficulty,
    val stats: RoundStats, val titleId: String, val achievedAtEpochMs: Long)
data class ScoreEntry(val id: String, val difficulty: Difficulty, val score: Int,
    val repelled: Int, val maxCombo: Int, val titleId: String,
    val durationSec: Int, val endedReason: String, val atEpochMs: Long)
data class AchievementDef(val id: String, val zh: String, val en: String,
    val zhDesc: String, val enDesc: String)
data class Profile(val totals: Totals, val achievements: Map<String, Long>, val titlesSeen: List<String>)
data class Settings(val locale: LocaleTag, val reduceTransparency: Boolean,
    val fontScale: FontScale, val reducedMotion: Boolean,
    val soundEnabled: Boolean, val hapticsEnabled: Boolean,
    val volume: Float, val defaultDifficulty: Difficulty)
```

**持久化**：

- `SharedPreferences("gazerepel_settings")`：上述 Settings，变更即 `apply()`；启动时 `restore` 并注入 Compose 状态（沿用脚手架 `restoreAppearance/chooseOpaqueSurfaces` 模式）。
- `filesDir/gazerepel/leaderboard.json`：`{version:1, entries:[ScoreEntry…]}`；写入新局后按难度分组、score 降序（同分比 maxCombo、时间），每难度保留 Top10，总上限 100 条。
- `filesDir/gazerepel/profile.json`：Profile（累计 rounds/repelled/ultimates/perfects/shares、成就解锁时间戳、已见称号）。
- 写盘一律「写 `*.tmp` → `renameTo` 目标」原子替换；读取用 `org.json`（离线缓存含 `org.json:json:20240303` 与 `junit:junit:4.13.2`）；解析失败把坏文件改名为 `.corrupt-<ts>` 并以空数据启动，绝不崩溃。不引入 Room/kapt/ksp/serialization 插件（离线与项目规则）。
- 成就评估集中在 `Achievements.evaluate(profile, result, event)`，结算与分享等事件后更新 profile；第二窗口与结算卡观察同一状态。
- **分享图**：`ShareCardRenderer` 以 Compose 绘制到 `ImageBitmap`（或 `android.graphics.Canvas`）输出 1080×1350 PNG；`MediaStore.Images.Media` + `ContentValues`（`RELATIVE_PATH=Pictures/GazeRepel`、`IS_PENDING`）写入，minSdk 32 无需存储权限；完成后 `IS_PENDING=0` 并触发媒体扫描；保存成功回写 `totals.shares` 与成就。

**测试**：`app/src/test/kotlin/...` 纯 JVM 单测覆盖波次生成（固定种子断言）、蓄力时序、连击窗口与倍率、计分/里程碑、精神扣减与结束条件、称号优先级、成就判定、Repository JSON 往返与坏文件恢复（`java.io.File` 临时目录 + JUnit4）。验收命令含 `testDebugUnitTest`。

## 8. 音频与触觉

**音频（仅 CC0，复制时登记 `ASSET_CREDITS.md`）**：从 `/Users/ln/Developer/Personal/pico-asset-library` 只复制 CC0 文件到 `app/src/main/assets/audio/game/`，CC-BY 组（Packsmithy/Gregor Quendel 等）一律不用。候选：

| 用途 | 候选文件（库内相对路径） | 许可 / 作者 |
| --- | --- | --- |
| 团子击退 boing | `audio/freesound/cute-sfx/576056_d4xx_cartoon-poing_hq.ogg`（备选 `731262_sdroliasnick_cartoon-sound-single-boing_hq.ogg`、`878316_qvantor_8-bit-spring-boing_hq.ogg`） | CC0 · D4XX / sdroliasnick / Qvantor |
| 满蓄提示铃 | `audio/freesound/gentle-notification/846674_nikoletb_little-bell_hq.ogg`（截短低音量；备选 `418164_johnnyguitar01_gentle-chime-tree_wav_hq.ogg`） | CC0 · NikoletB / johnnyguitar01 |
| 连击里程碑 | `audio/freesound/gentle-notification/708025_soup-underscore_wooden-wind-chime-in-breeze-sfx_hq.ogg` | CC0 · Soup_UnderScore |
| 结算 / 成就 jingle | `audio/freesound/gentle-notification/619840_cogfirestudios_achievement-accomplish-jingle-app-ui_hq.ogg`、`717771_1bob_victory-chime_hq.ogg` | CC0 · CogFireStudios / 1bob |
| 大招 whoosh | `audio/opengameart/roller-coaster/wind/` 内 CC0 whoosh（如 `whoosh2.wav`、`wind-woosh-loop.ogg`） | CC0 · lukerustltd / sketchman3 等 |
| UI 点击 | `kenney/ui-audio/Audio/` 短 OGG（Kenney UI Audio，整包 CC0）；或沿用 `LocalAudioEffectPlayer` 系统 cue | CC0 · Kenney |

播放用 `SoundPool`（短音、可并发、低延迟），按 Settings 的开关与音量缩放；暂停时停止；`release()` 在 DisposableEffect。Chrome 系统 cue 保留 `SpatialAudioCuePlayer` 的 try/catch 兜底。不使用网络音频、不打包非 CC0 音乐。

**触觉（仅刻意事件；保留 `ZeroHoverBuzzHapticConfiguration` 悬停零震动）**：满蓄 `pulse(level=25, 180Hz, 12ms)`；击退沿用 `commitPinch()`（45/180/18ms）；连击里程碑两次短 pulse；漏接 `destructiveConfirm()`（68/120/28ms）；大招 60ms 强脉冲 + 18ms 二次；设置 `hapticsEnabled=false` 或非头显环境时跳过/吞异常。

## 9. 视觉与设计语言

- 沿用 `tokens/SpatialTokens.kt` 与 `/Users/ln/Developer/Personal/pico-design-lab/glass/v1/compose/GlassTokens.kt` 的白色液态玻璃语言：高基线暖白填充（窗 `0xF8FFFFFF` 等）、左上柔光 + 右下冷反弹的 `FaceLight`、1dp 白→透明渐变反光边（`EdgeLight/RimLight`）、暖色轻影；同心圆角 32（窗）/22（面板）/16（控件）/999（胶囊）。**全仓禁止黑色或深灰实色描边**，分隔线只用低透明暖灰发丝线；验收以 grep + 逐屏目检。
- 团子马卡龙色板（填充 / 同色系深色五官，五官不用黑/深灰）：加班团子 薰衣草紫 `#C9B8F0` / `#5E548E`（抱公文包、黑眼圈）；未读消息团子 薄荷绿 `#B8E6D0` / `#2F6B57`（聊天气泡 + 三点）；催更团子 蜜桃粉 `#F7C6D0` / `#B05A4E`（笔与稿纸）；闹钟团子 奶油黄 `#F7E3A1` / `#9A6B1F`（双铃闹钟）；周一例会团子 天空蓝 `#BBD9F5` / `#3F6480`（日历）。
- 形象全部为 Compose Canvas 原创扁平绘制（圆胖身体、简单表情、主题小物、轻微挤压/摇摆），不使用任何现有 IP；**禁止 emoji 作为图标或角色**；功能图标用 `PicoIcons` 矢量（注意需逐图标 import，且无 Close/X 图标，关闭用文字按钮或自绘矢量）或自绘 Canvas 矢量。
- 排版沿用空间尺度：正文 ≥17sp Medium、元信息 ≥15sp；大字号档倍率 1.0 / 1.16 / 1.32；所有可点区域经 `Modifier.spatialHitTarget()` 保证 ≥60dp；相邻控件间距 ≥16dp，破坏性操作间距 ≥24dp；窗口 padding 24dp。
- 动效克制：入场一次上浮淡入；团子漂浮与挤压为低幅度循环；蓄力环 600ms；击退弹射 ~450ms `EaseOut`；面板切换用 NoBouncy 弹簧；粒子有上限。`reducedMotion` 开启时关闭呼吸、流光与拖尾粒子，保留状态变化所需的最短反馈。

## 10. 国际化

- 默认简体中文，应用内一键切 English，选择持久化并经 Compose state 即时重组所有窗口（沿用 `i18n/StarterStrings.kt` 的 copy data class + 中英实例 + lambda 参数化模式，实现时重命名为 `GazeCopy/GazeStrings`）。
- `res/values/strings.xml`（默认中文）、`values-zh-rCN/strings.xml`、`values-en/strings.xml` 的 `app_name` 分别为「眼神退退退」「眼神退退退」「Gaze Repel」。
- 团子类型名、称号、成就名与描述、难度名、设置项、HUD、结算卡、分享卡文案全部双语；英文文案简短以适配空间窗口宽度；保持 `supportsRtl` 与 `followViewpoints` 的 RTL 镜像路径不被破坏（中/英均 LTR）。

## 11. 无障碍

- **降低透明度**：设置开关持久化；所有 `spatialGlassSurface(opaque=…)` 与 `Augment(enableMaterialBackground=…)` 跟随切换为纯白实底（脚手架已验证模式）；实底模式下正文色对比 ≥4.5:1。
- **大字号**：标准/大/特大三档持久化，全局字号倍率作用于 HUD、菜单、结算、第二窗口与设置；长文案区域可滚动，不裁切、不重叠。
- **减弱动态效果**：开关持久化，并读取系统动画缩放作为初始建议；关闭非必要动画/粒子/呼吸光。
- **多输入等价**：眼动 + 捏合、手柄射线 + 扳机、键盘（Tab/方向键/Space/Enter/E/Esc）三条路径均可完成从开局到分享的完整流程；所有图标按钮有 `contentDescription`，团子命中节点有 semantics（类型 + 蓄力百分比 `stateDescription`）。
- **多通道信息**：目标与状态同时由环、颜色、文字标签、音效/触觉表达，不依赖单一颜色；连击有数字与文案。
- **舒适与安全**：无大面积 ≥3Hz 闪烁；不要求快速转头或大幅运动；目标环与命中盒足够大；随时可暂停/退出；单局 ≤90 秒；结算与设置提供清晰返回路径。

## 12. 权限、隐私与合规

- AndroidManifest **不申请 `INTERNET`** 或任何网络权限；不集成统计、广告、账号、崩溃上报 SDK；所有数据本地。
- 不申请眼动/手部原始追踪权限（见 §6）；分享仅经 MediaStore 写 `Pictures/GazeRepel`，不申请存储权限（minSdk 32）；不读取通讯录、位置、麦克风。
- 仓库公开：代码、文案、`vibelab.yaml`、`store/` 物料、分享卡中不得出现真实姓名、手机号、邮箱（git 提交身份沿用 `Boulea7` + `145515129+Boulea7@users.noreply.github.com`）、设备序列号、内网 IP/主机名。
- 每个复制的第三方素材在 `ASSET_CREDITS.md` 登记来源 URL、作者、许可与用途；仅复制 CC0 文件。
- 提交前如实填写 `vibelab.yaml`：`app.name="眼神退退退"`（或「眼神退退退 Gaze Repel」，≤50 字符）、`category: game`、slogan/description 按 VIBELAB_RULES §5 长度与 Markdown 白名单并保留 Space Program 参赛前缀口径；`build.features` 只勾选真机已验证且有降级路径的能力（首版至少 `controller_support`；`eye_tracking` 真机验证注视链路后加；`hand_tracking` 仅在双手大招验证后加）；`ai_tool/ai_model` 按真实工具链填写；`repo_url` 改为真实仓库地址。
- 工作纪律：只改 `/Users/ln/Developer/Personal/gaze-repel-xr`；不 `git push`；不对头显执行任何 adb 写操作（用户正在使用），真机安装/验收由用户执行；提交信息用英文 conventional commits。

## 13. 明确不做（首版范围外）

1. 不做 3D 引擎、GLB 模型、`Form.Volumetric` 容器或 `Stage` Full Space；全部玩法在 Planar 主窗口内用 Compose Canvas 2D 伪纵深实现。
2. 不做联网功能：云排行榜、账号、好友、云存档、网络图片/字体/音频、分享到社交平台；分享仅保存本地相册图片。
3. 不直接使用眼动/手部追踪原始数据 API 与运行时权限，不做自定义手势识别框架、手部/全身渲染。
4. 不做内购、广告、订阅、数据分析与崩溃上报。
5. 不做多人/联机/异步对战。
6. 不使用任何现有 IP 形象；不使用 emoji 作为图标或角色；首版素材只收 CC0，不引入 CC-BY/其他需署名或非商业限制素材（署名台账机制保留）。
7. 不做中文/英文以外语言；不专门适配手机/平板/桌面（代码可在普通 Android 编译，但体验只保证 PICO Space Pro 空间窗口）。
8. 不做后台对局、锁屏续玩、跨设备同步；不做语音输入或 TTS 解说。

## 14. 实现切片（供工作流排期）

1. 本 SPEC 文档与提交（本步）。
2. 品牌与基线：`app_name` 三资源、`GazeCopy` 中英全文、马卡龙/字号 token、`vibelab.yaml` 基础字段、`ASSET_CREDITS.md` 骨架。
3. 纯 Kotlin game engine + JVM 单测（模型/波次/蓄力/计分/连击/大招/精神/称号/成就）。
4. 数据层：SettingsStore、leaderboard/profile JSON 原子读写 + 单测、ShareCardRenderer + MediaStoreSaver。
5. 主窗口游戏 UI：GameCanvas + 团子绘制 + 命中层 + HUD + 菜单/倒计时/暂停/结算覆盖层 + 键盘等价。
6. 第二窗口 `GazeRepelHall`（排行榜 + 成就墙）与 navigator 接线、Back 层级、窗口 id 清单更新。
7. 音频 SoundPool + 触觉事件 + CC0 素材复制与 `ASSET_CREDITS` 登记。
8. 无障碍三开关、大字号、减弱动态、semantics/contentDescription 补齐。
9. 全量构建/单测/校验器、30 分钟稳定性与离线自查，产出用户真机验收说明。

## 15. 验收清单

### 15.1 构建与自动化

- [ ] `JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 ANDROID_HOME=$HOME/Library/Android/sdk ./gradlew --offline assembleDebug testDebugUnitTest` 全绿；云端 JDK17（`~/.local/share/mise/installs/java/temurin-17`）口径同样可构建。
- [ ] `python3 tools/vibelab_check.py` 通过；`python3 -I -m unittest discover -s tools` 通过。
- [ ] engine/repository 单测覆盖 §4.4 全部规则与 JSON 往返/坏文件恢复，`testDebugUnitTest` 无失败。

### 15.2 合规与静态红线

- [ ] Manifest 无 `INTERNET` 及多余权限；仓库无真实 PII；`ASSET_CREDITS.md` 覆盖每个复制的第三方文件且许可均为 CC0。
- [ ] 无黑色/深灰实色描边（grep 色值 + 目检）；所有交互控件 ≥60dp（SP-ERG-001 无 error）、间距符合 16/24dp；无 emoji 图标/形象。
- [ ] 默认中文，English 切换即时生效并持久化；三处 `app_name` 一致；`vibelab.yaml` 字段真实、物料规格符合 VIBELAB_RULES §5。

### 15.3 功能走查（编译/预览 + 用户真机）

- [ ] 主菜单 → 三难度 → 倒计时 → 波次：生成节奏、数量上限、由远及近缩放与漂浮符合 4.1。
- [ ] 注视锁定环、600ms 满蓄反馈、移开衰减；捏合/扳机/键盘均能击退；弹射动画、boing、触觉、计分正确。
- [ ] 连击窗口、倍率、里程碑、超时清零正确；漏接扣精神/断连击；两种结束原因均出结算。
- [ ] 大招充能、满屏提示、清屏计分与成就计数正确；按钮与键盘 `E` 等价。
- [ ] 结算卡全部数据与称号/新成就正确；分享图写入 `Pictures/GazeRepel` 且系统相册可打开、内容一致；飞行模式下保存成功。
- [ ] 第二窗口为独立 OS 窗口：三难度 Top10 与成就墙正确、与结算实时同步、可关闭、Bundle tab 定位生效。
- [ ] 设置六项（语言/透明度/大字号/减弱动态/音效+音量/触觉）持久化并即时生效。
- [ ] Back / 手柄 Y-B 层级正确；手柄射线+扳机无眼动全流程可玩；键盘全流程可玩。

### 15.4 稳定性与性能

- [ ] 30 分钟连续运行（自动/脚本驱动对局循环）不崩溃、无 ANR；暂停与退出取消帧循环；SoundPool/Bitmap/协程释放；堆内存无持续增长。
- [ ] 第二窗口反复开关 ≥50 次、开局/结算循环 ≥30 局无异常；损坏 JSON 被隔离重置。
- [ ] 同屏上限 + 粒子上限下稳定 ≥60fps，无每帧分配导致的明显 GC 卡顿。

### 15.5 离线与交付

- [ ] 飞行模式下启动、完整对局、排行榜/成就、保存图片全部可用；Gradle `--offline` 构建可复现。
- [ ] 仅提交本仓库改动；提交信息为英文 conventional commits 并带规定 Co-Authored-By 行；不 push；头显验证由用户执行并回填结果。

### 15.6 2026-12-04 评审修复轮验证记录

本轮 22 项评审意见已逐条处理并提交本地 commit（不 push）。自动化证据：

- 规定命令（JDK21 temurin-21 + 本机 Android SDK，`--offline assembleDebug testDebugUnitTest`）全绿；另跑 `assembleRelease` 成功产出未签名 APK。
- JVM 单测 76 个全部通过（0 failure/error/skip），含本轮新增 `WaveOverlapTest`（种子扫描证明三档难度均能达到满屏阈值 8/10/12，seed=7 精确峰值 9/10/15 钉测）、`GameEngineStabilityTest`（30 个确定性脚本对局跨三难度、含无 id 循环目标与空场大招路径，全部 SETTLED 且不变量成立）、`GameAppPersistenceTest`（持久化失败隔离：坏路径返回 null、不抛异常、结算仍可查看），以及 stale-lock 最新意图路由、空场大招不耗能量/计数等回归用例。
- `python3 -I tools/test_vibelab_check.py` 39 项全过；`python3 -I tools/vibelab_check.py --apk app/build/outputs/apk/release/app-release-unsigned.apk` 汇总 PASS 20 · WARN 0 · FAIL 0（含商店物料精确尺寸/体积、占位符扫描、zipalign -P 16 与 arm64 16KB ELF 对齐）。
- 商店物料已全部换为本项目原创 BlobArt 品牌图（`tools/make_brand_art.py` + 暖色调 `tools/make_icon.py`），R1001 `layer_0` 内切圆 alpha=255 校验通过。

仍由仓库所有者在真机/账户侧完成、本轮按纪律未执行（故 15.3/15.4 及 15.5 中真机相关方框保持未勾选，不得代勾）：

1. 在 PICO Space Pro 上按 15.3/15.4 走查眼动蓄力/捏合、三输入路径、Hall 双窗口、MediaStore 分享图、设置持久化与 30 分钟稳定性，并回填方框与结果；`GameEngineStabilityTest` 仅是 JVM 侧脚本对局对应物，不能替代头显验收。
2. 用真机 2560×1440 截图替换 `store/detail-1.jpg` 并按需补 `detail-2.jpg`…`detail-7.jpg`。
3. 在 GitHub 创建公开仓库 `Boulea7/gaze-repel-xr`（当前本地无 remote）并推送本 commit，随后在 Vibe Lab 表单填写完整 40 位 Commit SHA。

### 15.7 提交前事实刷新（2026-12-04 文档收尾，HEAD `25847c2`）

本节按实测刷新文档中的数字与检查器结论；§15.6 是上一轮评审修复的时点记录，其中「JVM 单测 76 个」与「PASS 20 · WARN 0」是该轮（收尾 commit `a5637f8`）当时的证据，作为历史记录保留不改。

- 测试总数：只读汇总 `app/build/test-results/testDebugUnitTest/` 下 11 份 JUnit XML（按任务约束未重跑 Gradle），实测 **tests=83、failures=0、errors=0、skipped=0**。其中 `core`/`state` 领域与持久化用例 76 项（即 §15.6 记录的 76 项），另 7 项为后续物料轮新增的 `screenshot.StoreScreenScreenshotTest` Roborazzi/Robolectric 截图测试；`store/screens/real-*.png` 7 张尺寸实测与 `store/README.md` 维度表一致（5 张 2240×1360、2 张 1920×1440）。
- 检查器 Python 自测：`python3 -I tools/test_vibelab_check.py` 实测 `Ran 39 tests ... OK`，与 §15.6 记录的 39 项一致。
- 本仓自带 `tools/vibelab_check.py` 为 **v1.1.0**（规则基线 `tools/vibelab_rules.json`，schema 1.0.0，证据基准 2026-12-04）；对磁盘现有 `app/build/outputs/apk/release/app-release-unsigned.apk`（mtime 2026-12-04 05:55）运行 README 记载命令，实测汇总 **PASS 24 · WARN 0 · FAIL 0**、退出码 0，覆盖仓库结构、禁用项扫描、Gradle 8.13 / AGP 8.13.2 / SDK / ABI / 字节码目标、vibelab.yaml 契约、7 张物料的精确尺寸与体积、参赛前缀、占位符、AI 字段、APK 体积、zipalign `-P 16` 与 arm64 16KB ELF 对齐；该版本不包含 `apk_stale` 构建时效检查。
- 就绪度审计使用 vibelab-starter 工具集的检查器 **v1.2.0**（含 `apk_stale` 时效检查）对本仓只读核查，记录结论为 **PASS 24 · WARN 1 · FAIL 0**、退出码 0：唯一 WARN 是现有 APK（05:55）早于 HEAD `25847c2`（06:53；其后 `3a4da2e` 等提交改动了商店物料与文档）。按提交前流程，本文档提交后由统一构建阶段用 JDK 17/21（不使用 JDK 25）执行 `./gradlew clean assembleRelease` 重建与最终 HEAD 对齐的 unsigned APK 并复跑检查，目标 WARN=0、保存输出；本次文档刷新按任务约束不运行 Gradle 构建。
- 提交与远端：`git rev-list --count HEAD` 实测本地 `main` 共 **12** 个提交，HEAD 为 `25847c20e51d14f0c6ad733421a4cf035b277478`，工作树干净；`git remote -v` 仍为空，GitHub 公开仓 `Boulea7/gaze-repel-xr` 尚未创建、未推送（就绪清单第 1 项，属需仓库所有者明确授权的外部写操作，本步骤不处理）。
- 其他核对：`tools/fonts/NotoSansSC-VF.ttf` 的 SHA-256 实测与 `tools/fonts/README.md` 登记值 `a3041811…99af0da` 一致；`ASSET_CREDITS.md` 台账登记的 9 个游戏音频与 `app/src/main/assets/audio/game/` 实际文件一一对应，模板兜底音 `app/src/main/assets/audio/spatial_commit_cue.wav` 存在；`Achievements.kt` 中本地成就定义为 12 个，与 README、`vibelab.yaml` version.notes 及 `store/README.md` 的口径一致。
- 本节不改变 §15.3/§15.4/§15.5 真机相关复选框的未勾选状态：眼动链路、三输入路径、Hall 双窗口、MediaStore 分享与 30 分钟稳定性仍须仓库所有者在 PICO Space Pro 上亲自验收并回填，Agent 不得代勾。
