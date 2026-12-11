package com.antigem.dexforge;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Orchestrates the whole unpack pipeline. Runs on a background thread. */
public final class Runner {

    private static Process fridaSession;

    public static class Result {
        public String pkg = "";
        public String label = "";
        public String engine = "";
        public String apkPath = "";
        public String outDir = "";
        public String destDir = "";
        public PackerDetector.Result packer;
        public final List<DexCarver.Dex> dexes = new ArrayList<DexCarver.Dex>();
        public final List<String> libs = new ArrayList<String>();
        public int pids;
        public int regions;
        public int cdex;
        public long scannedBytes;
        public long started;
        public long finished;
        public String error = "";
        public boolean root;
        public boolean exported;

        public long totalBytes() {
            long n = 0;
            for (DexCarver.Dex d : dexes) n += d.size;
            return n;
        }

        public String prettyTotal() {
            long n = totalBytes();
            if (n >= 1024L * 1024 * 1024) return String.format(Locale.US, "%.2f GB", n / 1073741824.0);
            if (n >= 1024 * 1024) return String.format(Locale.US, "%.1f MB", n / 1048576.0);
            return (n / 1024) + " KB";
        }

        public String prettyDuration() {
            long ms = Math.max(0, finished - started);
            long s = ms / 1000;
            return s >= 60 ? (s / 60) + "m " + (s % 60) + "s" : s + "s";
        }
    }

    private Runner() {}

    public static Result execute(Context ctx, Target target, EngineType type) {
        long t0 = System.currentTimeMillis();
        Result r = new Result();
        r.started = t0;
        r.pkg = target.pkg;
        r.label = target.label;
        r.engine = type.title;

        final Prefs prefs = Prefs.get(ctx);
        LogBus.raw("════════════════════════════════════");
        LogBus.info("目标  " + target.label + "  (" + target.pkg + ")");
        LogBus.info("引擎  " + type.title + "  [" + type.code + "]");

        if (type.root && !RootShell.isRoot()) {
            LogBus.err("ROOT 权限不可用，无法读取目标进程内存");
            r.error = "ROOT 未授权";
            r.finished = System.currentTimeMillis();
            return r;
        }
        r.root = true;

        String apkPath = Shell.pmPath(target.pkg);
        r.apkPath = apkPath;
        if (apkPath.length() == 0) {
            LogBus.warn("无法解析 APK 路径（应用可能已卸载）");
        }

        PackerDetector.Result pack = PackerDetector.detect(ctx, target.pkg, apkPath);
        r.packer = pack;
        if (pack.detected) {
            LogBus.warn("加固识别  " + pack.name + "  ·  " + pack.category + "  ·  "
                    + pack.confidence + "%" + (pack.custom ? "  ·  自研壳" : ""));
            if (pack.hits.size() > 0) {
                LogBus.info("命中特征  " + Ui.join(pack.hits.toArray(new String[0]), ", "));
            }
            if (pack.evidence.size() > 0) {
                LogBus.info("检测依据  " + Ui.join(pack.evidence.toArray(new String[0]), " · "));
            }
        } else {
            LogBus.info("加固识别  " + pack.name + "，按未加固流程处理");
        }

        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File outDir = new File(ctx.getFilesDir(), "out/" + safeDir(target.pkg) + "/" + stamp);
        outDir.mkdirs();
        r.outDir = outDir.getAbsolutePath();

        final DexCarver.Sink sink = new DexCarver.Sink(outDir);
        final DexCarver.Log log = new DexCarver.Log() {
            @Override public void line(String s) { LogBus.raw(s); }
        };
        final ProcessUtil.Log plog = new ProcessUtil.Log() {
            @Override public void line(String s) { LogBus.raw(s); }
        };

        try {
            if (type == EngineType.AUTO) {
                auto(ctx, target, pack, prefs, sink, r, log, plog);
            } else if (type == EngineType.MAP) {
                List<Integer> ids = ProcessUtil.launch(target.pkg, prefs.strongMode() ? (pack != null && pack.antiDebug ? 120 : 500) : 0, plog);
                if (!ids.isEmpty()) captureRounds(ctx, target.pkg, false, prefs, sink, r, log, pack != null && pack.antiDebug ? 1 : 0);
            } else if (type == EngineType.DEEP) {
                List<Integer> ids = ProcessUtil.launch(target.pkg, prefs.strongMode() ? (pack != null && pack.antiDebug ? 120 : 500) : 0, plog);
                if (!ids.isEmpty()) captureRounds(ctx, target.pkg, true, prefs, sink, r, log, pack != null && pack.antiDebug ? 1 : 0);
            } else if (type == EngineType.FILES) {
                extractFiles(ctx, target.pkg, sink, log);
            } else if (type == EngineType.VDEX) {
                extractVdex(ctx, apkPath, sink, log);
            } else if (type == EngineType.APK) {
                extractApk(ctx, target.pkg, apkPath, sink, log);
            } else if (type == EngineType.SO) {
                dumpLibs(ctx, target, prefs, r, log, plog);
            } else if (type == EngineType.FRIDA) {
                frida(ctx, target, prefs, sink, r, log, plog);
            }
        } catch (Throwable e) {
            LogBus.err("运行异常: " + e);
            r.error = "运行异常: " + e.getMessage();
        }

        finalizeDexes(sink);
        r.dexes.addAll(sink.items);
        r.cdex = sink.cdex;
        r.scannedBytes = sink.scanned;

        writeReport(ctx, r, stamp);
        export(ctx, r, prefs, stamp);

        r.finished = System.currentTimeMillis();
        LogBus.raw("────────────────────────────────────");
        if (r.dexes.isEmpty()) {
            LogBus.err("未提取到 DEX · 建议改用「深度内存扫描」或核对加固厂商");
        } else {
            LogBus.ok("完成 · " + r.dexes.size() + " 个 DEX · " + r.prettyTotal()
                    + " · 用时 " + r.prettyDuration());
            if (r.destDir.length() > 0) LogBus.info("输出  " + r.destDir);
        }
        LogBus.raw("════════════════════════════════════");
        return r;
    }

