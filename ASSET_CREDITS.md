# Asset Credits / 素材来源与许可台账

Gaze Repel（眼神退退退）是完全离线的本地应用：不打包任何网络字体、音乐或图片素材；
所有第三方音频均取自本机 CC0 素材库 `pico-asset-library`，并逐一核对许可为
**CC0 1.0 Universal（公共领域贡献，无需署名，无法定署名义务）**。作者欢迎署名，
本台账按来源登记以便追溯。所有团子形象、图标矢量、分享卡插画均为本项目原创
Compose / Canvas 绘制，不使用任何现有 IP，不使用 emoji 作为图标或角色。

- 许可文本：<https://creativecommons.org/publicdomain/zero/1.0/legalcode>
- 素材库总目录与许可核验：`/Users/ln/Developer/Personal/pico-asset-library/CATALOG.md`
- 本应用内音频目录：`app/src/main/assets/audio/game/`

## 音频（全部 CC0-1.0）

| 应用内文件 | 用途 | 原始文件（素材库相对路径） | 作者 | 来源 | 许可 |
| --- | --- | --- | --- | --- | --- |
| `gaze_repel_boing.ogg` | 捏合/扳机/键盘击退团子的 boing 音 | `audio/freesound/cute-sfx/576056_d4xx_cartoon-poing_hq.ogg` | D4XX | <https://freesound.org/people/D4XX/sounds/576056/> | CC0-1.0 |
| `gaze_charge_bell.ogg` | 注视蓄力满 600ms 的轻柔提示铃 | `audio/freesound/gentle-notification/846674_nikoletb_little-bell_hq.ogg` | NikoletB | <https://freesound.org/people/NikoletB/sounds/846674/> | CC0-1.0 |
| `gaze_milestone_chime.ogg` | 连击里程碑（5/10/15/20/30）木质风铃 | `audio/freesound/gentle-notification/708025_soup-underscore_wooden-wind-chime-in-breeze-sfx_hq.ogg` | Soup_UnderScore | <https://freesound.org/people/Soup_UnderScore/sounds/708025/> | CC0-1.0 |
| `gaze_settle_chime.ogg` | 一局结束结算轻钟声 | `audio/freesound/gentle-notification/717771_1bob_victory-chime_hq.ogg` | 1bob | <https://freesound.org/people/1bob/sounds/717771/> | CC0-1.0 |
| `gaze_achievement_jingle.ogg` | 新成就解锁 jingle | `audio/freesound/gentle-notification/619840_cogfirestudios_achievement-accomplish-jingle-app-ui_hq.ogg` | CogFireStudios | <https://freesound.org/people/CogFireStudios/sounds/619840/> | CC0-1.0 |
| `gaze_ultimate_whoosh.wav` | 「退！退！退！」大招冲击波 whoosh | `audio/opengameart/roller-coaster/wind/whoosh2.wav` | OpenGameArt `air-whoosh` 提交（同目录 wind1.wav 作者 lukerustltd、wind-woosh-loop.ogg 作者 sketchman3） | <https://opengameart.org/>（roller-coaster/wind 集合，CATALOG §2 登记为 CC0） | CC0-1.0 |
| `gaze_ui_click.ogg` | 通用 UI 点击（按钮/分段/开关） | `kenney/ui-audio/Audio/click1.ogg` | Kenney Vleugels（Kenney.nl） | <https://kenney.nl/assets/ui-audio>（包内 `License.txt`：CC0） | CC0-1.0 |
| `gaze_ui_confirm.ogg` | 开始一局等主要确认 | `kenney/interface-sounds/Audio/confirmation_001.ogg` | Kenney Vleugels（Kenney.nl） | <https://kenney.nl/assets/interface-sounds>（CC0 包） | CC0-1.0 |
| `gaze_escape_drop.ogg` | 团子贴脸漏接的轻柔低音 | `kenney/interface-sounds/Audio/drop_001.ogg` | Kenney Vleugels（Kenney.nl） | <https://kenney.nl/assets/interface-sounds>（CC0 包） | CC0-1.0 |

Kenney 音频包许可原文（`kenney/ui-audio/License.txt`）：

