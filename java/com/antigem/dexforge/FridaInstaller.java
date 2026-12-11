package com.antigem.dexforge;

import android.content.Context;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/** One-tap Frida server + inject deployment for rooted devices. */
public final class FridaInstaller {

    public interface Callback {
        void onLog(String line);
        void onDone(boolean ok, String message);
    }

    private static final String VERSION = "17.31.1";

    private FridaInstaller() {}

    public static String abi() {
        String a = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "arm64-v8a";
        if (a.contains("arm64")) return "arm64";
        if (a.contains("armeabi")) return "arm";
        if (a.contains("x86_64")) return "x86_64";
        if (a.contains("x86")) return "x86";
        return "arm64";
    }

    public static void deploy(final Context ctx, final Callback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String abi = abi();
                    cb.onLog("设备 ABI: " + abi + " · Frida " + VERSION);
                    File dir = new File(ctx.getCacheDir(), "frida_dl");
                    dir.mkdirs();
                    File serverXz = new File(dir, "fs.xz");
                    File injectXz = new File(dir, "fi.xz");

                    String base = "https://github.com/frida/frida/releases/download/" + VERSION + "/";
                    cb.onLog("下载 frida-server…");
                    download(base + "frida-server-" + VERSION + "-android-" + abi + ".xz", serverXz, cb);
                    cb.onLog("下载 frida-inject…");
                    download(base + "frida-inject-" + VERSION + "-android-" + abi + ".xz", injectXz, cb);
                    if (serverXz.length() < 100000 || injectXz.length() < 100000) {
                        cb.onDone(false, "下载文件不完整，请检查网络后重试");
                        return;
                    }

                    RootShell.exec("mkdir -p /data/local/tmp/df", 15);
                    RootShell.exec("cp " + RootShell.quote(serverXz.getAbsolutePath())
                            + " /data/local/tmp/df/fs.xz && cp " + RootShell.quote(injectXz.getAbsolutePath())
                            + " /data/local/tmp/df/fi.xz && chmod 644 /data/local/tmp/df/*.xz", 60);

                    String termux = "/data/data/com.termux/files/usr/bin";
                    String xz = execExists(termux + "/xz") ? termux + "/xz" : "";
                    String py = execExists(termux + "/python3") ? termux + "/python3" : "";
                    String extract = "";
                    if (xz.length() > 0) {
                        extract = "export PATH=" + termux + ":$PATH; cd /data/local/tmp/df && "
                                + "xz -d -f fs.xz && xz -d -f fi.xz && "
                                + "mv fs frida-server && mv fi frida-inject";
                    } else if (py.length() > 0) {
                        extract = py + " -c \"import lzma;"
                                + "open('/data/local/tmp/df/frida-server','wb').write(lzma.open('/data/local/tmp/df/fs.xz','rb').read());"
                                + "open('/data/local/tmp/df/frida-inject','wb').write(lzma.open('/data/local/tmp/df/fi.xz','rb').read())\"";
                    }
                    if (extract.length() == 0) {
                        cb.onDone(false, "需要 Termux 的 xz 或 python3 来解压 .xz；也可手动解压后放到 /data/local/tmp");
                        return;
                    }
                    cb.onLog("解压 .xz…");
                    RootShell.Result ex = RootShell.exec(extract, 120);
                    if (!execExists("/data/local/tmp/df/frida-server") && py.length() > 0 && xz.length() > 0) {
                        cb.onLog("xz 解压失败，改用 Termux python3 lzma…");
                        RootShell.exec(py + " -c \"import lzma;"
                                + "open('/data/local/tmp/df/frida-server','wb').write(lzma.open('/data/local/tmp/df/fs.xz','rb').read());"
                                + "open('/data/local/tmp/df/frida-inject','wb').write(lzma.open('/data/local/tmp/df/fi.xz','rb').read())\"", 120);
                    }
                    if (!execExists("/data/local/tmp/df/frida-server")) {
                        cb.onDone(false, "解压失败: " + Ui.ellipsize(ex.out, 200));
                        return;
                    }
                    RootShell.exec("cp /data/local/tmp/df/frida-server /data/local/tmp/frida-server && "
                            + "cp /data/local/tmp/df/frida-inject /data/local/tmp/frida-inject && "
                            + "chmod 755 /data/local/tmp/frida-server /data/local/tmp/frida-inject", 30);

                    cb.onLog("启动 frida-server…");
                    RootShell.exec("kill $(pidof frida-server) 2>/dev/null", 10);
                    RootShell.exec("nohup /data/local/tmp/frida-server -D >/dev/null 2>&1 &", 10);
                    boolean up = false;
                    for (int i = 0; i < 10; i++) {
                        try { Thread.sleep(400); } catch (InterruptedException ignored) {}
                        RootShell.Result ps = RootShell.exec("ps -A -o NAME 2>/dev/null | grep -i frida-server | grep -v grep", 10);
                        if (ps.out != null && ps.out.contains("frida-server")) {
                            up = true;
                            break;
                        }
                    }
                    if (up) cb.onDone(true, "Frida 环境就绪 · server + inject 已启动");
                    else cb.onDone(false, "frida-server 未启动（检查 su / 架构 / SELinux）");
                } catch (Throwable t) {
                    cb.onDone(false, "部署失败: " + t.getMessage());
                }
            }
        }, "frida-deploy").start();
    }

    private static void download(String url, File out, Callback cb) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(60000);
        conn.setRequestProperty("User-Agent", "DEXFORGE");
        int code = conn.getResponseCode();
        if (code != 200) throw new Exception("HTTP " + code);
        long total = conn.getContentLength();
        InputStream in = conn.getInputStream();
        FileOutputStream fos = new FileOutputStream(out);
        byte[] buf = new byte[65536];
        long done = 0;
        int n;
        int last = -10;
        while ((n = in.read(buf)) > 0) {
            fos.write(buf, 0, n);
            done += n;
            if (total > 0) {
                int pct = (int) (done * 100 / total);
                if (pct / 10 != last / 10) {
                    last = pct;
                    cb.onLog("  " + pct + "% · " + (done / 1024 / 1024) + "MB");
                }
            }
        }
        in.close();
        fos.close();
        cb.onLog("  完成 " + (done / 1024 / 1024) + "MB");
    }

    private static boolean execExists(String path) {
        RootShell.Result r = RootShell.exec("[ -x " + RootShell.quote(path) + " ] && echo YES", 8);
        return r.out != null && r.out.contains("YES");
    }

    public static String version() { return VERSION; }
}
