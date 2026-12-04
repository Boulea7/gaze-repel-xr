#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Store-material pipeline for Gaze Repel / 眼神退退退.

Composes the PICO Vibe Lab / Space Program marketing images from the REAL
Compose screens rendered on the JVM by the Roborazzi/Robolectric screenshot
tests (``app/src/test/kotlin/.../screenshot/StoreScreenScreenshotTest.kt``):

  store/screens/real-home-zh.png                 start page, Chinese default
  store/screens/real-home-en.png                 start page, English locale
  store/screens/real-game-playing-zh.png         core loop, charge/combo/ultimate
  store/screens/real-game-playing-en.png         core loop, ultimate ready
  store/screens/real-settlement-zh.png           settlement card + six stats
  store/screens/real-hall-leaderboard-zh.png     Hall window, leaderboard tab
  store/screens/real-hall-achievements-zh.png    Hall window, achievements wall

Regenerate the screenshots first when the UI changes:

  JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \\
  ANDROID_HOME=$HOME/Library/Android/sdk \\
  ./gradlew --no-daemon :app:recordStoreScreens

Then build the store JPGs (Pillow required; the shared asset venv has it):

  /tmp/lamp-assets-venv/bin/python tools/make_poster.py
  # or, with uv's ephemeral environment:
  uv run --with pillow python tools/make_poster.py

Outputs (all exact pixel sizes, JPEG <= 5 MiB):

  store/poster-2560x1440.jpg      wide poster, title/copy left, real play right
  store/detail-1.jpg              settlement card (2560x1440)
  store/detail-2.jpg              core gameplay loop (2560x1440)
  store/detail-3.jpg              start / difficulty / how-to (2560x1440)
  store/detail-4.jpg              Hall leaderboard with bullet card (2560x1440)
  store/detail-5.jpg              Hall achievements wall with bullet card (2560x1440)
  store/detail-6.jpg              GR challenge-code rematch loop: real 1080x1350
                                  share card + code-dialog auxiliary frame (2560x1440)
  store/detail-7.jpg              daily challenge loop: real home daily tile +
                                  daily settlement frames with bullet card (2560x1440)
  store/square-poster-1024.jpg    Space Program square poster with the real home

``--screenshot PATH`` overrides the hero shot used by the wide poster (the
core-play screen by default); ``--home/--settlement/--leaderboard/
--achievements`` override the other source screens independently.

