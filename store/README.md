# Store materials / 提交物料

This folder holds the PICO Vibe Lab and PICO Space Program marketing assets for
**Gaze Repel（眼神退退退 / GAZE REPEL）**. The store JPGs are real interfaces:
`poster-2560x1440.jpg`, `detail-1.jpg` … `detail-7.jpg` and
`square-poster-1024.jpg` are composed by `../tools/make_poster.py` from the
latest `screens/real-*.png` renders — real production Compose screens rasterized
on the JVM by Roborazzi/Robolectric — framed in the white liquid-glass language
with the Gaze Repel terracotta palette and the original Chinese/English copy.
The app icon (`icon-1024.jpg`) and the in-package R1001 icon set come from the
original worry-blob branding built with the same flat grammar as
`app/src/main/kotlin/io/github/boulea7/gazerepel/ui/game/BlobArt.kt` and
`data/ShareCardRenderer.kt`, via `../tools/make_brand_art.py` (icon source) and
`../tools/make_icon.py`. No vibelab-starter / Hello Space template imagery
remains in the shipped materials.

`screens/real-*.png` are a separate, reproducible asset set: real Compose
screens (start page, playing state in zh/en with the charge ring and combo
banner, settlement card, and both Hall tabs) rendered on the JVM with
Roborazzi + Robolectric from the production composables and sample state. See
[Regenerate the real Compose screens on the JVM](#regenerate-the-real-compose-screens-on-the-jvm)
for the one-command regeneration and the dimension table.

The committed poster and detail images now use the real JVM renders directly:
`make_poster.py` contain-fits each 2240×1360 / 1920×1440 screen into exact
2560×1440 (or 1024×1024) canvases with rounded glass frames, so no UI is
cropped and every text line stays legible. These are real Compose screens but
not PICO Space Pro headset captures; replacing or extending the set with native
device captures at the exact 2560×1440 spec remains an optional owner upgrade
(checklist below), and the `screens/` renders stay the reproducible source for
re-compositing after UI changes.

## Specs (from `../docs/VIBELAB_RULES.md`, evidence 2026-12-04)

| File | Spec | Current content | Required by |
| --- | --- | --- | --- |
| `icon-1024.jpg` | 1024×1024 JPG, ≤ 4 MiB, sRGB, no EXIF | OVERTIME worry blob centred on one terracotta glass card over the warm R1001 circle | Vibe Lab app icon (optional in the form) |
| `poster-2560x1440.jpg` | 2560×1440 (16:9) JPG, ≤ 5 MiB | Left title/copy + right real `real-game-playing-zh.png` in a glass frame | Wide poster, **required** |
| `detail-1.jpg` … `detail-7.jpg` | 2560×1440 JPG, ≤ 5 MiB each, 1–7 images | Real settlement / playing / home / leaderboard / achievements screens with bilingual captions; detail-4/5 add bullet cards; detail-6 pairs the real GR challenge-code share card with the code-input dialog and four loop bullets; detail-7 pairs the daily home tile with the daily settlement frame and four loop bullets | Detail images, **required**; all seven listed in `../vibelab.yaml` |
| `square-poster-1024.jpg` | 1024×1024 JPG, ≤ 5 MiB | Brand title block + framed real `real-home-zh.png` | Space Program contest square poster |
| `source/icon-source-1024.png` | 1024×1024 transparent PNG | Face-only OVERTIME blob source, 400×384 mark bbox centred | Input to `make_icon.py` / `make_brand_art.py` |

The in-package launcher assets are not in this folder: `../app/src/main/res/`
contains the `PXRC-Package-R1001` three-layer PNG icon
(`drawable/icon_3d_layer_{0,1,2}.png`), the matching SDF/depth masks
(`drawable/icon_3d_sdf_{0,1,2}.png`), the flat `mipmap-xxxhdpi/ic_spatial_launcher.png`
(used for both `android:icon` and `android:roundIcon`), and the
`icon_3d_list` / `icon_sdf_list` arrays in `values/drawables_3d.xml`. The suffix
convention matches the official PICO icon tool: **`layer_0` is the opaque
inscribed-circle background** (the R1001 alpha == 255 redline layer, verified by
`make_icon.py`), `layer_1` is the single brand-terracotta glass card (the old
orbit ring + white plate double frame was removed because the oversized blob
overflowed the plate), and `layer_2` is the front source mark; the XML arrays
list the stack as `[layer_2, layer_1, layer_0]`.

## Regenerate the store images from real screens

The store JPG pipeline is `../tools/make_poster.py` (the same real-screen
composition pattern as the lamp-letters-xr pilot): it reads
`screens/real-*.png`, keeps the left-title / right-interface poster layout and
the reviewed Chinese copy, and writes the exact-size JPGs. Pillow is not in the
system Python on this machine; use `uv`'s ephemeral environment or the shared
asset venv that already has Pillow:

```sh
# After any UI change, re-render the real JVM screens first (the first
# resolution needs the network once; afterwards add --offline):
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --no-daemon :app:recordStoreScreens

# Compose poster + detail-1..7 + square poster from the latest screens:
uv run --with pillow python tools/make_poster.py
# or:  /tmp/lamp-assets-venv/bin/python tools/make_poster.py

# Override individual sources, e.g. a future headset capture for the hero:
python tools/make_poster.py --screenshot /path/to/hero.png
```

The script uses only the bundled SIL-OFL font
`../tools/fonts/NotoSansSC-VF.ttf` (Noto Sans SC; license text
`../tools/fonts/NotoSansSC-OFL.txt`) and Pillow, runs fully offline, and
verifies every output's exact pixel size and the 5 MiB JPEG limit.

## Regenerate the icon / blob source

The app icon and R1001 launcher set still come from the original Pillow blob
artwork:

```sh
# 1) Original face-only blob source (store/source/icon-source-1024.png).
#    make_brand_art.py also keeps the legacy illustrated poster/detail composers.
uv run --with pillow python tools/make_brand_art.py

# 2) Rebuild the R1001 icon set + store/icon-1024.jpg + launcher PNG with the
#    Gaze Repel warm palette (terracotta accent #C05F3C on warm lavender paper)
uv run --with pillow python tools/make_icon.py \
  --accent '#C05F3C' \
  --bg-bottom '#E9E2F5' \
  --flat-bottom '#E7E0F6'
```

Any Python with Pillow installed works too (`python3 tools/make_brand_art.py`).
Both scripts use the bundled Noto Sans SC font and run fully offline. Note that
running `make_brand_art.py` rewrites the legacy *illustrated* poster/detail JPGs;
the committed store images are the real-screen outputs of `make_poster.py`, so
run `make_poster.py` last if you run both.

`make_icon.py` produces the upload JPG, the flat launcher PNG, the three R1001
color layers, the three signed-distance masks and `drawables_3d.xml`, then
verifies the PXRC redline (1024×1024 and every pixel inside the inscribed
circle of `icon_3d_layer_0.png` has alpha == 255) and the JPG byte limit. Run
`uv run --with pillow python tools/make_icon.py --check` to re-verify the
committed assets without regenerating them. The default palette (blue
`#2E5BFF`) reproduces the generic template framing; always pass the warm Gaze
Repel overrides above for this project.

The source mark is used verbatim as the front layer (`icon_3d_layer_2.png`).
`make_brand_art.make_icon_source()` renders the OVERTIME worry blob without
its briefcase prop (the case collapses into an unreadable dark lump at 96 px;
it stays on the larger stage/settlement blobs in the posters), crops the
silhouette to its alpha bounding box and centres a **400×384 px** mark on the
1024 canvas. `make_icon.py` draws the single brand-terracotta glass card at
`CARD_BOX = (220, 240, 804, 784)` (**584×544**, radius 116, gradient
`#CE7F46 → #C05F3C → #A84E2E` with a soft warm shadow and pale glass rims).
The mark bbox is **~68.5% of the card width** with **92 px horizontal padding
(~15.8%)** and **80 px vertical padding (~14.7%)** on every side, so nothing
touches or clips at the card border and the face stays readable at 96 px.
The earlier orbit ring + white rounded plate double frame was removed; the
R1001 opaque circle background (`layer_0`, warm white → `#E9E2F5` with the
terracotta ambient glow) is unchanged.

## Regenerate the real Compose screens on the JVM

`store/screens/real-*.png` are **true renders of the app's actual Compose UI**,
not illustrations and not hierarchy diagrams: the screenshot tests
(`app/src/test/kotlin/io/github/boulea7/gazerepel/screenshot/`) host the
extracted inner content composables under Robolectric with NATIVE Skia graphics
(`app/src/test/resources/robolectric.properties` sets `graphicsMode=NATIVE`;
without it Roborazzi silently outputs its hierarchy-dump visualization) and
rasterize them with Roborazzi.

The Spatial SDK panel/scene hosts (`DefaultWindowContainer` /
`WindowContainer`, `Augment`, `Subwindow`, the spatial navigator and the
haptic/audio CompositionLocals) do not exist on the JVM, so each window's inner
tree was extracted into an `internal` composable with the production call site
wiring unchanged: `HomeScreenContent` (plus the shared `GazeBottomCapsuleContent`),
`GamePlayingContent` (plus `GazeBottomCapsuleContent`), `SettlementCard` (already
standalone) and `HallScreenContent`. The tests feed those trees real sample
state through the repository's own pipeline — the playing shot drives a real
`GameEngine` with the deterministic `WaveDirector` seed plan (countdown → wave
spawn → five real `repel()` calls producing the `ComboMilestone(5)` banner →
hover lock with the real 120 ms debounce / 600 ms charge integration to a
~68% ring), and the settlement/Hall shots record seeded rounds through a real
`GameRepository` over a temp directory (`recordRound` runs CoreJson
encode/decode, leaderboard trimming and the 12 achievements evaluation). All
action callbacks are empty lambdas; no UI was deleted or replaced for
rendering.

Screenshot-only dependencies (`gradle/libs.versions.toml`, all
`testImplementation`, never packaged into the APK):

- Roborazzi + roborazzi-compose **1.49.0** (the 1.8x line ships Kotlin 2.3
  metadata that this repo's Kotlin 2.1.20 compiler cannot read; 1.49.0 is the
  newest compatible line with `captureRoboImage { Compose }`)
- Robolectric **4.18.1** (android-all SDK 35 / Android 15 runtime)
- androidx.test:core **1.6.1**

The Test tasks add the JDK 21 `--add-opens` flags for `java.base/java.io`,
`java.base/java.lang` and `java.base/java.util`, and
`testOptions.unitTests.isIncludeAndroidResources = true`. PNG dimensions are
asserted by parsing the IHDR chunk (BitmapFactory trips Robolectric's
FileDescriptor interceptor on JDK 21).

```sh
# Render only the store-screen tests and write the PNGs straight into
# store/screens/ (the :app:recordStoreScreens task). The first resolution needs
# the network once; afterwards add --offline.
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --no-daemon :app:recordStoreScreens

# Equivalent offline verification of the whole module (also runs all screenshot
# tests; their PNGs land under app/build/store-screens/):
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --offline assembleDebug testDebugUnitTest
```

Panel sizes are read from the real configuration: the main Planar window is
`1120x680 dp` (`AndroidManifest.xml` meta `pico.spatial.windowcontainer.defaultsize`),
the independent Hall window is `960x720 dp` (`Main.kt`
`WindowContainerSize(960.dp, 720.dp)`). The tests use `xhdpi` qualifiers
(density 2.0), so dp sizes render at exactly 2× pixels.

| File | Size (px) | Screen / sample state |
| --- | --- | --- |
| `store/screens/real-home-zh.png` | 2240×1360 | Start page, Chinese default, all sections fit the 680dp panel at standard font scale after the review-pass rhythm tightening (6dp gaps): brand eyebrow `眼手解压 · 每局 60–90 秒` above the wordmark, new tagline, Normal difficulty selected with HARD labelled `硬核` and full wave/calm descriptions, 开始一局 CTA, bordered Hall/Settings entries, the daily/challenge tiles with two-line-capable sublines, the three semantic How-to tiles (outlined Eye / filled Hand / Gaze Bolt in 36dp AccentSoft tiles) and the dedicated EyeSlash success-glass controller-fallback strip. The bottom status capsule is a separate Spatial Augment and is not composited into this panel frame |
| `store/screens/real-home-en.png` | 2240×1360 | Same start page in full English (`Eye-hand chill · 60–90 s rounds`, `Start round`, `Leaderboard & Awards`, `Settings`, `Hard`); the reviewed concise How-to lines stay single-line in their tiles while the longer daily/challenge sublines wrap to two lines inside their cards, and the long controller-fallback hint fits one line in the glass strip |
| `store/screens/real-game-playing-zh.png` | 2240×1360 | Playing: overlapping two-wave field of all five blob types, Monday blob locked with a ~68% charge ring, `连击 ×5` pill and `手感来了 +100` milestone banner, HUD/calm/energy and the target capsule; the ultimate button is in the ~70% charging state with an in-button energy bar and full-contrast label |
| `store/screens/real-game-playing-en.png` | 2240×1360 | Same deterministic scene in English (`Combo ×5`, `In the Groove +100`, `Target: Monday Meeting Blob 68%`) with the ultimate meter full: the strong clay `ULTIMATE!` ready CTA (renamed from `REPEL!` to avoid colliding with the ordinary repel action) and the `Ultimate ready · tap or press E` capsule state |
| `store/screens/real-game-playing-xl-zh.png` | 2240×1360 | Extra-large font resilience frame (`FontScale.EXTRA_LARGE`, 1.32×) via `realGamePlayingExtraLargeChinese`: the ZH playing sample rendered through `GameCaptureHost(sample, fontMultiplier = 1.32)` which forwards the multiplier to both `GamePlayingContent` and `GazeBottomCapsuleContent`; the unified single-line top-bar pills (score label + value on one row, tabular numerals) and the ellipsized target capsule stay inside the 1120×680dp panel with no overflow or clipping (the test asserts 2240×1360 and a >30 KB PNG). Like `real-home-xl-zh`, this is a regression artifact rather than a store listing frame |
| `store/screens/real-settlement-zh.png` | 2240×1360 | Settlement card over the dimmed stage: 时间到 + 新纪录 badges, `精神状态良好` title, the `GR-JBGW-WXKQ` challenge-code strip with a copy button (hero seed 20261204, the same code as `real-share-card-challenge-zh.png`) and the one-line `把这串码发给朋友，TA 输入后就能开同一波` hint under the code, score 2860, 3×2 stats (14 repelled / max combo 10 / 10 perfect / 2 missed / 75 s / 0 ultimates); the five newly unlocked achievements (初次退退退 / 手感来了 / 一串到底 / 完美蓄力 / 精神状态良好) are laid out as two rows of compact green-check name chips that fit the card viewport with no clipping (Success-green pixel guard ≥300 stays at 890), and the fixed bottom-left action is `查看成就墙` (Achievement wall) opening the Hall awards tab; every secondary glass button carries the 1dp HairlineStrong pill border; the large-font tier still scrolls behind the bottom fade |
| `store/screens/real-hall-leaderboard-zh.png` | 1920×1440 | Hall window, 排行榜 tab on 标准: seven seeded Normal rows with real titles/scores/dates, macaron-colored rank badges (gold/blue/pink for ranks 1–3), column headers and lifetime totals (13 rounds / 99 repels / 1 ultimate / 0 shares) |
| `store/screens/real-hall-achievements-zh.png` | 1920×1440 | Hall window, 成就墙 tab: all 12 achievement cards in a compact **3×4 grid that fits the 960×720dp viewport in one screen** (10dp gaps, 44dp icon tiles, 15sp name/desc with 1–2 line ellipsis); the tuned 7/12 unlocked mix shows soft-green check tiles with unlock dates (including 完美蓄力 / 大招初体验 / 三档通关 / 精神状态良好 in the last row) and soft-grey locked tiles; the four TotalTiles (13/99/1/0) stay fully visible with no scroll fade |
| `store/screens/real-hall-achievements-en.png` | 1920×1440 | Same 3×4 achievement wall in full English (`Leaderboard & Achievement Wall`, `7 / 12 unlocked`, `Awards`); two-line descriptions such as `Finish a TIME_UP round on Easy, Normal and Hard` stay complete |
| `store/screens/real-share-card-challenge-zh.png` | 1080×1350 | The `ShareCardRenderer` bitmap for a seed=20261204 hero round (score 2860, 新纪录, title 精神状态良好): the new challenge-code line `挑战码 GR-JBGW-WXKQ` (28sp muted label + 46sp bold accent code) sits between the meta line and the shifted stats panel; panel/blob row/footer were re-laid-out (+48px) so nothing overlaps or clips |
| `store/screens/real-challenge-dialog-zh.png` | 2240×1360 | The real `ChallengeCodeDialog` Compose tree on the main 1120×680dp frame: `输入挑战码` title, GlassInput field with the verified `例如 GR-JBGW-WXKQ` placeholder, the two-line format help `码在朋友的结算卡或分享图上，格式 GR-XXXX-XXXX；不区分大小写，可直接粘贴。`, bordered 粘贴 / 关闭 glass buttons and the CTA `开始同一波挑战`. The shot has an empty field, so the CTA stays `enabled=true` and swaps to the explicit warm-grey pair `#E8E1D6` container / `#4C463C` content (WCAG 7.19:1; pixel guard asserts ≥200 `#E8E1D6` pixels and 0 of the old PICO disable-alpha wash `#E8C9BC`), avoiding the ~1.45:1 `enabled=false` wash |
| `store/screens/real-coach-LOCK_HINT-zh.png` | 2240×1360 | First-round coach beat 1 over the real driven playing scene (~68% charge ring, `连击 ×5` / `手感来了 +100` banner, ultimate at 70%): `1` tile, title `盯住团子`, reviewed neutral body `用视线或手柄射线对准团子；蓄力环填满后，捏合、扣扳机或按空格把它弹飞` and the bordered `知道了` dismiss button; the bubble now sits at **top=196dp** in the top safety slot (below the score pill and the milestone banner), fully clear of the locked blob and charge ring at y≥739px@2x |
| `store/screens/real-coach-CHARGE_HINT-zh.png` | 2240×1360 | Coach beat 2 (`2` tile, `蓄力已满！`, reviewed body `现在捏合 / 扣扳机 / 按空格，把团子「退退退」！`) driven by the ChargeFull transition, same top=196dp slot |
| `store/screens/real-coach-SUCCESS-zh.png` | 2240×1360 | Coach beat 3 with the green CheckCircle tile, `漂亮，就是这样！` and the reviewed summary `对准 → 蓄力 → 弹飞；连续击退叠连击，能量满后放大招清场`; this stage auto-finishes after 2.2s and persists `profile.coachCompleted` |
| `store/screens/real-home-daily-zh.png` | 2240×1360 | HOME with the compact side-by-side entry row: the `每日挑战` tile (day-number chip `4`, `2026-12-04 · 今日最佳 2860`, seeded through a real repository + `DailyChallenge` date seed 896346730) beside `挑战码约战` (new body `输入好友结算卡上的挑战码，重开同一波团子`); the compact 6dp rhythm keeps brand eyebrow → brand → tagline → difficulty → start/Hall/Settings → both entry tiles → 三步上手 semantic tiles → EyeSlash fallback strip all inside the 680dp panel with no clipping |
| `store/screens/real-home-xl-zh.png` | 2240×1360 | Large-font resilience frame (`FontScale.EXTRA_LARGE`, 1.32×) via `realHomeExtraLargeChinese`: all upper HOME sections scale and reflow with the two-line card sublines; the lower 三步上手 row reaches the scroll fold by design (the panel `verticalScroll`s for this tier), so this is a regression artifact for label wrapping rather than a store listing frame |
| `store/screens/real-home-capsule-overlay-zh.png` | 2240×1360 | I04/U10 overlap-regression frame via `homeCapsuleOverlayChinese`: the real HOME `GazeBottomCapsuleContent` (status dot + `就绪 · 选好难度，点「开始一局」` + the accent `English` toggle only — the duplicate Settings capsule button was removed) composited at the GameCaptureHost BottomCenter + 14dp slot over the panel at scroll top, documenting the pre-scroll overlap that the 96dp scroll-tail Spacer reserves clearance for in production |
| `store/screens/real-daily-settlement-zh.png` | 2240×1360 | Daily settlement frame: the terracotta daily strip `每日挑战 · 2026-12-04 · 今日最佳 3240` under the header, the date-seeded GR code strip (`GR-KXPW-XGX8`, same seed as the daily share card) with the new `把这串码发给朋友…` hint line, hero score 3240 and the full 3×2 stats grid (16/12/12/1/75s/1); the six freshly unlocked achievements (the five first-round ones plus 大招初体验) render as two compact green-check chip rows inside the viewport (green pixel guard 534 ≥ 300), and the fixed bottom-left button jumps to the achievement wall |
| `store/screens/real-share-card-daily-zh.png` | 1080×1350 | The `ShareCardRenderer` bitmap for the same daily seed (code `GR-KXPW-XGX8`): a soft terracotta daily pill `每日挑战 2026-12-04 · 最佳 3240` sits on the free right side of the challenge-code row, auto-shrunk and collision-checked against the measured code; stats panel/blob row/footer unchanged |

These JVM renders need no headset and no adb; they are reproducible on any
machine with the JDK 21 / Android SDK environment above. `tools/make_poster.py`
composites them into the committed marketing JPGs (poster, detail-1..7, square
poster); the PNGs can also be used directly as store detail images.

## Real-device screenshots (owner follow-up)

The task discipline for this review pass forbids adb writes while the owner is
using the headset, so no PICO Space Pro captures were taken; the committed
store images are the reproducible JVM real-screen composites described above.
Before the final submission, optionally upgrade to device captures:

1. On the device, capture the core flows at 2560×1440 (or the headset's native
   capture and export to exact 2560×1440 JPG):
   hook frame (gaze charge + repel) → core play with all five blob types →
   combo/milestone banner → full-screen ultimate → settlement card → Hall
   leaderboard/achievements window → settings + privacy entry.
2. Replace or extend `detail-1.jpg` … `detail-7.jpg` in
   the narrative order recommended by `../docs/VIBELAB_RULES.md`: hook → core
   flow → Space Pro capabilities → multi-window → art → share card. Keep each
   ≤ 5 MiB and exact dimensions, list every path in `../vibelab.yaml`, and
   re-run `tools/make_poster.py` with `--screenshot/--home/...` overrides or
   equivalent compositing.
3. Optionally rebuild the wide/square poster around a headset capture; the
   committed posters already frame the latest real JVM screens.
4. Re-run the checker and the full verification command from `../README.md`.

## Validate

```sh
python3 -I tools/test_vibelab_check.py          # checker unit tests (stdlib only)
python3 -I tools/vibelab_check.py --apk app/build/outputs/apk/release/app-release-unsigned.apk
```

The checker vendored in this repository (`tools/vibelab_check.py`, v1.1.0,
with `tools/vibelab_rules.json`) validates repository shape and forbidden
items, the Gradle/AGP/SDK/ABI red lines, manifest/yaml fields and length/enum
contracts, exact image dimensions and byte limits, placeholder/secret scans,
and (with an APK) APK size plus `zipalign -P 16` and native-library ELF 16 KB
alignment. It is read-only and exits 0 when there is no FAIL (WARN allowed).
The `apk_stale` build-freshness check (the APK must not be older than the
tracked source inputs or HEAD) is implemented by the newer v1.2.0 checker in
the `vibelab-starter` toolkit used by the readiness audit; whichever checker
is run, build with `./gradlew --offline assembleRelease` immediately before
the check so the auto-detected
`app/build/outputs/apk/release/app-release-unsigned.apk` (also pinned by
`build.apk_path` in `../vibelab.yaml`) is current.
