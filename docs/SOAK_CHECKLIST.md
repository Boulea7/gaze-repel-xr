# 30 分钟头显浸泡与稳定性验收清单（SOAK_CHECKLIST）

> 适用项目：眼神退退退 · Gaze Repel（`io.github.boulea7.gazerepel`，Kotlin + PICO Spatial SDK 6.3.4）。
> 用途：满足比赛要求的「30 分钟无崩溃运行」验收。本清单分两部分：
> 1. **仓库内自动化浸泡仿真**：`app/src/test/.../state/SoakSimulationTest.kt`，纯 JVM、固定随机种子、虚拟时钟，每次 `testDebugUnitTest` 都会跑；
> 2. **所有者在 PICO Space Pro 头显上执行的 30 分钟真机协议**：Agent 不对正在使用的头显执行 adb，下面的 adb 命令由所有者本人在头显空闲/连接时运行，结果回填本文末尾表格。
>
> 真机复选框与 `docs/SPEC.md` §15.4 保持一致：**Agent 不代勾真机验收项**。

## 一、自动化浸泡仿真（已纳入构建）

运行：

```sh
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline testDebugUnitTest --tests "io.github.boulea7.gazerepel.state.SoakSimulationTest"
```

`SoakSimulationTest.fortyFiveMinuteSeededSoakStaysHealthyAndStateRoundTrips` 用固定种子 `20261204` 的 `kotlin.random.Random` 和 50 ms 钳制帧块驱动**至少 45 模拟分钟**（比比赛要求的 30 分钟多 50% 余量），约每模拟秒一个种子化操作决策：

- **会话生命周期**：轮换三条开局路径——三档难度普通局（`GameApp.startRound(difficulty, seed)`）、日期派生每日挑战（`startDailyChallenge(LocalDate)`，按每日局序号覆盖 2026-12-01 起 7 个日期键）、`GR-XXXX-XXXX` 挑战码同种子局（`startChallenge(encode(...))`）；每 7 局插入一次非法码 `GR-0000-0000`，断言当前会话不被替换；每局结束经 `GameApp.recordSettlement` 走生产持久化路径，再 `exitToHome()` 并计入菜单间隔。
- **暂停**：约每 24 秒以种子概率触发 2–6 秒暂停段，断言暂停期间虚拟时钟冻结、恢复后继续。
- **语言切换**：每 30 秒及种子概率在 `ZH/EN` 间切换 `GameApp.updateSettings`（与底部胶囊/设置面板同一写路径），全程 ≥10 次。
- **持久化往返**：每 3 局用**全新 `GameRepository`** 从同一目录重读 `leaderboard.json`/`profile.json`，断言 `Leaderboard.entries` 与 `Profile` 数据类逐字段相等；终局再做一次全量往返，并断言数据目录恰好只有 `leaderboard.json`、`profile.json` 两个文件（无 `.tmp`/`.corrupt-*` 残留）。
- **不变量（每个 1 秒 tick 后断言）**：`calm ∈ 0..100`、`energy ∈ 0..100`、`combo ≤ maxCombo`、分数与各计数非负、`timeRemainingMs ∈ 0..难度时长`、存活团子数 ≤ `Difficulty.maxOnScreen`（10/14/18）、实体列表 ≤ `2×maxOnScreen+4`（存活上限 + 520 ms 终态残影）、波次计划数 ≤ 由波数×每波最大数推导的命名上限（轻松 24 / 标准 50 / 挑战 105）。
- **有界集合（命名上限）**：排行榜全局 ≤ `Leaderboard.GLOBAL_CAP=100` 且每难度 ≤ `TOP_PER_DIFFICULTY=10`（实际裁剪后至多 30 行）；成就 map ≤ `Achievements.ALL.size=12`；称号列表 ≤ `TitleEvaluator.ALL.size=8` 且去重；`dailyBest` 每日期一键（≤ 本次模拟日期数 8），分值 0..1,000,000。
- **计数不回绕**：`Profile.totals` 的 rounds/repelled/ultimates/perfects 与逐局 Long 求和精确相等，`timeUpByDifficulty` 逐难度对账；所有 Int 计数断言 `< Int.MAX_VALUE`。
- **耗时**：测试方法内部计时断言整个 45 分钟战役 < 20 s 墙钟。

