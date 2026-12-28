#!/usr/bin/env python3
"""초간단아이스케쥴 런처 아이콘·스토어 에셋 생성 (PIL).

아이콘 원본: downloads/kids-schedule-icons-v2/04-indigo-straight-avatars-check.png
(인디고 라운드 배경 + 달력에 기댄 두 아이 + 민트 체크 — 사용자가 고른 4번 시안)
"""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
OUT_STORE = "/workspace/downloads/kids-schedule-store-v1.0.0"
SRC = "/workspace/downloads/kids-schedule-icons-v2/04-indigo-straight-avatars-check.png"
PREVIEW_DIR = "/workspace/tmp/kids-schedule-icon-preview"

# 적응형 아이콘(108dp 캔버스)에서 아트워크(비-indigo 부분)를 96dp 로 키워 가운데 배치.
# → 아이콘 내용(달력+두 아이+체크)이 안전 영역(지름 66dp) 안에 들어온다.
ADAPTIVE_ART_DP = 96.0
ADAPTIVE_CANVAS_DP = 108.0

BG_START = "#4F5EDF"
BG_MID = "#5B6FE9"
BG_END = "#7E8FF7"
BG_START_RGB = (79, 94, 223)
BG_MID_RGB = (91, 111, 233)
BG_END_RGB = (126, 143, 247)
BG_DIST = 42.0  # 배경(indigo) 판정 거리


def load_src():
    return Image.open(SRC).convert("RGB")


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
    """원본의 인디고 라운드 사각형만 남기고 모서리는 투명(또는 원형)."""
    img = src.resize((size, size), Image.LANCZOS).convert("RGBA")
    mask = rounded_mask(size, kind=kind)
    img.putalpha(mask)
    return img


def artwork_alpha(src, size):
    """원본에서 인디고 배경을 뺀 ‘달력+아이들+체크’ 실루엣 알파(0..255)."""
    im = src.resize((size, size), Image.LANCZOS).convert("RGB")
    a = np.asarray(im).astype(np.float32)
    R, G, B = a[..., 0], a[..., 1], a[..., 2]
    # 인디고 배경과의 색 거리
    d0 = np.sqrt((R - BG_START_RGB[0]) ** 2 + (G - BG_START_RGB[1]) ** 2 + (B - BG_START_RGB[2]) ** 2)
    d1 = np.sqrt((R - BG_END_RGB[0]) ** 2 + (G - BG_END_RGB[1]) ** 2 + (B - BG_END_RGB[2]) ** 2)
    # 두 그라디언트 사이 색도 배경: B 가 R·G 보다 확실히 크고 채도 높은 파랑 계열
    bluish = (B - G > 85) & (B - R > 100) & (B > 190)
    dist = np.minimum(d0, d1)
    bg = bluish & (dist < 120)
    # 모서리의 흰 여백(라운드 바깥)도 투명 처리
    rmask = np.asarray(rounded_mask(size)).astype(np.float32) / 255.0
    white = (R > 246) & (G > 246) & (B > 246)
    yy, xx = np.mgrid[0:size, 0:size]
    near_corner = (rmask < 0.999) & white
    art = (~bg) & (~near_corner)
    alpha = (art.astype(np.float32) * rmask)
    # 가장자리 부드럽게(작은 블러)
    al = Image.fromarray((alpha * 255.0 + 0.5).astype(np.uint8), "L").filter(ImageFilter.GaussianBlur(max(1.0, size / 420.0)))
    al = al.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(max(0.8, size / 520.0)))
    return al


def make_foreground(src, canvas_px):
    """108dp 캔버스 가운데에 아트워크(인디고 배경 제외)를 96dp 로 배치."""
    art_px = int(round(canvas_px * ADAPTIVE_ART_DP / ADAPTIVE_CANVAS_DP))
    art = src.resize((art_px, art_px), Image.LANCZOS).convert("RGBA")
    art.putalpha(artwork_alpha(src, art_px))
    out = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    off = (canvas_px - art_px) // 2
    out.alpha_composite(art, (off, off))
    return out


def make_monochrome(src, canvas_px):
    """테마 아이콘용 모노크롬 글리프(흰색·투명)."""
    art_px = int(round(canvas_px * ADAPTIVE_ART_DP / ADAPTIVE_CANVAS_DP))
    alpha = artwork_alpha(src, art_px)
    glyph = Image.new("RGBA", (art_px, art_px), (255, 255, 255, 255))
    glyph.putalpha(alpha)
    out = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    off = (canvas_px - art_px) // 2
    out.alpha_composite(glyph, (off, off))
    return out


def bg_gradient(size):
    """ic_launcher_background.xml 과 같은 대각선 그라디언트."""
    c0 = np.array(BG_START_RGB, dtype=np.float32)
    c1 = np.array(BG_MID_RGB, dtype=np.float32)
    c2 = np.array(BG_END_RGB, dtype=np.float32)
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

    bg = f"""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- 인디고 그라디언트 (아이콘 원본 배경 실측: 좌상단 {BG_START} → 중앙 {BG_MID} → 우하단 {BG_END}) -->
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="0"
                android:startY="0"
                android:endX="108"
                android:endY="108"
                android:startColor="{BG_START}"
                android:centerColor="{BG_MID}"
                android:endColor="{BG_END}" />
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

    # Play 스토어 512 아이콘 — 모서리는 같은 인디고 그라디언트로 채운 정사각(RGB, 투명 없음)
    os.makedirs(OUT_STORE, exist_ok=True)
    bg512 = bg_gradient(512)
    icon = make_full_icon(src, 512, "rounded")
    icon512 = Image.alpha_composite(bg512, icon).convert("RGB")
    icon512.save(os.path.join(OUT_STORE, "icon-512.png"), optimize=True)
    docs_icon = os.path.join(ROOT, "docs", "icon-512.png")
    if os.path.isdir(os.path.dirname(docs_icon)):
        icon512.save(docs_icon, optimize=True)

    # 미리보기(원형·스퀴클·라운드·모노크롬)
    os.makedirs(PREVIEW_DIR, exist_ok=True)
    fg432 = make_foreground(src, 432)
    mono432 = make_monochrome(src, 432)
    bg432 = bg_gradient(432)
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
