package com.antigem.dexforge;

import android.app.Dialog;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;

/** Built-in Frida script library: view, export, inject. */
public class ScriptsPage {

    private final MainActivity host;
    public final ScrollView root;
    private final LinearLayout list;
    private final TextView envLabel;
    private FridaEngine.Env env;

    public ScriptsPage(MainActivity host) {
        this.host = host;
        root = new ScrollView(host);
        root.setBackgroundColor(Ui.BG);
        root.setFillViewport(true);
        root.setLayoutParams(new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        LinearLayout content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(22), Ui.dp(16), Ui.dp(22), Ui.dp(30));
        root.addView(content, new ScrollView.LayoutParams(Ui.MATCH, Ui.WRAP));

        content.addView(Ui.kicker("04 / FRIDA SCRIPTS"));
        content.addView(Ui.spacer(10));
        content.addView(Ui.rule());
        content.addView(Ui.spacer(12));
        TextView t = Ui.h1("脚本");
        t.setTextSize(38);
        content.addView(t);
        content.addView(Ui.spacer(8));
        content.addView(Ui.body("内置于 APK 的运行时脚本：Hook 类加载器、抓取内存镜像、转储加固 SO。"));

        content.addView(Ui.spacer(20));
        LinearLayout envCard = Ui.card();
        LinearLayout envTop = Ui.row();
        envTop.addView(Ui.section("FRIDA 环境"));
        envTop.addView(Ui.spaceWeight());
        envLabel = Ui.mono("检测中…", 10.2f, Ui.FAINT);
        envTop.addView(envLabel);
        envCard.addView(envTop);
        envCard.addView(Ui.spacer(10));
        envCard.addView(Ui.body("脚本模式需要设备上存在 frida-server。没有也能用：所有脱壳引擎都走原生内存链路，不依赖 Frida。"));
        envCard.addView(Ui.spacer(12));
        LinearLayout envBtns = Ui.row();
        TextView recheck = Ui.miniButton("重新检测");
        recheck.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { detectEnv(); }
        });
        envBtns.addView(recheck);
        envBtns.addView(Ui.spacer(8));
        TextView help = Ui.miniButton("部署说明");
        help.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showFridaHelp(); }
        });
        envBtns.addView(help);
        envCard.addView(envBtns);
        content.addView(envCard);

        content.addView(Ui.spacer(22));
        list = Ui.column();
        content.addView(list);

        content.addView(Ui.spacer(18));
        TextView exportAll = Ui.ghostButton("导出全部脚本 + 宿主机工具");
        exportAll.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exportAll(); }
        });
        content.addView(exportAll);

        content.addView(Ui.spacer(14));
        TextView note = Ui.mono("脚本经 send() 回传 DEX 字节，配套 host 工具负责修复与落盘。\n"
                + "仅用于自有应用 / 授权测试。", 10.2f, Ui.FAINT);
        note.setLineSpacing(Ui.dp(4), 1f);
        content.addView(note);

        buildList();
        detectEnv();
    }

    public void onShow() {
        if (env == null) detectEnv();
    }

    private void detectEnv() {
        if (envLabel != null) envLabel.setText("检测中…");
        new Thread(new Runnable() {
            @Override public void run() {
                final FridaEngine.Env e = FridaEngine.detect();
                host.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        env = e;
                        if (envLabel != null) {
                            envLabel.setText(e.summary());
                            envLabel.setTextColor(e.usable() ? Ui.TEXT : Ui.FAINT);
                        }
                    }
                });
            }
        }).start();
    }

    private void buildList() {
        list.removeAllViews();
        int i = 1;
        for (final ScriptLibrary.Item item : ScriptLibrary.ITEMS) {
            LinearLayout card = Ui.card();
            LinearLayout top = Ui.row();
            top.addView(Ui.mono(String.format("%02d", i++), 11f, Ui.FAINT));
            top.addView(Ui.spacer(10));
            TextView it = Ui.text(item.title, 16f, Ui.TEXT);
            it.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
            it.setMaxLines(1);
            it.setEllipsize(android.text.TextUtils.TruncateAt.END);
            top.addView(it, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
            top.addView(Ui.badge(item.tag));
            card.addView(top);
            card.addView(Ui.spacer(9));
            TextView d = Ui.body(item.desc);
            d.setTextSize(12.2f);
            card.addView(d);
            card.addView(Ui.spacer(13));
            LinearLayout btns = Ui.row();
            TextView view = Ui.miniButton("查看代码");
            view.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showCode(item); }
            });
            btns.addView(view);
            btns.addView(Ui.spacer(8));
            TextView export = Ui.miniButton("导出");
            export.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { exportScript(item.asset, true); }
            });
            btns.addView(export);
            btns.addView(Ui.spaceWeight());
            TextView inject = Ui.miniButton("注入运行");
            inject.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ScriptLibrary.forced = item.asset;
                    host.start(EngineType.FRIDA);
                }
            });
            btns.addView(inject);
            card.addView(btns);

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP);
            clp.setMargins(0, 0, 0, Ui.dp(10));
            list.addView(card, clp);
        }
    }

    private void showCode(final ScriptLibrary.Item item) {
        String code = FridaEngine.readAsset(host, item.asset);
        LinearLayout panel = DialogKit.panel(true);
        panel.setPadding(0, Ui.dp(8), 0, 0);

        View handle = new View(host);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(3));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        handle.setLayoutParams(hlp);
        handle.setBackground(Ui.shape(Ui.LINE_HI, 0, 2));
        panel.addView(handle);

        LinearLayout head = new LinearLayout(host);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(22), Ui.dp(16), Ui.dp(22), Ui.dp(12));
        head.addView(Ui.kicker("SCRIPT / " + item.tag));
        head.addView(Ui.spacer(8));
        head.addView(Ui.h2(item.title));
        head.addView(Ui.spacer(6));
        TextView d = Ui.body(item.desc);
        d.setTextSize(12.2f);
        head.addView(d);
        panel.addView(head);

        ScrollView scroll = new ScrollView(host);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f);
        slp.setMargins(Ui.dp(18), 0, Ui.dp(18), Ui.dp(12));
        scroll.setLayoutParams(slp);
        scroll.setBackground(Ui.shape(Ui.BG, Ui.LINE, 4));
        TextView codeView = Ui.mono(code, 10f, Ui.TEXT);
        codeView.setTextIsSelectable(true);
        codeView.setPadding(Ui.dp(12), Ui.dp(12), Ui.dp(12), Ui.dp(12));
        codeView.setHorizontallyScrolling(false);
        scroll.addView(codeView);
        panel.addView(scroll);

        LinearLayout actions = Ui.row();
        actions.setPadding(Ui.dp(18), 0, Ui.dp(18), Ui.dp(18));
        TextView copy = Ui.ghostButton("复制");
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
        lp1.setMargins(0, 0, Ui.dp(5), 0);
        copy.setLayoutParams(lp1);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                host.copy("script", FridaEngine.readAsset(host, item.asset));
            }
        });
        TextView run = Ui.primaryButton("注入运行");
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
        lp2.setMargins(Ui.dp(5), 0, 0, 0);
        run.setLayoutParams(lp2);
        actions.addView(copy);
        actions.addView(run);
        panel.addView(actions);

        final Dialog dlg = DialogKit.sheet(host, panel, 0.9f);
        run.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dlg.dismiss();
                ScriptLibrary.forced = item.asset;
                host.start(EngineType.FRIDA);
            }
        });
        dlg.show();
    }

    private void showFridaHelp() {
        DialogKit.message(host, "FRIDA", "部署 frida-server",
                "1. 下载与设备架构一致的 frida-server\n"
                        + "2. su 后推送到 /data/local/tmp/frida-server\n"
                        + "3. chmod 755 /data/local/tmp/frida-server\n"
                        + "4. 后台启动：su -c \"/data/local/tmp/frida-server -D &\"\n\n"
                        + "脚本模式的注入会自动检测并启动 server；没有 Frida 时，"
                        + "其余六个引擎仍可正常脱壳。", "知道了", null);
    }

    private void exportScript(final String asset, final boolean toast) {
        new Thread(new Runnable() {
            @Override public void run() {
                String js = FridaEngine.readAsset(host, asset);
                File local = FridaEngine.writeScript(host, asset, js);
                final boolean ok = copyToSdcard(local, asset);
                if (toast) {
                    host.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            host.toast(ok ? "已导出到 " + host.prefs.outDir() + "/scripts/" + asset
                                    : "导出失败，请检查 ROOT / 存储");
                        }
                    });
                }
            }
        }).start();
    }

    private boolean copyToSdcard(File local, String name) {
        if (local == null) return false;
        String dir = host.prefs.outDir() + "/scripts";
        String dest = dir + "/" + name;
        RootShell.Result r = RootShell.exec("mkdir -p " + RootShell.quote(dir) + " && cp "
                + RootShell.quote(local.getAbsolutePath()) + " " + RootShell.quote(dest)
                + " && chmod 644 " + RootShell.quote(dest) + " && echo OK", 30);
        return r.out != null && r.out.contains("OK");
    }

    private void exportAll() {
        host.toast("正在导出脚本…");
        new Thread(new Runnable() {
            @Override public void run() {
                int count = 0;
                for (ScriptLibrary.Item item : ScriptLibrary.ITEMS) {
                    String js = FridaEngine.readAsset(host, item.asset);
                    File local = FridaEngine.writeScript(host, item.asset, js);
                    if (copyToSdcard(local, item.asset)) count++;
                }
                // host-side helper
                try {
                    java.io.InputStream in = host.getAssets().open("tools/dexforge_host.py");
                    File f = new File(host.getCacheDir(), "dexforge_host.py");
                    java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
                    in.close();
                    fos.close();
                    if (copyToSdcard(f, "dexforge_host.py")) count++;
                } catch (Throwable ignored) {}
                final int c = count;
                host.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        host.toast("已导出 " + c + " 个文件 → " + host.prefs.outDir() + "/scripts");
                    }
                });
            }
        }).start();
    }
}
