# 眼神退退退 · Gaze Repel

一款面向 **PICO Space Pro** 与 **Vibe Lab / PICO Space Program** 的眼手解压小游戏（Kotlin + PICO Spatial SDK 6.3.4 Spatial Compose）。60–90 秒一局：圆润可爱的原创「烦恼团子」（加班、未读消息、催更、闹钟、周一例会）成波从远处飘来，注视团子约 0.6 秒填满蓄力环，捏合 / 扳机 / 空格释放「退退退」把它弹飞；视线连串可叠连击，能量满后点按大招按钮 / 手柄扳机 / 键盘 E 清屏。每局结束给出结算卡（击退数、最高连击、称号梗、新成就），可渲染 1080×1350 分享图经 MediaStore 保存到相册。独立第二窗口「排行榜与成就墙」展示三档难度 Top10 与 12 个本地成就。

界面为白色液态玻璃语言 + 柔和马卡龙色团子，整体克制；音效全部为 CC0。**纯离线，不申请 INTERNET 权限。**

## 玩法与输入

- **三档难度**：轻松 60s（每波 3–4 只）、标准 75s（4–5 只）、挑战 90s（5–7 只，含快速小只）；波次间隔与行程经过重叠调优，可出现「满屏」时刻触发大招红点提示。
- **三条等价输入路径**：
  1. 眼动注视 + 捏合（Spatial Compose hover/click 命中层，120ms 锁定防抖 + 600ms 满蓄 + 180ms 衰减）；
  2. 手柄射线指向 + 扳机（无眼动时完整兜底）；
  3. 键盘 / `adb input`：方向键或 Tab 循环目标，Space/Enter 击退，E/F 大招，Esc 走返回层级。
- **返回层级**：设置 Subwindow → Hall 独立窗口 → 暂停/继续/倒计时或结算→主菜单 → 退出 Activity；Android 13+ `OnBackInvokedCallback` 覆盖手柄 Y/B 与系统返回。
- **无障碍**：默认简体中文、可切 English 并持久化；标准/大/特大三档字号（空间元信息 ≥15sp）；降低透明度、减弱动态、音效/音量/触觉开关；所有可点区域 ≥60dp；无黑色/深灰实色描边；不使用 emoji 作为图标。

## 截图与视觉物料

`store/` 已提交全套原创品牌物料：1024 透明 Pillow 源图 `store/source/icon-source-1024.png`（居中留白的原创加班团子面部形象，无文字、无 emoji；96 px 小尺寸下省略小公文包），经仓库 `tools/make_icon.py`（vibelab-starter 同款 R1001 图标管线，暖色调色板）在 R1001 内切圆背景上生成单一赤陶色玻璃卡片 + 居中团子的商店图标与包内三层图标，经 `tools/make_brand_art.py`（`tools/make_poster.py` 为其兼容入口）用内置 OFL Noto Sans SC 离线排版生成海报。规格与再生成命令见 [store/README.md](store/README.md)。

![眼神退退退 2560×1440 宽海报：赛事标识、中文标题、玩法要点与游戏舞台示意](store/poster-2560x1440.jpg)

![结算卡、成就墙与离线分享图的 2560×1440 品牌详情图](store/detail-1.jpg)

![眼神退退退 1024×1024 Space Program 方海报](store/square-poster-1024.jpg)

![眼神退退退 1024×1024 应用图标](store/icon-1024.jpg)

以上海报与详情图中的游戏画面是按 `BlobArt.kt` 同一套扁平语法绘制的品牌插画，不是真机截图。正式提交前需在 PICO Space Pro 上采集真实画面，按下列截图位替换 `detail-1.jpg` 并新增 `detail-2.jpg` … `detail-7.jpg`（统一导出 2560×1440 JPG、每张 ≤5 MiB，共 1–7 张）：

| 截图位 | 建议画面 | 目标路径 | 状态 |
| --- | --- | --- | --- |
| 1 | 主菜单与三档难度选择 | `store/detail-1.jpg`（替换现有插画） | 待真机截取 |
| 2 | 注视团子蓄力环填满 + 捏合击退钩子帧 | `store/detail-2.jpg` | 待真机截取 |
| 3 | 五种烦恼团子波次与连击横幅 | `store/detail-3.jpg` | 待真机截取 |
| 4 | 满屏能量大招清屏 | `store/detail-4.jpg` | 待真机截取 |
| 5 | 结算卡（击退数/最高连击/称号/新成就）与分享图保存 | `store/detail-5.jpg` | 待真机截取 |
| 6 | 独立第二窗口：排行榜与成就墙 | `store/detail-6.jpg` | 待真机截取 |
| 7 | 设置侧栏：双语切换、无障碍与隐私入口 | `store/detail-7.jpg` | 待真机截取 |

