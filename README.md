# 眼神退退退 · Gaze Repel

一款面向 **PICO Space Pro** 与 **Vibe Lab / PICO Space Program** 的眼手解压小游戏（Kotlin + PICO Spatial SDK 6.3.4 Spatial Compose）。60–90 秒一局：圆润可爱的原创「烦恼团子」（加班、未读消息、催更、闹钟、周一例会）成波从远处飘来，注视团子约 0.6 秒填满蓄力环，捏合 / 扳机 / 空格释放「退退退」把它弹飞；视线连串可叠连击，能量满后点按大招按钮 / 手柄扳机 / 键盘 E 清屏。每局结束给出结算卡（击退数、最高连击、称号梗、新成就），可渲染 1080×1350 分享图经 MediaStore 保存到相册；结算卡与分享图还带 `GR-XXXX-XXXX` 挑战码，码内编码难度与确定性波次种子（带 6bit 校验），朋友在主菜单输入同一码即可开出完全相同的一波团子，形成「打完 → 带码结算卡/分享图 → 输码 → 同波约战」的纯离线异步社交闭环。主菜单另有「每日挑战」：种子由本地日历日期经纯函数派生（FNV-1a + SplitMix 混合），同一天任何设备得到同一波，每日最高分按日期保存在本机 Profile；击退（hit）与漏接（miss）音效还按团子在游戏区的水平位置做等功率立体声像（`StereoPan`：左=cosθ、右=sinθ、θ=xNorm·π/2，中心 0.707/0.707），主音量/静音设置照常生效。独立第二窗口「排行榜与成就墙」展示三档难度 Top10 与 12 个本地成就（成就墙为 3 列紧凑网格，12 张卡含解锁日期在 960×720dp 窗口一屏全见，卡片可焦点到达，溢出时才有底部渐隐）。

界面为白色液态玻璃语言 + 柔和马卡龙色团子，整体克制；音效全部为 CC0。**纯离线，不申请 INTERNET 权限。**

> 路演/答辩使用：[docs/ROADSHOW.md](docs/ROADSHOW.md) —— 3 分钟逐秒分镜（钩子/实玩/空间多窗口/离线闭环/开源/收尾）、头显逐步操作手册与输入失败兜底、官方六维评分到代码文件的映射表、8 个评委问答（含已知限制的诚实回答）。

## 玩法与输入

- **三档难度**：轻松 60s（每波 3–4 只）、标准 75s（4–5 只）、硬核 90s（5–7 只，含快速小只）；波次间隔与行程经过重叠调优，可出现「满屏」时刻触发大招红点提示。
- **三条等价输入路径**：
  1. 眼动注视 + 捏合（Spatial Compose hover/click 命中层，120ms 锁定防抖 + 600ms 满蓄 + 180ms 衰减）；
  2. 手柄射线指向 + 扳机（无眼动时完整兜底）；
  3. 键盘 / `adb input`：方向键或 Tab 循环目标，Space/Enter 击退，E/F 大招，Esc 走返回层级。
- **挑战码同种子约战**：每局种子驱动确定性 `WaveDirector`；结算卡新增挑战码条（一键复制），1080×1350 分享图在称号下方印出同一码。主菜单「挑战码约战」弹窗输入 `GR-XXXX-XXXX`（解析容错大小写、空格、连字符与 `GR` 前缀，字母表去除易混 I/O/0/1，校验和或难度非法一律提示重试），即按原难度与种子复现逐字段相同的波次计划；编解码为纯 Kotlin（`core/ChallengeCode.kt`），无网络、无新权限。
- **每日挑战**：主菜单「每日挑战」瓦片显示当天日期芯片与 `yyyy-MM-dd · 今日最佳 N`（未玩过显示同种子承诺）；`core/DailyChallenge.kt` 把本地日期映射为 `1..Int.MAX_VALUE-1` 的确定性种子（固定标准难度），同日同波、跨设备一致；每日期最高分经 `GameRepository.recordDailyBest` 以 max 合并写入 `profile.json` 的 `dailyBest`（旧存档缺字段按空表解码）；结算卡每日条与分享卡右侧每日胶囊显示日期和今日最佳；暂停重开/结算再来一局都复用当天种子。纯函数带固定向量单测与「同日期 → 同 `WaveDirector.plan()`」断言。
- **团子位置立体声像**：`audio/StereoPan.kt` 是无 Android 依赖的纯等功率声像函数（输入归一化水平位置，越界夹紧、输出系数夹紧到 0..1）；`GameFeedback.repel/escape` 用 `GameScreen` 中与 Canvas/命中盒同源的 `StageGeometry` x 分数传参，`GameAudioPlayer.play` 把左右音量分别交给 `SoundPool.play`；UI 与结算等非定位音效保持等音量，Settings 音效开关与主音量不变。
- **首局上下文凝视教练**：首次游玩时由真实 `GameEvent` 驱动三态气泡——`TargetLocked` 提示「盯住团子」、`ChargeFull` 提示「蓄力已满，现在捏合」、首次 `BlobRepelled`/大招击退进入成功总结；状态机为纯 Kotlin `core/CoachGuide`（11 个 JUnit 用例），玩家点「知道了」或成功态 2.2s 自动结束后写入 `profile.json` 的 `coachCompleted`（旧存档缺字段按 false 处理），之后永久不再出现；暂停/结算时气泡隐藏且状态保留，三态均有 Roborazzi JVM 截图佐证。
- **返回层级**：设置 Subwindow → Hall 独立窗口 → 暂停/继续/倒计时或结算→主菜单 → 退出 Activity；Android 13+ `OnBackInvokedCallback` 覆盖手柄 Y/B 与系统返回。
- **无障碍**：默认简体中文、可切 English 并持久化；标准/大/特大三档字号（空间元信息 ≥15sp）；降低透明度、减弱动态、音效/音量/触觉开关；所有可点区域 ≥60dp；无黑色/深灰实色描边；不使用 emoji 作为图标。

