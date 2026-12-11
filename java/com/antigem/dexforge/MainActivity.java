package com.antigem.dexforge;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final String[] TABS = {"脱壳", "引擎", "壳库", "脚本", "日志", "设置"};

    public static final int TAB_HOME = 0;
    public static final int TAB_ENGINES = 1;
    public static final int TAB_VENDORS = 2;
    public static final int TAB_SCRIPTS = 3;
    public static final int TAB_LOGS = 4;
    public static final int TAB_SETTINGS = 5;

    public Prefs prefs;
    public Target target;
    public Runner.Result lastResult;
    public EngineType selectedEngine = EngineType.AUTO;
    public boolean running;
    public boolean rootOk;
    public boolean rootChecked;
    public String rootState = "检测中";

    public final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newSingleThreadExecutor();

    private FrameLayout content;
    private View[] pageViews;
    private TextView[] navLabels;
    private View[] navBars;
    private int tab;

    public HomePage home;
    public EnginesPage engines;
    public ScriptsPage scripts;
    public LogsPage logsPage;
    public SettingsPage settingsPage;
    public VendorsPage vendors;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = Prefs.get(this);
        setTheme(ThemeManager.isLight(this, prefs) ? R.style.AppTheme_Light : R.style.AppTheme);
        super.onCreate(savedInstanceState);
        Ui.init(this);
        ThemeManager.apply(this, prefs);
        applyWindowTheme();
        target = restoreTarget(prefs.targetPkg());
        buildUi();
        selectTab(savedInstanceState == null ? TAB_HOME
                : savedInstanceState.getInt("tab", TAB_HOME));
        applyWindowTheme();
        checkRoot(false);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("tab", tab);
    }

    private void applyWindowTheme() {
        getWindow().setBackgroundDrawable(new ColorDrawable(Ui.BG));
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        View decor = getWindow().getDecorView();
        int vis = decor.getSystemUiVisibility();
        if (Ui.LIGHT) vis |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        else vis &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= 26) {
            if (Ui.LIGHT) vis |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            else vis &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(vis);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (prefs.appearance() == ThemeManager.MODE_AUTO) {
            boolean light = ThemeManager.isLight(this, prefs);
            if (light != Ui.LIGHT) recreate();
        }
    }

    public void applyThemeChange() {
        if (running) {
            toast("任务运行中，完成后再切换主题");
            return;
        }
        ThemeManager.rerollRandom();
        recreate();
    }

    private Target restoreTarget(String pkg) {
        if (pkg == null || pkg.length() == 0) return null;
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence label = ai.loadLabel(pm);
            Drawable icon = null;
            try { icon = pm.getApplicationIcon(ai); } catch (Throwable ignored) {}
            return new Target(pkg, label == null ? pkg : label.toString(), icon,
                    (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0);
        } catch (Throwable t) {
            return null;
        }
    }

    private void buildUi() {
        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(Ui.BG);
        rootLayout.setFitsSystemWindows(true);

        content = new FrameLayout(this);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f);
        rootLayout.addView(content, clp);

        home = new HomePage(this);
        engines = new EnginesPage(this);
        vendors = new VendorsPage(this);
        scripts = new ScriptsPage(this);
        logsPage = new LogsPage(this);
        settingsPage = new SettingsPage(this);
        pageViews = new View[]{home.root, engines.root, vendors.root, scripts.root,
                logsPage.root, settingsPage.root};
        for (View v : pageViews) {
            v.setVisibility(View.GONE);
            content.addView(v, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        }

        rootLayout.addView(buildNav());
        setContentView(rootLayout);
    }

    private View buildNav() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(Ui.BG);
        wrap.addView(Ui.divider());

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Ui.BG);
        bar.setLayoutParams(new LinearLayout.LayoutParams(Ui.MATCH, Ui.dp(68)));
        bar.setPadding(0, 0, 0, 0);

        navLabels = new TextView[TABS.length];
        navBars = new View[TABS.length];

        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.MATCH, 1f));
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { selectTab(index); }
            });

            View barView = new View(this);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.dp(20), Ui.dp(3));
            blp.setMargins(0, 0, 0, Ui.dp(8));
            barView.setLayoutParams(blp);
            barView.setBackgroundColor(0x00000000);
            item.addView(barView);
            navBars[i] = barView;

            TextView label = Ui.mono(TABS[i], 11f, Ui.FAINT);
            label.setLetterSpacing(0.08f);
            label.setGravity(Gravity.CENTER);
            item.addView(label);
            navLabels[i] = label;

            bar.addView(item);
        }
        wrap.addView(bar);
        return wrap;
    }

    public void selectTab(int index) {
        if (pageViews == null || index < 0 || index >= pageViews.length) return;
        tab = index;
        for (int i = 0; i < pageViews.length; i++) {
            pageViews[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
            navLabels[i].setTextColor(i == index ? Ui.TEXT : Ui.FAINT);
            navLabels[i].setTypeface(android.graphics.Typeface.create("monospace",
                    i == index ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL));
            navBars[i].setBackgroundColor(i == index ? Ui.ACCENT : 0x00000000);
        }
        if (index == TAB_HOME) home.refresh();
        else if (index == TAB_ENGINES) engines.refresh();
        else if (index == TAB_VENDORS) vendors.refresh();
        else if (index == TAB_SCRIPTS) scripts.onShow();
        else if (index == TAB_LOGS) logsPage.onShow();
        else if (index == TAB_SETTINGS) settingsPage.refresh();
    }

    /* ------------------------------------------------------------------ */
    /* root                                                                */
    /* ------------------------------------------------------------------ */

    public void checkRoot(final boolean interactive) {
        if (running) {
            toast("任务进行中，稍后再检测 ROOT");
            return;
        }
        rootChecked = false;
        rootState = "检测中…";
        home.refresh();
        pool.execute(new Runnable() {
            @Override public void run() {
                final boolean ok = RootShell.isRoot();
                ui.post(new Runnable() {
                    @Override public void run() {
                        rootOk = ok;
                        rootChecked = true;
                        rootState = ok ? "已授权 · uid=0" : "未授权 / 无 su";
                        home.refresh();
                        if (interactive) {
                            if (ok) toast("ROOT 已授权");
                            else showRootHelp();
                        }
                    }
                });
            }
        });
    }

    private void showRootHelp() {
        DialogKit.message(this, "ROOT", "需要 ROOT 权限",
                "DEXFORGE 的所有内存操作都在 su 下执行，没有 ROOT 无法读取目标进程。\n\n"
                        + "1. 确认设备已通过 Magisk / KernelSU / APatch 获得 ROOT\n"
                        + "2. 在超级用户应用中授权 DEXFORGE\n"
                        + "3. 回来点「重新检测」", "重新检测", new Runnable() {
                    @Override public void run() { checkRoot(true); }
                });
    }

    /* ------------------------------------------------------------------ */
    /* target + run                                                        */
    /* ------------------------------------------------------------------ */

    public void pickTarget() {
        new AppPickerDialog(this, new AppPickerDialog.Callback() {
            @Override public void onPick(Target t) {
                target = t;
                prefs.setTargetPkg(t.pkg);
                home.refresh();
                toast("已选择 " + t.label);
            }
        }).show();
    }

    public void launchTarget() {
        if (target == null) {
            toast("请先选择目标应用");
            selectTab(TAB_HOME);
            return;
        }
        final String pkg = target.pkg;
        LogBus.info("手动启动 " + pkg);
        new Thread(new Runnable() {
            @Override public void run() {
                String out = "";
                if (rootOk) {
                    RootShell.exec("am force-stop " + pkg, 20);
                    out = RootShell.exec("monkey -p " + pkg
                            + " -c android.intent.category.LAUNCHER 1", 25).out;
                } else {
                    out = Shell.sh("monkey -p " + pkg
                            + " -c android.intent.category.LAUNCHER 1", 20).out;
                }
                final String o = out == null ? "" : out;
                LogBus.raw("·· " + (o.length() > 0 ? Ui.ellipsize(o.replace('\n', ' '), 160) : "已发送启动"));
                ui.post(new Runnable() {
                    @Override public void run() { toast("启动指令已发送"); }
                });
            }
        }).start();
    }

    public void identifyPacker() {
        if (target == null) {
            toast("请先选择目标应用");
            selectTab(TAB_HOME);
            return;
        }
        final Target t = target;
        toast("正在识别加固…");
        new Thread(new Runnable() {
            @Override public void run() {
                String apk = Shell.pmPath(t.pkg);
                final PackerDetector.Result r = PackerDetector.detect(MainActivity.this, t.pkg, apk);
                LogBus.info("加固识别 " + r.summary() + (r.detected ? " · 置信度 " + r.score : ""));
                ui.post(new Runnable() {
                    @Override public void run() {
                        StringBuilder b = new StringBuilder();
                        b.append("厂商    ").append(r.vendor.length() > 0 ? r.vendor : "—").append('\n');
                        b.append("类别    ").append(r.category.length() > 0 ? r.category : "—").append('\n');
                        if (r.detected) {
                            b.append("置信度  ").append(r.confidence).append("%").append('\n');
                            b.append("难度    ").append(r.difficulty).append('\n');
                        } else {
                            b.append("结论    DEX 未加密，可直接静态提取\n");
                            b.append("反调试  ").append(r.antiDebug ? "检测到" : "未发现").append('\n');
                            b.append("扫描    ").append(r.apkCount).append(" 个 APK").append('\n');
                        }
                        b.append("建议脚本  ").append(r.script.length() > 0 ? r.script : "01_universal_dexdump.js").append('\n');
                        if (r.hits.size() > 0) {
                            b.append("命中特征  ").append(Ui.join(r.hits.toArray(new String[0]), ", ")).append('\n');
                        }
                        if (r.evidence.size() > 0) {
                            b.append("检测依据  ").append(Ui.join(r.evidence.toArray(new String[0]), " · ")).append('\n');
                        }
                        if (r.sig != null) {
                            b.append('\n').append("保护层  ").append(Ui.join(r.sig.layers, " · ")).append('\n');
                            b.append('\n').append("DEX 还原：\n").append(r.sig.recovery).append('\n');
                            b.append('\n').append("链路建议：内存映射 → 深度扫描 → 私有目录 → VDEX，")
                                    .append(r.sig.preferDeep ? "该壳推荐深度优先。" : "常规映射优先。")
                                    .append("额外等待 +").append(r.sig.extraWait).append("s。");
                        }
                        b.append('\n').append(r.note);
                        DialogKit.message(MainActivity.this, "PACKER", r.summary(), b.toString(),
                                "知道了", null);
                    }
                });
            }
        }).start();
    }

    public void startAttach() {
        if (target == null) {
            toast("请先选择目标应用");
            selectTab(TAB_HOME);
            return;
        }
        selectedEngine = EngineType.DEEP;
        toast("附加当前进程，深度抓取已加载的 DEX");
        start(EngineType.DEEP);
    }

    public void start(EngineType type) {
        if (running) {
            toast("已有任务在运行");
            selectTab(TAB_LOGS);
            return;
        }
        if (target == null) {
            toast("请先选择目标应用");
            selectTab(TAB_HOME);
            return;
        }
        if (type.root && !rootOk) {
            if (!rootChecked) {
                toast("正在检测 ROOT，请稍候");
                checkRoot(true);
            } else {
                showRootHelp();
            }
            return;
        }
        running = true;
        selectedEngine = type;
        LogBus.clear();
        LogBus.raw("DEXFORGE v1.0  ·  " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
        home.refresh();
        engines.refresh();
        logsPage.refreshStatus();
        selectTab(TAB_LOGS);

        final Target t = target;
        final EngineType et = type;
        pool.execute(new Runnable() {
            @Override public void run() {
                final Runner.Result r = Runner.execute(MainActivity.this, t, et);
                ui.post(new Runnable() {
                    @Override public void run() {
                        running = false;
                        lastResult = r;
                        home.refresh();
                        engines.refresh();
                        logsPage.refreshStatus();
                        selectTab(TAB_HOME);
                        if (r.error != null && r.error.length() > 0) {
                            DialogKit.message(MainActivity.this, "FAILED", "未能完成脱壳",
                                    r.error, "知道了", null);
                        } else if (r.dexes.isEmpty()) {
                            DialogKit.message(MainActivity.this, "EMPTY", "没有抓到 DEX",
                                    "可能原因：\n"
                                            + "· 应用没有真正启动（需要解锁屏幕 / 登录）\n"
                                            + "· 壳在 dump 前退出，试试加大「加载等待」\n"
                                            + "· 映射段不含明文，改用「深度内存扫描」\n"
                                            + "· 官方 App 需要先登录/进入首页，再用「附加抓取」\n"
                                            + "· 目标检测 ROOT 后自杀：用 Magisk DenyList / Shamiko 隐藏后重试\n"
                                            + "· 目标有强反调试：在设置里把「强力捕获」打开并加大轮数",
                                    "查看日志", new Runnable() {
                                        @Override public void run() { selectTab(TAB_LOGS); }
                                    });
                        } else {
                            toast("完成 · " + r.dexes.size() + " 个 DEX · " + r.prettyTotal());
                        }
                    }
                });
            }
        });
    }

    /* ------------------------------------------------------------------ */
    /* report                                                              */
    /* ------------------------------------------------------------------ */

    public void showReport() {
        final Runner.Result r = lastResult;
        if (r == null) {
            toast("还没有报告");
            return;
        }
        LinearLayout panel = DialogKit.panel(true);
        panel.setPadding(0, Ui.dp(8), 0, 0);

        View handle = new View(this);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(3));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        handle.setLayoutParams(hlp);
        handle.setBackground(Ui.shape(Ui.LINE_HI, 0, 2));
        panel.addView(handle);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(22), Ui.dp(16), Ui.dp(22), Ui.dp(12));
        head.addView(Ui.kicker("REPORT / " + r.engine));
        head.addView(Ui.spacer(8));
        head.addView(Ui.h2(r.label));
        TextView meta = Ui.mono(r.pkg + "\n" + (r.packer == null ? "未知" : r.packer.summary())
                + "  ·  " + r.dexes.size() + " DEX  ·  " + r.prettyTotal()
                + "  ·  " + r.prettyDuration(), 10.8f, Ui.FAINT);
        meta.setPadding(0, Ui.dp(8), 0, 0);
        meta.setLineSpacing(Ui.dp(3), 1f);
        head.addView(meta);
        panel.addView(head);

        ScrollView scroll = new ScrollView(this);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f);
        slp.setMargins(Ui.dp(18), 0, Ui.dp(18), Ui.dp(10));
        scroll.setLayoutParams(slp);
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(inner);
        panel.addView(scroll);

        int i = 1;
        for (DexCarver.Dex d : r.dexes) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
            row.setBackground(Ui.shape(Ui.BG, Ui.LINE, 4));
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP);
            rowLp.setMargins(0, 0, 0, Ui.dp(8));
            row.setLayoutParams(rowLp);

            LinearLayout top = Ui.row();
            top.addView(Ui.mono(String.format("%02d", i++), 10f, Ui.FAINT));
            top.addView(Ui.spacer(10));
            TextView name = Ui.mono(d.file == null ? "?" : d.file.getName(), 11.5f, Ui.TEXT);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
            top.addView(name);
            top.addView(Ui.mono(d.prettySize(), 10.5f, Ui.DIM));
            row.addView(top);
            row.addView(Ui.spacer(7));
            TextView detail = Ui.mono(d.classes + " 个类  ·  dex 0" + d.version + "  ·  "
                    + (d.headerOk ? "头部已修复" : "头部异常")
                    + "\n" + d.source + "\n" + d.sha256, 10.8f, Ui.FAINT);
            detail.setLineSpacing(Ui.dp(3), 1f);
            row.addView(detail);
            inner.addView(row);
        }
        if (r.dexes.isEmpty()) {
            inner.addView(Ui.body("本次没有提取到 DEX。"));
        }
        if (!r.libs.isEmpty()) {
            TextView libs = Ui.mono("native libs: " + r.libs.size() + " 个（已随报告导出）", 10.8f, Ui.FAINT);
            libs.setPadding(0, Ui.dp(8), 0, 0);
            inner.addView(libs);
        }

        LinearLayout actions = Ui.row();
        actions.setPadding(Ui.dp(18), 0, Ui.dp(18), Ui.dp(18));
        TextView copy = Ui.ghostButton("复制输出路径");
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
        l1.setMargins(0, 0, Ui.dp(5), 0);
        copy.setLayoutParams(l1);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { copy("输出路径", r.destDir); }
        });
        TextView close = Ui.primaryButton("完成");
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
        l2.setMargins(Ui.dp(5), 0, 0, 0);
        close.setLayoutParams(l2);
        actions.addView(copy);
        actions.addView(close);
        panel.addView(actions);

        final Dialog dlg = DialogKit.sheet(this, panel, 0.86f);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        dlg.show();
    }

    /* ------------------------------------------------------------------ */
    /* misc                                                                */
    /* ------------------------------------------------------------------ */

    public void toast(String msg) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show();
    }

    public void magiskDenyList(final boolean add) {
        if (target == null) {
            toast("请先选择目标应用");
            return;
        }
        if (!rootOk) {
            showRootHelp();
            return;
        }
        final String pkg = target.pkg;
        toast(add ? "正在写入 DenyList…" : "正在解除隐藏…");
        new Thread(new Runnable() {
            @Override public void run() {
                RootShell.Result w = RootShell.exec("command -v magisk 2>/dev/null", 10);
                String bin = w.out == null ? "" : w.out.trim();
                if (bin.length() == 0) {
                    bin = "/data/adb/magisk/magisk64";
                    RootShell.Result ex = RootShell.exec("[ -x " + RootShell.quote(bin) + " ] && echo YES", 8);
                    if (ex.out == null || !ex.out.contains("YES")) bin = "";
                }
                if (bin.length() == 0) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            DialogKit.message(MainActivity.this, "STEALTH", "未找到 Magisk",
                                    "当前设备不是 Magisk，或 magisk CLI 不在 PATH。\n"
                                            + "KernelSU / APatch 请使用各自的隐藏功能。", "知道了", null);
                        }
                    });
                    return;
                }
                String cmd = RootShell.quote(bin) + " --denylist "
                        + (add ? "add " : "rm ") + pkg + " 2>&1";
                final RootShell.Result r = RootShell.exec(cmd, 20);
                LogBus.raw("·· Magisk DenyList: " + (r.out == null ? "" : r.out));
                ui.post(new Runnable() {
                    @Override public void run() {
                        DialogKit.message(MainActivity.this, "STEALTH",
                                add ? "已写入 DenyList" : "已解除隐藏",
                                add ? "请确认 Magisk 已开启 Zygisk，然后强行停止目标应用再重新脱壳。\n"
                                        + "部分设备还需要 Shamiko 才会真正隐藏 ROOT。"
                                        : "目标已从 DenyList 移除，重启应用后生效。",
                                "知道了", null);
                    }
                });
            }
        }).start();
    }

    public void openUrl(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            copy("链接", url);
        }
    }

    public void copy(String label, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
            toast("已复制");
        } catch (Throwable t) {
            toast("复制失败");
        }
    }

    @Override
    public void onBackPressed() {
        if (tab != 0) {
            selectTab(TAB_HOME);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (logsPage != null) logsPage.destroy();
        pool.shutdownNow();
    }
}