    /* ------------------------------------------------------------------ */
    /* strategies                                                          */
    /* ------------------------------------------------------------------ */

    private static void auto(Context ctx, Target t, PackerDetector.Result pack, Prefs p,
                             DexCarver.Sink sink, Result r, DexCarver.Log log, ProcessUtil.Log plog) {
        boolean packed = pack != null && pack.detected;
        if (!packed) {
            LogBus.info("未命中加固指纹，先做静态提取");
            extractApk(ctx, t.pkg, r.apkPath, sink, log);
            if (sink.isEmpty()) extractVdex(ctx, r.apkPath, sink, log);

            int classes = 0;
            for (DexCarver.Dex d : sink.items) classes += d.classes;
            long apkSize = new File(r.apkPath).length();
            boolean suspicious = pack != null && pack.score >= 25;
            boolean stubLike = !sink.isEmpty() && classes > 0 && classes < 200 && apkSize > 1024 * 1024;
            if (!sink.isEmpty() && !suspicious && !stubLike) return;
            if (sink.isEmpty()) {
                LogBus.warn("静态提取为空，转入内存引擎");
            } else {
                LogBus.warn("静态结果可疑（可见类 " + classes + " 个），继续内存扫描");
            }
        }

        int initial = p.strongMode() ? ((pack != null && pack.antiDebug) ? 120 : 500) : 0;
        List<Integer> ids = ProcessUtil.launch(t.pkg, initial, plog);
        if (ids.isEmpty()) {
            extractApk(ctx, t.pkg, r.apkPath, sink, log);
            return;
        }
        r.pids = ids.size();
        if (pack != null && pack.antiDebug) {
            LogBus.warn("检测到反调试 / ROOT 检测特征，自动使用脉冲捕获；如仍失败请用 Magisk 隐藏目标");
        }
        int extraRounds = (pack != null && pack.antiDebug) ? 1 : 0;
        if (extraRounds > 0) LogBus.warn("检测到反调试特征，追加捕获轮次");
        captureRounds(ctx, t.pkg, false, p, sink, r, log, extraRounds);

        boolean needDeep = sink.isEmpty()
                || (packed && pack != null && pack.sig != null && pack.sig.preferDeep)
                || (pack != null && pack.antiDebug && sink.items.size() < 2);
        if (needDeep) {
            if (sink.isEmpty()) LogBus.warn("映射扫描为空，进入深度内存扫描");
            else LogBus.info("该企业壳推荐深度扫描，补齐隐藏 DEX");
            captureRounds(ctx, t.pkg, true, p, sink, r, log, extraRounds);
        }
        if (sink.isEmpty() || (packed && sink.items.size() < 3)) {
            if (sink.isEmpty()) LogBus.warn("深度扫描为空，扫描应用私有目录");
            else LogBus.info("补充扫描私有目录，查找壳落盘的额外 DEX");
            extractFiles(ctx, t.pkg, sink, log);
        }
        if (sink.isEmpty()) {
            LogBus.warn("私有目录无产出，尝试 VDEX / OAT");
            extractVdex(ctx, r.apkPath, sink, log);
        }
        if (sink.isEmpty()) {
            LogBus.warn("VDEX 无产出，回退 APK 静态提取");
            extractApk(ctx, t.pkg, r.apkPath, sink, log);
        }
    }