真机截图由设备所有者在空闲窗口执行；本仓库的物料准备过程不对正在使用的头显执行任何 adb 写操作，真机走查清单见 [docs/SPEC.md](docs/SPEC.md) §15。

## 环境要求

- JDK 21（本机验证）；云端 Vibe Lab 构建使用 JDK 17（字节码目标 ≤17）。
- Android SDK 35（compileSdk/targetSdk 35，minSdk 32），`ANDROID_HOME=$HOME/Library/Android/sdk`。
- Gradle Wrapper 8.13（依赖已在本机离线缓存；构建使用 `--offline`）。
- 可选：Python 3 + Pillow（仅重新生成商店物料时需要，可用 `uv run --with pillow python tools/make_brand_art.py`）；自检器与 Python 测试仅用标准库。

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

JVM 单测覆盖纯 Kotlin 领域核心：引擎状态机、锁定/蓄力/衰减、连击/里程碑、大招（含空场 no-op）、波次重叠与满屏阈值守卫、JSON 往返与坏档隔离、仓库成就规则、称号评估、日期边界。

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
                         #   make_poster.py、make_brand_art.py（原创团子品牌物料）、字体
store/                   # 商店图标/宽海报/方海报/详情图与图标源图
docs/SPEC.md             # 产品与技术规格、验收清单（真机走查项待头显执行回填）
PRIVACY.md               # 简体中文隐私政策（附英文摘要）
ASSET_CREDITS.md         # CC0 音效与原创视觉素材台账
```

## 本地数据与隐私

排行榜与成就仅写入应用私有 `filesDir/gazerepel/leaderboard.json` 与 `profile.json`（tmp + 原子 rename；坏档隔离）。设置存 SharedPreferences。分享图经 MediaStore 写入 `Pictures/GazeRepel`，不联网。应用不申请 INTERNET 及任何敏感权限，无统计/广告/账号/崩溃上报 SDK。详见 [PRIVACY.md](PRIVACY.md)。

## 素材与许可

- 团子形象、图标矢量、分享卡与商店品牌图均为本项目原创绘制（`ui/game/BlobArt.kt`、`data/ShareCardRenderer.kt`、`tools/make_brand_art.py`），不使用任何现有 IP 或 emoji 图标。
- 音效全部复制自本机 CC0 素材库并在 [ASSET_CREDITS.md](ASSET_CREDITS.md) 逐一登记来源与许可（CC0 1.0）。
- 白色液态玻璃令牌移植自团队设计参考；仓库代码以 [MIT](LICENSE) 发布；捆绑字体 Noto Sans SC 为 SIL OFL 1.1（见 `tools/fonts/`）。

## 商店物料再生成

```sh
uv run --with pillow python tools/make_brand_art.py   # 原创团子 1024 源图 + 宽/方/详情品牌图
uv run --with pillow python tools/make_icon.py --accent '#C05F3C' --bg-bottom '#E9E2F5' --flat-bottom '#E7E0F6'  # R1001 三层图标 + 启动图标 + store/icon-1024.jpg
uv run --with pillow python tools/make_icon.py --check  # 校验 R1001 内切圆 alpha=255 与 JPG 规格
```

`store/detail-1.jpg` 当前为原创品牌插画；正式提交前需在 PICO Space Pro 真机截取 1–7 张 2560×1440 真实画面（钩子帧 → 注视蓄力/捏合击退 → 连击/大招 → 结算卡/分享图 → Hall 双窗口 → 设置/成就墙）替换，并按 `docs/SPEC.md §15.3/§15.4` 完成真机走查与 30 分钟稳定性验收后回填清单。

## 提交状态

- 离线 `assembleDebug` + `testDebugUnitTest` 与 `vibelab_check.py`（含 release-unsigned APK 对齐检查）在本机通过。
- 代码提交在本地 `main`；按任务纪律未执行 push。Vibe Lab 云端拉码前需由仓库所有者在 GitHub 创建公开仓库 `Boulea7/gaze-repel-xr`（与 `vibelab.yaml` 的 `build.repo_url` 一致）并推送，提交表单填写完整 40 位 Commit SHA。
- 真机验收（眼动链路、Hall 独立窗口、MediaStore 相册、30 分钟稳定性）尚待在 PICO Space Pro 上执行，清单见 `docs/SPEC.md`。
