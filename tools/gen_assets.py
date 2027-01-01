#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""초간단OTT인기순위 런처 아이콘·스토어 아이콘 생성 (PIL).

아이콘 원본: downloads/ott-rank-icons-v2/05-blue-tv-chart-crown.png
(블루 3D 타일 + TV 상승 차트 + 골드 왕관 — 사용자가 고른 5번 시안)
"""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
OUT_STORE = "/workspace/downloads/ott-rank-store-v1.0.0"
SRC = "/workspace/downloads/ott-rank-icons-v2/05-blue-tv-chart-crown.png"
PREVIEW_DIR = "/workspace/tmp/ott-rank-icon-preview"

ADAPTIVE_ART_DP = 86.0
ADAPTIVE_CANVAS_DP = 108.0


def load_src():
    return Image.open(SRC).convert("RGB")


def tile_bbox(src):
    """파란 타일의 경계 상자 — 흰 배경을 뺀 채도 높은 영역."""
    a = np.asarray(src).astype(np.float32)
    R, G, B = a[..., 0], a[..., 1], a[..., 2]
    sat = np.maximum(np.maximum(R, G), B) - np.minimum(np.minimum(R, G), B)
    mask = sat > 40
    ys, xs = np.where(mask)
    x0, x1 = int(xs.min()), int(xs.max()) + 1
    y0, y1 = int(ys.min()), int(ys.max()) + 1
    side = max(x1 - x0, y1 - y0)
    cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
    half = side // 2
    return max(0, cx - half), max(0, cy - half), min(src.width, cx + half), min(src.height, cy + half)


def sample_bg_colors(src):
    box = tile_bbox(src)
    tile = src.crop(box)
    w, h = tile.size
    a = np.asarray(tile).astype(np.float32)

    def avg(x0, y0, x1, y1):
        reg = a[int(h * y0):int(h * y1), int(w * x0):int(w * x1)]
        v = reg.reshape(-1, 3).mean(axis=0)
        return tuple(int(round(c)) for c in v)

    start = avg(0.06, 0.08, 0.16, 0.18)
    mid = avg(0.44, 0.10, 0.56, 0.20)
    end = avg(0.84, 0.84, 0.96, 0.96)
    return start, mid, end


def rounded_mask(size, radius_frac=0.223, kind="rounded"):
    s4 = size * 4
    m = Image.new("L", (s4, s4), 0)
    d = ImageDraw.Draw(m)
    if kind == "circle":
        d.ellipse([0, 0, s4 - 1, s4 - 1], fill=255)
    else:
        d.rounded_rectangle([0, 0, s4 - 1, s4 - 1], radius=int(s4 * radius_frac), fill=255)
    return m.resize((size, size), Image.LANCZOS)


def make_full_icon(src, size, kind="rounded"):
    box = tile_bbox(src)
    tile = src.crop(box).resize((size, size), Image.LANCZOS).convert("RGBA")
    tile.putalpha(rounded_mask(size, kind=kind))
    return tile


def artwork_alpha(src, size):
    """타일 안에서 파란 배경을 뺀 TV·차트·왕관 실루엣 알파."""
    box = tile_bbox(src)
    im = src.crop(box).resize((size, size), Image.LANCZOS).convert("RGB")
    a = np.asarray(im).astype(np.float32)
    R, G, B = a[..., 0], a[..., 1], a[..., 2]
    alpha = np.clip((90.0 - (B - R)) / 60.0, 0.0, 1.0)
    rmask = np.asarray(rounded_mask(size, radius_frac=0.223)).astype(np.float32) / 255.0
    alpha *= rmask
    al = Image.fromarray((alpha * 255.0 + 0.5).astype(np.uint8), "L")
    al = al.filter(ImageFilter.GaussianBlur(max(0.6, size / 600.0)))
    return al


def make_foreground(src, canvas_px):
    art_px = int(round(canvas_px * ADAPTIVE_ART_DP / ADAPTIVE_CANVAS_DP))
    art = make_full_icon(src, art_px, "rounded")
    out = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    off = (canvas_px - art_px) // 2
    out.alpha_composite(art, (off, off))
    return out


def make_monochrome(src, canvas_px):
    art_px = int(round(canvas_px * ADAPTIVE_ART_DP / ADAPTIVE_CANVAS_DP))
    alpha = artwork_alpha(src, art_px)
    glyph = Image.new("RGBA", (art_px, art_px), (255, 255, 255, 255))
    glyph.putalpha(alpha)
    out = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    off = (canvas_px - art_px) // 2
    out.alpha_composite(glyph, (off, off))
    return out


def bg_gradient(size, colors):
    c0 = np.array(colors[0], dtype=np.float32)
    c1 = np.array(colors[1], dtype=np.float32)
    c2 = np.array(colors[2], dtype=np.float32)
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    t = (xx + yy) / (2.0 * (size - 1))
    arr = np.where((t < 0.5)[..., None], c0 + (c1 - c0) * (t / 0.5)[..., None],
                   c1 + (c2 - c1) * ((t - 0.5) / 0.5)[..., None])
    return Image.fromarray(arr.clip(0, 255).astype(np.uint8), "RGB").convert("RGBA")


def write_adaptive_xml():
    xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
    <monochrome android:drawable="@mipmap/ic_launcher_monochrome" />
</adaptive-icon>
"""
    d = os.path.join(RES, "mipmap-anydpi-v26")
    os.makedirs(d, exist_ok=True)
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        with open(os.path.join(d, name), "w", encoding="utf-8") as f:
            f.write(xml)