    /**
     * Multi-round capture: freeze short, mirror regions, resume, wait, repeat.
     * This catches DEX that is decrypted late and survives shells that wipe memory
     * or kill the process when they detect debugging.
     */
    private static void captureRounds(Context ctx, String pkg, boolean deep, Prefs p,
                                      DexCarver.Sink sink, Result r, DexCarver.Log log,
                                      int extraRounds) {
        int baseRounds = p.strongMode() ? Math.max(1, Math.min(6, p.captureRounds())) : 2;
        baseRounds += extraRounds;
        int gap = Math.max(200, Math.min(3000, p.captureGapMs()));
        if (extraRounds > 0) {
            // anti-debug shells: pulse faster and freeze more often
            baseRounds = Math.max(baseRounds, 4);
            gap = Math.min(gap, 350);
            LogBus.warn("反调试模式：短间隔脉冲捕获（" + baseRounds + " 轮 / " + gap + "ms）");
        }
        long budget = deep
                ? (p.strongMode() ? Math.max(8, p.waitSeconds()) * 1000L : 5000L)
                : (p.strongMode() ? Math.min(5000L, Math.max(3000L, p.waitSeconds() * 350L)) : 2500L);
        long deadline = System.currentTimeMillis() + budget;
        boolean relaunched = false;
        int round = 1;
        while (round <= 16) {
            List<Integer> ids = ProcessUtil.pids(pkg);
            if (ids.isEmpty()) {
                if (!relaunched) {
                    relaunched = true;
                    LogBus.warn("目标进程已退出，重新启动一次以抢占解密窗口");
                    ProcessUtil.launch(pkg, 350, new ProcessUtil.Log() {
                        @Override public void line(String s) { LogBus.raw(s); }
                    });
                    round++;
                    continue;
                }
                LogBus.warn("目标进程已退出（反调试 / ROOT 检测）· 可在设置用 Magisk 隐藏目标后重试");
                break;
            }
            r.pids = Math.max(r.pids, ids.size());
            int before = sink.items.size();
            scanPids(ctx, ids, deep, p, sink, r, log, round > 1);
            int added = sink.items.size() - before;
            LogBus.info("捕获轮次 " + round + " · 新增 " + added + " · 累计 " + sink.items.size());
            boolean enough = round >= baseRounds && !sink.isEmpty();
            boolean timeout = System.currentTimeMillis() >= deadline;
            if (enough || timeout) break;
            round++;
            try { Thread.sleep(gap); } catch (InterruptedException ignored) {}
        }
        if (sink.isEmpty()) {
            LogBus.warn("多轮捕获仍未取到 DEX · 检查 ROOT 隐藏 / 提高等待时间 / 改用深度扫描");
        }
    }

