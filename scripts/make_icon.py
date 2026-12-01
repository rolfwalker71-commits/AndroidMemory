#!/usr/bin/env python3
"""Renders the app icon: art/icon-1024.png, the adaptive-icon layer and legacy mipmaps.
   python3 scripts/make_icon.py"""
import math, os
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
S = 2048  # supersampled canvas


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def gradient(size, top, bottom, diagonal=True):
    w, h = size
    img = Image.new("RGBA", size)
    px = img.load()
    for y in range(h):
        for x in range(w):
            t = ((x / w + y / h) / 2) if diagonal else y / h
            px[x, y] = lerp(top, bottom, t)
    return img


def card(w, h, front):
    r = int(w * 0.16)
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), r, fill=255)
    if front:
        body = Image.new("RGBA", (w, h), (255, 246, 222, 255))
        d = ImageDraw.Draw(body)
        cx, cy, R = w / 2, h / 2, w * 0.34
        pts = []
        for i in range(10):
            a = -math.pi / 2 + i * math.pi / 5
            rr = R if i % 2 == 0 else R * 0.45
            pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
        d.polygon(pts, fill=(255, 189, 46, 255))
        d.polygon([(cx + (x - cx) * 0.62, cy + (y - cy) * 0.62 - R * 0.05) for x, y in pts], fill=(255, 214, 102, 255))
    else:
        body = gradient((w, h), (108, 75, 255, 255), (176, 79, 224, 255))
        layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        d = ImageDraw.Draw(layer)
        step = w / 5
        y = step / 2
        odd = False
        while y < h:
            x = step if odd else step / 2
            while x < w:
                rr = step * 0.12
                d.ellipse((x - rr, y - rr, x + rr, y + rr), fill=(255, 255, 255, 34))
                x += step
            y += step * 0.9
            odd = not odd
        ins = int(w * 0.1)
        d.rounded_rectangle((ins, ins, w - ins, h - ins), ins, outline=(255, 255, 255, 60), width=max(2, int(w * 0.025)))
        # question mark drawn as shapes (no font dependency)
        cx, R = w / 2, w * 0.17
        top = h * 0.24
        lw = int(w * 0.085)
        white = (255, 255, 255, 235)
        d.arc((cx - R, top, cx + R, top + 2 * R), 180, 450, fill=white, width=lw)
        d.line((cx, top + 2 * R - lw / 2, cx, top + 2.75 * R), fill=white, width=lw)
        dr = lw * 0.62
        dy = top + 3.45 * R
        d.ellipse((cx - dr, dy - dr, cx + dr, dy + dr), fill=white)
        body.alpha_composite(layer)
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    out.paste(body, (0, 0), mask)
    return out


def compose(size, scale):
    """Background gradient plus two tilted cards; [scale] shrinks the motif for the adaptive safe zone."""
    bg = gradient((size, size), (52, 34, 140, 255), (17, 12, 48, 255))
    glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse((size * 0.2, size * 0.15, size * 0.8, size * 0.75), fill=(176, 79, 224, 110))
    bg.alpha_composite(glow.filter(ImageFilter.GaussianBlur(size * 0.08)))
    cw, ch = int(size * 0.36 * scale), int(size * 0.46 * scale)
    for front, angle, dx in ((False, 14, -0.13), (True, -10, 0.13)):
        c = card(cw, ch, front).rotate(angle, resample=Image.BICUBIC, expand=True)
        shadow = Image.new("RGBA", c.size, (0, 0, 0, 0))
        shadow.putalpha(c.split()[3].point(lambda a: int(a * 0.45)))
        shadow = shadow.filter(ImageFilter.GaussianBlur(size * 0.02))
        x = int(size / 2 + dx * size * scale - c.width / 2)
        y = int(size / 2 - c.height / 2)
        bg.alpha_composite(shadow, (x + int(size * 0.012), y + int(size * 0.025)))
        bg.alpha_composite(c, (x, y))
    return bg


full = compose(S, 1.0).resize((1024, 1024), Image.LANCZOS)
os.makedirs(f"{ROOT}/art", exist_ok=True)
full.save(f"{ROOT}/art/icon-1024.png")

res = f"{ROOT}/app/src/main/res"
adaptive = compose(S, 0.66).resize((432, 432), Image.LANCZOS)
os.makedirs(f"{res}/drawable-nodpi", exist_ok=True)
adaptive.save(f"{res}/drawable-nodpi/ic_launcher_fg.png")
for name, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
    os.makedirs(f"{res}/mipmap-{name}", exist_ok=True)
    m = Image.new("L", (px, px), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, px - 1, px - 1), int(px * 0.22), fill=255)
    icon = Image.new("RGBA", (px, px), (0, 0, 0, 0))
    icon.paste(full.resize((px, px), Image.LANCZOS), (0, 0), m)
    icon.save(f"{res}/mipmap-{name}/ic_launcher.png")
os.makedirs(f"{res}/mipmap-anydpi-v26", exist_ok=True)
open(f"{res}/mipmap-anydpi-v26/ic_launcher.xml", "w").write(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
    '    <background android:drawable="@drawable/ic_launcher_fg" />\n'
    '    <foreground android:drawable="@android:color/transparent" />\n'
    '</adaptive-icon>\n')
print("icon written")
