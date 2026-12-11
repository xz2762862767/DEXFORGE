#!/usr/bin/env python3
# DEXFORGE icon v5: a fractured "D" monogram releasing a DEX gem.
import zlib, struct, os, math

SS = 3

def write_png(path, w, h, rgba):
    raw = b"".join(b"\x00" + bytes(rgba[y*w*4:(y+1)*w*4]) for y in range(h))
    def chunk(t, d):
        c = struct.pack(">I", len(d)) + t + d
        return c + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)
    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    open(path, "wb").write(png)

def lerp(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))

def inside_round_rect(x, y, r=0.22):
    if x < 0 or x > 1 or y < 0 or y > 1:
        return False
    if x < r and y < r:
        return (x - r) ** 2 + (y - r) ** 2 <= r * r
    if x > 1 - r and y < r:
        return (x - (1 - r)) ** 2 + (y - r) ** 2 <= r * r
    if x < r and y > 1 - r:
        return (x - r) ** 2 + (y - (1 - r)) ** 2 <= r * r
    if x > 1 - r and y > 1 - r:
        return (x - (1 - r)) ** 2 + (y - (1 - r)) ** 2 <= r * r
    return True

def in_outer_d(x, y, o):
    # bold vertical stem + right half of an ellipse (the bowl)
    if 0.255 <= x <= 0.405 and 0.215 <= y <= 0.785:
        return True
    if x >= 0.405 and ((x - 0.405) / o[0]) ** 2 + ((y - 0.5) / o[1]) ** 2 <= 1:
        return True
    return False

def in_hole_d(x, y, h):
    if x >= 0.385 and ((x - 0.385) / h[0]) ** 2 + ((y - 0.5) / h[1]) ** 2 <= 1:
        return True
    return False

def near_crack(x, y):
    ax, ay = 0.52, 0.72
    bx, by = 0.86, 0.45
    dx, dy = bx - ax, by - ay
    L = dx * dx + dy * dy
    t = max(0.0, min(1.0, ((x - ax) * dx + (y - ay) * dy) / L))
    px, py = ax + t * dx, ay + t * dy
    return math.hypot(x - px, y - py) < 0.030

