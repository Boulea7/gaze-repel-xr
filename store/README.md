# Store materials / 提交物料

This folder holds the PICO Vibe Lab and PICO Space Program marketing assets for
**Gaze Repel（眼神退退退 / GAZE REPEL）**. All committed artwork is original
project branding built from the game's own worry-blob characters (the same flat
grammar as `app/src/main/kotlin/io/github/boulea7/gazerepel/ui/game/BlobArt.kt`
and `data/ShareCardRenderer.kt`), generated offline by the Pillow pipeline in
`../tools/make_brand_art.py` and the R1001 icon pipeline `../tools/make_icon.py`.
No vibelab-starter / Hello Space template imagery remains in the shipped
materials.

`screens/real-*.png` are a separate, reproducible asset set: real Compose
screens (start page, playing state in zh/en with the charge ring and combo
banner, settlement card, and both Hall tabs) rendered on the JVM with
Roborazzi + Robolectric from the production composables and sample state. See
[Regenerate the real Compose screens on the JVM](#regenerate-the-real-compose-screens-on-the-jvm)
for the one-command regeneration and the dimension table.

The one remaining owner action before submission is replacing the illustrated
`detail-1.jpg` (and adding `detail-2.jpg` … `detail-7.jpg`) with real PICO Space
Pro headset captures at the exact 2560×1440 spec; the current detail image is a
branded illustration of the settlement card, not a device screenshot. The JVM
renders in `screens/` are real UI but at the panel's dp-derived pixel sizes
(2240×1360 / 1920×1440), so they are the reproducible store-screen source and
can be upscaled/composited into the 2560×1440 detail JPGs rather than replacing
the headset-capture checklist below.

## Specs (from `../docs/VIBELAB_RULES.md`, evidence 2026-12-04)

| File | Spec | Current content | Required by |
| --- | --- | --- | --- |
| `icon-1024.jpg` | 1024×1024 JPG, ≤ 4 MiB, sRGB, no EXIF | OVERTIME worry blob centred on one terracotta glass card over the warm R1001 circle | Vibe Lab app icon (optional in the form) |
| `poster-2560x1440.jpg` | 2560×1440 (16:9) JPG, ≤ 5 MiB | Brand wide poster with stage illustration | Wide poster, **required** |
| `detail-1.jpg` | 2560×1440 JPG/PNG, ≤ 5 MiB each, 1–7 images | Brand settlement-card illustration (replace with real capture) | Detail images, **required** |
| `square-poster-1024.jpg` | 1024×1024 JPG, ≤ 5 MiB | Square icon-tile poster with the same terracotta card + blob | Space Program contest square poster |
| `source/icon-source-1024.png` | 1024×1024 transparent PNG | Face-only OVERTIME blob source, 400×384 mark bbox centred | Input to `make_icon.py` |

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

## Regenerate all brand artwork

Pillow is not in the system Python on this machine; use `uv`'s ephemeral
environment (no project venv needed):

```sh
# 1) Original blob source + wide/square/detail JPGs (also regenerates the source)
uv run --with pillow python tools/make_brand_art.py

# 2) Rebuild the R1001 icon set + store/icon-1024.jpg + launcher PNG with the
#    Gaze Repel warm palette (terracotta accent #C05F3C on warm lavender paper)
uv run --with pillow python tools/make_icon.py \
  --accent '#C05F3C' \
  --bg-bottom '#E9E2F5' \
  --flat-bottom '#E7E0F6'
```

Any Python with Pillow installed works too (`python3 tools/make_brand_art.py`).
Both scripts use only the bundled SIL-OFL font `../tools/fonts/NotoSansSC-VF.ttf`
(Noto Sans SC; license text `../tools/fonts/NotoSansSC-OFL.txt`) and run fully
offline. `tools/make_poster.py` is a compatibility shim that forwards to
`make_brand_art.py` (the old Hello Space template generator was removed because
its output was the review-blocker placeholder material).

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

# Equivalent offline verification of the whole module (also runs the 7
# screenshot tests; their PNGs land under app/build/store-screens/):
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
| `store/screens/real-home-zh.png` | 2240×1360 | Start page, Chinese default, all sections fit the 680dp panel at standard font scale: brand mark/wordmark, tagline, Normal difficulty selected, 开始一局 CTA, Hall/Settings entries and the compact 三步上手 hint row plus controller fallback. The bottom status capsule is a separate Spatial Augment and is not composited into this panel frame |
| `store/screens/real-home-en.png` | 2240×1360 | Same start page in full English (`Start round`, `Leaderboard & Awards`, `Settings`) with the compact single-line `How to play` hints |
| `store/screens/real-game-playing-zh.png` | 2240×1360 | Playing: overlapping two-wave field of all five blob types, Monday blob locked with a ~68% charge ring, `连击 ×5` pill and `手感来了 +100` milestone banner, HUD/calm/energy and the target capsule; the ultimate button is in the ~70% charging state with an in-button energy bar and full-contrast label |
| `store/screens/real-game-playing-en.png` | 2240×1360 | Same deterministic scene in English (`Combo ×5`, `In the Groove +100`, `Target: Monday Meeting Blob 68%`) with the ultimate meter full: the strong clay `REPEL!` ready CTA and the `Ultimate ready · tap or press E` capsule state |
| `store/screens/real-settlement-zh.png` | 2240×1360 | Settlement card over the dimmed stage: 时间到 + 新纪录 badges, `精神状态良好` title, score 2860, 3×2 stats (14 repelled / max combo 10 / 10 perfect / 2 missed / 75 s / 0 ultimates) and the four fixed actions |
| `store/screens/real-hall-leaderboard-zh.png` | 1920×1440 | Hall window, 排行榜 tab on 标准: seven seeded Normal rows with real titles/scores/dates, macaron-colored rank badges (gold/blue/pink for ranks 1–3), column headers and lifetime totals (13 rounds / 99 repels / 1 ultimate / 0 shares) |
| `store/screens/real-hall-achievements-zh.png` | 1920×1440 | Hall window, 成就墙 tab: the 12-definition grid with the tuned 7/12 unlocked mix (soft-green icon tiles with check + unlock date) and soft-grey locked tiles |

These JVM renders need no headset and no adb; they are reproducible on any
machine with the JDK 21 / Android SDK environment above. They can be composited
into the marketing JPGs with the Pillow pipeline (`tools/make_brand_art.py` /
`tools/make_poster.py`) or used directly as store detail images.

## Real-device screenshots (owner follow-up)

The task discipline for this review pass forbids adb writes while the owner is
using the headset, so no PICO Space Pro captures were taken. Before submitting:

1. On the device, capture the core flows at 2560×1440 (or the headset's native
   capture and downscale/cover-export to exact 2560×1440 JPG):
   hook frame (gaze charge + repel) → core play with all five blob types →
   combo/milestone banner → full-screen ultimate → settlement card → Hall
   leaderboard/achievements window → settings + privacy entry.
2. Replace `detail-1.jpg` with the best settlement/share shot and add
   `detail-2.jpg` … `detail-7.jpg` in the narrative order recommended by
   `../docs/VIBELAB_RULES.md`: hook → core flow → Space Pro capabilities →
   multi-window → art → share card. Keep each ≤ 5 MiB and exact dimensions.
3. Optionally rebuild a poster that frames a capture with your own image tooling;
   the committed `poster-2560x1440.jpg` remains a valid branded illustration.
4. Re-run the checker and the full verification command from `../README.md`.

## Validate

```sh
python3 -I tools/test_vibelab_check.py          # checker unit tests (stdlib only)
python3 -I tools/vibelab_check.py --apk app/build/outputs/apk/release/app-release-unsigned.apk
```

The checker validates manifest/yaml fields, exact image dimensions and byte
limits, and (with `--apk`) zipalign/ELF 16 KB alignment.
