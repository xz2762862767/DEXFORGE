#!/usr/bin/env python3
# DEXFORGE icon: an isometric crate opening up, with a DEX gem floating out.
import zlib, struct, os, math

SS = 4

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

def render(n, transparent=False, zoom=1.0):
    W = n * SS
    bg = (0, 0, 0, 0) if transparent else (7, 7, 7, 255)
    buf = bytearray(bytes(bg) * (W * W))
    fg = (255, 255, 255, 255)

    def put(ix, iy):
        if 0 <= ix < W and 0 <= iy < W:
            i = (iy * W + ix) * 4
            buf[i:i+4] = bytes(fg)

    def T(p):
        return (0.5 + (p[0] - 0.5) / zoom, 0.5 + (p[1] - 0.5) / zoom)

    def seg(a, b, t):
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
                        put(ix, iy)

    def diamond(cx, cy, d):
        c = T((cx, cy))
        d = d / zoom
        for iy in range(W):
            yy = (iy + 0.5) / W
            for ix in range(W):
                xx = (ix + 0.5) / W
                if abs(xx - c[0]) + abs(yy - c[1]) <= d:
                    put(ix, iy)

    # isometric crate: open top rhombus + four walls + front centre edge
    L = (0.26, 0.50)
    B = (0.50, 0.38)
    R = (0.74, 0.50)
    F = (0.50, 0.62)
    FL = (0.26, 0.74)
    FB = (0.50, 0.86)
    FR = (0.74, 0.74)

    t = 0.030
    for a, b in [(L, B), (B, R), (R, F), (F, L),
                 (L, FL), (R, FR), (F, FB), (FL, FB), (FB, FR)]:
        seg(a, b, t)

    # DEX gem rising out of the crate
    diamond(0.50, 0.175, 0.092)
    seg((0.445, 0.300), (0.445, 0.348), 0.013)
    seg((0.555, 0.300), (0.555, 0.348), 0.013)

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
master = render(192)
sizes = {"mipmap-mdpi": 48, "mipmap-hdpi": 72, "mipmap-xhdpi": 96,
         "mipmap-xxhdpi": 144, "mipmap-xxxhdpi": 192}
for d, s in sizes.items():
    if s == 192:
        px = master
    else:
        px = bytearray(s*s*4)
        for y in range(s):
            for x in range(s):
                i = ((y*192//s)*192 + (x*192//s))*4
                o = (y*s + x)*4
                px[o:o+4] = master[i:i+4]
    write_png(os.path.join(base, "res", d, "ic_launcher.png"), s, s, px)

write_png(os.path.join(base, "icon-1024.png"), 192, 192, master)
fg = render(432, True, 0.90)
write_png(os.path.join(base, "res", "drawable-nodpi", "ic_foreground.png"), 432, 432, fg)
print("icons written")