def render(n, transparent=False, rounded=True, zoom=1.0, with_art=True):
    W = n * SS
    buf = bytearray(W * W * 4)
    top = (18, 14, 44)
    bottom = (5, 8, 18)
    glow = (34, 211, 238)

    for iy in range(W):
        ny = (iy + 0.5) / W
        base = lerp(top, bottom, ny)
        for ix in range(W):
            nx = (ix + 0.5) / W
            if transparent:
                col = (0, 0, 0, 0)
            elif rounded and not inside_round_rect(nx, ny):
                col = (0, 0, 0, 0)
            else:
                d = math.hypot(nx - 0.72, ny - 0.70)
                a = max(0.0, 1.0 - d / 0.52) ** 2 * 0.52
                rgb = lerp(base, glow, a)
                col = (rgb[0], rgb[1], rgb[2], 255)
            o = (iy * W + ix) * 4
            buf[o:o+4] = bytes(col)

    def T(p):
        return (0.5 + (p[0] - 0.5) / zoom, 0.5 + (p[1] - 0.5) / zoom)

    def put(ix, iy, c):
        if 0 <= ix < W and 0 <= iy < W:
            o = (iy * W + ix) * 4
            buf[o:o+4] = bytes(c)

    if with_art:
        for iy in range(W):
            ny = (iy + 0.5) / W
            for ix in range(W):
                nx = (ix + 0.5) / W
                zx = 0.5 + (nx - 0.5) / zoom
                zy = 0.5 + (ny - 0.5) / zoom
                if in_outer_d(zx, zy, (0.335, 0.285)) and not in_hole_d(zx, zy, (0.215, 0.170)):
                    if not near_crack(zx, zy):
                        put(ix, iy, (238, 244, 255, 255))

        # DEX gem escaping through the fracture
        cx, cy, d = 0.792, 0.742, 0.086
        zc = T((cx, cy))
        dd = d / zoom
        for iy in range(W):
            yy = (iy + 0.5) / W
            for ix in range(W):
                xx = (ix + 0.5) / W
                if abs(xx - zc[0]) + abs(yy - zc[1]) <= dd:
                    t = (yy - (zc[1] - dd)) / (2 * dd)
                    t = max(0.0, min(1.0, t))
                    rgb = lerp((103, 232, 249), (34, 197, 94), t)
                    put(ix, iy, (rgb[0], rgb[1], rgb[2], 255))
        # gem facet
        ax, ay = T((cx - 0.052, cy - 0.020))
        bx, by = T((cx, cy - d))
        gx, gy = T((cx + 0.052, cy - 0.020))
        for k in range(30):
            t = k / 29.0
            x = ax + (bx - ax) * t
            y = ay + (by - ay) * t
            for oy in (-1, 0, 1):
                for ox in (-1, 0, 1):
                    px = int(x * W) + ox
                    py = int(y * W) + oy
                    if 0 <= px < W and 0 <= py < W:
                        put(px, py, (255, 255, 255, 230))
            x = bx + (gx - bx) * t
            y = by + (gy - by) * t
            for oy in (-1, 0, 1):
                for ox in (-1, 0, 1):
                    px = int(x * W) + ox
                    py = int(y * W) + oy
                    if 0 <= px < W and 0 <= py < W:
                        put(px, py, (255, 255, 255, 230))

    out = bytearray(n * n * 4)
    k = SS * SS
    for y in range(n):
        for x in range(n):
            r = g = b = a = 0
            for sy in range(SS):
                for sx in range(SS):
                    i = ((y*SS + sy) * W + (x*SS + sx)) * 4
                    r += buf[i]; g += buf[i+1]; b += buf[i+2]; a += buf[i+3]
            o = (y*n + x) * 4
            out[o:o+4] = bytes((r//k, g//k, b//k, a//k))
    return out

base = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
master = render(256, rounded=True)
sizes = {"mipmap-mdpi": 48, "mipmap-hdpi": 72, "mipmap-xhdpi": 96,
         "mipmap-xxhdpi": 144, "mipmap-xxxhdpi": 192}
for d, s in sizes.items():
    px = bytearray(s*s*4)
    for y in range(s):
        for x in range(s):
            i = ((y*256//s)*256 + (x*256//s))*4
            o = (y*s + x)*4
            px[o:o+4] = master[i:i+4]
    write_png(os.path.join(base, "res", d, "ic_launcher.png"), s, s, px)

write_png(os.path.join(base, "icon-1024.png"), 256, 256, master)

fg = render(432, transparent=True, rounded=False, zoom=0.90)
write_png(os.path.join(base, "res", "drawable-nodpi", "ic_foreground.png"), 432, 432, fg)

def render_bg(n):
    W = n * SS
    buf = bytearray(W * W * 4)
    top = (18, 14, 44)
    bottom = (5, 8, 18)
    glow = (34, 211, 238)
    for iy in range(W):
        ny = (iy + 0.5) / W
        basec = lerp(top, bottom, ny)
        for ix in range(W):
            nx = (ix + 0.5) / W
            d = math.hypot(nx - 0.72, ny - 0.70)
            a = max(0.0, 1.0 - d / 0.52) ** 2 * 0.52
            rgb = lerp(basec, glow, a)
            o = (iy * W + ix) * 4
            buf[o:o+4] = bytes((rgb[0], rgb[1], rgb[2], 255))
    out = bytearray(n * n * 4)
    k = SS * SS
    for y in range(n):
        for x in range(n):
            r = g = b = 0
            for sy in range(SS):
                for sx in range(SS):
                    i = ((y*SS + sy) * W + (x*SS + sx)) * 4
                    r += buf[i]; g += buf[i+1]; b += buf[i+2]
            o = (y*n + x) * 4
            out[o:o+4] = bytes((r//k, g//k, b//k, 255))
    return out

write_png(os.path.join(base, "res", "drawable-nodpi", "ic_bg.png"), 432, 432, render_bg(432))
print("icons written")
