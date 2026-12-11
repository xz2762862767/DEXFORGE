package com.antigem.dexforge;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;

/** Parses /proc/pid/maps and mirrors regions out of the target process. */
public final class DumpEngine {

    public static class Region {
        public long start;
        public long end;
        public long fileOffset;
        public String perms = "";
        public String path = "";

        public long size() { return end - start; }

        public String name() {
            if (path == null || path.length() == 0) return "[anon]";
            int slash = path.lastIndexOf('/');
            String base = slash >= 0 ? path.substring(slash + 1) : path;
            return base.length() > 34 ? base.substring(0, 33) + "…" : base;
        }

        public String pretty() {
            return String.format(Locale.US, "%08x-%08x %s %s", start, end, perms, name());
        }
    }

    private DumpEngine() {}

    public static List<Region> parseMaps(String maps) {
        List<Region> list = new ArrayList<Region>();
        if (maps == null) return list;
        String[] lines = maps.split("\n");
        for (String line : lines) {
            line = line.trim();
            if (line.length() < 20) continue;
            String[] p = line.split("\\s+", 6);
            if (p.length < 5) continue;
            int dash = p[0].indexOf('-');
            if (dash <= 0) continue;
            try {
                Region r = new Region();
                r.start = Long.parseLong(p[0].substring(0, dash), 16);
                r.end = Long.parseLong(p[0].substring(dash + 1), 16);
                r.perms = p[1];
                r.fileOffset = Long.parseLong(p[2], 16);
                r.path = p.length >= 6 ? p[5] : "";
                if (r.end > r.start) list.add(r);
            } catch (Throwable ignored) {}
        }
        return list;
    }

    public static boolean isDexLike(String path) {
        return isDexLike(path, true);
    }

    private static boolean isDexLike(String path, boolean deep) {
        if (path == null) return false;
        String p = path.toLowerCase(Locale.US);
        if (p.length() == 0) return false;
        if (p.startsWith("/system") || p.startsWith("/apex") || p.startsWith("/vendor")
                || p.startsWith("/product") || p.startsWith("/system_ext")) return false;
        if (p.endsWith(".so") || p.endsWith(".apk") || p.endsWith(".zip")) return false;
        if (p.contains("dalvik-dex") || p.contains("memfd") || p.endsWith(".dex")
                || p.contains("[anon:dalvik")) return true;
        if (deep && (p.endsWith(".vdex") || p.endsWith(".odex"))) return true;
        return false;
    }

    public static int countDexLike(List<Region> all) {
        int n = 0;
        for (Region r : all) {
            if (r.size() <= 160L * 1024 * 1024 && isDexLike(r.path)) n++;
        }
        return n;
    }

    public static List<Region> select(List<Region> all, boolean deep, long maxBytes) {
        List<Region> primary = new ArrayList<Region>();
        List<Region> secondary = new ArrayList<Region>();
        Set<String> seen = new HashSet<String>();
        for (Region r : all) {
            if (r.perms.length() < 1 || r.perms.charAt(0) != 'r') continue;
            long sz = r.size();
            if (sz < 4096 || sz > 96L * 1024 * 1024) continue;
            String p = r.path.toLowerCase(Locale.US);
            if (p.endsWith(".apk") || p.endsWith(".zip") || p.endsWith(".so")) continue;
            boolean named = isDexLike(p, deep);
            if (named) {
                String key = p + ":" + r.fileOffset;
                if (!seen.add(key)) continue;
                primary.add(r);
            } else if (deep && r.perms.charAt(0) == 'r' && !r.perms.startsWith("r-x")) {
                boolean anon = p.length() == 0 || p.startsWith("[anon:");
                if (anon && sz >= 64 * 1024 && sz <= 64L * 1024 * 1024) secondary.add(r);
            }
        }
        java.util.Collections.sort(primary, new java.util.Comparator<Region>() {
            @Override public int compare(Region a, Region b) {
                int sa = priority(a.path);
                int sb = priority(b.path);
                if (sa != sb) return sa < sb ? -1 : 1;
                return a.size() < b.size() ? -1 : (a.size() == b.size() ? 0 : 1);
            }
        });
        java.util.Collections.sort(secondary, new java.util.Comparator<Region>() {
            @Override public int compare(Region a, Region b) {
                return a.size() < b.size() ? -1 : (a.size() == b.size() ? 0 : 1);
            }
        });
        List<Region> out = new ArrayList<Region>();
        long total = 0;
        for (Region r : primary) {
            if (out.size() >= 160) break;
            if (total + r.size() > maxBytes) continue;
            out.add(r);
            total += r.size();
        }
        for (Region r : secondary) {
            if (out.size() >= 220) break;
            if (total + r.size() > maxBytes) continue;
            out.add(r);
            total += r.size();
        }
        java.util.Collections.sort(out, new java.util.Comparator<Region>() {
            @Override public int compare(Region a, Region b) {
                return a.start < b.start ? -1 : (a.start == b.start ? 0 : 1);
            }
        });
        List<Region> merged = new ArrayList<Region>();
        for (Region r : out) {
            if (!merged.isEmpty()) {
                Region last = merged.get(merged.size() - 1);
                if (last.end == r.start && last.path.equals(r.path)) {
                    last.end = r.end;
                    continue;
                }
            }
            Region c = new Region();
            c.start = r.start;
            c.end = r.end;
            c.fileOffset = r.fileOffset;
            c.perms = r.perms;
            c.path = r.path;
            merged.add(c);
        }
        return merged;
    }