## 截图与视觉物料

`store/` 已提交全套商店物料：`store/icon-1024.jpg` 与包内 R1001 三层图标由 `tools/make_icon.py` 从 1024 透明团子源图 `store/source/icon-source-1024.png`（`tools/make_brand_art.py` 生成，居中留白的原创加班团子面部，96 px 下省略公文包）生成——单一赤陶色（`#C05F3C`）玻璃卡片 + 居中团子，暖色调 R1001 内切圆背景。`store/poster-2560x1440.jpg` 宽海报、`store/detail-1.jpg` … `store/detail-7.jpg` 详情图与 `store/square-poster-1024.jpg` 方海报则由 `tools/make_poster.py` 用内置 OFL Noto Sans SC 离线排版，把 `store/screens/real-*.png` 中 Roborazzi/Robolectric 在 JVM 上渲染的**最新真实 Compose 界面**合成进白色液态玻璃相框：宽海报保持左标题/文案、右真实玩法界面的版式并沿用原有中文文案；七张详情图依次为结算卡、核心玩法、开始界面、Hall 排行榜、Hall 成就墙、GR 挑战码闭环与每日挑战闭环。规格与再生成命令见 [store/README.md](store/README.md)。

![眼神退退退 2560×1440 宽海报：赛事标识、中文标题、玩法要点与真实游戏界面](store/poster-2560x1440.jpg)

![结算卡真实界面的 2560×1440 详情图](store/detail-1.jpg)

![眼神退退退 1024×1024 Space Program 方海报（真实主界面）](store/square-poster-1024.jpg)

![眼神退退退 1024×1024 应用图标](store/icon-1024.jpg)

海报与详情图中的界面全部来自 `store/screens/real-*.png`：生产 composable 在 Robolectric + NATIVE Skia 下的真实 JVM 渲染（主窗口 2240×1360、Hall 窗口 1920×1440，xhdpi），由 `:app:recordStoreScreens` 一键复现；它们是真实 UI 而非插画，但还不是 PICO Space Pro 真机截图。当前 `detail-1.jpg` … `detail-7.jpg` 覆盖结算卡、核心玩法、开始界面、排行榜、成就墙、挑战码闭环与每日挑战闭环。正式提交前仍建议由设备所有者在头显空闲时采集原生 2560×1440 画面（钩子帧 → 注视蓄力/捏合击退 → 连击/大招 → 结算卡/分享图 → Hall 双窗口 → 设置），按 [store/README.md](store/README.md) 的清单替换或增补到 1–7 张。本仓库的物料准备不对正在使用的头显执行任何 adb 写操作，真机走查清单见 [docs/SPEC.md](docs/SPEC.md) §15。

## 环境要求

- JDK 21（本机验证）；云端 Vibe Lab 构建使用 JDK 17（字节码目标 ≤17）。
- Android SDK 35（compileSdk/targetSdk 35，minSdk 32），`ANDROID_HOME=$HOME/Library/Android/sdk`。
- Gradle Wrapper 8.13（依赖已在本机离线缓存；构建使用 `--offline`）。
- 可选：Python 3 + Pillow（仅重新生成商店物料时需要，可用 `uv run --with pillow python tools/make_poster.py` 合成真实截图海报/详情图，或 `uv run --with pillow python tools/make_brand_art.py` 重建团子图标源图）；自检器与 Python 测试仅用标准库。