> UI SFX Set by Kenney Vleugels (Kenney.nl). License (Creative Commons Zero, CC0)
> <http://creativecommons.org/publicdomain/zero/1.0/>. You may use these assets in
> personal and commercial projects. Credit (Kenney or www.kenney.nl) would be nice
> but is not mandatory.

## 保留的脚手架系统提示音

- `app/src/main/assets/audio/spatial_commit_cue.wav` 为 VibeLab Starter 模板自带的
  16-bit mono 48 kHz PCM 提示音（本仓库 MIT 许可，Copyright (c) 2026 Boulea7），
  仅由 `SpatialAudioCuePlayer` 作为 PICO 系统音效不可用时的防御性兜底资源保留；
  游戏内所有可闻反馈均使用上表 CC0 音频经 `GameAudioPlayer`（SoundPool）播放。
- PICO Spatial SDK 的 `LocalAudioEffectPlayer.playSystem(...)` 播放的是
  PICO OS 系统自带 UI 音效，不属于本仓库打包的第三方素材。

## 视觉与字体

- 白色液态玻璃主题令牌移植自本机设计参考 `pico-design-lab/glass/v1/compose/GlassTokens.kt`
  （团队自有设计稿，随本项目 MIT 许可使用），颜色/圆角/间距/字号/反光边在
  `app/src/main/kotlin/io/github/boulea7/gazerepel/tokens/GazeTokens.kt` 落地。
- 五种烦恼团子（加班 / 未读消息 / 催更 / 闹钟 / 周一例会）的形象、马卡龙配色、
  表情与主题小物均为本项目原创 Compose Canvas 矢量绘制；功能图标使用
  PICO Spatial SDK 6.3.4 自带 `PicoIcons` 矢量集与本项目自绘矢量（爱心、闪电、
  奖牌、锁等），未复制任何第三方图标或图片。
- 商店物料 `store/` 下的 1024 透明团子源图（400×384 居中面部标记，96 px
  下省略公文包小物）、`icon-1024.jpg`、宽海报、方海报与详情图均为本项目
  原创品牌位图：`tools/make_brand_art.py` 以 Pillow 移植
  `ShareCardRenderer` 的团子绘制语法（身体/高光/腮红/眼睛/高光点/微笑与各
  主题小物），使用内置 OFL 字体
  `tools/fonts/NotoSansSC-VF.ttf`（Noto Sans SC，SIL OFL 1.1，许可文本见
  `tools/fonts/NotoSansSC-OFL.txt`）离线排版；包内 R1001 三层图标、SDF 遮罩与
  `mipmap-xxxhdpi/ic_spatial_launcher.png` 由 `tools/make_icon.py` 从该原创源图
  生成：`layer_0` 为暖色调内切圆背景，`layer_1` 为单一赤陶色（`#C05F3C`）
  玻璃卡片（584×544，标记约占卡宽 68.5%、四周 ≥14% 留白），不再使用
  vibelab-starter 的蓝色四瓣花模板图标，也不再堆叠轨道环 + 白色底板。
  `tools/make_poster.py` 是商店图合成管线：读取
  `store/screens/real-*.png`（Roborazzi/Robolectric 在 JVM 上渲染的本项目
  真实 Compose 界面），用内置 Noto Sans SC 按左标题右界面版式合成
  `store/poster-2560x1440.jpg`、`store/detail-1.jpg` … `detail-5.jpg` 与
  `store/square-poster-1024.jpg`。`make_brand_art.py` 另保留早期原创结算卡/
  舞台插画合成函数；上架前可按 `store/README.md` 再补 PICO Space Pro 真机
  截图替换或增补详情图（截图本身为本项目游戏画面，不含第三方素材）。

## 合规口径

- 本应用不申请 `INTERNET` 权限，不发起任何网络请求；排行榜与成就仅存于
  `filesDir/gazerepel/`，分享图仅经 Android MediaStore 写入
  `Pictures/GazeRepel`（minSdk 32，无需存储权限）。
- 未使用任何 CC-BY / 需署名或非商业限制素材；素材库中 Gregor Quendel 等
  CC-BY-4.0 音频组未复制、未打包。
