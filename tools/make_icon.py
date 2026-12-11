#!/usr/bin/env python3
# DEXFORGE icon v4: a solid 3D crate opening, with a glowing DEX gem rising out.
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

def render(n, transparent=False, rounded=True, zoom=1.0):
    W = n * SS
    buf = bytearray(W * W * 4)
    top = (12, 17, 44)
    bottom = (5, 7, 16)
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
                d = math.hypot(nx - 0.5, (ny - 0.30) * 1.15)
                a = max(0.0, 1.0 - d / 0.50) ** 2 * 0.50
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

    def poly(verts, c_top, c_bottom):
        vv = [T(p) for p in verts]
        ys = [p[1] for p in vv]
        y0 = int(max(0, min(ys)) * W)
        y1 = int(min(1, max(ys)) * W) + 1
        for iy in range(y0, y1):
            yy = (iy + 0.5) / W
            t = max(0.0, min(1.0, (yy - 0.28) / 0.62))
            rgb = lerp(c_top, c_bottom, t)
            for ix in range(W):
                xx = (ix + 0.5) / W
                if in_poly(xx, yy, vv):
                    put(ix, iy, (rgb[0], rgb[1], rgb[2], 255))

    def seg(a, b, t, c=(236, 243, 255, 255)):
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
                        put(ix, iy, c)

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

    # open top: dark cavity with a soft teal energy glow
    vv = [T(p) for p in [L, B, R, F]]
    ys = [p[1] for p in vv]
    for iy in range(int(max(0, min(ys)) * W), int(min(1, max(ys)) * W) + 1):
        yy = (iy + 0.5) / W
        for ix in range(W):
            xx = (ix + 0.5) / W
            if in_poly(xx, yy, vv):
                d = math.hypot(xx - 0.5, yy - 0.52)
                a = max(0.0, 1.0 - d / 0.24) ** 2 * 0.55
                rgb = lerp((3, 6, 14), (30, 150, 145), a)
                put(ix, iy, (rgb[0], rgb[1], rgb[2], 255))

    # front faces
    poly([L, F, FB, FL], (42, 54, 92), (17, 23, 43))
    poly([F, R, FR, FB], (31, 41, 72), (12, 17, 32))

    # steel edges
    for a, b in [(L, B), (B, R), (R, F), (F, L),
                 (L, FL), (R, FR), (F, FB), (FL, FB), (FB, FR)]:
        seg(a, b, 0.040)

    # DEX gem with a cool cyan -> emerald gradient
    def gem_color(x, y):
        t = (y - 0.06) / 0.20
        t = max(0.0, min(1.0, t))
        rgb = lerp((103, 232, 249), (34, 197, 94), t)
        return (rgb[0], rgb[1], rgb[2], 255)

    diamond(0.50, 0.165, 0.100, gem_color)
    seg((0.438, 0.135), (0.50, 0.065), 0.010, (255, 255, 255, 240))
    seg((0.50, 0.065), (0.562, 0.135), 0.010, (255, 255, 255, 240))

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

def render_bg(n):
    W = n * SS
    buf = bytearray(W * W * 4)
    top = (12, 17, 44)
    bottom = (5, 7, 16)
    glow = (34, 211, 238)
    for iy in range(W):
        ny = (iy + 0.5) / W
        basec = lerp(top, bottom, ny)
        for ix in range(W):
            nx = (ix + 0.5) / W
            d = math.hypot(nx - 0.5, (ny - 0.30) * 1.15)
            a = max(0.0, 1.0 - d / 0.50) ** 2 * 0.50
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

fg = render(432, transparent=True, rounded=False, zoom=0.90)
write_png(os.path.join(base, "res", "drawable-nodpi", "ic_bg.png"), 432, 432, render_bg(432))
write_png(os.path.join(base, "res", "drawable-nodpi", "ic_foreground.png"), 432, 432, fg)
print("icons written")
