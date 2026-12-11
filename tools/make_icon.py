#!/usr/bin/env python3
# DEXFORGE icon v3: a glowing DEX gem rising out of an opened crate, in color.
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

def inside_round_rect(x, y, r):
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

def render(n, transparent_bg=False, rounded=True, zoom=1.0, with_art=True):
    W = n * SS
    buf = bytearray(W * W * 4)
    top = (24, 30, 72)
    bottom = (8, 10, 22)
    glow = (34, 211, 238)

    for iy in range(W):
        ny = (iy + 0.5) / W
        base = lerp(top, bottom, ny)
        for ix in range(W):
            nx = (ix + 0.5) / W
            if transparent_bg:
                col = (top[0], top[1], top[2], 0)
            else:
                if rounded and not inside_round_rect(nx, ny, 0.22):
                    col = (0, 0, 0, 0)
                else:
                    # radial glow behind the gem
                    d = math.hypot(nx - 0.5, ny - 0.21)
                    a = max(0.0, 1.0 - d / 0.46) ** 2 * 0.55
                    rgb = lerp(base, glow, a)
                    col = (rgb[0], rgb[1], rgb[2], 255)
            o = (iy * W + ix) * 4
            buf[o:o+4] = bytes(col)

    def T(p):
        return (0.5 + (p[0] - 0.5) / zoom, 0.5 + (p[1] - 0.5) / zoom)

    def put(ix, iy, color):
        if 0 <= ix < W and 0 <= iy < W:
            o = (iy * W + ix) * 4
            buf[o:o+4] = bytes(color)

    def seg(a, b, t, color=(245, 248, 255, 255)):
        x1, y1 = T(a)
        x2, y2 = T(b)
        t = t / zoom
        dx, dy = x2 - x1, y2 - y1
        L = math.hypot(dx, dy)
        steps = int(L * W * 2) + 1
        for k in range(steps + 1):
            x = x1 + dx * k / steps
            y = y1 + dy * k / steps
            r = t / 2
            for iy in range(int((y - r) * W), int((y + r) * W) + 1):
                for ix in range(int((x - r) * W), int((x + r) * W) + 1):
                    if ((ix + 0.5) / W - x) ** 2 + ((iy + 0.5) / W - y) ** 2 <= r * r:
                        put(ix, iy, color)

    def diamond(cx, cy, d, color_fn):
        c = T((cx, cy))
        d = d / zoom
        for iy in range(W):
            yy = (iy + 0.5) / W
            for ix in range(W):
                xx = (ix + 0.5) / W
                if abs(xx - c[0]) + abs(yy - c[1]) <= d:
                    put(ix, iy, color_fn(xx, yy))

    L = (0.26, 0.50)
    B = (0.50, 0.38)
    R = (0.74, 0.50)
    F = (0.50, 0.62)
    FL = (0.26, 0.74)
    FB = (0.50, 0.86)
    FR = (0.74, 0.74)

    if not with_art:
        art_done = True
    for a, b in ([] if not with_art else [(L, B), (B, R), (R, F), (F, L),
                 (L, FL), (R, FR), (F, FB), (FL, FB), (FB, FR)]):
        seg(a, b, 0.032)

    # gem gradient: cyan at the top, emerald at the bottom
    def gem_color(x, y):
        t = (y - 0.07) / 0.22
        t = max(0.0, min(1.0, t))
        rgb = lerp((103, 232, 249), (34, 197, 94), t)
        return (rgb[0], rgb[1], rgb[2], 255)

    if with_art:
        diamond(0.50, 0.175, 0.100, gem_color)
    # top facet highlight
    if with_art:
        seg((0.435, 0.145), (0.50, 0.075), 0.012, (255, 255, 255, 235))
        seg((0.50, 0.075), (0.565, 0.145), 0.012, (255, 255, 255, 235))
        # small sparkles
        seg((0.335, 0.155), (0.335, 0.185), 0.010, (253, 230, 138, 235))
        seg((0.320, 0.170), (0.350, 0.170), 0.010, (253, 230, 138, 235))
        seg((0.665, 0.245), (0.665, 0.270), 0.009, (253, 230, 138, 210))
        seg((0.652, 0.257), (0.678, 0.257), 0.009, (253, 230, 138, 210))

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

def downscale(src, s, src_size):
    px = bytearray(s*s*4)
    for y in range(s):
        for x in range(s):
            i = ((y*src_size//s)*src_size + (x*src_size//s))*4
            o = (y*s + x)*4
            px[o:o+4] = src[i:i+4]
    return px

base = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
master = render(256, transparent_bg=False, rounded=True)
sizes = {"mipmap-mdpi": 48, "mipmap-hdpi": 72, "mipmap-xhdpi": 96,
         "mipmap-xxhdpi": 144, "mipmap-xxxhdpi": 192}
for d, s in sizes.items():
    write_png(os.path.join(base, "res", d, "ic_launcher.png"), s, s, downscale(master, s, 256))

write_png(os.path.join(base, "icon-1024.png"), 256, 256, master)

# adaptive icon layers
bg = render(432, transparent_bg=False, rounded=False, with_art=False)
fg = render(432, transparent_bg=True, rounded=False, zoom=0.90)
write_png(os.path.join(base, "res", "drawable-nodpi", "ic_bg.png"), 432, 432, bg)
write_png(os.path.join(base, "res", "drawable-nodpi", "ic_foreground.png"), 432, 432, fg)
print("icons written")