## 构建、测试与校验

```sh
# 本机（JDK 21）：离线 assembleDebug + JVM 单元测试
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline assembleDebug testDebugUnitTest

# 云端口径（JDK 17）
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-17 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline assembleDebug testDebugUnitTest

# Release 未签名包（Vibe Lab 云端统一签名）
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline assembleRelease

# 仓库静态/物料/APK 自检（0 FAIL 才可提交）
python3 -I tools/vibelab_check.py --apk app/build/outputs/apk/release/app-release-unsigned.apk

# 工具脚本的 Python 单测（标准库 unittest）
python3 -I tools/test_vibelab_check.py
```

JVM 单测当前 **172 个用例 0 失败**，覆盖纯 Kotlin 领域核心与音频数学：引擎状态机、锁定/蓄力/衰减、连击/里程碑、大招（含空场 no-op）、波次重叠与满屏阈值守卫、键盘 Tab/方向键循环的 `keyboardCrosshairId` 专属准星槽（`KeyboardCrosshairTest`）、命中盒扩张尺寸与 depth/id 堆叠顺序（`HitGeometryTest`）、减弱动态对四类粒子与横幅/弹簧/缩放/挤压的门控（`ReducedMotionFxTest`）、JSON 往返与坏档隔离、仓库成就规则、称号评估、日期边界、挑战码校验和/容错、每日日期种子固定向量与同日期同波计划、等功率声像锚点/夹紧/单调性，以及按钮 WCAG 对比（`ButtonColorContrastTest`）与中英引导文案键值/禁用词守卫（`GazeCopyStringsTest`）；另有 Robolectric + Roborazzi 的真实 Compose 截图测试（`app/src/test/.../screenshot/`，含 `real-home-xl-zh` 与 `real-game-playing-xl-zh` 大字号回归、`real-home-capsule-overlay-zh` 胶囊叠帧回归，以及把键盘准星渲染到 `app/build/store-screens/` 供目检的 `CrosshairScreenshotTest`）。

**30 分钟稳定性浸泡**：`app/src/test/.../state/SoakSimulationTest.kt` 用固定种子与虚拟时钟驱动至少 45 模拟分钟（约每秒一个种子化操作，含三难度/每日/挑战码开局、暂停、中英切换、持久化往返），逐 tick 断言状态机不变量与全部命名上限（存活团子 ≤ 难度 `maxOnScreen`、排行榜 Top10/难度与全局 100、成就 12、称号 8、粒子 120/冲击波 8 等），并对账累计计数不回绕；整个战役墙钟 < 20 s。配套的头显 30 分钟真机浸泡协议（每 5 分钟检查项、卡顿/音频/输入/热/内存观察、所有者可选 `adb dumpsys` 命令、风险→代码位置映射表与结果回填表）见 [docs/SOAK_CHECKLIST.md](docs/SOAK_CHECKLIST.md)；JVM 仿真不能替代 PICO Space Pro 真机验收。

## 目录结构

```
app/src/main/kotlin/io/github/boulea7/gazerepel/
├── core/          # 纯 Kotlin 领域：GameEngine、WaveDirector、GameRules、Models、
│                  #   GameRepository/JsonFileStore、Achievements、TitleEvaluator、Dates
├── data/          # Android 数据层：SettingsStore(SharedPreferences)、
│                  #   ShareCardRenderer(android.graphics)、MediaStoreSaver
├── i18n/          # GazeCopy 中英双语文案（GazeStrings.forLocale）
├── state/         # GameApp 进程单例、RoundSession/HudSnapshot、返回与按键路由
├── platform/      # LaunchActivity（OnBackInvoked + dispatchKeyEvent）、SpatialApplication
├── spatial/       # GameFeedback 音效/触觉门面、SoundPool 播放、触觉封装
├── tokens/        # GazeTokens 白色玻璃设计令牌与 Modifier 扩展
└── ui/
    ├── GazeMainRoot.kt   # 主窗口根：Home/GameScreen + 底部 Augment 胶囊 + 设置 Subwindow
    ├── home/             # 主菜单
    ├── game/             # GameScreen 帧循环、GameCanvas/BlobArt/BlobHitLayer、
    │                     #   Hud、SettlementCard、PauseOverlay、StageFx
    ├── hall/             # 独立 GazeRepelHall 窗口（排行榜 + 成就墙）与导航
    └── settings/         # 设置 Subwindow（含隐私政策入口）
app/src/main/res/        # R1001 三层图标 + SDF 掩码、mipmap 启动图标、中英 app_name
tools/                   # vibelab_check.py 自检器 + 规则 + 单测、make_icon.py、
                         #   make_poster.py（真实截图合成海报/详情/方海报）、
                         #   make_brand_art.py（团子图标源图与品牌插画）、字体
store/                   # 商店图标/宽海报/方海报/detail-1..5（真实界面合成）、screens/ 真实 JVM 渲染与图标源图
docs/SPEC.md             # 产品与技术规格、验收清单（真机走查项待头显执行回填）
PRIVACY.md               # 简体中文隐私政策（附英文摘要）
ASSET_CREDITS.md         # CC0 音效与原创视觉素材台账
```

