#!/usr/bin/env python3
# DEXFORGE launcher icon: cracked hexagon (shell) with a released shard.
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

def hexagon(cx, cy, r):
    pts = []
    for i in range(6):
        a = math.radians(90 + i * 60)
        pts.append((cx + r * math.cos(a), cy - r * math.sin(a)))
    return pts

def in_poly(x, y, verts):
    inside = False
    j = len(verts) - 1
    for i in range(len(verts)):
        xi, yi = verts[i]
        xj, yj = verts[j]
        if ((yi > y) != (yj > y)) and (x < (xj - xi) * (y - yi) / (yj - yi + 1e-12) + xi):
            inside = not inside
        j = i
    return inside

def seg_dist(px, py, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay
    L = dx*dx + dy*dy
    if L == 0:
        return math.hypot(px-ax, py-ay)
    t = max(0.0, min(1.0, ((px-ax)*dx + (py-ay)*dy) / L))
    return math.hypot(px - (ax + t*dx), py - (ay + t*dy))

def render(n, transparent=False, zoom=1.0):
    W = n * SS
    bg = (0, 0, 0, 0) if transparent else (7, 7, 7, 255)
    fg = (255, 255, 255, 255)
    buf = bytearray(bg * (W * W))

    outer = hexagon(0.5, 0.5, 0.300)
    inner = hexagon(0.5, 0.5, 0.252)
    crack = [(0.500, 0.150), (0.462, 0.330), (0.538, 0.470),
             (0.452, 0.630), (0.522, 0.800), (0.500, 0.870)]
    band = 0.026

    for y in range(W):
        ny = (y + 0.5) / W
        base = y * W * 4
        for x in range(W):
            nx = (x + 0.5) / W
            zx = 0.5 + (nx - 0.5) / zoom
            zy = 0.5 + (ny - 0.5) / zoom
            on = False

            # right half of the shell is displaced: it has been broken open
            sx, sy = zx, zy
            if zx > 0.5:
                sx = zx - 0.044
                sy = zy - 0.020

            if in_poly(sx, sy, outer) and not in_poly(sx, sy, inner):
                on = True

            # cut the crack out of the ring
            if on:
                for i in range(len(crack) - 1):
                    if seg_dist(zx, zy, crack[i][0], crack[i][1],
                                crack[i+1][0], crack[i+1][1]) < band:
                        on = False
                        break

            if on:
                buf[base + x*4:base + x*4+4] = bytes(fg)

    out = bytearray(n * n * 4)
    k = SS * SS
    for y in range(n):
        for x in range(n):
            r = g = b = a = 0
            for sy in range(SS):
                for sx in range(SS):
                    i = ((y*SS + sy) * W + (x*SS + sx)) * 4
                    r += buf[i]; g += buf[i+1]; b += buf[i+2]; a += buf[i+3]
            o = (y*n + x)*4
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