def write_bg_vector(colors):
    def hexs(rgb):
        return "#%02X%02X%02X" % rgb
    bg = f"""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- 블루 그라디언트 (아이콘 원본 타일 실측: {hexs(colors[0])} → {hexs(colors[1])} → {hexs(colors[2])}) -->
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="0"
                android:endX="108"
                android:endY="108"
                android:startColor="{hexs(colors[0])}"
                android:centerColor="{hexs(colors[1])}"
                android:endColor="{hexs(colors[2])}" />
        </aapt:attr>
    </path>
</vector>
"""
    dd = os.path.join(RES, "drawable")
    os.makedirs(dd, exist_ok=True)
    with open(os.path.join(dd, "ic_launcher_background.xml"), "w", encoding="utf-8") as f:
        f.write(bg)


def main():
    src = load_src()
    colors = sample_bg_colors(src)
    print("tile bbox:", tile_bbox(src), "bg colors:", colors)
    densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    for name, scale in densities.items():
        folder = os.path.join(RES, f"mipmap-{name}")
        os.makedirs(folder, exist_ok=True)
        legacy_size = int(round(48 * scale))
        fg_size = int(round(ADAPTIVE_CANVAS_DP * scale))
        make_full_icon(src, legacy_size, "rounded").save(os.path.join(folder, "ic_launcher.png"), optimize=True)
        make_full_icon(src, legacy_size, "circle").save(os.path.join(folder, "ic_launcher_round.png"), optimize=True)
        make_foreground(src, fg_size).save(os.path.join(folder, "ic_launcher_foreground.png"), optimize=True)
        make_monochrome(src, fg_size).save(os.path.join(folder, "ic_launcher_monochrome.png"), optimize=True)

    write_adaptive_xml()
    write_bg_vector(colors)

    os.makedirs(OUT_STORE, exist_ok=True)
    bg512 = bg_gradient(512, colors)
    icon = make_full_icon(src, 512, "rounded")
    icon512 = Image.alpha_composite(bg512, icon).convert("RGB")
    icon512.save(os.path.join(OUT_STORE, "icon-512.png"), optimize=True)
    docs_icon = os.path.join(ROOT, "docs", "icon-512.png")
    if os.path.isdir(os.path.dirname(docs_icon)):
        icon512.save(docs_icon, optimize=True)

    os.makedirs(PREVIEW_DIR, exist_ok=True)
    fg432 = make_foreground(src, 432)
    mono432 = make_monochrome(src, 432)
    bg432 = bg_gradient(432, colors)
    comp = Image.alpha_composite(bg432, fg432)
    for kind in ("circle", "rounded"):
        m = rounded_mask(432, kind=kind)
        out = Image.new("RGBA", (432, 432), (242, 244, 246, 255))
        out.paste(comp, (0, 0), m)
        out.save(os.path.join(PREVIEW_DIR, f"preview_{kind}.png"))
    out = Image.new("RGBA", (432, 432), (24, 24, 28, 255))
    tint = Image.new("RGBA", (432, 432), (214, 232, 255, 255))
    tint.putalpha(mono432.split()[3])
    Image.alpha_composite(out, tint).save(os.path.join(PREVIEW_DIR, "preview_monochrome.png"))
    print("icons done")


if __name__ == "__main__":
    main()