本次运行结果（2026-12-04，JDK 21 Temurin，`testDebugUnitTest` 全量 138 例 0 失败；`SoakSimulationTest` 单独耗时约 0.13 s）：

| 指标 | 实测值（`SOAK_SUMMARY`） | 断言阈值 |
| --- | --- | --- |
| 模拟时长 | `simulatedMs=2,715,409` ≈ **45.26 分钟** | ≥ 2,700,000 ms（45 分钟） |
| 完成局数 | `rounds=30`（三难度 + 每日 + 挑战码轮换） | ≥ 24 |
| 1 Hz 操作 tick | `actionTicks=2235` | ≥ 2000 |
| 暂停段 / 暂停秒 | `pauseEpisodes=95` / `pausedSeconds=361` | ≥ 5 / ≥ 10 |
| 语言切换 | `languageSwitches=83`（ZH↔EN） | ≥ 10 |
| 持久化往返次数 | `reloadCycles=10`（每 3 局全新仓库重读比对 + 终局全量） | ≥ 5 |
| 大招释放 / 成功击退 | `ultimates=134` / `repels=1014`（动作计数口径，不含外层大招批量） | ≥ 1 / > 100 |
| 排空事件数 | `events=2281` | > 0 |
| 战役墙钟耗时 | `elapsedWallMs=50`（JUnit 套件时间 0.13 s） | < 20,000 ms |
| 终态排行榜行 / 成就 / 每日键 | `boardRows=27`（≤100，每难度 ≤10）/ `achievements=10`（≤12）/ `dailyKeys=7` | 各命名上限 |

全量测试聚合：`tests=138 skipped=0 failures=0 errors=0`（含新增 `FxStateCapTest` 4 例、`GameAppShareCardLifecycleTest` 1 例）。仿真中未触发 `first_share`（浸泡不调用分享保存）与单局 10 次满蓄的 `perfect_10`，故成就解锁 10/12，属覆盖口径而非缺陷。

**仿真不能覆盖的部分**（必须靠下面的真机协议）：PICO Spatial SDK / Compose Spatial 运行时与窗口容器、眼动追踪与注视命中、SoundPool/AudioTrack 原生音频与触觉、MediaStore 相册写入、真实帧节奏与 GPU、头显温度/降频、进程级内存（PSS/原生堆）与系统 LMK、长时间真实待机/后台切换。

## 二、头显 30 分钟真机协议（所有者执行）

### 2.1 开始前准备（约 5 分钟）