    private static void scanPids(Context ctx, List<Integer> ids, boolean deep, Prefs p,
                                 DexCarver.Sink sink, Result r, DexCarver.Log log,
                                 boolean anonOnly) {
        if (ids == null || ids.isEmpty()) {
            LogBus.err("目标进程不存在，无法扫描内存");
            return;
        }
        long maxBytes = Math.max(64, p.maxScanMb()) * 1024L * 1024L;
        for (int pid : ids) {
            if (sink.items.size() >= 120) break;
            String maps = ProcessUtil.maps(pid);
            List<DumpEngine.Region> all = DumpEngine.parseMaps(maps);
            List<DumpEngine.Region> sel = DumpEngine.select(all, deep, maxBytes);
            if (anonOnly) {
                List<DumpEngine.Region> filtered = new ArrayList<DumpEngine.Region>();
                for (DumpEngine.Region rr : sel) {
                    String pp = rr.path.toLowerCase(Locale.US);
                    if (pp.length() == 0 || pp.contains("dalvik") || pp.contains("memfd")) {
                        filtered.add(rr);
                    }
                }
                sel = filtered;
            }
            r.regions += sel.size();
            LogBus.info("pid " + pid + " · 内存段 " + all.size() + " · 候选 " + sel.size()
                    + " · 上限 " + (maxBytes / 1048576) + "MB" + (deep ? " · DEEP" : ""));
            if (sel.isEmpty()) continue;

            ProcessUtil.freeze(pid);
            try {
                long total = 0;
                int okCount = 0;
                File cache = new File(ctx.getCacheDir(), "segments");
                cache.mkdirs();
                int i = 0;
                int batchId = 0;
                while (i < sel.size()) {
                    List<DumpEngine.Region> batch = new ArrayList<DumpEngine.Region>();
                    long batchBytes = 0;
                    while (i < sel.size() && batch.size() < 24
                            && (batch.isEmpty() || batchBytes + sel.get(i).size() <= 96L * 1024 * 1024)) {
                        DumpEngine.Region rr = sel.get(i);
                        batch.add(rr);
                        batchBytes += rr.size();
                        i++;
                    }
                    List<File> raws = DumpEngine.dumpBatch(pid, batch, cache, batchId++);
                    for (int j = 0; j < raws.size(); j++) {
                        File raw = raws.get(j);
                        if (raw.exists() && raw.length() > 0) {
                            okCount++;
                            total += raw.length();
                            DexCarver.carve(raw, batch.get(j).name(), sink, log);
                        }
                        if (p.keepTemp()) {
                            File keep = new File(sink.outDir, "raw_" + pid + "_" + batchId + "_" + j + ".bin");
                            raw.renameTo(keep);
                        } else {
                            raw.delete();
                        }
                    }
                    LogBus.info("进度 " + i + "/" + sel.size() + " 段 · "
                            + (total / 1048576) + "MB · 已取 " + sink.items.size() + " DEX");
                    if (total > maxBytes) {
                        LogBus.warn("达到扫描上限 " + (maxBytes / 1048576) + "MB，停止");
                        break;
                    }
                }
                r.scannedBytes += total;
                if (okCount == 0 && !sel.isEmpty()) {
                    LogBus.warn("无法读取 /proc/" + pid + "/mem · 请确认 su 拥有 ptrace 权限且 SELinux 放行");
                }
            } finally {
                ProcessUtil.thaw(pid);
            }
        }
    }

