# Store materials / 提交物料

This folder holds the PICO Vibe Lab and PICO Space Program marketing assets for
**Gaze Repel（眼神退退退 / GAZE REPEL）**. All committed artwork is original
project branding built from the game's own worry-blob characters (the same flat
grammar as `app/src/main/kotlin/io/github/boulea7/gazerepel/ui/game/BlobArt.kt`
and `data/ShareCardRenderer.kt`), generated offline by the Pillow pipeline in
`../tools/make_brand_art.py` and the R1001 icon pipeline `../tools/make_icon.py`.
No vibelab-starter / Hello Space template imagery remains in the shipped
materials.

The one remaining owner action before submission is replacing the illustrated
`detail-1.jpg` (and adding `detail-2.jpg` … `detail-7.jpg`) with real PICO Space
Pro headset captures; the current detail image is a branded illustration of the
settlement card, not a device screenshot.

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