1. 头显电量 ≥ 50% 或接电；左右手柄电量充足；留出约 2 m × 2 m 安全空间；室温正常。
2. 在开发机仓库根构建并安装 debug 包（Agent 不代执行 adb；以下由所有者运行）：

   ```sh
   JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
   ANDROID_HOME=$HOME/Library/Android/sdk \
   ./gradlew --offline assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

   若要安装未签名流程之外的本地 release 包：`./gradlew --offline assembleRelease -Pvibelab.localDebugSigning=true` 后安装 `app/build/outputs/apk/release/app-release.apk`。
3. 头显与开发机保持 adb 连接（`adb devices` 能看到设备）；记录基线内存：

   ```sh
   adb shell pidof io.github.boulea7.gazerepel
   adb shell dumpsys meminfo io.github.boulea7.gazerepel | grep -E "TOTAL PSS|TOTAL RSS|Java Heap|Native Heap|Graphics"
   ```

   把首个 `TOTAL PSS` 记入文末采样表 `t=0`。
4. 关闭头显上其他重型应用；确认音量非 0、设置中音效/触觉开关符合本次观察需要（建议默认全开）。

### 2.2 30 分钟时间线与每 5 分钟检查点

全程像真实玩家一样游玩，三条输入路径都要用到（眼动+捏合为主，手柄射线+扳机兜底，键盘/`adb input keyevent` 至少各试一次）。

| 时间 | 要做的事 | 同时观察 |
| --- | --- | --- |
| 0:00 | 启动应用，确认主菜单、中文文案、底部胶囊（语言/设置按钮）正常 | 启动耗时、有无黑屏/闪退 |
| 0–5 min | 开一局**标准 NORMAL**：完成 3-2-1 倒计时；注视团子等蓄力环满再捏合击退 ≥ 10 只；用手柄射线+扳机击退 ≥ 3 只；用键盘方向键/Tab 循环 + Space 击退 ≥ 3 次；中途暂停 10 s 再继续；语言 中→英→中；打开 Hall 窗口看排行榜/成就墙后关闭；打开设置面板改音量/开关后关闭 | 卡顿、音效、输入、温度（检查点 #1） |
| 5:00 | 检查点 #1：记录内存采样 `t=5`；`adb logcat -d -t 300 \| grep -E "FATAL EXCEPTION\|AndroidRuntime\|ANR in io.github.boulea7.gazerepel"` | 见 2.3 观察清单 |
| 5–10 min | 开一局**轻松 EASY** 打到时间到；刻意叠出 5 连击、10 连击里程碑；能量满时放 1 次大招清屏；观察粒子/冲击波/飘分 | 满屏+大招同帧时的帧率与音效 |
| 10:00 | 检查点 #2：内存 `t=10`；logcat 崩溃扫描；`adb shell dumpsys gfxinfo io.github.boulea7.gazerepel`（可选，先 `reset`） | 内存趋势、janky frames |
| 10–15 min | 开**每日挑战**（同一天种子固定）；结算后点「保存分享图」，到系统相册 `Pictures/GazeRepel` 确认 PNG 存在且画面完整；查看结算卡挑战码 `GR-...` | MediaStore 写入、Bitmap 路径、分享成功 toast/成就 |
| 15:00 | 检查点 #3：内存 `t=15`；确认暂停期间音效自动暂停、恢复后正常（无残留音轨） | 音频生命周期 |
| 15–20 min | 开一局**挑战 HARD**：体验快速小团子与满屏提示；放大招；故意漏接 2–3 只（精神值下降但不要耗尽）；暂停→设置里切换「减弱动态」「降低透明」 | 高负载帧率、热感、设置即时生效 |
| 20:00 | 检查点 #4：内存 `t=20`；摸头显前面板/手柄温度；logcat 扫描 | 热与降频 |
| 20–25 min | 标准局结算后用「再来一局」**连续重开 3 次**（验证旧帧循环协程/音频/特效状态随引擎释放、不重复注册）；每次重开后打几只确认 HUD/蓄力/粒子正常 | 重开后输入与动画是否正常、有无日志重复/泄漏 |
| 25:00 | 检查点 #5：内存 `t=25`；打开 Hall 双窗口停留约 2 分钟，切换排行榜三难度与成就墙 tab；确认新解锁成就出现 | 独立窗口、共享状态、列表滚动 |
| 25–30 min | 回主窗口开一局 EASY 打到结算；再切一次语言；按返回层级走 设置→暂停→结算→主菜单→退出 Activity（或停在结算卡） | 返回层级、退出后进程状态 |
| 30:00 | 结束检查：内存 `t=30`；崩溃/ANR 全量扫描；`adb shell pidof` 确认进程状态（退出 Activity 后进程可缓存，属正常）；回填文末表格与结论 | 总判定 |

### 2.3 每 5 分钟重点观察什么

- **卡顿/掉帧（stutter）**：满屏团子 + 大招冲击波 + 粒子爆发同帧时最容易暴露；主观记录「流畅 / 偶发卡顿 / 持续卡顿」。可选量化：`adb shell dumpsys gfxinfo io.github.boulea7.gazerepel reset` 后玩一个检查点周期，再 `adb shell dumpsys gfxinfo io.github.boulea7.gazerepel | grep -E "Janky frames|Total frames|90th|99th"`。
- **音频 dropout / 异常**：每次击退应有短促 boing 且声像随团子左右位置变化；里程碑/大招/结算有对应音效；长时间后不得出现静音、爆音、叠音失控；暂停（`SoundPool.autoPause`）后所有音轨停，恢复（`autoResume`）后正常；Hall 窗口与主窗口各有一个 SoundPool，关窗后应 `release()`。
- **输入丢失（input loss）**：眼动锁定环（120 ms 防抖 + 600 ms 满蓄）是否稳定出现、捏合是否每次命中；手柄射线/扳机是否兜底；键盘/Tab/Space/E/Esc 是否全程可用；Hall 窗口关闭返回主窗口后眼动/手柄输入是否恢复。
- **热（thermals）**：记录头显前面板与手柄温度感受（凉/温/热/烫）；若出现因过热导致的持续降频卡顿或系统过热提示，记为 FAIL 并提前结束。
- **内存**：6 个 PSS 采样点看趋势。健康形态是随对局波动、重开/结算后回落；若 `TOTAL PSS`/`Native Heap` 单调爬升且末点较 `t=0` 增长超过约 30%，或出现 `lowmemorykiller`/进程被杀，记为 FAIL。

### 2.4 通过 / 失败判据

**PASS（30 分钟浸泡通过）需同时满足：**

1. 全程无 `FATAL EXCEPTION`、无 ANR、应用未被系统杀死或重启；
2. 完成 ≥ 6 局（EASY/NORMAL/HARD 各 ≥ 1、每日挑战 ≥ 1、结算后连续重开 ≥ 3 次中的对局）、≥ 3 次大招、≥ 1 次分享图保存并在相册可见、Hall 双窗口打开 ≥ 2 次、语言切换 ≥ 4 次、暂停/恢复 ≥ 5 次；
3. 每个检查点无**持续性**卡顿（偶发单帧抖动可接受）、无音频永久丢失/卡死、三条输入路径全程至少各成功使用一次；
4. 内存采样无单调泄漏趋势（允许 GC/缓存波动），无 OOM/LMK；
5. 无过热保护退出或不可接受的烫感/降频。

**FAIL（任一即不通过，需修复后重跑完整 30 分钟）：** 崩溃/ANR；输入在某路径永久失效；音频永久静音或资源不释放导致异常；内存持续增长触发 LMK/OOM；过热退出。

### 2.5 所有者可选的只读 adb 命令

```sh
# 进程是否存活
adb shell pidof io.github.boulea7.gazerepel

