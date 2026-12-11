package com.antigem.dexforge;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Root command runner.
 *
 * A persistent `su` shell is kept open so that hundreds of dd/maps/chmod calls
 * don't each trigger a new superuser grant. This is the difference between a
 * 13-minute scan and a scan that finishes in seconds.
 */
public final class RootShell {

    public static class Result {
        public int code = -1;
        public String out = "";
        public boolean timeout = false;

        public boolean ok() { return code == 0; }

        public boolean has(String needle) {
            return out != null && out.contains(needle);
        }
    }

    private static Process shell;
    private static BufferedWriter shellIn;
    private static volatile boolean shellAlive;
    private static final BlockingQueue<String> shellLines = new LinkedBlockingQueue<String>();
    private static final Object LOCK = new Object();
    private static final String READY = "__DF_READY__";
    private static int seq;
    private static long shellFailUntil;

    private RootShell() {}

    public static Result exec(String cmd) {
        return exec(cmd, 90);
    }

    public static Result exec(String cmd, int timeoutSec) {
        synchronized (LOCK) {
            if (!ensureShell()) return execOnce(cmd, timeoutSec);

            int id = ++seq;
            String marker = "__DF_DONE_" + id + "__";
            try {
                shellLines.clear();
                shellIn.write(cmd + "\necho " + marker + "$?\n");
                shellIn.flush();

                long deadline = System.currentTimeMillis() + timeoutSec * 1000L;
                StringBuilder out = new StringBuilder();
                while (true) {
                    long remain = deadline - System.currentTimeMillis();
                    if (remain <= 0) {
                        killShell();
                        Result r = new Result();
                        r.timeout = true;
                        r.out = out.toString().trim();
                        return r;
                    }
                    String line = shellLines.poll(remain, TimeUnit.MILLISECONDS);
                    if (line == null) {
                        if (!shellAlive) {
                            killShell();
                            return execOnce(cmd, timeoutSec);
                        }
                        continue;
                    }
                    int idx = line.indexOf(marker);
                    if (idx >= 0) {
                        if (idx > 0) out.append(line, 0, idx).append('\n');
                        Result r = new Result();
                        String code = line.substring(idx + marker.length()).trim();
                        try { r.code = Integer.parseInt(code); } catch (Throwable ignored) {}
                        r.out = out.toString().trim();
                        return r;
                    }
                    out.append(line).append('\n');
                }
            } catch (Throwable t) {
                killShell();
                return execOnce(cmd, timeoutSec);
            }
        }
    }

    private static boolean ensureShell() {
        if (shell != null && shellAlive && shell.isAlive()) return true;
        if (System.currentTimeMillis() < shellFailUntil) return false;
        killShell();
        try {
            Process p = new ProcessBuilder("su").redirectErrorStream(true).start();
            final BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            shell = p;
            shellAlive = true;
            shellLines.clear();
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            shellLines.put(line);
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        shellAlive = false;
                    }
                }
            });
            t.setDaemon(true);
            t.start();
            shellIn = new BufferedWriter(new OutputStreamWriter(p.getOutputStream()));

            shellIn.write("echo " + READY + "$?\n");
            shellIn.flush();
            long deadline = System.currentTimeMillis() + 30000;
            while (System.currentTimeMillis() < deadline) {
                String line = shellLines.poll(500, TimeUnit.MILLISECONDS);
                if (line == null) {
                    if (!shellAlive) break;
                    continue;
                }
                if (line.contains(READY)) return true;
            }
            killShell();
            shellFailUntil = System.currentTimeMillis() + 5 * 60 * 1000L;
            return false;
        } catch (Throwable t) {
            killShell();
            shellFailUntil = System.currentTimeMillis() + 5 * 60 * 1000L;
            return false;
        }
    }

    /** Fallback for su builds that don't keep an interactive shell. */
    private static Result execOnce(String cmd, int timeoutSec) {
        Result r = new Result();
        Process p;
        try {
            p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
        } catch (Throwable e) {
            r.out = "无法启动 su: " + e.getMessage();
            return r;
        }
        final InputStream in = p.getInputStream();
        final ByteArrayOutputStream bos = new ByteArrayOutputStream();
        Thread reader = new Thread(new Runnable() {
            @Override public void run() {
                byte[] b = new byte[8192];
                int n;
                try {
                    while ((n = in.read(b)) > 0) bos.write(b, 0, n);
                } catch (Throwable ignored) {}
            }
        });
        reader.setDaemon(true);
        reader.start();

        long deadline = System.currentTimeMillis() + timeoutSec * 1000L;
        while (true) {
            try {
                r.code = p.exitValue();
                break;
            } catch (IllegalThreadStateException e) {
                if (System.currentTimeMillis() > deadline) {
                    r.timeout = true;
                    try { p.destroy(); } catch (Throwable ignored) {}
                    break;
                }
                try { Thread.sleep(40); } catch (InterruptedException ie) { break; }
            }
        }
        try { reader.join(1500); } catch (Throwable ignored) {}
        r.out = bos.toString().trim();
        return r;
    }

    private static void killShell() {
        shellAlive = false;
        try { if (shellIn != null) shellIn.close(); } catch (Throwable ignored) {}
        try { if (shell != null) shell.destroy(); } catch (Throwable ignored) {}
        shell = null;
        shellIn = null;
        shellLines.clear();
    }

    /** Start a root command without using the shared shell (for long-running frida sessions). */
    public static Process execDetached(String cmd) {
        try {
            return new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean isRoot() {
        Result r = exec("id", 30);
        return r.out != null && r.out.contains("uid=0");
    }

    public static String quote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }
}