The original blob icon source and the R1001 launcher/icon set are produced by
``tools/make_brand_art.py`` (``make_icon_source``) and ``tools/make_icon.py``;
this script only composites the real-screen store images.
"""

from __future__ import annotations

import argparse
import io
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFilter, ImageFont
except ImportError:  # pragma: no cover
    sys.stderr.write(
        "ERROR: Pillow is required by tools/make_poster.py.\n"
        "Use the asset venv:  /tmp/lamp-assets-venv/bin/python tools/make_poster.py\n"
        "or:  uv run --with pillow python tools/make_poster.py\n"
    )
    raise SystemExit(2)

ROOT = Path(__file__).resolve().parent.parent
STORE = ROOT / "store"
SCREENS = STORE / "screens"
FONT_PATH = ROOT / "tools" / "fonts" / "NotoSansSC-VF.ttf"

W, H = 2560, 1440
SQUARE = 1024
MAX_JPG_BYTES = 5 * 1024 * 1024

# ---- Gaze Repel brand palette (mirrors app/.../tokens/GazeTokens.kt and
#      tools/make_brand_art.py; warm paper + single terracotta accent) ----
PAPER_BRIGHT = (255, 253, 248)
BG_MID = (247, 244, 251)
BG_BOTTOM = (239, 234, 247)
INK = (35, 32, 26)            # GazeTokens.InkPrimary (text only, never a border)
INK_SECONDARY = (76, 70, 60)  # InkSecondary
INK_MUTED = (107, 99, 84)      # InkMuted, >= 4.5:1 on glass
ACCENT = (192, 95, 60)         # GazeTokens.Accent terracotta
ACCENT_DEEP = (168, 78, 46)    # AccentStrong
WHITE = (255, 255, 255)
GLASS_HAIRLINE = (222, 216, 230)   # app glass-pill outline (very light lavender)
WARM_HAIRLINE = (214, 200, 178)

BLOB_LAVENDER = (201, 184, 240)
BLOB_GREEN = (184, 230, 208)

_FONT_CACHE: dict[tuple[int, int, str | None], ImageFont.FreeTypeFont] = {}


# --------------------------------------------------------------------------- #
# Fonts and text
# --------------------------------------------------------------------------- #

def load_font(size: int, weight: int = 700, font_path: Path | None = None) -> ImageFont.FreeTypeFont:
    key = (int(size), int(weight), str(font_path) if font_path else None)
    cached = _FONT_CACHE.get(key)
    if cached is not None:
        return cached
    candidates: list[Path] = []
    if font_path is not None:
        candidates.append(font_path)
    candidates.append(FONT_PATH)
    candidates.extend(
        [
            Path("/System/Library/Fonts/PingFang.ttc"),
            Path("/System/Library/Fonts/Hiragino Sans GB.ttc"),
            Path("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"),
            Path("/usr/share/fonts/truetype/noto/NotoSansSC-Regular.ttf"),
        ]
    )
    for path in candidates:
        try:
            font = ImageFont.truetype(str(path), int(size))
            try:
                font.set_variation_by_axes([weight])
            except Exception:
                try:
                    font.set_variation_by_name("Bold" if weight >= 600 else "Regular")
                except Exception:
                    pass
            _FONT_CACHE[key] = font
            return font
        except Exception:
            continue
    return ImageFont.load_default()


def text_width(draw: ImageDraw.ImageDraw, text: str, font: ImageFont.ImageFont) -> float:
    box = draw.textbbox((0, 0), text, font=font)
    return box[2] - box[0]


def _tokenize(text: str) -> list[tuple[str, str]]:
    """Split text into CJK characters, Latin words, whitespace and newlines."""
    tokens: list[tuple[str, str]] = []
    i = 0
    while i < len(text):
        ch = text[i]
        if ch == "\n":
            tokens.append(("nl", ch))
            i += 1
        elif ch.isspace():
            j = i
            while j < len(text) and text[j].isspace():
                j += 1
            tokens.append(("space", text[i:j]))
            i = j
        elif ord(ch) > 0x2E7F:  # CJK ideographs and full-width punctuation
            tokens.append(("cjk", ch))
            i += 1
        else:
            j = i
            while j < len(text) and not text[j].isspace() and ord(text[j]) <= 0x2E7F:
                j += 1
            tokens.append(("word", text[i:j]))
            i = j
    return tokens


NO_LINE_START = set("，。；：！？、）】」』》…·")


def wrap_cjk(draw: ImageDraw.ImageDraw, text: str, font: ImageFont.ImageFont, max_width: int) -> list[str]:
    """Greedy wrap that breaks CJK per character but keeps Latin words intact."""
    lines: list[str] = []
    current = ""
    for kind, token in _tokenize(text):
        if kind == "nl":
            lines.append(current.rstrip())
            current = ""
            continue
        if kind == "space":
            if current and not current.endswith(" "):
                current += " "
            continue
        candidate = current + token
        if text_width(draw, candidate, font) <= max_width or not current.strip():
            current = candidate
        elif kind == "cjk" and token in NO_LINE_START:
            # Kinsoku: keep closing punctuation on the previous line.
            current = candidate
        else:
            lines.append(current.rstrip())
            current = token
    if current.strip():
        lines.append(current.rstrip())
    return lines


def draw_wrapped(
    draw: ImageDraw.ImageDraw,
    text: str,
    xy: tuple[int, int],
    font: ImageFont.ImageFont,
    fill: tuple[int, int, int],
    max_width: int,
    line_gap: int = 14,
) -> int:
    x, y = xy
    for line in wrap_cjk(draw, text, font, max_width):
        draw.text((x, y), line, font=font, fill=fill)
        y += font.size + line_gap
    return y - line_gap


def pill(
    draw: ImageDraw.ImageDraw,
    box: tuple[int, int, int, int],
    fill: tuple[int, int, int, int] | None,
    outline: tuple[int, int, int, int] | None = None,
    width: int = 2,
    radius: int | None = None,
) -> None:
    x0, y0, x1, y1 = box
    r = radius if radius is not None else (y1 - y0) // 2
    draw.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)


# --------------------------------------------------------------------------- #
# Backgrounds and glass frames
# --------------------------------------------------------------------------- #

def gradient_bg(size: tuple[int, int],
                top: tuple[int, int, int] = PAPER_BRIGHT,
                mid: tuple[int, int, int] = BG_MID,
                bottom: tuple[int, int, int] = BG_BOTTOM) -> Image.Image:
    w, h = size
    column = Image.new("RGB", (1, h))
    px = column.load()
    for y in range(h):
        t = y / max(1, h - 1)
        if t < 0.55:
            k = t / 0.55
            a, b = top, mid
        else:
            k = (t - 0.55) / 0.45
            a, b = mid, bottom
        px[0, y] = tuple(int(a[i] + (b[i] - a[i]) * k) for i in range(3))  # type: ignore
    return column.resize((w, h), Image.Resampling.BILINEAR)


def soft_glows(canvas: Image.Image,
               blobs: list[tuple[float, float, float, tuple[int, int, int], int]],
               blur: int = 120) -> None:
    """Soft brand-color ambient glows (fractions of canvas size)."""
    w, h = canvas.size
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for fx, fy, fr, color, alpha in blobs:
        cx, cy, r = fx * w, fy * h, fr * min(w, h)
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=color + (alpha,))
    canvas.alpha_composite(layer.filter(ImageFilter.GaussianBlur(blur)))


def decorative_rings(canvas: Image.Image, center: tuple[float, float]) -> None:
    """Faint terracotta orbit rings behind a screen frame."""
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    cx, cy = center
    for r, alpha, width in ((760, 26, 6), (620, 34, 4), (480, 22, 3)):
        d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=ACCENT + (alpha,), width=width)
    canvas.alpha_composite(layer)


def fit_contain(area: tuple[int, int, int, int], src_ar: float) -> tuple[int, int, int, int]:
    """Largest box inside ``area`` with the source aspect ratio (whole shot)."""
    ax0, ay0, ax1, ay1 = area
    aw, ah = ax1 - ax0, ay1 - ay0
    frame_h = ah
    frame_w = int(round(frame_h * src_ar))
    if frame_w > aw:
        frame_w = aw
        frame_h = int(round(frame_w / src_ar))
    fx0 = ax0 + (aw - frame_w) // 2
    fy0 = ay0 + (ah - frame_h) // 2
    return (fx0, fy0, fx0 + frame_w, fy0 + frame_h)


def paste_screen_frame(
    canvas: Image.Image,
    shot: Image.Image,
    box: tuple[int, int, int, int],
    radius: int,
    shadow: bool = True,
) -> None:
    """Paste the whole screenshot (contain-sized ``box``) in a rounded glass
    frame with a warm shadow, a white reflective rim and a faint terracotta
    inner rim. No dark stroke anywhere."""
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    if shadow:
        shadow_layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(shadow_layer)
        sd.rounded_rectangle((x0, y0 + 26, x1, y1 + 26), radius=radius,
                             fill=(66, 54, 38, 96))
        shadow_layer = shadow_layer.filter(ImageFilter.GaussianBlur(34))
        canvas.alpha_composite(shadow_layer)

    fitted = shot.convert("RGBA").resize((w, h), Image.Resampling.LANCZOS)
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w, h), radius=radius, fill=255)
    canvas.paste(fitted, (x0, y0), mask)

    bd = ImageDraw.Draw(canvas)
    bd.rounded_rectangle(box, radius=radius, outline=(255, 255, 255, 235), width=4)
    bd.rounded_rectangle((x0 + 3, y0 + 3, x1 - 3, y1 - 3),
                         radius=max(2, radius - 3), outline=ACCENT + (56,), width=2)


def measure_bullet_list(draw: ImageDraw.ImageDraw, items: list[str],
                        font: ImageFont.ImageFont, max_text_width: int, gap: int = 40) -> int:
    line_h = font.size + 14
    total = 0
    for item in items:
        lines = wrap_cjk(draw, item, font, max_text_width - 44)
        total += len(lines) * line_h + gap - 14
    return total


def draw_bullet_list(
    draw: ImageDraw.ImageDraw,
    items: list[str],
    xy: tuple[int, int],
    max_width: int,
    font: ImageFont.ImageFont,
    gap: int = 40,
    marker_color: tuple[int, int, int] = ACCENT,
    text_fill: tuple[int, int, int] = INK_SECONDARY,
) -> int:
    """Draw terracotta-dot feature lines with CJK wrapping; returns y after."""
    x, y = xy
    line_h = font.size + 14
    for item in items:
        lines = wrap_cjk(draw, item, font, max_width - 44)
        dot_cy = y + font.size // 2 + 4
        draw.ellipse((x, dot_cy - 7, x + 14, dot_cy + 7), fill=marker_color)
        ty = y
        for line in lines:
            draw.text((x + 34, ty), line, font=font, fill=text_fill)
            ty += line_h
        y = ty + gap - 14
    return y


# --------------------------------------------------------------------------- #
# Store copy (kept identical to the reviewed brand-art poster/square/detail)
# --------------------------------------------------------------------------- #

POSTER_BADGE = "PICO SPATIAL COMPOSE · 原创眼手小游戏"
POSTER_TITLE_ZH = "眼神退退退"
POSTER_TITLE_EN = "GAZE REPEL"
POSTER_SUBTITLE = (
    "注视烦恼团子蓄力约 0.6 秒，捏合「退退退」把它弹飞。"
    "每局 60–90 秒，三档难度、连击大招、双窗口榜单成就，全程离线。"
)
POSTER_CHIPS = [
    "注视蓄力 · 捏合退飞",
    "三档难度 · 三路径输入",
    "连击 · 满屏大招",
    "排行榜与成就墙",
    "纯离线 · CC0 音效",
    "挑战码约战 · 每日同波",
]
POSTER_FOOTER = "github.com/Boulea7/gaze-repel-xr  ·  PICO Space Pro  ·  Vibe Lab"
POSTER_CAPTION = "注视 → 蓄力 → 捏合退飞"

SQUARE_TAG = "注视蓄力 · 捏合退退退 · 全程离线"

# detail-1 frames only the real settlement card (rank/title, score and the
# 3x2 stat grid plus the four actions); the achievements wall lives in
# detail-5 and the share card is only the "save share image" action button.
DETAIL_1_ZH = "结算卡 · 分数与六项战绩"
DETAIL_1_EN = "Settlement card: score and six round stats"

DETAIL_2_ZH = "核心玩法 · 注视蓄力，捏合退飞"
DETAIL_2_EN = "Core loop: gaze charge ring, combos and screen-clearing ultimate"

DETAIL_3_ZH = "开始界面 · 三档难度与三步上手"
DETAIL_3_EN = "Home: three difficulties and a three-step how-to"

DETAIL_4_ZH = "排行榜 · 三难度榜单与累计统计"
DETAIL_4_EN = "Leaderboard: per-difficulty ranks and lifetime totals"
DETAIL_4_BULLETS = [
    "轻松 / 标准 / 挑战三档独立 Top10",
    "称号、分数、击退、连击与日期完整记录",
    "金银粉名次徽标，成绩保存在本地",
    "总局数、累计击退、大招与分享统计",
]

DETAIL_5_ZH = "成就墙 · 12 个本地成就"
DETAIL_5_EN = "Achievements wall: 12 offline milestones"
DETAIL_5_BULLETS = [
    "12 个成就定义，示例存档解锁 7 个",
    "绿色对勾玻璃瓷砖记录解锁日期",
    "锁定成就显示达成条件与灰色锁",
    "成就与排行榜共享同一本地仓库",
]

DETAIL_6_ZH = "挑战码约战 · 纯离线同波"
DETAIL_6_EN = "Challenge codes: offline seed rematches"
DETAIL_6_BULLETS = [
    "结算卡与分享图印 GR-XXXX-XXXX：难度 + 32 位种子 + 6 位校验和",
    "主菜单输入朋友的码，逐只复现完全相同的波次与难度",
    "码就是一局种子：无账号、无网络、不申请 INTERNET 权限",
    "真实 1080×1350 分享卡：挑战码、六项战绩与五只团子同框",
]
DETAIL_6_DIALOG_TAG = "主菜单输码弹窗"

DETAIL_7_ZH = "每日挑战 · 日期种子同日同波"
DETAIL_7_EN = "Daily challenge: date-seeded same waves"
DETAIL_7_BULLETS = [
    "按本地日期派生确定性种子，当天所有玩家同一波团子",
    "固定标准难度，每日最佳分只保存在本机 Profile",
    "主菜单瓦片、结算条、分享卡三处同步日期与今日最佳",
    "菜单与结算均为 JVM Roborazzi 渲染的真实 Compose 帧",
]
DETAIL_7_HOME_TAG = "主菜单每日入口"
DETAIL_7_SETTLEMENT_TAG = "每日结算"


# --------------------------------------------------------------------------- #
# Compositions
# --------------------------------------------------------------------------- #

def make_wide_poster(play_shot: Image.Image, font_path: Path | None) -> Image.Image:
    canvas = gradient_bg((W, H)).convert("RGBA")
    soft_glows(
        canvas,
        [
            (0.08, 0.12, 0.22, BLOB_LAVENDER, 70),
            (0.92, 0.85, 0.26, BLOB_GREEN, 60),
            (0.78, 0.10, 0.18, ACCENT, 40),
        ],
        blur=130,
    )
    d = ImageDraw.Draw(canvas)

    font_badge = load_font(34, 600, font_path)
    font_title = load_font(168, 700, font_path)
    font_title_en = load_font(104, 700, font_path)
    font_sub = load_font(42, 400, font_path)
    font_chip = load_font(32, 600, font_path)
    font_footer = load_font(30, 400, font_path)
    font_caption = load_font(34, 600, font_path)

    left_x = 150

    # Brand badge. Deep terracotta AccentStrong (#A84E2E): white 34 px label
    # contrast is 5.53:1 (WCAG AA); the base Accent #C05F3C was only 4.25:1.
    badge_w = int(text_width(d, POSTER_BADGE, font_badge)) + 64
    pill(d, (left_x, 132, left_x + badge_w, 206), fill=ACCENT_DEEP + (255,), radius=37)
    d.text((left_x + 32, 169), POSTER_BADGE, font=font_badge, fill=WHITE, anchor="lm")

    # Titles (title/copy left; the real play screen sits on the right).
    d.text((left_x - 6, 250), POSTER_TITLE_ZH, font=font_title, fill=INK)
    d.text((left_x, 470), POSTER_TITLE_EN, font=font_title_en, fill=ACCENT_DEEP)

    # Subtitle.
    draw_wrapped(d, POSTER_SUBTITLE, (left_x, 660), font_sub, INK_SECONDARY,
                 max_width=1020, line_gap=14)

    # Feature chips (wrap within the left column).
    cx, cy = left_x, 980
    for chip in POSTER_CHIPS:
        cw = int(text_width(d, chip, font_chip)) + 56
        ch = 72
        if cx + cw > 1180:
            cx = left_x
            cy += 92
        pill(d, (cx, cy, cx + cw, cy + ch), fill=(255, 255, 255, 235),
             outline=GLASS_HAIRLINE + (255,), width=2, radius=36)
        d.text((cx + 28, cy + ch / 2), chip, font=font_chip, fill=INK, anchor="lm")
        cx += cw + 24

    d.text((left_x, 1300), POSTER_FOOTER, font=font_footer, fill=INK_MUTED)

    # Right-side real gameplay screenshot in an aspect-matched glass frame.
    frame_box = fit_contain((1230, 270, 2420, 1010), play_shot.size[0] / play_shot.size[1])
    decorative_rings(canvas, ((frame_box[0] + frame_box[2]) / 2,
                              (frame_box[1] + frame_box[3]) / 2))
    paste_screen_frame(canvas, play_shot, frame_box, radius=44)

    # Floating caption pill under the frame (warm ink pill, cream text).
    cap_w = int(text_width(d, POSTER_CAPTION, font_caption)) + 64
    cap_box = (1230, 1040, 1230 + cap_w, 1110)
    pill(d, cap_box, fill=INK + (238,), radius=35)
    d.text((1262, 1075), POSTER_CAPTION, font=font_caption, fill=WHITE, anchor="lm")

    return canvas.convert("RGB")


def make_detail_wide(shot: Image.Image, font_path: Path | None,
                     caption_zh: str, caption_en: str) -> Image.Image:
    """Detail image for a 16:9 screen: caption band + large centered frame."""
    canvas = gradient_bg((W, H)).convert("RGBA")
    soft_glows(
        canvas,
        [
            (0.10, 0.10, 0.20, BLOB_LAVENDER, 60),
            (0.90, 0.90, 0.22, (187, 217, 245), 60),
        ],
        blur=120,
    )
    d = ImageDraw.Draw(canvas)

    font_cap = load_font(88, 700, font_path)
    font_cap_en = load_font(42, 700, font_path)
    d.text((110, 60), caption_zh, font=font_cap, fill=INK)
    d.text((114, 172), caption_en, font=font_cap_en, fill=ACCENT_DEEP)

    frame_box = fit_contain((80, 268, 2480, 1408), shot.size[0] / shot.size[1])
    decorative_rings(canvas, ((frame_box[0] + frame_box[2]) / 2,
                              (frame_box[1] + frame_box[3]) / 2))
    paste_screen_frame(canvas, shot, frame_box, radius=40)
    return canvas.convert("RGB")


def make_detail_side(shot: Image.Image, font_path: Path | None,
                     caption_zh: str, caption_en: str, bullets: list[str]) -> Image.Image:
    """Detail image for a 4:3 Hall screen: caption band, large frame on the
    left and a tight glass bullet card on the right."""
    canvas = gradient_bg((W, H)).convert("RGBA")
    soft_glows(
        canvas,
        [
            (0.12, 0.12, 0.20, BLOB_LAVENDER, 58),
            (0.92, 0.88, 0.22, BLOB_GREEN, 55),
        ],
        blur=120,
    )
    d = ImageDraw.Draw(canvas)

    font_cap = load_font(88, 700, font_path)
    font_cap_en = load_font(42, 700, font_path)
    font_bullet = load_font(36, 500, font_path)
    d.text((110, 60), caption_zh, font=font_cap, fill=INK)
    d.text((114, 172), caption_en, font=font_cap_en, fill=ACCENT_DEEP)

    # Large aspect-preserving frame on the left (the 4:3 Hall renders).
    frame_area = (90, 250, 1620, 1408)
    frame_box = fit_contain(frame_area, shot.size[0] / shot.size[1])
    paste_screen_frame(canvas, shot, frame_box, radius=40)

    # Glass bullet card on the right, vertically centred on the frame.
    bullet_x = 1660
    bullet_max_w = 780
    block_h = measure_bullet_list(d, bullets, font_bullet, bullet_max_w, gap=40)
    pad_x, pad_y = 36, 44
    card_w = bullet_max_w + 34 + pad_x * 2
    card_h = block_h + pad_y * 2
    card_x = bullet_x - pad_x
    card_y0 = int((frame_box[1] + frame_box[3]) / 2 - card_h / 2)
    card_layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    cd = ImageDraw.Draw(card_layer)
    cd.rounded_rectangle((card_x, card_y0, card_x + card_w, card_y0 + card_h),
                          radius=36, fill=(255, 255, 255, 214),
                          outline=GLASS_HAIRLINE + (255,), width=2)
    canvas.alpha_composite(card_layer)
    draw_bullet_list(d, bullets, (bullet_x, card_y0 + pad_y), bullet_max_w,
                     font_bullet, gap=40)
    return canvas.convert("RGB")


def _draw_caption_pill(
    d: ImageDraw.ImageDraw,
    center_x: int,
    y0: int,
    text: str,
    font_path: Path | None,
    font_size: int = 32,
) -> tuple[int, int, int, int]:
    """Ink-filled white-text caption pill (POSTER_CAPTION grammar), centered
    on ``center_x`` with its top at ``y0``; returns the pill box."""
    font = load_font(font_size, 600, font_path)
    width = int(text_width(d, text, font)) + 64
    height = font_size + 32
    box = (center_x - width // 2, y0, center_x + width // 2, y0 + height)
    pill(d, box, fill=INK + (238,), radius=height // 2)
    d.text(
        (box[0] + 32, (box[1] + box[3]) // 2),
        text, font=font, fill=WHITE, anchor="lm",
    )
    return box


def _draw_frame_tag(
    d: ImageDraw.ImageDraw,
    frame_box: tuple[int, int, int, int],
    text: str,
    font_path: Path | None,
    font_size: int = 30,
) -> tuple[int, int, int, int]:
    """Small ink tag pill pinned to the top-right inner corner of a frame."""
    font = load_font(font_size, 600, font_path)
    width = int(text_width(d, text, font)) + 48
    height = font_size + 22
    x1 = frame_box[2] - 20
    y0 = frame_box[1] + 20
    box = (x1 - width, y0, x1, y0 + height)
    pill(d, box, fill=INK + (224,), radius=height // 2)
    d.text(
        (box[0] + 24, (box[1] + box[3]) // 2),
        text, font=font, fill=WHITE, anchor="lm",
    )
    return box


def crop_dialog_card(shot: Image.Image) -> Image.Image:
    """Crop the real challenge-dialog host frame (2240x1360) to the centered
    dialog card with a small margin. The host is mostly the dimmed scrim
    around the card, so framing the whole shot made the auxiliary frame read
    as an empty grey box with a tiny dialog; the crop keeps the input field,
    粘贴/关闭 buttons and the CTA legible in the detail-6 side frame."""
    w, h = shot.size
    box = (int(w * 0.185), int(h * 0.295), int(w * 0.815), int(h * 0.705))
    return shot.crop(box)


def make_detail_challenge_loop(
    share_shot: Image.Image,
    dialog_shot: Image.Image,
    font_path: Path | None,
) -> Image.Image:
    """detail-6: the GR challenge-code rematch closed loop.

    Right hero frame is the real 1080x1350 share card (large GR code, six
    stats, five blobs); the left column stacks a four-point glass bullet card
    and the real code-input dialog as a small auxiliary frame with an ink
    caption pill underneath.
    """
    canvas = gradient_bg((W, H)).convert("RGBA")
    soft_glows(
        canvas,
        [
            (0.12, 0.12, 0.20, BLOB_LAVENDER, 58),
            (0.92, 0.88, 0.22, BLOB_GREEN, 55),
        ],
        blur=120,
    )
    d = ImageDraw.Draw(canvas)

    font_cap = load_font(88, 700, font_path)
    font_cap_en = load_font(42, 700, font_path)
    d.text((110, 60), DETAIL_6_ZH, font=font_cap, fill=INK)
    d.text((114, 172), DETAIL_6_EN, font=font_cap_en, fill=ACCENT_DEEP)

    # Right main frame: the vertical share card (source AR 1080/1350 = 0.8).
    share_box = fit_contain(
        (1500, 250, 2450, 1396), share_shot.size[0] / share_shot.size[1],
    )
    decorative_rings(canvas, ((share_box[0] + share_box[2]) / 2,
                              (share_box[1] + share_box[3]) / 2))
    paste_screen_frame(canvas, share_shot, share_box, radius=44)

    # Left upper bullet glass card (same card grammar as make_detail_side).
    font_bullet = load_font(36, 500, font_path)
    bullet_x = 146  # card left edge lands at x=110 after pad_x=36
    bullet_max_w = 1240
    block_h = measure_bullet_list(d, DETAIL_6_BULLETS, font_bullet, bullet_max_w, gap=40)
    pad_x, pad_y = 36, 44
    card_w = bullet_max_w + 34 + pad_x * 2
    card_h = block_h + pad_y * 2
    card_x = bullet_x - pad_x
    card_y0 = 285
    card_layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    cd = ImageDraw.Draw(card_layer)
    cd.rounded_rectangle(
        (card_x, card_y0, card_x + card_w, card_y0 + card_h),
        radius=36, fill=(255, 255, 255, 214),
        outline=GLASS_HAIRLINE + (255,), width=2,
    )
    canvas.alpha_composite(card_layer)
    draw_bullet_list(
        d, DETAIL_6_BULLETS, (bullet_x, card_y0 + pad_y),
        bullet_max_w, font_bullet, gap=40,
    )

    # Left lower auxiliary frame: the real code-input dialog, cropped to the
    # dialog card so the controls stay legible; the area leaves a caption band
    # below the frame for the ink pill.
    dialog_card = crop_dialog_card(dialog_shot)
    dialog_area = (110, 780, 1420, 1330)
    dialog_box = fit_contain(
        dialog_area, dialog_card.size[0] / dialog_card.size[1],
    )
    paste_screen_frame(canvas, dialog_card, dialog_box, radius=36)
    _draw_caption_pill(
        d,
        center_x=(dialog_box[0] + dialog_box[2]) // 2,
        y0=1342,
        text=DETAIL_6_DIALOG_TAG,
        font_path=font_path,
        font_size=32,
    )
    return canvas.convert("RGB")


def make_detail_daily_loop(
    home_shot: Image.Image,
    settlement_shot: Image.Image,
    font_path: Path | None,
) -> Image.Image:
    """detail-7: the daily-challenge closed loop.

    Left column stacks the real HOME daily-entry frame (date + today's best
    tile) and the real daily-settlement frame (date strip + 3240); the right
    glass bullet card reuses make_detail_side's exact column parameters and is
    centred on the two-frame stack. Small ink corner tags label each frame.
    """
    canvas = gradient_bg((W, H)).convert("RGBA")
    soft_glows(
        canvas,
        [
            (0.12, 0.12, 0.20, BLOB_LAVENDER, 58),
            (0.92, 0.88, 0.22, BLOB_GREEN, 55),
        ],
        blur=120,
    )
    d = ImageDraw.Draw(canvas)

    font_cap = load_font(88, 700, font_path)
    font_cap_en = load_font(42, 700, font_path)
    d.text((110, 60), DETAIL_7_ZH, font=font_cap, fill=INK)
    d.text((114, 172), DETAIL_7_EN, font=font_cap_en, fill=ACCENT_DEEP)

    home_box = fit_contain((90, 268, 1560, 830), home_shot.size[0] / home_shot.size[1])
    paste_screen_frame(canvas, home_shot, home_box, radius=36)
    settlement_box = fit_contain(
        (90, 880, 1560, 1408), settlement_shot.size[0] / settlement_shot.size[1],
    )
    paste_screen_frame(canvas, settlement_shot, settlement_box, radius=36)
    _draw_frame_tag(d, home_box, DETAIL_7_HOME_TAG, font_path)
    _draw_frame_tag(d, settlement_box, DETAIL_7_SETTLEMENT_TAG, font_path)

    # Right bullet card: exact make_detail_side right-column parameters,
    # vertically centred on the midpoint of the two-frame stack.
    font_bullet = load_font(36, 500, font_path)
    bullet_x = 1660
    bullet_max_w = 780
    block_h = measure_bullet_list(d, DETAIL_7_BULLETS, font_bullet, bullet_max_w, gap=40)
    pad_x, pad_y = 36, 44
    card_w = bullet_max_w + 34 + pad_x * 2
    card_h = block_h + pad_y * 2
    card_x = bullet_x - pad_x
    stack_mid_y = (home_box[1] + settlement_box[3]) / 2
    card_y0 = int(stack_mid_y - card_h / 2)
    card_layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    cd = ImageDraw.Draw(card_layer)
    cd.rounded_rectangle(
        (card_x, card_y0, card_x + card_w, card_y0 + card_h),
        radius=36, fill=(255, 255, 255, 214),
        outline=GLASS_HAIRLINE + (255,), width=2,
    )
    canvas.alpha_composite(card_layer)
    draw_bullet_list(
        d, DETAIL_7_BULLETS, (bullet_x, card_y0 + pad_y),
        bullet_max_w, font_bullet, gap=40,
    )
    return canvas.convert("RGB")


def make_square_poster(home_shot: Image.Image, font_path: Path | None) -> Image.Image:
    """1024x1024 Space Program poster: brand title block on top and the real
    home screen in a wide glass frame below."""
    canvas = gradient_bg((SQUARE, SQUARE), top=(255, 253, 248), mid=(244, 240, 250),
                         bottom=(232, 226, 246)).convert("RGBA")
    soft_glows(
        canvas,
        [
            (0.18, 0.16, 0.30, BLOB_LAVENDER, 80),
            (0.85, 0.80, 0.28, BLOB_GREEN, 70),
            (0.80, 0.18, 0.16, ACCENT, 45),
        ],
        blur=90,
    )
    d = ImageDraw.Draw(canvas)

    font_title = load_font(104, 700, font_path)
    font_en = load_font(46, 700, font_path)
    font_tag = load_font(30, 500, font_path)

    zh_w = text_width(d, POSTER_TITLE_ZH, font_title)
    d.text(((SQUARE - zh_w) / 2, 58), POSTER_TITLE_ZH, font=font_title, fill=INK)
    en_w = text_width(d, POSTER_TITLE_EN, font_en)
    d.text(((SQUARE - en_w) / 2, 178), POSTER_TITLE_EN, font=font_en, fill=ACCENT_DEEP)
    tag_w = text_width(d, SQUARE_TAG, font_tag)
    d.text(((SQUARE - tag_w) / 2, 240), SQUARE_TAG, font=font_tag, fill=INK_MUTED)

    frame_box = fit_contain((56, 306, 968, 966), home_shot.size[0] / home_shot.size[1])
    paste_screen_frame(canvas, home_shot, frame_box, radius=36)
    return canvas.convert("RGB")


# --------------------------------------------------------------------------- #
# IO
# --------------------------------------------------------------------------- #

def save_jpg_limited(image: Image.Image, path: Path, max_bytes: int) -> int:
    quality = 90
    while quality >= 55:
        buf = io.BytesIO()
        image.save(buf, format="JPEG", quality=quality, optimize=True)
        data = buf.getvalue()
        if len(data) <= max_bytes or quality == 55:
            path.write_bytes(data)
            return len(data)
        quality -= 5
    raise RuntimeError("could not compress JPEG under limit")


def load_shot(path: Path, role: str) -> Image.Image:
    if not path.exists():
        print(f"ERROR: {role} screenshot not found: {path}", file=sys.stderr)
        print("       Generate the real Compose screens first:", file=sys.stderr)
        print("       ./gradlew --no-daemon :app:recordStoreScreens", file=sys.stderr)
        raise SystemExit(2)
    img = Image.open(path)
    print(f"[..] {role}: {path.name} ({img.size[0]}x{img.size[1]})")
    return img


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Generate Gaze Repel store poster/detail/square JPGs from real Compose screenshots."
    )
    parser.add_argument("--root", type=Path, default=ROOT)
    parser.add_argument("--out-dir", type=Path, default=None, help="Output directory (default: <root>/store)")
    parser.add_argument("--screens-dir", type=Path, default=None, help="Screenshot directory (default: <root>/store/screens)")
    parser.add_argument("--poster", "--screenshot", dest="poster", type=Path, default=None,
                        help="Hero shot for the wide poster (default: store/screens/real-game-playing-zh.png)")
    parser.add_argument("--home", type=Path, default=None,
                        help="Home shot for detail-3 and the square poster (default: real-home-zh.png)")
    parser.add_argument("--settlement", type=Path, default=None,
                        help="Settlement shot for detail-1 (default: real-settlement-zh.png)")
    parser.add_argument("--leaderboard", type=Path, default=None,
                        help="Leaderboard shot for detail-4 (default: real-hall-leaderboard-zh.png)")
    parser.add_argument("--achievements", type=Path, default=None,
                        help="Achievements shot for detail-5 (default: real-hall-achievements-zh.png)")
    parser.add_argument("--challenge-share", type=Path, default=None,
                        help="Challenge share-card shot for detail-6 (default: real-share-card-challenge-zh.png)")
    parser.add_argument("--challenge-dialog", type=Path, default=None,
                        help="Challenge-code dialog shot for detail-6 (default: real-challenge-dialog-zh.png)")
    parser.add_argument("--daily-home", type=Path, default=None,
                        help="Daily home tile shot for detail-7 (default: real-home-daily-zh.png)")
    parser.add_argument("--daily-settlement", type=Path, default=None,
                        help="Daily settlement shot for detail-7 (default: real-daily-settlement-zh.png)")
    parser.add_argument("--font", type=Path, default=None, help="TTF/OTF font (default: bundled Noto Sans SC)")
    args = parser.parse_args(argv)

    root = args.root.resolve()
    out_dir = (args.out_dir or (root / "store")).resolve()
    screens_dir = (args.screens_dir or (root / "store" / "screens")).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)
    font_path = args.font.resolve() if args.font else None

    poster_path = (args.poster or (screens_dir / "real-game-playing-zh.png")).resolve()
    home_path = (args.home or (screens_dir / "real-home-zh.png")).resolve()
    settlement_path = (args.settlement or (screens_dir / "real-settlement-zh.png")).resolve()
    leaderboard_path = (args.leaderboard or (screens_dir / "real-hall-leaderboard-zh.png")).resolve()
    achievements_path = (args.achievements or (screens_dir / "real-hall-achievements-zh.png")).resolve()
    challenge_share_path = (args.challenge_share or (screens_dir / "real-share-card-challenge-zh.png")).resolve()
    challenge_dialog_path = (args.challenge_dialog or (screens_dir / "real-challenge-dialog-zh.png")).resolve()
    daily_home_path = (args.daily_home or (screens_dir / "real-home-daily-zh.png")).resolve()
    daily_settlement_path = (args.daily_settlement or (screens_dir / "real-daily-settlement-zh.png")).resolve()

    play = load_shot(poster_path, "poster/core-play")
    home = load_shot(home_path, "home")
    settlement = load_shot(settlement_path, "settlement")
    leaderboard = load_shot(leaderboard_path, "hall-leaderboard")
    achievements = load_shot(achievements_path, "hall-achievements")
    challenge_share = load_shot(challenge_share_path, "challenge-share")
    challenge_dialog = load_shot(challenge_dialog_path, "challenge-dialog")
    daily_home = load_shot(daily_home_path, "daily-home")
    daily_settlement = load_shot(daily_settlement_path, "daily-settlement")

    outputs: list[tuple[Image.Image, Path, tuple[int, int]]] = [
        (make_wide_poster(play, font_path), out_dir / "poster-2560x1440.jpg", (W, H)),
        (make_detail_wide(settlement, font_path, DETAIL_1_ZH, DETAIL_1_EN),
         out_dir / "detail-1.jpg", (W, H)),
        (make_detail_wide(play, font_path, DETAIL_2_ZH, DETAIL_2_EN),
         out_dir / "detail-2.jpg", (W, H)),
        (make_detail_wide(home, font_path, DETAIL_3_ZH, DETAIL_3_EN),
         out_dir / "detail-3.jpg", (W, H)),
        (make_detail_side(leaderboard, font_path, DETAIL_4_ZH, DETAIL_4_EN, DETAIL_4_BULLETS),
         out_dir / "detail-4.jpg", (W, H)),
        (make_detail_side(achievements, font_path, DETAIL_5_ZH, DETAIL_5_EN, DETAIL_5_BULLETS),
         out_dir / "detail-5.jpg", (W, H)),
        (make_detail_challenge_loop(challenge_share, challenge_dialog, font_path),
         out_dir / "detail-6.jpg", (W, H)),
        (make_detail_daily_loop(daily_home, daily_settlement, font_path),
         out_dir / "detail-7.jpg", (W, H)),
        (make_square_poster(home, font_path), out_dir / "square-poster-1024.jpg", (SQUARE, SQUARE)),
    ]

    ok = True
    for image, path, expected_size in outputs:
        nbytes = save_jpg_limited(image, path, MAX_JPG_BYTES)
        with Image.open(path) as check:
            size_ok = check.size == expected_size
        size_ok = size_ok and nbytes <= MAX_JPG_BYTES
        ok = ok and size_ok
        print(f"[{'ok' if size_ok else 'FAIL'}] {path.relative_to(root)} "
              f"{expected_size[0]}x{expected_size[1]} JPEG {nbytes // 1024} KiB (limit 5 MiB)")
    if not ok:
        print("ERROR: poster pipeline verification failed.", file=sys.stderr)
        return 1
    print("Poster pipeline complete: all store images use the latest real Compose screens.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
