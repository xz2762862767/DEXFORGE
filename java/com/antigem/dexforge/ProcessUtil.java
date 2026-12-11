package com.antigem.dexforge;

import java.util.ArrayList;
import java.util.List;

/** Process discovery and launch helpers (root shell based). */
public final class ProcessUtil {

    public interface Log { void line(String s); }

    private ProcessUtil() {}

    public static List<Integer> pids(String pkg) {
        List<Integer> ids = new ArrayList<Integer>();
        RootShell.Result r = RootShell.exec("ps -A -o PID,NAME 2>/dev/null", 20);
        if (r.out != null) {
            String[] lines = r.out.split("\n");
            for (String line : lines) {
                line = line.trim();
                if (line.length() == 0) continue;
                String[] p = line.split("\\s+");
                if (p.length < 2) continue;
                int pid;
                try { pid = Integer.parseInt(p[0]); } catch (Throwable t) { continue; }
                String name = p[1];
                if (name.equals(pkg) || name.startsWith(pkg + ":")) {
                    if (!ids.contains(pid)) ids.add(pid);
                }
            }
        }
        if (ids.isEmpty()) {
            RootShell.Result pr = RootShell.exec("pidof " + pkg, 10);
            if (pr.out != null) {
                String[] parts = pr.out.trim().split("\\s+");
                for (String s : parts) {
                    try {
                        int pid = Integer.parseInt(s.trim());
                        if (!ids.contains(pid)) ids.add(pid);
                    } catch (Throwable ignored) {}
                }
            }
        }
        return ids;
    }

    public static String maps(int pid) {
        RootShell.Result r = RootShell.exec("cat /proc/" + pid + "/maps 2>/dev/null", 25);
        return r.out == null ? "" : r.out;
    }

    public static void freeze(int pid) { RootShell.exec("kill -STOP " + pid, 10); }

    public static void thaw(int pid) { RootShell.exec("kill -CONT " + pid, 10); }

    /** Launch (or attach to) the target and return after a short settle. */
    public static List<Integer> launch(String pkg, int settleMs, Log log) {
        List<Integer> ids = pids(pkg);
        if (!ids.isEmpty()) {
            log.line("·· 目标已在运行 · pid " + ids.get(0));
            if (settleMs > 0) sleep(settleMs);
            return pids(pkg);
        }

        log.line("·· 启动目标应用…");
        RootShell.exec("am force-stop " + pkg, 25);
        String comp = Shell.launcherComponent(pkg);
        if (comp.length() > 0) {
            RootShell.exec("am start -n " + comp, 20);
        } else {
            RootShell.exec("monkey -p " + pkg + " -c android.intent.category.LAUNCHER 1", 30);
        }

        ids = waitPid(pkg, 12000);
        if (ids.isEmpty() && comp.length() > 0) {
            log.line("·· 使用 monkey 重试");
            RootShell.exec("monkey -p " + pkg + " -c android.intent.category.LAUNCHER 1", 30);
            ids = waitPid(pkg, 12000);
        }
        if (ids.isEmpty()) {
            log.line("-- 应用未能启动（可能已停止或需要解锁屏幕）");
            return ids;
        }
        log.line("++ 已启动 · pid " + ids.get(0));
        if (settleMs > 0) sleep(settleMs);
        return pids(pkg);
    }

    public static List<Integer> ensureRunning(String pkg, int waitSeconds, Log log) {
        List<Integer> ids = pids(pkg);
        if (!ids.isEmpty()) {
            log.line("·· 目标已在运行 · pid " + ids.get(0));
            settle(ids.get(0), waitSeconds, log);
            return pids(pkg);
        }
        ids = launch(pkg, 0, log);
        if (!ids.isEmpty()) settle(ids.get(0), waitSeconds, log);
        return pids(pkg);
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }

    private static List<Integer> waitPid(String pkg, int timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        List<Integer> ids = new ArrayList<Integer>();
        while (System.currentTimeMillis() < deadline) {
            ids = pids(pkg);
            if (!ids.isEmpty()) return ids;
            try { Thread.sleep(150); } catch (InterruptedException ignored) {}
        }
        return ids;
    }

    /** Give the packer time to decrypt; stop early once real DEX segments show up. */
    private static void settle(int pid, int waitSeconds, Log log) {
        int max = Math.max(4, waitSeconds);
        int waited = 0;
        while (waited < max) {
            try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
            waited++;
            if (waited % 2 == 0) {
                int n = DumpEngine.countDexLike(DumpEngine.parseMaps(maps(pid)));
                if (waited >= 8 && n >= 3) {
                    log.line("·· 已出现 " + n + " 个 DEX 内存段，提前开始");
                    break;
                }
            }
        }
        log.line("·· 加载等待 " + waited + "s");
    }
}