# 内存采样（每 5 分钟一次，记录 TOTAL PSS 等行）
adb shell dumpsys meminfo io.github.boulea7.gazerepel | grep -E "TOTAL PSS|TOTAL RSS|Java Heap|Native Heap|Graphics"

# 崩溃 / ANR 扫描（30 分钟结束时）
adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime|ANR in io.github.boulea7.gazerepel"

# 帧统计：先 reset，玩一个 5 分钟周期后查看
adb shell dumpsys gfxinfo io.github.boulea7.gazerepel reset
adb shell dumpsys gfxinfo io.github.boulea7.gazerepel | grep -E "Janky frames|Total frames|50th|90th|99th"

# 温度（部分 PICO 系统暴露 thermal 服务，机型不同输出不同，只读）
adb shell dumpsys thermalservice | grep -iE "mStatus|Temperature" | head -20
```

这些命令只读取设备状态；本仓库的自动化任务不执行任何 adb 写操作。

## 三、30 分钟风险 → 代码位置 → 缓解与测试映射

| 风险类别 | 代码位置 | 现状 / 命名上限 | 自动化覆盖 | 真机观察项 |
| --- | --- | --- | --- | --- |
| 帧循环协程永不取消 / 后台跳帧 | `ui/game/GameScreen.kt:148-207`（`LaunchedEffect(engine)` + `while(true){ withFrameNanos }`，dt 钳制 50 ms）；`ui/GazeMainRoot.kt:73-90`（session 切换换 `GameScreen`，key 为新 engine） | effect 以 engine 为 key，换局/退出即取消；`rememberCoroutineScope()` 随组合销毁；结算后的落盘用 `scope.launch + Dispatchers.IO` | `SoakSimulationTest` 以虚拟帧块驱动同一 `step` 路径 45 分钟、多局切换 | 连续重开 3 次后无重复帧循环/日志；退出后无后台占用 |
| 返回回调重复注册 | `ui/game/GameScreen.kt:112-139`（`DisposableEffect(engine)` 注册 `gameBackHandler`，onDispose 用身份比较清空）；`ui/hall/HallScreen.kt:86-98`（`hallBackHandler` + `markHallClosed`）；`platform/LaunchActivity.kt:24-36,63-76`（`OnBackInvokedCallback` onCreate 注册 / onDestroy 反注册） | 单引用槽位 + 身份校验，旧 handler 不会清空新 handler；Activity 销毁反注册 | `ChallengeStartTest`/`GameAppPersistenceTest` 覆盖控制器状态；注册/反注册为 Compose/Android 生命周期 | 多次进出游戏/Hall 后返回层级正确，无双重响应 |
| 无限动画每帧分配 / 无效重绘 | `ui/game/GameCanvas.kt:113`（每帧 `allBlobs().sortedBy{depth}`，列表 ≤ 实体上限）、`:224`（半透明层 `Paint` 每 alpha 层分配）；`ui/game/Hud.kt:256-259,289-292`（连击/倒计时动画 `LaunchedEffect(key)` 一次性 spring/tween）；`ui/components/GazeComponents.kt:259-264`（toast `LaunchedEffect(toast.id)` 延时自消） | 每帧分配量随有界团子数（≤36 实体）；HUD 仅在 phase 变化/动画中发布 `frameTick`（`GameScreen.kt:193-205`），暂停/结算排空后停止重绘 | `FxStateCapTest` 覆盖特效列表上限与过期清理；截图测试渲染真实 Canvas | 满屏大招同帧帧率；长时间运行无卡顿累积 |
| 粒子/冲击波/飘分列表无界 | `ui/game/StageFx.kt:112-219`（`FxState`：`MAX_PARTICLES=120` 最旧先丢；新增 `MAX_SHOCKWAVES=8`；`advance` 按寿命移除） | 粒子硬顶 120；冲击波 680 ms 寿命逐帧清理 + 8 个硬顶；banner 单实例 | `FxStateCapTest`（30 次冲击波只留最新 8、过期清理、20×22 粒子风暴封顶 120 并排空、`clear`） | 大招连发后特效数量与帧率稳定 |
| SoundPool / AudioTrack 不释放 | `audio/GameAudioPlayer.kt:23-124`（`SoundPool` maxStreams=12；9 个 cue 的 `AssetFileDescriptor` 全部登记；`release()` 释放 SoundPool 并关闭 AFD）；`audio/GameAudioPlayer.kt:127-137`（`rememberGameAudioPlayer` + `DisposableEffect.onDispose release`）；`spatial/SpatialAudioCuePlayer.kt:70-80,96-106`（`AudioResource.close()` + DisposableEffect） | 主窗口与 Hall 各一个 player，随各自组合销毁释放；所有平台调用 try/catch 降级静音；无 MediaPlayer/AudioTrack | `StereoPanTest` 覆盖声像数学；释放路径为 Android 资源，需真机/ Robolectric 旁证 | 30 分钟音频无 dropout/爆音；关 Hall/退出后音频资源释放（meminfo/音频日志） |
| Bitmap 持有 / 分享图泄漏 | `state/GameApp.kt:306-356`（`saveShareCard`：1080×1350 ARGB_8888 ≈ 5.8 MB，内层 `try/finally { bitmap.recycle() }` 保证所有出口回收；`shareBusy` finally 复位）；`data/MediaStoreSaver.kt:43-62`（流 `.use{}` 关闭、失败删除半成品行）；`data/ShareCardRenderer.kt:49-51` | 每次保存一张、同步压缩完成后回收；并发守卫 `shareBusy` | `GameAppShareCardLifecycleTest`（Robolectric，连续 5 次保存不抛异常且 `shareBusy` 复位）；`ChallengeShareCardRenderTest` 验证真实渲染 | 连续保存多张分享图后 Native Heap/Graphics 不单调增长；相册图片完整 |
| 引擎实体/队列/缓存无界 | `core/GameEngine.kt:31-35`（`spawnQueue` 来自有限 `plan`）、`:347-370`（满屏门控 `maxOnScreen`，到期生成留队重试）、`:397-402`（终态团子 520 ms 后 `removeAll`）；`core/WaveDirector.kt:39-49`（波数由时长/间隔决定） | 存活 ≤ 10/14/18；实体 ≤ 2×上限+4；计划 ≤ 24/50/105；`pendingEvents` 每 step drain | `SoakSimulationTest` 每 tick 断言全部上限；`GameEngineStabilityTest` 30 局；`WaveOverlapTest` 等 | 长局/连续多局后场景实体数稳定 |
| 排行榜 / Profile / Map 无限增长 | `core/Models.kt:259-268`（`Leaderboard.TOP_PER_DIFFICULTY=10`、`GLOBAL_CAP=100`）；`core/GameRepository.kt:112-151` + `core/LeaderboardRules.kt:28-37`（合并后每难度 Top10 再全局 100）；`core/Achievements.kt:96-111`（12 个定义，map 键只可能来自定义）；`core/TitleEvaluator.kt:31-42`（8 称号，`titlesSeen.distinct()`）；`core/GameRepository.kt:185-194`（`dailyBest` 每日期 max 合并） | 排行榜实际 ≤ 30 行；成就 ≤ 12；称号 ≤ 8 去重；dailyBest 一键/日期（约 365/年，值为 Int） | `GameRepositoryTest`（13 例）、`AchievementsTest`、`TitleEvaluatorTest`、`DailyChallengePersistenceTest` + 浸泡终局对账 | Hall 列表滚动与内存稳定；长期每日挑战后 profile.json 体积 |
| 持久化写坏 / 异常逃逸到帧循环 | `core/JsonFileStore.kt:44-66`（tmp + 原子 rename，失败删 tmp 并抛 IOException）、`:69-72`（坏档改名 `.corrupt-<epoch>` 隔离）；`state/GameApp.kt:252-275`（`recordSettlement` 全 try/catch，失败仍给结算卡兜底 + `dataError`） | 原子替换；坏档不崩；存储失败不影响帧循环 | `GameAppPersistenceTest`（含阻塞目录失败注入）、`GameRepositoryTest` 坏档隔离、`CoachPersistenceTest` | 真机存储异常路径（可由所有者按需制造，非本次必须） |
| 整数计数负数 / 溢出 | `core/GameEngine.kt`（score/combo/energy/calm 全部 `coerceAtMost/coerceAtLeast`）；`core/GameRules.kt`（常量与夹紧纯函数）；`core/GameRepository.kt:121-133`（Totals Int 累加） | 单局分数/计数量级远低于 Int 上限；浸泡用 Long 求和对账 | `SoakSimulationTest` 终局逐字段对账 + `< Int.MAX_VALUE` 断言；`GameEngineTest`（18 例） | 30 分钟多局后 Hall 总计数字正常 |
| 监听器在重组中重复注册 | `ui/game/BlobHitLayer.kt:67-76`（每个团子 `remember(blob.id){ MutableInteractionSource() }` + `LaunchedEffect(isHovered, blob.id)`）；`ui/hall/HallScreen.kt:100-101`（`LaunchedEffect(bundle)` / `LaunchedEffect(Unit){ refreshData() }`） | key 随 blob id / composition 生命周期；hover 回调按 id 清槽；`refreshData` 为一次性 effect | 截图测试渲染真实命中层树；浸泡覆盖引擎目标槽 | 频繁生成/消失团子时眼动目标不错乱、无重复 hover 回调 |
| 协程/定时器（里程碑双脉冲、教练 2.2 s、toast 1.6/2.2 s） | `ui/game/GameScreen.kt:103-109`（教练 SUCCESS 延时）、`:564-567,585-588`（里程碑/大招第二脉冲 `scope.launch{ delay }`）；`ui/game/SettlementCard.kt:213-218`（复制反馈 1.6 s） | 全部挂在组合 `scope` 或 keyed `LaunchedEffect`，离开组合即取消；延时短（≤2.2 s） | `CoachGuideTest`（11 例）覆盖状态机；UI 定时为 Compose 生命周期 | 结算瞬间快速退出/重开无回调打到已销毁状态 |

### 本次审计实际改动（ITEM 1）

- 新增 `app/src/test/kotlin/io/github/boulea7/gazerepel/state/SoakSimulationTest.kt`：45 分钟种子浸泡（本清单第一节）。
- 加固 `ui/game/StageFx.kt`：`FxState.shockwave` 增加 `MAX_SHOCKWAVES=8` 硬顶（原先仅靠 `advance` 寿命清理），新增 `app/src/test/kotlin/io/github/boulea7/gazerepel/ui/game/FxStateCapTest.kt`（4 例）。
- 加固 `state/GameApp.kt`：`saveShareCard` 的分享图 Bitmap 改为内层 `try/finally { recycle() }`，保证渲染后任何出口都回收；新增 Robolectric 测试 `app/src/test/kotlin/io/github/boulea7/gazerepel/state/GameAppShareCardLifecycleTest.kt`（1 例，连续 5 次保存不抛异常且 `shareBusy` 复位）。
- 其余风险经逐文件审计未发现新的廉价真实缺陷：音频/位图/协程/回调/列表上限在既往审计轮次（测试注释中的 review finding #8、#16 等）已修复并有测试；剩余风险均为真机/原生运行时项，列入第二节协议由所有者验收。

## 四、真机结果回填表（所有者执行后填写）

| 检查点 | 时间 | TOTAL PSS (KB) | 卡顿(流畅/偶发/持续) | 音频(正常/异常) | 输入(正常/异常) | 温度(凉/温/热/烫) | 备注 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 基线 | 0:00 |  |  |  |  |  |  |
| #1 | 5:00 |  |  |  |  |  |  |
| #2 | 10:00 |  |  |  |  |  |  |
| #3 | 15:00 |  |  |  |  |  |  |
| #4 | 20:00 |  |  |  |  |  |  |
| #5 | 25:00 |  |  |  |  |  |  |
| 结束 | 30:00 |  |  |  |  |  |  |

崩溃/ANR 扫描结果：`adb logcat` 关键行：________________________________

分享图相册确认：是 / 否；Hall 双窗口：是 / 否；三条输入路径均成功：眼动 / 手柄 / 键盘。

**最终结论（所有者填写）**：□ PASS（30 分钟无崩溃，满足比赛要求）　□ FAIL（问题与复现：________________）

> 本文件的自动化部分由 `SoakSimulationTest` 每次构建守护；真机部分是比赛 30 分钟要求的最终证据，需在 PICO Space Pro 上由设备所有者亲自执行并回填，仓库中的 JVM 仿真与 Robolectric 截图不能替代该验收。
