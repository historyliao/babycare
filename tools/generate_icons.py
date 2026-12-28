#!/usr/bin/env python3
"""Generate legacy launcher PNGs with no third-party dependencies."""

from pathlib import Path
import struct
import zlib

ROOT = Path(__file__).resolve().parent.parent
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
CREAM = (248, 238, 218, 255)
BRAND = (47, 99, 87, 255)
AMBER = (211, 163, 95, 255)


def inside_rounded_rect(x, y, left, top, right, bottom, radius):
    if x < left or x > right or y < top or y > bottom:
        return False
    cx = min(max(x, left + radius), right - radius)
    cy = min(max(y, top + radius), bottom - radius)
    return (x - cx) ** 2 + (y - cy) ** 2 <= radius ** 2


def inside_heart(x, y):
    # Implicit heart curve, with y pointing up and the point near the bottom.
    return (x * x + y * y - 1) ** 3 - x * x * y ** 3 <= 0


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
    scale = 4
    pixels = []
    for py in range(size * scale):
        row = []
        for px in range(size * scale):
            x = (px + 0.5) / (size * scale)
            y = (py + 0.5) / (size * scale)
            color = (0, 0, 0, 0)
            if inside_rounded_rect(x, y, 0.035, 0.035, 0.965, 0.965, 0.205):
                color = BRAND
                hx = (x - 0.47) / 0.31
                hy = -(y - 0.485) / 0.31
                if inside_heart(hx, hy):
                    color = CREAM
                # A small amber dot gives the mark a second, warm accent.
                if (x - 0.735) ** 2 + (y - 0.31) ** 2 <= 0.048 ** 2:
                    color = AMBER
            row.append(color)
        pixels.append(row)

    rows = []
    for y in range(size):
        row = bytearray()
        for x in range(size):
            a = r = g = b = 0
            for dy in range(scale):
                for dx in range(scale):
                    pr, pg, pb, pa = pixels[y * scale + dy][x * scale + dx]
                    r += pr * pa
                    g += pg * pa
                    b += pb * pa
                    a += pa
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