    private static void extractApk(Context ctx, String pkg, String apkPath, DexCarver.Sink sink,
                                   DexCarver.Log log) {
        List<String> paths = Shell.pmPaths(pkg);
        if (paths.isEmpty() && apkPath != null && apkPath.length() > 0) paths.add(apkPath);
        if (paths.isEmpty()) {
            LogBus.warn("APK 路径不可用，跳过静态提取");
            return;
        }
        int idx = 0;
        for (String path : paths) {
            File apk = readableApk(ctx, path);
            if (apk == null) continue;
            ZipFile zip = null;
            try {
                zip = new ZipFile(apk);
                java.util.Enumeration<? extends ZipEntry> en = zip.entries();
                while (en.hasMoreElements()) {
                    ZipEntry e = en.nextElement();
                    String name = e.getName();
                    String lower = name.toLowerCase(Locale.US);
                    boolean isDex = lower.matches("classes[0-9]*\\.dex")
                            || (lower.startsWith("assets/") && lower.endsWith(".dex"));
                    if (!isDex) continue;
                    long size = e.getSize();
                    if (size <= 0 || size > 96L * 1024 * 1024) continue;
                    File tmp = new File(ctx.getCacheDir(), "apk_entry_" + (idx++) + ".dex");
                    if (!copyEntry(zip, e, tmp, size)) continue;
                    DexCarver.carve(tmp, "APK:" + new File(name).getName(), sink, log);
                    tmp.delete();
                }
                LogBus.info("静态提取  " + new File(path).getName());
            } catch (Throwable ex) {
                LogBus.warn("解包失败 " + new File(path).getName() + ": " + ex.getMessage());
            } finally {
                if (zip != null) try { zip.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static boolean copyEntry(ZipFile zip, ZipEntry e, File out, long size) {
        InputStream in = null;
        FileOutputStream fos = null;
        try {
            in = zip.getInputStream(e);
            fos = new FileOutputStream(out);
            byte[] buf = new byte[65536];
            long total = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > size + 1024) break;
                fos.write(buf, 0, n);
            }
            fos.flush();
            return total > 0;
        } catch (Throwable t) {
            return false;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
            if (fos != null) try { fos.close(); } catch (Throwable ignored) {}
        }
    }

    private static void extractFiles(Context ctx, String pkg, DexCarver.Sink sink, DexCarver.Log log) {
        String[] roots = {"/data/data/" + pkg, "/data/user/0/" + pkg, "/data/user_de/0/" + pkg};
        StringBuilder cmd = new StringBuilder("find ");
        for (String root : roots) cmd.append(RootShell.quote(root)).append(' ');
        cmd.append("-type f \\( -name '*.dex' -o -name '*.vdex' -o -name '*.odex' \\) -size +4k 2>/dev/null | head -n 40");
        RootShell.Result r = RootShell.exec(cmd.toString(), 60);
        if (r.out == null || r.out.trim().length() == 0) {
            LogBus.info("私有目录没有 dex/vdex 文件");
            return;
        }
        String[] paths = r.out.trim().split("\n");
        File cache = new File(ctx.getCacheDir(), "files");
        cache.mkdirs();
        int n = 0;
        for (String path : paths) {
            path = path.trim();
            if (path.length() == 0) continue;
            File tmp = new File(cache, "file_" + (n++) + ".bin");
            RootShell.exec("dd if=" + RootShell.quote(path) + " of=" + RootShell.quote(tmp.getAbsolutePath())
                    + " bs=65536 2>/dev/null; chmod 644 " + RootShell.quote(tmp.getAbsolutePath()), 180);
            if (tmp.exists() && tmp.length() > 0) {
                LogBus.info("文件  " + path + "  " + (tmp.length() / 1024) + " KB");
                DexCarver.carve(tmp, "FILE:" + new File(path).getName(), sink, log);
            }
            tmp.delete();
            if (sink.items.size() >= 120) break;
        }
        LogBus.info("私有目录扫描完成 · " + n + " 个文件");
    }

    private static void extractVdex(Context ctx, String apkPath, DexCarver.Sink sink, DexCarver.Log log) {        if (apkPath == null || !apkPath.startsWith("/data/app/")) {
            LogBus.warn("未找到应用安装目录，跳过 VDEX");
            return;
        }
        File apk = new File(apkPath);
        String dir = apk.getParent();
        if (dir == null) return;
        String[] abis = {"arm64", "arm", "x86_64", "x86"};
        String[] exts = {"vdex", "odex"};
        int i = 0;
        boolean found = false;
        for (String abi : abis) {
            for (String ext : exts) {
                String path = dir + "/oat/" + abi + "/base." + ext;
                RootShell.Result ex = RootShell.exec("[ -f " + RootShell.quote(path) + " ] && echo YES", 10);
                if (ex.out == null || !ex.out.contains("YES")) continue;
                found = true;
                String sz = RootShell.exec("stat -c %s " + RootShell.quote(path) + " 2>/dev/null", 10).out;
                long size = 0;
                try { size = Long.parseLong(sz.trim()); } catch (Throwable ignored) {}
                if (size > 768L * 1024 * 1024) {
                    LogBus.warn("跳过过大的 " + ext + " (" + (size / 1048576) + "MB)");
                    continue;
                }
                File tmp = new File(ctx.getCacheDir(), "vdex_" + (i++) + "." + ext);
                LogBus.info("复制 " + abi + "/base." + ext + " · " + (size / 1048576) + "MB");
                RootShell.exec("dd if=" + RootShell.quote(path) + " of=" + RootShell.quote(tmp.getAbsolutePath())
                        + " bs=65536 2>/dev/null; chmod 644 " + RootShell.quote(tmp.getAbsolutePath()), 300);
                if (tmp.exists() && tmp.length() > 0) {
                    DexCarver.carve(tmp, "VDEX:" + abi + "/base." + ext, sink, log);
                }
                tmp.delete();
            }
        }
        if (!found) LogBus.warn("未找到 base.vdex（应用可能从未编译过）");
    }

    private static void dumpLibs(Context ctx, Target t, Prefs p, Result r, DexCarver.Log log,
                                 ProcessUtil.Log plog) {
        List<Integer> ids = ProcessUtil.ensureRunning(t.pkg, Math.min(8, p.waitSeconds()), plog);
        if (ids.isEmpty()) return;
        File soDir = new File(r.outDir, "so");
        soDir.mkdirs();
        Set<String> seen = new HashSet<String>();
        int count = 0;
        for (int pid : ids) {
            List<DumpEngine.Region> all = DumpEngine.parseMaps(ProcessUtil.maps(pid));
            for (DumpEngine.Region rg : all) {
                String path = rg.path;
                if (path == null || !path.endsWith(".so") || !path.startsWith("/data/")) continue;
                if (seen.contains(path)) continue;
                seen.add(path);
                String base = new File(path).getName();
                String out = base + "_" + Integer.toHexString(path.hashCode());
                File dst = new File(soDir, out);
                RootShell.exec("cp " + RootShell.quote(path) + " " + RootShell.quote(dst.getAbsolutePath())
                        + " 2>/dev/null; chmod 644 " + RootShell.quote(dst.getAbsolutePath()), 60);
                if (dst.exists() && dst.length() > 0) {
                    r.libs.add(base + "  " + (dst.length() / 1024) + " KB");
                    count++;
                    LogBus.ok("SO  " + base + "  " + (dst.length() / 1024) + " KB");
                }
            }
        }
        LogBus.info("共转储 " + count + " 个 native 库 → " + soDir.getAbsolutePath());
    }

    private static void frida(Context ctx, Target t, Prefs p, DexCarver.Sink sink, Result r,
                              DexCarver.Log log, ProcessUtil.Log plog) {
        FridaEngine.Env env = FridaEngine.detect();
        LogBus.info("Frida 环境  " + env.summary());
        String asset;
        if (ScriptLibrary.forced != null && ScriptLibrary.forced.length() > 0) {
            asset = ScriptLibrary.forced;
        } else if (r.packer != null && r.packer.antiDebug) {
            asset = "05_antidetect.js";
        } else if (r.packer != null && r.packer.script != null && r.packer.script.length() > 0) {
            asset = r.packer.script;
        } else {
            asset = "01_universal_dexdump.js";
        }
        ScriptLibrary.forced = "";
        LogBus.info("选用脚本  " + asset);
        String js = FridaEngine.readAsset(ctx, asset);
        if (js.length() == 0) {
            LogBus.err("内置脚本读取失败");
        } else {
            File local = FridaEngine.writeScript(ctx, asset, js);
            String remote = local == null ? "" : FridaEngine.pushScript(local, "dexforge_" + System.currentTimeMillis() + ".js");
            if (remote.length() > 0) LogBus.info("脚本已推送  " + remote);

            Process fridaProc = null;
            if (env.usable() && remote.length() > 0) {
                if (FridaEngine.ensureServer(env)) {
                    int pid = 0;
                    boolean spawn = r.packer != null && r.packer.antiDebug;
                    if (!env.hasCli() && !spawn) {
                        List<Integer> early = ProcessUtil.launch(t.pkg, 350, plog);
                        pid = early.isEmpty() ? 0 : early.get(0);
                    }
                    LogBus.info("frida-server 就绪，后台注入反检测 / Hook 脚本"
                            + (spawn ? "（spawn 早期注入）…" : "…"));
                    fridaProc = FridaEngine.injectDetached(t.pkg, pid, remote, env, spawn);
                    if (fridaProc != null) {
                        try { Thread.sleep(1400); } catch (InterruptedException ignored) {}
                        LogBus.info("Frida 已注入，进入内存抓取阶段");
                    } else {
                        LogBus.warn("Frida 注入进程启动失败");
                    }
                } else {
                    LogBus.warn("frida-server 启动失败（检查 su 权限 / 架构）");
                }
            } else {
                LogBus.warn("未检测到可用的 frida-server / inject");
                LogBus.info("可在本页点「一键部署」自动下载 server + inject");
            }
            fridaSession = fridaProc;
        }

        LogBus.info("启动内存兜底引擎，确保本次仍有 DEX 产出");
        List<Integer> ids = null;
        if (fridaSession != null && fridaSession.isAlive()) {
            for (int i = 0; i < 25; i++) {
                ids = ProcessUtil.pids(t.pkg);
                if (!ids.isEmpty()) break;
                try { Thread.sleep(200); } catch (InterruptedException ignored) {}
            }
            if (ids == null || ids.isEmpty()) {
                LogBus.warn("Frida spawn 后进程未就绪，重新启动目标");
            }
        }
        if (ids == null || ids.isEmpty()) {
            ids = ProcessUtil.launch(t.pkg, p.strongMode() ? 300 : 0, plog);
        }
        if (!ids.isEmpty()) {
            r.pids = ids.size();
            int extra = (r.packer != null && r.packer.antiDebug) ? 1 : 0;
            captureRounds(ctx, t.pkg, false, p, sink, r, log, extra);
            if (sink.isEmpty()) captureRounds(ctx, t.pkg, true, p, sink, r, log, extra);
        }
        if (sink.isEmpty()) extractVdex(ctx, r.apkPath, sink, log);
        if (fridaSession != null) {
            try { fridaSession.destroy(); } catch (Throwable ignored) {}
            fridaSession = null;
        }
    }

    /* ------------------------------------------------------------------ */
    /* output                                                              */
    /* ------------------------------------------------------------------ */

    private static void finalizeDexes(DexCarver.Sink sink) {
        Collections.sort(sink.items, new Comparator<DexCarver.Dex>() {
            @Override public int compare(DexCarver.Dex a, DexCarver.Dex b) {
                if (a.size != b.size) return b.size > a.size ? 1 : -1;
                return b.classes - a.classes;
            }
        });
        for (int i = 0; i < sink.items.size(); i++) {
            DexCarver.Dex d = sink.items.get(i);
            File target = new File(sink.outDir, String.format(Locale.US, "classes_%02d.dex", i + 1));
            if (d.file != null && d.file.exists()) {
                if (target.exists()) target.delete();
                if (!d.file.renameTo(target)) {
                    try {
                        copyFile(d.file, target);
                        d.file.delete();
                    } catch (Throwable ignored) {}
                }
                d.file = target;
            }
        }
    }

    private static void writeReport(Context ctx, Result r, String stamp) {
        StringBuilder b = new StringBuilder();
        b.append("DEXFORGE / UNPACK REPORT\n");
        b.append("========================\n");
        b.append("time      : ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())).append('\n');
        b.append("package   : ").append(r.pkg).append('\n');
        b.append("label     : ").append(r.label).append('\n');
        b.append("engine    : ").append(r.engine).append('\n');
        b.append("packer    : ").append(r.packer == null ? "unknown" : r.packer.summary()).append('\n');
        b.append("apk       : ").append(r.apkPath).append('\n');
        b.append("pids      : ").append(r.pids).append('\n');
        b.append("regions   : ").append(r.regions).append('\n');
        b.append("scanned   : ").append(r.scannedBytes / 1048576).append(" MB\n");
        b.append("duration  : ").append(r.prettyDuration()).append('\n');
        b.append("cdex      : ").append(r.cdex).append(" (CompactDex skipped)\n");
        b.append("dex count : ").append(r.dexes.size()).append('\n');
        b.append("dex bytes : ").append(r.prettyTotal()).append("\n\n");
        int i = 1;
        for (DexCarver.Dex d : r.dexes) {
            b.append(String.format(Locale.US, "[%02d] %s\n", i++, d.file == null ? "?" : d.file.getName()));
            b.append("     size    : ").append(d.size).append(" bytes\n");
            b.append("     classes : ").append(d.classes).append('\n');
            b.append("     version : ").append(d.version).append('\n');
            b.append("     sha256  : ").append(d.sha256).append('\n');
            b.append("     source  : ").append(d.source).append('\n');
        }
        if (!r.libs.isEmpty()) {
            b.append("\nnative libs:\n");
            for (String s : r.libs) b.append("  ").append(s).append('\n');
        }
        String text = b.toString();
        try {
            FileOutputStream fos = new FileOutputStream(new File(r.outDir, "report.txt"));
            fos.write(text.getBytes("UTF-8"));
            fos.close();
        } catch (Throwable ignored) {}
    }

    private static void export(Context ctx, Result r, Prefs p, String stamp) {
        if (!p.autoExport()) {
            r.destDir = r.outDir;
            return;
        }
        String base = p.outDir();
        if (base == null || base.trim().length() == 0) base = "/sdcard/DEXFORGE";
        String dest = base.replaceAll("/+$", "") + "/" + safeDir(r.pkg) + "/" + stamp;
        StringBuilder cmd = new StringBuilder();
        cmd.append("mkdir -p ").append(RootShell.quote(dest)).append("; ");
        cmd.append("cp ").append(RootShell.quote(r.outDir)).append("/*.dex ")
                .append(RootShell.quote(dest)).append("/ 2>/dev/null; ");
        cmd.append("cp ").append(RootShell.quote(r.outDir)).append("/report.txt ")
                .append(RootShell.quote(dest)).append("/ 2>/dev/null; ");
        if (!r.libs.isEmpty()) {
            cmd.append("mkdir -p ").append(RootShell.quote(dest)).append("/so; ");
            cmd.append("cp ").append(RootShell.quote(r.outDir)).append("/so/* ")
                    .append(RootShell.quote(dest)).append("/so/ 2>/dev/null; ");
        }
        cmd.append("chmod 755 ").append(RootShell.quote(dest)).append(" 2>/dev/null; ");
        cmd.append("chmod 644 ").append(RootShell.quote(dest)).append("/*.dex ")
                .append(RootShell.quote(dest)).append("/report.txt 2>/dev/null; ");
        if (!r.libs.isEmpty()) {
            cmd.append("chmod 755 ").append(RootShell.quote(dest)).append("/so 2>/dev/null; ");
            cmd.append("chmod 644 ").append(RootShell.quote(dest)).append("/so/* 2>/dev/null; ");
        }
        cmd.append("ls ").append(RootShell.quote(dest)).append(" 2>/dev/null");
        RootShell.Result rr = RootShell.exec(cmd.toString(), 120);
        if (rr.out != null && rr.out.contains(".dex")) {
            r.destDir = dest;
            r.exported = true;
        } else {
            LogBus.warn("导出到 " + dest + " 失败，文件保留在应用私有目录");
            r.destDir = r.outDir;
        }
    }

    /* ------------------------------------------------------------------ */
    /* helpers                                                             */
    /* ------------------------------------------------------------------ */

    private static int waitSecs(Prefs p, PackerDetector.Result pack) {
        int base = Math.max(3, p.waitSeconds());
        if (pack != null && pack.detected) {
            if (pack.sig != null) base += pack.sig.extraWait;
            else base += 4; // self-developed shells usually decrypt a bit later
        }
        return base;
    }

    private static File readableApk(Context ctx, String path) {
        File f = new File(path);
        if (f.canRead() && f.length() > 0) return f;
        File out = new File(ctx.getCacheDir(), "src_" + Math.abs(path.hashCode()) + ".apk");
        if (out.exists() && out.length() > 0) return out;
        RootShell.exec("cat " + RootShell.quote(path) + " > " + RootShell.quote(out.getAbsolutePath())
                + " && chmod 644 " + RootShell.quote(out.getAbsolutePath()), 240);
        return out.exists() && out.length() > 0 ? out : null;
    }

    private static void copyFile(File src, File dst) throws Exception {
        InputStream in = new java.io.FileInputStream(src);
        FileOutputStream out = new FileOutputStream(dst);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        out.close();
    }

    private static String safeDir(String pkg) {
        return pkg.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
