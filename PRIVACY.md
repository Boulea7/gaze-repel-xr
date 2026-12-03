# 隐私政策 / Privacy Policy — 眼神退退退 Gaze Repel

更新日期：2026-12-04

本政策说明「眼神退退退 / Gaze Repel」（包名 `io.github.boulea7.gazerepel`，以下简称“本应用”）如何处理信息。本应用是一款完全离线运行的 PICO 空间眼手小游戏，**不收集、不上传任何个人信息**。

## 1. 我们处理的数据

| 数据 | 存放位置 | 用途 | 是否离开设备 |
| --- | --- | --- | --- |
| 排行榜成绩（分数、连击、击退数、称号、难度、日期） | 应用私有目录 `filesDir/gazerepel/leaderboard.json` | 本地排行榜与结算展示 | 否 |
| 累计统计与成就解锁记录 | 应用私有目录 `filesDir/gazerepel/profile.json` | 成就墙、称号与累计统计 | 否 |
| 偏好设置（语言、字号、透明度、动态效果、音效/触觉开关、音量、默认难度） | 应用私有 `SharedPreferences` | 个性化体验 | 否 |
| 分享图片（1080×1350 结算卡 PNG） | 系统相册 `Pictures/GazeRepel`（经 Android MediaStore 写入） | 供你保存、查看与自行分享 | 否（仅写入本地媒体库，不联网上传） |

上述数据均不包含姓名、手机号、邮箱、身份证、位置、序列号等个人身份信息；排行榜中的“称号”是游戏内生成的趣味梗（如“精神状态良好”），不是用户昵称。

## 2. 权限申请

本应用**不申请 `INTERNET` 网络权限**，因此无法发起任何网络请求；也不申请存储、眼动、手部追踪、麦克风、相机等敏感权限。

- 分享图通过 Android 10+ 的 MediaStore 写入公共相册目录 `Pictures/GazeRepel`，在 `minSdk 32` 下无需存储运行时权限。
- 眼动注视与捏合、手柄射线与扳机均通过 PICO Spatial SDK 的系统输入/交互能力获得，本应用不直接访问眼动或手部原始传感器数据，也不声明 `EYE_TRACKING` / `HAND_TRACKING` / `SPATIAL_DATA` 权限。
- `android.hardware.vr.headtracking` 以 `required="false"` 声明，仅表示设备具备头部追踪能力，不涉及数据采集。

## 3. 第三方组件

- **PICO Spatial SDK 6.3.4** 是 PICO 平台运行时库，由系统/SDK 提供空间窗口、合成与输入能力；本应用不通过它向任何服务发送个人数据。
- 音效全部为 CC0 1.0 公共领域素材（来源与许可见 `ASSET_CREDITS.md`），随应用打包，运行时不联网获取。
- 本应用**不集成**任何统计分析、广告、崩溃上报、账号或推送 SDK。

## 4. 数据的删除

你可以随时：

1. 在系统设置中清除本应用的应用数据（会删除 `filesDir/gazerepel` 下的排行榜、成就与设置）；
2. 卸载本应用（应用私有数据随之删除）；
3. 在系统相册中自行删除 `Pictures/GazeRepel` 下的分享图片。

## 5. 未成年人保护

本应用为轻松休闲的眼手小游戏，不含账号、社交与付费内容，不主动收集任何未成年人信息。

## 6. 联系我们

如对本政策或本地数据有任何疑问，可通过项目公开仓库的 GitHub Issues 联系：

- <https://github.com/Boulea7/gaze-repel-xr/issues>

我们不会在仓库或应用中公开真实姓名、手机号或私人邮箱。

## 7. 政策更新

本政策可能随功能变化更新；更新后将在本文件与应用内“设置 → 关于与素材许可 → 隐私政策”中同步。应用内设置面板提供本政策的简版摘要，完整内容以本文件为准。

---

## English summary

Gaze Repel is a fully offline PICO Spatial game. It requests no `INTERNET` permission and no sensitive permissions (storage, eye/hand tracking, microphone, camera). Leaderboard, achievements and settings are stored only in the app-private `filesDir/gazerepel` JSON files and SharedPreferences. Share cards are written to the system Gallery (`Pictures/GazeRepel`) via MediaStore and never uploaded. There are no analytics, ads, accounts or crash-reporting SDKs. Clear app data or uninstall the app to remove all local records; delete saved share images from the Gallery yourself. Contact via GitHub Issues at <https://github.com/Boulea7/gaze-repel-xr/issues>.
