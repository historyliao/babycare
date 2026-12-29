#!/usr/bin/env python3
"""Generate the 心芽 (heart sprout) launcher PNGs using only the standard library."""

from pathlib import Path
import struct
import zlib

ROOT = Path(__file__).resolve().parent.parent
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
BRAND = (46, 102, 88, 255)      # #2E6658
CREAM = (245, 235, 221, 255)    # #F5EBDD
AMBER = (211, 163, 95, 255)     # #D3A35F

# Coordinates use a 512-unit canvas; the same geometry is the master SVG source.
CURVE_STEPS = 10


def cubic_points(start, p1, p2, end, steps=CURVE_STEPS):
    """Sample a cubic Bézier, excluding its start point to keep the contour closed."""
    points = []
    x0, y0 = start
    x1, y1 = p1
    x2, y2 = p2
    x3, y3 = end
    for i in range(1, steps + 1):
        t = i / steps
        q = 1 - t
        x = q * q * q * x0 + 3 * q * q * t * x1 + 3 * q * t * t * x2 + t * t * t * x3
        y = q * q * q * y0 + 3 * q * q * t * y1 + 3 * q * t * t * y2 + t * t * t * y3
        points.append((x, y))
    return points


def closed_curve(start, segments):
    points = []
    current = start
    for p1, p2, end in segments:
        points.extend(cubic_points(current, p1, p2, end))
        current = end
    return points


HEART = closed_curve((256, 416), [
    ((190, 364), (92, 300), (92, 224)),
    ((92, 158), (138, 114), (196, 114)),
    ((225, 114), (246, 128), (256, 152)),
    ((266, 128), (287, 114), (316, 114)),
    ((374, 114), (420, 158), (420, 224)),
    ((420, 300), (322, 364), (256, 416)),
])
SLIT = closed_curve((256, 144), [
    ((246, 188), (246, 232), (256, 286)),
    ((266, 232), (266, 188), (256, 144)),
])


def inside_rounded_rect(x, y, left, top, right, bottom, radius):
    if x < left or x > right or y < top or y > bottom:
        return False
    cx = min(max(x, left + radius), right - radius)
    cy = min(max(y, top + radius), bottom - radius)
    return (x - cx) ** 2 + (y - cy) ** 2 <= radius ** 2


def inside_polygon(x, y, points, bounds):
    if x < bounds[0] or x > bounds[2] or y < bounds[1] or y > bounds[3]:
        return False
    inside = False
    j = len(points) - 1
    for i in range(len(points)):
        xi, yi = points[i]
        xj, yj = points[j]
        if (yi > y) != (yj > y) and x < (xj - xi) * (y - yi) / (yj - yi) + xi:
            inside = not inside
        j = i
    return inside


HEART_BOUNDS = (92, 114, 420, 416)
SLIT_BOUNDS = (246, 144, 266, 286)


def sample(x, y):
    if not inside_rounded_rect(x, y, 18, 18, 494, 494, 108):
        return (0, 0, 0, 0)
    color = BRAND
    if inside_polygon(x, y, HEART, HEART_BOUNDS):
        color = CREAM
    if inside_polygon(x, y, SLIT, SLIT_BOUNDS):
        color = BRAND
    if (x - 408) ** 2 + (y - 102) ** 2 <= 20 ** 2:
        color = AMBER
    return color


def write_png(path, width, height, rows):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    raw = b"".join(b"\x00" + row for row in rows)
    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def render(size):
    """Render at 4× and box-filter back to the requested size for smooth edges."""
    scale = 4
    rows = []
    for py in range(size):
        row = bytearray()
        for px in range(size):
            r = g = b = a = 0
            for dy in range(scale):
                for dx in range(scale):
                    x = (px + (dx + 0.5) / scale) * 512 / size
                    y = (py + (dy + 0.5) / scale) * 512 / size
                    sr, sg, sb, sa = sample(x, y)
                    r += sr * sa
                    g += sg * sa
                    b += sb * sa
                    a += sa
            count = scale * scale
            out_a = round(a / count)
            if out_a == 0:
                row.extend((0, 0, 0, 0))
            else:
                row.extend((round(r / a), round(g / a), round(b / a), out_a))
        rows.append(bytes(row))
    return rows


def main():
    for density, size in SIZES.items():
        path = ROOT / "app/src/main/res" / ("mipmap-" + density) / "ic_launcher.png"
        write_png(path, size, size, render(size))
        print(path.relative_to(ROOT), size)


if __name__ == "__main__":
    main()