## 本地数据与隐私

排行榜与成就仅写入应用私有 `filesDir/gazerepel/leaderboard.json` 与 `profile.json`（tmp + 原子 rename；坏档隔离）。设置存 SharedPreferences。分享图经 MediaStore 写入 `Pictures/GazeRepel`，不联网。应用不申请 INTERNET 及任何敏感权限，无统计/广告/账号/崩溃上报 SDK。详见 [PRIVACY.md](PRIVACY.md)。

## 素材与许可

- 团子形象、图标矢量与分享卡均为本项目原创绘制（`ui/game/BlobArt.kt`、`data/ShareCardRenderer.kt`、`tools/make_brand_art.py`）；商店海报/详情图中的界面是本项目自己的 Compose 真实渲染（`tools/make_poster.py` 合成 `store/screens/real-*.png`），不使用任何现有 IP 或 emoji 图标。
- 音效全部复制自本机 CC0 素材库并在 [ASSET_CREDITS.md](ASSET_CREDITS.md) 逐一登记来源与许可（CC0 1.0）。
- 白色液态玻璃令牌移植自团队设计参考；仓库代码以 [MIT](LICENSE) 发布；捆绑字体 Noto Sans SC 为 SIL OFL 1.1（见 `tools/fonts/`）。

## 商店物料再生成

```sh
# 1) （UI 变更后）在 JVM 上重渲染七张真实界面到 store/screens/real-*.png
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --no-daemon :app:recordStoreScreens

# 2) 用最新真实截图合成 poster / detail-1..7 / square-poster（Pillow）
uv run --with pillow python tools/make_poster.py
#   本机也可用已装 Pillow 的共享资产 venv：/tmp/lamp-assets-venv/bin/python tools/make_poster.py

# 3) 仅在团子源图需要重建时：原创 1024 透明源图（make_brand_art 另含旧插画合成函数）
uv run --with pillow python tools/make_brand_art.py

# 4) R1001 三层图标 + 启动图标 + store/icon-1024.jpg，并校验规格
uv run --with pillow python tools/make_icon.py --accent '#C05F3C' --bg-bottom '#E9E2F5' --flat-bottom '#E7E0F6'
uv run --with pillow python tools/make_icon.py --check
```

`store/poster-2560x1440.jpg`、`store/detail-1.jpg` … `store/detail-7.jpg` 与 `store/square-poster-1024.jpg` 现在都是真实 Compose 界面的合成图（JVM 渲染，非真机截图）。正式提交前仍建议在 PICO Space Pro 上采集 1–7 张原生 2560×1440 真实画面（钩子帧 → 注视蓄力/捏合击退 → 连击/大招 → 结算卡/分享图 → Hall 双窗口 → 设置），用 `tools/make_poster.py --screenshot/--home/...` 或同等合成替换，并按 `docs/SPEC.md §15.3/§15.4` 完成真机走查与 30 分钟稳定性验收后回填清单。

## 提交状态

- 离线 `assembleDebug` + `testDebugUnitTest` 与 `vibelab_check.py`（含 release-unsigned APK 对齐检查）在本机通过。
- 代码提交在本地 `main`；按任务纪律未执行 push。Vibe Lab 云端拉码前需由仓库所有者在 GitHub 创建公开仓库 `Boulea7/gaze-repel-xr`（与 `vibelab.yaml` 的 `build.repo_url` 一致）并推送，提交表单填写完整 40 位 Commit SHA。
- 真机验收（眼动链路、Hall 独立窗口、MediaStore 相册、30 分钟稳定性）尚待在 PICO Space Pro 上执行；30 分钟浸泡协议与风险映射见 [docs/SOAK_CHECKLIST.md](docs/SOAK_CHECKLIST.md)，完整真机走查清单见 `docs/SPEC.md` §15（Agent 不代勾真机复选框）。
