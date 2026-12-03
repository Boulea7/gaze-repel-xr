#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
make_brand_art.py — Gaze Repel original store-brand artwork pipeline.

Replaces the vibelab-starter Hello Space placeholder materials with artwork
built from the project's own original worry-blob characters (the same flat
grammar as app/.../ui/game/BlobArt.kt and data/ShareCardRenderer.kt):

  store/source/icon-source-1024.png   1024x1024 transparent OVERTIME blob source
  store/poster-2560x1440.jpg         required wide brand poster
  store/square-poster-1024.jpg       Space Program square poster
  store/detail-1.jpg                 branded feature illustration (until real
                                     PICO Space Pro captures replace it)

Only the bundled SIL-OFL Noto Sans SC font and Pillow are used; no network.

Run with the project's documented Pillow provisioning:
    uv run --with pillow python tools/make_brand_art.py
or any Python with Pillow installed:
    python3 tools/make_brand_art.py
Then run tools/make_icon.py to rebuild the R1001 icon set from the source.
"""

from __future__ import annotations

import io
import math
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFilter, ImageFont
except ImportError:  # pragma: no cover
    sys.stderr.write(
        "ERROR: Pillow is required. Run: uv run --with pillow python tools/make_brand_art.py\n"
    )
    raise SystemExit(2)

ROOT = Path(__file__).resolve().parent.parent
STORE = ROOT / "store"
FONT_PATH = ROOT / "tools" / "fonts" / "NotoSansSC-VF.ttf"

WIDE_W, WIDE_H = 2560, 1440
SQUARE = 1024
MAX_JPG = 5 * 1024 * 1024

# ---- GazeTokens palette (mirrors tokens/GazeTokens.kt) ----
PAPER_BRIGHT = (255, 253, 248)
BG_MID = (247, 244, 251)
BG_BOTTOM = (239, 234, 247)
INK = (35, 32, 26)
INK_SECONDARY = (76, 70, 60)
INK_MUTED = (107, 99, 84)
ACCENT = (192, 95, 60)
ACCENT_DEEP = (168, 78, 46)
WHITE = (255, 255, 255)

BLOB = {
    "overtime": {"fill": (201, 184, 240), "ink": (94, 84, 142)},
    "unread": {"fill": (184, 230, 208), "ink": (47, 107, 87)},
    "deadline": {"fill": (247, 198, 208), "ink": (176, 90, 78)},
    "alarm": {"fill": (247, 227, 161), "ink": (154, 107, 31)},
    "monday": {"fill": (187, 217, 245), "ink": (63, 100, 128)},
}
BLOB_ORDER = ["overtime", "unread", "deadline", "alarm", "monday"]

_FONT_CACHE: dict[tuple[int, int], ImageFont.FreeTypeFont] = {}


def font(size: int, weight: int = 700) -> ImageFont.FreeTypeFont:
    key = (int(size), weight)
    if key in _FONT_CACHE:
        return _FONT_CACHE[key]
    f = ImageFont.truetype(str(FONT_PATH), int(size))
    try:
        f.set_variation_by_axes([weight])
    except Exception:
        try:
            f.set_variation_by_name("Bold" if weight >= 600 else "Regular")
        except Exception:
            pass
    _FONT_CACHE[key] = f
    return f


def text_width(d: ImageDraw.ImageDraw, text: str, f: ImageFont.ImageFont) -> float:
    return d.textbbox((0, 0), text, font=f)[2]


def draw_text_center(d, cx: float, y: float, text: str, f: ImageFont.ImageFont, fill,
                     anchor: str = "ma") -> None:
    d.text((cx, y), text, font=f, fill=fill, anchor=anchor)


def gradient_bg(size: tuple[int, int], top=PAPER_BRIGHT, mid=BG_MID, bottom=BG_BOTTOM) -> Image.Image:
    w, h = size
    col = Image.new("RGB", (1, h))
    px = col.load()
    for y in range(h):
        t = y / max(1, h - 1)
        if t < 0.55:
            k = t / 0.55
            a, b = top, mid
        else:
            k = (t - 0.55) / 0.45
            a, b = mid, bottom
        px[0, y] = tuple(int(a[i] + (b[i] - a[i]) * k) for i in range(3))
    return col.resize((w, h), Image.Resampling.BILINEAR)


def soft_glow_layer(size: tuple[int, int], blobs: list[tuple[float, float, float, tuple[int, int, int], int]],
                    blur: int = 120) -> Image.Image:
    layer = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    w, h = size
    for fx, fy, fr, color, alpha in blobs:
        cx, cy, r = fx * w, fy * h, fr * min(w, h)
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=color + (alpha,))
    return layer.filter(ImageFilter.GaussianBlur(blur))


def rounded_mask(size: tuple[int, int], radius: int) -> Image.Image:
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius=radius, fill=255)
    return m


def glass_frame(canvas: Image.Image, box: tuple[int, int, int, int], radius: int,
                fill=(255, 255, 255, 235), border=(255, 255, 255, 230), border_width: int = 4,
                shadow: bool = True) -> None:
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    if shadow:
        sh = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(sh)
        sd.rounded_rectangle((x0, y0 + 26, x1, y1 + 26), radius=radius, fill=(66, 54, 38, 90))
        sh = sh.filter(ImageFilter.GaussianBlur(34))
        canvas.alpha_composite(sh)
    layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ld = ImageDraw.Draw(layer)
    ld.rounded_rectangle((0, 0, w - 1, h - 1), radius=radius, fill=fill,
                         outline=border, width=border_width)
    canvas.alpha_composite(layer, (x0, y0))


def save_jpg(image: Image.Image, path: Path, max_bytes: int = MAX_JPG, quality: int = 90) -> int:
    rgb = image.convert("RGB")
    q = quality
    while q >= 55:
        buf = io.BytesIO()
        rgb.save(buf, format="JPEG", quality=q, optimize=True)
        data = buf.getvalue()
        if len(data) <= max_bytes or q == 55:
            path.write_bytes(data)
            return len(data)
        q -= 5
    raise RuntimeError("could not compress JPEG under limit")


# ---------------------------------------------------------------------------
# Original blob character (Pillow port of ShareCardRenderer.drawAndroidBlob)
# ---------------------------------------------------------------------------

def _draw_blob_features(d: ImageDraw.ImageDraw, C: float, R: float, btype: str, phase: float) -> None:
    """Draw blob features in supersampled coordinates centered at (C, C), radius R."""
    pal = BLOB[btype]
    fill, ink = pal["fill"], pal["ink"]
    k = R / 250.0  # geometry was tuned at r=250 in the icon source

    def X(v: float) -> float:
        return C + v * R

    def Y(v: float) -> float:
        return C + v * R

    def w(v: float) -> int:
        return max(1, int(round(v * R)))

    squash = 1.0 + 0.03 * math.sin(phase)

    # Contact shadow (on the base layer caller handles body; shadow here too is
    # fine because the base layer already composited the body — we only draw
    # features layer, so skip shadow/body here).

    # Soft upper-left belly light.
    d.ellipse((X(-0.62), Y(-0.72), X(0.05), Y(-0.18)), fill=(255, 255, 255, 85))

    # Cheeks.
    for sx in (-0.52, 0.52):
        cr = 0.13 * R
        d.ellipse((X(sx) - cr, Y(0.16) - cr, X(sx) + cr, Y(0.16) + cr), fill=ink + (34,))

    # Eyes + catchlights.
    eye_r = 0.105 * R
    for ex in (-0.30, 0.30):
        ey = Y(-0.12)
        d.ellipse((X(ex) - eye_r, ey - eye_r, X(ex) + eye_r, ey + eye_r), fill=ink + (255,))
    for hx in (-0.27, 0.33):
        hr = eye_r * 0.34
        hy = Y(-0.155)
        d.ellipse((X(hx) - hr, hy - hr, X(hx) + hr, hy + hr), fill=(255, 255, 255, 255))

    # Smile.
    d.arc((X(-0.24), Y(0.02), X(0.24), Y(0.34)), start=22, end=158,
          fill=ink + (255,), width=w(0.075))

    ink_stroke = ink + (255,)

    if btype == "overtime":
        # Eye bags + briefcase (case sits low-right so its handle never reads
        # as a second smile next to the mouth).
        d.line([(X(-0.42), Y(0.02)), (X(-0.18), Y(0.02))], fill=ink_stroke, width=w(0.07))
        d.line([(X(0.18), Y(0.02)), (X(0.42), Y(0.02))], fill=ink_stroke, width=w(0.07))
        case = (X(0.16), Y(0.46), X(0.70), Y(0.74))
        d.rounded_rectangle(case, radius=w(0.10), fill=ink + (255,))
        d.arc((X(0.30), Y(0.36), X(0.56), Y(0.52)), start=180, end=360,
              fill=ink_stroke, width=w(0.07))

    elif btype == "unread":
        # Chat bubble with three dots, upper-right.
        bubble = (X(0.02), Y(-1.02), X(0.86), Y(-0.42))
        d.rounded_rectangle(bubble, radius=w(0.22), fill=(255, 255, 255, 242),
                            outline=ink_stroke, width=w(0.07))
        d.polygon([(X(0.20), Y(-0.44)), (X(0.10), Y(-0.20)), (X(0.40), Y(-0.44))],
                  fill=(255, 255, 255, 242))
        for i in range(3):
            dx = 0.24 + i * 0.22
            dr = 0.07 * R
            d.ellipse((X(dx) - dr, Y(-0.72) - dr, X(dx) + dr, Y(-0.72) + dr), fill=ink + (255,))

    elif btype == "deadline":
        # Manuscript paper with lines + pen.
        paper = (X(-0.78), Y(0.28), X(-0.10), Y(0.86))
        d.rounded_rectangle(paper, radius=w(0.08), fill=(255, 255, 255, 242))
        line_col = ink + (160,)
        for i in range(3):
            ly = 0.44 + i * 0.15
            d.line([(X(-0.66), Y(ly)), (X(-0.22), Y(ly))], fill=line_col, width=w(0.045))
        d.line([(X(0.18), Y(0.86)), (X(0.62), Y(0.20))], fill=ink_stroke, width=w(0.07))
        pr = 0.07 * R
        d.ellipse((X(0.64) - pr, Y(0.17) - pr, X(0.64) + pr, Y(0.17) + pr), fill=ink + (255,))

    elif btype == "alarm":
        # Twin alarm bells on top.
        for bx in (-0.46, 0.46):
            br = 0.22 * R
            d.ellipse((X(bx) - br, Y(-0.92) - br, X(bx) + br, Y(-0.92) + br), fill=ink + (255,))
        d.line([(X(-0.46), Y(-1.12)), (X(-0.30), Y(-1.22))], fill=ink_stroke, width=w(0.07))
        d.line([(X(0.46), Y(-1.12)), (X(0.30), Y(-1.22))], fill=ink_stroke, width=w(0.07))
        face = (X(-0.26), Y(0.30), X(0.26), Y(0.82))
        d.rounded_rectangle(face, radius=w(0.26), fill=(255, 255, 255, 242))
        d.line([(X(0.0), Y(0.56)), (X(0.0), Y(0.40))], fill=ink_stroke, width=w(0.06))
        d.line([(X(0.0), Y(0.56)), (X(0.14), Y(0.62))], fill=ink_stroke, width=w(0.06))

    elif btype == "monday":
        # Calendar with top binding and dots.
        cal = (X(0.06), Y(0.30), X(0.80), Y(0.88))
        d.rounded_rectangle(cal, radius=w(0.10), fill=(255, 255, 255, 242))
        top_bar = (cal[0], cal[1], cal[2], cal[1] + 0.20 * R)
        d.rounded_rectangle(top_bar, radius=w(0.10), fill=ink + (255,))
        d.line([(X(0.22), Y(0.22)), (X(0.22), Y(0.40))], fill=ink_stroke, width=w(0.06))
        d.line([(X(0.64), Y(0.22)), (X(0.64), Y(0.40))], fill=ink_stroke, width=w(0.06))
        for row in range(2):
            for col in range(3):
                dx = 0.22 + col * 0.22
                dy = 0.62 + row * 0.16
                dr = 0.055 * R
                d.ellipse((X(dx) - dr, Y(dy) - dr, X(dx) + dr, Y(dy) + dr), fill=ink + (255,))


def render_blob_image(radius_px: float, btype: str, phase: float = 0.0, ss: int = 3) -> Image.Image:
    """Return a downscaled RGBA blob sprite sized ~2.6*radius_px square."""
    pad = 1.32
    out_size = int(radius_px * 2 * pad)
    S = out_size * ss
    C = S / 2.0
    R = radius_px * ss
    base = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    bd = ImageDraw.Draw(base)
    pal = BLOB[btype]
    # Contact shadow.
    bd.ellipse((C - R * 0.9, C + R * 0.82, C + R * 0.9, C + R * 1.02),
               fill=(66, 54, 38, 34))
    squash = 1.0 + 0.03 * math.sin(phase)
    # Body.
    bd.ellipse((C - R * 1.02, C - R * 0.98 / squash,
                C + R * 1.02, C + R * 0.98 * squash), fill=pal["fill"] + (255,))
    feat = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    fd = ImageDraw.Draw(feat)
    _draw_blob_features(fd, C, R, btype, phase)
    blob = Image.alpha_composite(base, feat)
    return blob.resize((out_size, out_size), Image.Resampling.LANCZOS)


def paste_blob(canvas: Image.Image, cx: float, cy: float, radius: float, btype: str,
               phase: float = 0.0, ss: int = 3) -> None:
    sprite = render_blob_image(radius, btype, phase, ss=ss)
    canvas.alpha_composite(sprite, (int(cx - sprite.width / 2), int(cy - sprite.height / 2)))


# ---------------------------------------------------------------------------
# Text wrapping (CJK-aware, copied from tools/make_poster.py)
# ---------------------------------------------------------------------------

def _tokenize(text: str):
    tokens = []
    i = 0
    while i < len(text):
        ch = text[i]
        if ch == "\n":
            tokens.append(("nl", ch)); i += 1
        elif ch.isspace():
            j = i
            while j < len(text) and text[j].isspace():
                j += 1
            tokens.append(("space", text[i:j])); i = j
        elif ord(ch) > 0x2E7F:
            tokens.append(("cjk", ch)); i += 1
        else:
            j = i
            while j < len(text) and not text[j].isspace() and ord(text[j]) <= 0x2E7F:
                j += 1
            tokens.append(("word", text[i:j])); i = j
    return tokens


NO_LINE_START = set("，。；：！？、）】」』》…·")


def wrap_cjk(d: ImageDraw.ImageDraw, text: str, f: ImageFont.ImageFont, max_width: int) -> list[str]:
    lines, current = [], ""
    for kind, token in _tokenize(text):
        if kind == "nl":
            lines.append(current.rstrip()); current = ""; continue
        if kind == "space":
            if current and not current.endswith(" "):
                current += " "
            continue
        candidate = current + token
        if text_width(d, candidate, f) <= max_width or not current.strip():
            current = candidate
        elif kind == "cjk" and token in NO_LINE_START:
            # Kinsoku: keep closing punctuation on the previous line even if it
            # slightly overflows the measure.
            current = candidate
        else:
            lines.append(current.rstrip()); current = token
    if current.strip():
        lines.append(current.rstrip())
    return lines


def draw_wrapped(d, text, xy, f, fill, max_width, line_gap=14):
    x, y = xy
    for line in wrap_cjk(d, text, f, max_width):
        d.text((x, y), line, font=f, fill=fill)
        y += f.size + line_gap
    return y - line_gap


def pill(d, box, fill, radius=None, outline=None, width=2):
    x0, y0, x1, y1 = box
    r = radius if radius is not None else (y1 - y0) / 2
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)


# ---------------------------------------------------------------------------
# In-scene UI mock (game stage / settlement card)
# ---------------------------------------------------------------------------

def draw_hud_pill(d, x, y, w, h, text, f, fill=(253, 251, 248, 255), ink=INK):
    pill(d, (x, y, x + w, y + h), fill=fill, radius=h / 2,
         outline=(222, 216, 230, 255), width=2)
    d.text((x + w / 2, y + h / 2), text, font=f, fill=ink, anchor="mm")


def render_stage_scene(w: int, h: int) -> Image.Image:
    """A branded illustration of the live game stage (not a device capture)."""
    img = gradient_bg((w, h)).convert("RGBA")
    d = ImageDraw.Draw(img)
    u = h / 870.0  # design scale

    # Vanishing glow + perspective lanes + near line.
    vx, vy = w * 0.5, h * 0.22
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gr = w * 0.42
    gd.ellipse((vx - gr, vy - gr, vx + gr, vy + gr), fill=(201, 184, 240, 60))
    glow = glow.filter(ImageFilter.GaussianBlur(60))
    img.alpha_composite(glow)
    d = ImageDraw.Draw(img)
    for fx in (0.12, 0.5, 0.88):
        d.line([(vx, vy), (w * fx, h * 0.99)], fill=(178, 168, 182, 255), width=max(2, int(2 * u)))
    d.line([(w * 0.05, h * 0.72), (w * 0.95, h * 0.72)], fill=(196, 188, 178, 255), width=max(2, int(3 * u)))

    # Blobs at pseudo-depth positions.
    scene_blobs = [
        (0.16, 0.60, 0.075, "monday", 0.2),
        (0.34, 0.50, 0.058, "unread", 1.1),
        (0.52, 0.66, 0.088, "overtime", 2.0),   # charged target
        (0.71, 0.52, 0.062, "deadline", 2.8),
        (0.88, 0.66, 0.080, "alarm", 3.6),
    ]
    for fx, fy, fr, bt, ph in scene_blobs:
        paste_blob(img, w * fx, h * fy, h * fr, bt, phase=ph, ss=2)

    # Charge ring around the charged OVERTIME blob.
    cx, cy, rr = w * 0.52, h * 0.66, h * 0.088 * 1.28
    ring_w = max(5, int(10 * u))
    d = ImageDraw.Draw(img)
    d.ellipse((cx - rr, cy - rr, cx + rr, cy + rr), outline=(214, 206, 196, 255), width=ring_w)
    d.arc((cx - rr, cy - rr, cx + rr, cy + rr), start=-90, end=-90 + int(360 * 0.86),
          fill=ACCENT + (255,), width=ring_w)

    # Top HUD pills: time/score anchored left; calm/energy + Hall/pause
    # buttons anchored right with explicit non-overlapping geometry.
    hud_f = font(int(26 * u), 700)
    ph = int(52 * u)
    py = int(20 * u)
    draw_hud_pill(d, int(24 * u), py, int(190 * u), ph, "0:42", hud_f)
    draw_hud_pill(d, int(228 * u), py, int(230 * u), ph, "分数 1280", hud_f)

    br = int(27 * u)
    grid_cx = w - int(44 * u)
    pause_cx = w - int(122 * u)
    energy_w = int(172 * u)
    energy_x = pause_cx - br - int(20 * u) - energy_w
    calm_w = int(168 * u)
    calm_x = energy_x - int(16 * u) - calm_w
    draw_hud_pill(d, calm_x, py, calm_w, ph, "精神 80", hud_f, ink=(63, 122, 91))
    draw_hud_pill(d, energy_x, py, energy_w, ph, "能量 100", hud_f, ink=ACCENT_DEEP)

    # Pause button: glass circle with two bars.
    pill(d, (pause_cx - br, py, pause_cx + br, py + ph), fill=(253, 251, 248, 255),
         radius=ph / 2, outline=(222, 216, 230, 255), width=2)
    bar_w = max(3, int(5 * u))
    d.line([(pause_cx - int(8 * u), py + int(15 * u)),
             (pause_cx - int(8 * u), py + ph - int(15 * u))], fill=INK, width=bar_w)
    d.line([(pause_cx + int(8 * u), py + int(15 * u)),
             (pause_cx + int(8 * u), py + ph - int(15 * u))], fill=INK, width=bar_w)
    # Hall button: glass circle with a 2x2 grid glyph.
    pill(d, (grid_cx - br, py, grid_cx + br, py + ph), fill=(253, 251, 248, 255),
         radius=ph / 2, outline=(222, 216, 230, 255), width=2)
    gy = py + ph / 2
    cell = int(11 * u)
    step = int(16 * u)
    for r_ in range(2):
        for c_ in range(2):
            gx0 = grid_cx - int(13 * u) + c_ * step
            gy0 = gy - int(13 * u) + r_ * step
            d.rounded_rectangle((gx0, gy0, gx0 + cell, gy0 + cell),
                                radius=max(2, int(3 * u)), fill=INK)

    # Combo + milestone banners.
    combo_f = font(int(30 * u), 700)
    cw = text_width(d, "连击 ×7", combo_f) + int(56 * u)
    pill(d, (w / 2 - cw / 2, int(96 * u), w / 2 + cw / 2, int(96 * u) + int(56 * u)),
         fill=(240, 226, 221, 255), radius=28 * u, outline=(214, 158, 138, 255), width=2)
    d.text((w / 2, int(96 * u) + int(28 * u)), "连击 ×7", font=combo_f, fill=ACCENT_DEEP, anchor="mm")

    ban_f = font(int(40 * u), 700)
    bw = text_width(d, "手感来了", ban_f) + int(80 * u)
    pill(d, (w / 2 - bw / 2, int(170 * u), w / 2 + bw / 2, int(170 * u) + int(76 * u)),
         fill=(253, 251, 247, 240), radius=38 * u, outline=(255, 255, 255, 220), width=3)
    d.text((w / 2, int(170 * u) + int(38 * u)), "手感来了", font=ban_f, fill=ACCENT_DEEP, anchor="mm")

    # Ultimate button.
    ub_f = font(int(38 * u), 700)
    label = "退！退！退！"
    ub_w = text_width(d, label, ub_f) + int(150 * u)
    ub_h = int(88 * u)
    ux0, uy0 = w / 2 - ub_w / 2, h - int(150 * u)
    pill(d, (ux0, uy0, ux0 + ub_w, uy0 + ub_h), fill=ACCENT + (255,), radius=ub_h / 2)
    # Bolt glyph.
    bx, by = ux0 + int(52 * u), uy0 + ub_h / 2
    bolt = [(bx + 10 * u, by - 26 * u), (bx - 12 * u, by + 4 * u),
            (bx + 2 * u, by + 4 * u), (bx - 10 * u, by + 28 * u),
            (bx + 14 * u, by - 6 * u), (bx, by - 6 * u)]
    d.polygon(bolt, fill=(255, 248, 242, 255))
    d.text((ux0 + ub_w / 2 + int(20 * u), uy0 + ub_h / 2), label, font=ub_f,
           fill=(255, 248, 242), anchor="mm")
    # Full-screen red dot.
    d.ellipse((ux0 + ub_w - int(40 * u), uy0 - int(10 * u),
               ux0 + ub_w - int(16 * u), uy0 + int(14 * u)), fill=(178, 64, 47, 255),
              outline=(255, 255, 255, 255), width=3)
    return img


def render_settlement_scene(w: int, h: int) -> Image.Image:
    """Detail illustration: stage dimmed behind the settlement card."""
    scene = render_stage_scene(w, h)
    veil = Image.new("RGBA", (w, h), (58, 50, 38, 70))
    scene = Image.alpha_composite(scene, veil)
    d = ImageDraw.Draw(scene)
    u = h / 1070.0

    card_w = int(w * 0.46)
    card_h = int(h * 0.92)
    x0 = (w - card_w) / 2
    y0 = (h - card_h) / 2
    x1, y1 = x0 + card_w, y0 + card_h
    glass_frame(scene, (int(x0), int(y0), int(x1), int(y1)), radius=int(36 * u),
                fill=(253, 251, 247, 255), border=(255, 255, 255, 230),
                border_width=3, shadow=True)
    d = ImageDraw.Draw(scene)
    pad = int(34 * u)
    cx = (x0 + x1) / 2

    # Header blob + pills + title + meta.
    paste_blob(scene, x0 + pad + int(44 * u), y0 + pad + int(44 * u), int(40 * u),
               "overtime", phase=0.5, ss=2)
    d = ImageDraw.Draw(scene)
    pill_f = font(int(22 * u), 700)
    pill(d, (x0 + pad + int(104 * u), y0 + pad + int(8 * u),
             x0 + pad + int(104 * u) + int(120 * u), y0 + pad + int(8 * u) + int(40 * u)),
         fill=(246, 231, 224, 255), radius=20 * u)
    d.text((x0 + pad + int(164 * u), y0 + pad + int(28 * u)), "时间到", font=pill_f,
           fill=ACCENT_DEEP, anchor="mm")
    pill(d, (x0 + pad + int(232 * u), y0 + pad + int(8 * u),
             x0 + pad + int(232 * u) + int(120 * u), y0 + pad + int(48 * u)),
         fill=ACCENT + (255,), radius=20 * u)
    d.text((x0 + pad + int(292 * u), y0 + pad + int(28 * u)), "新纪录", font=pill_f,
           fill=(255, 248, 242), anchor="mm")
    title_f = font(int(58 * u), 700)
    d.text((x0 + pad + int(104 * u), y0 + pad + int(52 * u)), "精神状态良好",
           font=title_f, fill=ACCENT_DEEP)
    meta_f = font(int(22 * u), 500)
    d.text((x0 + pad + int(106 * u), y0 + pad + int(128 * u)), "标准 · 2026-12-04",
           font=meta_f, fill=INK_MUTED)

    # Hero score.
    label_f = font(int(24 * u), 500)
    score_f = font(int(96 * u), 700)
    hy = y0 + pad + int(190 * u)
    d.text((cx, hy), "分数", font=label_f, fill=INK_MUTED, anchor="ma")
    d.text((cx, hy + int(34 * u)), "1280", font=score_f, fill=INK, anchor="ma")
    line_y = hy + int(150 * u)
    d.line([(x0 + pad, line_y), (x1 - pad, line_y)], fill=(94, 82, 64, 36), width=2)

    # 3x2 stat tiles.
    stats = [("18", "击退数"), ("9", "最高连击"), ("6", "满蓄完美"),
             ("2", "漏接数"), ("75s", "用时"), ("2", "大招次数")]
    tile_fv = font(int(34 * u), 700)
    tile_fl = font(int(20 * u), 500)
    grid_top = line_y + int(24 * u)
    tile_w = (card_w - 2 * pad - 2 * int(12 * u)) / 3
    tile_h = int(92 * u)
    for i, (v, lab) in enumerate(stats):
        r_, c_ = divmod(i, 3)
        tx0 = x0 + pad + c_ * (tile_w + int(12 * u))
        ty0 = grid_top + r_ * (tile_h + int(12 * u))
        pill(d, (tx0, ty0, tx0 + tile_w, ty0 + tile_h), fill=(255, 255, 255, 150),
             radius=int(18 * u), outline=(255, 255, 255, 180), width=2)
        d.text((tx0 + tile_w / 2, ty0 + int(26 * u)), v, font=tile_fv, fill=INK, anchor="ma")
        d.text((tx0 + tile_w / 2, ty0 + int(62 * u)), lab, font=tile_fl, fill=INK_MUTED, anchor="ma")

    # Achievement row.
    ay = grid_top + 2 * (tile_h + int(12 * u)) + int(10 * u)
    pill(d, (x0 + pad, ay, x1 - pad, ay + int(64 * u)), fill=(224, 235, 226, 255),
         radius=int(18 * u))
    d.ellipse((x0 + pad + int(18 * u), ay + int(16 * u), x0 + pad + int(48 * u), ay + int(46 * u)),
              fill=(63, 122, 91, 255))
    d.line([(x0 + pad + int(27 * u), ay + int(32 * u)),
             (x0 + pad + int(32 * u), ay + int(38 * u)),
             (x0 + pad + int(42 * u), ay + int(24 * u))], fill=WHITE, width=int(4 * u))
    ach_f = font(int(24 * u), 700)
    d.text((x0 + pad + int(62 * u), ay + int(32 * u)), "新解锁成就：初次退退退",
           font=ach_f, fill=(51, 99, 73), anchor="lm")

    # Action rows.
    btn_f = font(int(26 * u), 700)
    by = ay + int(84 * u)
    btn_h = int(64 * u)
    gap = int(14 * u)
    bw = (card_w - 2 * pad - gap) / 2
    pill(d, (x0 + pad, by, x0 + pad + bw, by + btn_h), fill=ACCENT + (255,), radius=btn_h / 2)
    d.text((x0 + pad + bw / 2, by + btn_h / 2), "保存分享图", font=btn_f, fill=(255, 248, 242), anchor="mm")
    pill(d, (x0 + pad + bw + gap, by, x1 - pad, by + btn_h), fill=(255, 253, 248, 220),
         radius=btn_h / 2, outline=(255, 255, 255, 200), width=2)
    d.text((x0 + pad + bw + gap + bw / 2, by + btn_h / 2), "再来一局", font=btn_f, fill=INK, anchor="mm")
    by2 = by + btn_h + gap
    pill(d, (x0 + pad, by2, x0 + pad + bw, by2 + btn_h), fill=(255, 253, 248, 220),
         radius=btn_h / 2, outline=(255, 255, 255, 200), width=2)
    d.text((x0 + pad + bw / 2, by2 + btn_h / 2), "查看排行榜", font=btn_f, fill=INK, anchor="mm")
    pill(d, (x0 + pad + bw + gap, by2, x1 - pad, by2 + btn_h), fill=(255, 253, 248, 220),
         radius=btn_h / 2, outline=(255, 255, 255, 200), width=2)
    d.text((x0 + pad + bw + gap + bw / 2, by2 + btn_h / 2), "返回主页", font=btn_f, fill=INK, anchor="mm")
    return scene


# ---------------------------------------------------------------------------
# Poster compositions
# ---------------------------------------------------------------------------

def make_icon_source() -> Image.Image:
    S = 1024 * 2
    C = S / 2
    R = 250 * 2
    canvas = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    bd = ImageDraw.Draw(canvas)
    pal = BLOB["overtime"]
    bd.ellipse((C - R * 0.9, C + R * 0.82, C + R * 0.9, C + R * 1.02), fill=(66, 54, 38, 40))
    cy = C + 30 * 2
    bd.ellipse((C - R * 1.02, cy - R * 0.98, C + R * 1.02, cy + R * 0.98), fill=pal["fill"] + (255,))
    feat = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    fd = ImageDraw.Draw(feat)
    # Feature geometry is tuned around center C with radius R; shift Y by cy-C.
    _draw_blob_features(fd, C, R, "overtime", 0.0)
    # The feature helper centers at (C,C); shift the feature layer down by 60px
    # (supersampled) to match the body center offset.
    shifted = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    shifted.alpha_composite(feat, (0, int(cy - C)))
    blob = Image.alpha_composite(canvas, shifted)
    return blob.resize((1024, 1024), Image.Resampling.LANCZOS)


def make_wide_poster() -> Image.Image:
    canvas = gradient_bg((WIDE_W, WIDE_H)).convert("RGBA")
    canvas.alpha_composite(soft_glow_layer(
        (WIDE_W, WIDE_H),
        [(0.08, 0.12, 0.22, BLOB["overtime"]["fill"], 70),
         (0.92, 0.85, 0.26, BLOB["unread"]["fill"], 60),
         (0.78, 0.10, 0.18, ACCENT, 40)],
        blur=130))
    d = ImageDraw.Draw(canvas)

    left_x = 150
    # Badge.
    badge_f = font(34, 600)
    badge_text = "PICO SPATIAL COMPOSE · 原创眼手小游戏"
    bw = text_width(d, badge_text, badge_f) + 64
    pill(d, (left_x, 132, left_x + bw, 206), fill=ACCENT + (255,), radius=37)
    d.text((left_x + 32, 169), badge_text, font=badge_f, fill=WHITE, anchor="lm")

    # Titles.
    title_f = font(168, 700)
    d.text((left_x - 6, 250), "眼神退退退", font=title_f, fill=INK)
    en_f = font(104, 700)
    d.text((left_x, 470), "GAZE REPEL", font=en_f, fill=ACCENT_DEEP)

    # Subtitle.
    sub_f = font(42, 400)
    draw_wrapped(d, "注视烦恼团子蓄力约 0.6 秒，捏合「退退退」把它弹飞。"
                    "每局 60–90 秒，三档难度、连击大招、双窗口榜单成就，全程离线。",
                 (left_x, 660), sub_f, INK_SECONDARY, max_width=1020, line_gap=14)

    # Feature chips.
    chips = ["注视蓄力 · 捏合退飞", "三档难度 · 三路径输入", "连击 · 满屏大招",
             "排行榜与成就墙", "纯离线 · CC0 音效"]
    chip_f = font(32, 600)
    cx, cy = left_x, 980
    for chip in chips:
        cw = int(text_width(d, chip, chip_f)) + 56
        ch = 72
        if cx + cw > 1180:
            cx = left_x
            cy += 92
        pill(d, (cx, cy, cx + cw, cy + ch), fill=(255, 255, 255, 235), radius=36,
             outline=(210, 222, 246, 255), width=2)
        d.text((cx + 28, cy + ch / 2), chip, font=chip_f, fill=INK, anchor="lm")
        cx += cw + 24

    d.text((left_x, 1300), "github.com/Boulea7/gaze-repel-xr  ·  PICO Space Pro  ·  Vibe Lab",
           font=font(30, 400), fill=INK_MUTED)

    # Right glass frame with the stage illustration.
    frame_box = (1230, 250, 2420, 1080)
    # Decorative rings behind the frame.
    ring_layer = Image.new("RGBA", (WIDE_W, WIDE_H), (0, 0, 0, 0))
    rd = ImageDraw.Draw(ring_layer)
    rcx, rcy = 1825, 665
    for r, a, wdt in ((760, 26, 6), (620, 34, 4), (480, 22, 3)):
        rd.ellipse((rcx - r, rcy - r, rcx + r, rcy + r), outline=ACCENT + (a,), width=wdt)
    canvas.alpha_composite(ring_layer)

    fw, fh = frame_box[2] - frame_box[0], frame_box[3] - frame_box[1]
    scene = render_stage_scene(fw, fh)
    glass_frame(canvas, frame_box, radius=44)
    mask = rounded_mask((fw, fh), 44)
    canvas.paste(scene, (frame_box[0], frame_box[1]), mask)

    # Caption pill under the frame.
    cap_f = font(34, 600)
    cap = "注视 → 蓄力 → 捏合退飞"
    cw = text_width(d, cap, cap_f) + 64
    pill(d, (1230, 1110, 1230 + cw, 1180), fill=INK + (235,), radius=35)
    d.text((1262, 1145), cap, font=cap_f, fill=WHITE, anchor="lm")
    return canvas.convert("RGB")


def make_square_poster(icon: Image.Image) -> Image.Image:
    canvas = gradient_bg((SQUARE, SQUARE), top=(255, 253, 248), mid=(244, 240, 250),
                         bottom=(232, 226, 246)).convert("RGBA")
    canvas.alpha_composite(soft_glow_layer(
        (SQUARE, SQUARE),
        [(0.18, 0.16, 0.30, BLOB["overtime"]["fill"], 80),
         (0.85, 0.80, 0.28, BLOB["unread"]["fill"], 70),
         (0.80, 0.18, 0.16, ACCENT, 45)], blur=90))
    d = ImageDraw.Draw(canvas)

    # Glass tile with the blob mark.
    tile = (282, 150, 742, 610)
    glass_frame(canvas, tile, radius=104, fill=(255, 255, 255, 235),
                border=(255, 255, 255, 230), border_width=4)
    icon_tile = icon.resize((420, 420), Image.Resampling.LANCZOS)
    canvas.alpha_composite(icon_tile, (302, 170))

    title_f = font(118, 700)
    tw = text_width(d, "眼神退退退", title_f)
    d.text(((SQUARE - tw) / 2, 668), "眼神退退退", font=title_f, fill=INK)
    en_f = font(64, 700)
    ew = text_width(d, "GAZE REPEL", en_f)
    d.text(((SQUARE - ew) / 2, 812), "GAZE REPEL", font=en_f, fill=ACCENT_DEEP)
    tag_f = font(34, 500)
    tag = "注视蓄力 · 捏合退退退 · 全程离线"
    tgw = text_width(d, tag, tag_f)
    d.text(((SQUARE - tgw) / 2, 918), tag, font=tag_f, fill=INK_MUTED)
    return canvas.convert("RGB")


def make_detail() -> Image.Image:
    canvas = gradient_bg((WIDE_W, WIDE_H), top=(255, 253, 248), mid=(247, 244, 251),
                         bottom=(239, 234, 247)).convert("RGBA")
    canvas.alpha_composite(soft_glow_layer(
        (WIDE_W, WIDE_H),
        [(0.10, 0.10, 0.20, BLOB["deadline"]["fill"], 60),
         (0.90, 0.90, 0.22, BLOB["monday"]["fill"], 60)], blur=120))
    d = ImageDraw.Draw(canvas)
    cap_f = font(92, 700)
    d.text((110, 64), "结算卡 · 成就 · 分享图", font=cap_f, fill=INK)
    cap_en = font(46, 700)
    d.text((114, 196), "Settlement, achievements and offline share card",
           font=cap_en, fill=ACCENT_DEEP)

    frame_box = (80, 290, 2480, 1360)
    fw, fh = frame_box[2] - frame_box[0], frame_box[3] - frame_box[1]
    scene = render_settlement_scene(fw, fh)
    glass_frame(canvas, frame_box, radius=40)
    mask = rounded_mask((fw, fh), 40)
    canvas.paste(scene, (frame_box[0], frame_box[1]), mask)
    return canvas.convert("RGB")


def main() -> int:
    STORE.mkdir(parents=True, exist_ok=True)
    source_dir = STORE / "source"
    source_dir.mkdir(parents=True, exist_ok=True)

    icon_source = make_icon_source()
    source_path = source_dir / "icon-source-1024.png"
    icon_source.save(source_path, format="PNG", optimize=True)
    print(f"[ok] {source_path.relative_to(ROOT)} 1024x1024 transparent")

    outputs = [
        (make_wide_poster(), STORE / "poster-2560x1440.jpg", (WIDE_W, WIDE_H)),
        (make_square_poster(icon_source), STORE / "square-poster-1024.jpg", (SQUARE, SQUARE)),
        (make_detail(), STORE / "detail-1.jpg", (WIDE_W, WIDE_H)),
    ]
    ok = True
    for image, path, expected in outputs:
        nbytes = save_jpg(image, path)
        with Image.open(path) as check:
            size_ok = check.size == expected
        ok = ok and size_ok and nbytes <= MAX_JPG
        print(f"[{'ok' if size_ok else 'FAIL'}] {path.relative_to(ROOT)} "
              f"{expected[0]}x{expected[1]} JPEG {nbytes // 1024} KiB")
    if not ok:
        print("ERROR: brand art verification failed", file=sys.stderr)
        return 1
    print("Brand art complete. Next: uv run --with pillow python tools/make_icon.py "
          "--accent '#C05F3C' --bg-bottom '#E9E2F5' --plate-bottom '#F1ECF8' --flat-bottom '#E7E0F6'")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