    private static int priority(String path) {
        String p = path == null ? "" : path.toLowerCase(Locale.US);
        if (p.contains("dalvik-dex") || p.contains("memfd")) return 0;
        if (p.endsWith(".dex")) return 1;
        if (p.contains("dalvik")) return 2;
        if (p.endsWith(".vdex")) return 3;
        if (p.endsWith(".odex")) return 4;
        return 5;
    }

    /**
     * Mirror a batch of regions with one root shell invocation.
     * This avoids spawning su once per region even on devices where the
     * persistent shell is unavailable.
     */
    public static List<File> dumpBatch(int pid, List<Region> regions, File dir, int batchId) {
        List<File> outs = new ArrayList<File>();
        if (regions == null || regions.isEmpty()) return outs;
        dir.mkdirs();
        File script = new File(dir, "batch_" + pid + "_" + batchId + ".sh");
        StringBuilder sb = new StringBuilder("#!/system/bin/sh\n");
        for (int i = 0; i < regions.size(); i++) {
            Region r = regions.get(i);
            File out = new File(dir, "seg_" + pid + "_" + batchId + "_" + i + ".bin");
            outs.add(out);
            long block = (r.start % 65536 == 0) ? 65536 : 4096;
            long a = r.start & ~(block - 1);
            long e = (r.end + block - 1) & ~(block - 1);
            long blocks = (e - a) / block;
            sb.append("dd if=/proc/").append(pid).append("/mem of=")
                    .append(RootShell.quote(out.getAbsolutePath()))
                    .append(" bs=").append(block).append(" skip=").append(a / block)
                    .append(" count=").append(blocks).append(" 2>/dev/null\n");
            sb.append("chmod 644 ").append(RootShell.quote(out.getAbsolutePath()))
                    .append(" 2>/dev/null\n");
        }
        try {
            java.io.FileOutputStream fos = new java.io.FileOutputStream(script);
            fos.write(sb.toString().getBytes("UTF-8"));
            fos.close();
            RootShell.exec("sh " + RootShell.quote(script.getAbsolutePath()), 300);
        } catch (Throwable ignored) {
        }
        script.delete();
        return outs;
    }

    public static boolean dumpRegion(int pid, Region r, File out) {
        long block = (r.start % 65536 == 0) ? 65536 : 4096;
        long a = r.start & ~(block - 1);
        long e = (r.end + block - 1) & ~(block - 1);
        long blocks = (e - a) / block;
        String q = RootShell.quote(out.getAbsolutePath());
        String cmd = "dd if=/proc/" + pid + "/mem of=" + q + " bs=" + block
                + " skip=" + (a / block) + " count=" + blocks + " 2>/dev/null; chmod 644 " + q;
        RootShell.exec(cmd, 180);
        if (!out.exists() || out.length() < 4096) {
            // fall back to page sized blocks for odd mappings
            block = 4096;
            a = r.start & ~(block - 1);
            e = (r.end + block - 1) & ~(block - 1);
            blocks = (e - a) / block;
            cmd = "dd if=/proc/" + pid + "/mem of=" + q + " bs=" + block
                    + " skip=" + (a / block) + " count=" + blocks + " 2>/dev/null; chmod 644 " + q;
            RootShell.exec(cmd, 180);
        }
        if ((!out.exists() || out.length() < 4096) && r.path.startsWith("/")) {
            // file backed mapping: copy straight from the backing file
            block = 64 * 1024;
            a = r.fileOffset & ~(block - 1);
            long delta = r.fileOffset - a;
            long want = (r.end - r.start + delta + block - 1) / block;
            cmd = "dd if=" + RootShell.quote(r.path) + " of=" + q + " bs=" + block
                    + " skip=" + (a / block) + " count=" + want + " 2>/dev/null; chmod 644 " + q;
            RootShell.exec(cmd, 180);
        }
        return out.exists() && out.length() > 0;
    }
}
