package com.antigem.dexforge;

import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

/** Landing page: root status, target selection, engine chips, one-tap run. */
public class HomePage {

    private final MainActivity host;
    public final ScrollView root;
    private final LinearLayout content;

    private LinearLayout rootCard;
    private LinearLayout targetHolder;
    private LinearLayout engineHolder;
    private TextView runBtn;
    private TextView runSub;
    private LinearLayout resultHolder;

    public HomePage(MainActivity host) {
        this.host = host;
        root = new ScrollView(host);
        root.setBackgroundColor(Ui.BG);
        root.setFillViewport(true);
        root.setLayoutParams(new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(22), Ui.dp(16), Ui.dp(22), Ui.dp(30));
        root.addView(content, new ScrollView.LayoutParams(Ui.MATCH, Ui.WRAP));

        content.addView(Ui.kicker("DEXFORGE — MEMORY UNPACKER"));
        content.addView(Ui.spacer(10));
        content.addView(Ui.rule());
        content.addView(Ui.spacer(12));
        TextView h = Ui.h1("脱壳");
        h.setTextSize(34);
        content.addView(h);
        content.addView(Ui.spacer(8));
        content.addView(Ui.body("从运行内存中取出加固应用的真实 DEX，自动修复文件头，可直接反编译。"));

        content.addView(Ui.spacer(16));
        LinearLayout stats = Ui.row();
        stats.addView(stat("08", "引擎"));
        stats.addView(stat("06", "脚本"));
        stats.addView(stat("14", "壳特征"));
        stats.addView(stat("ROOT", "必需"));
        content.addView(stats);

        content.addView(Ui.spacer(22));
        rootCard = Ui.card();
        content.addView(rootCard);

        content.addView(Ui.spacer(24));
        content.addView(Ui.section("目标应用"));
        content.addView(Ui.spacer(10));
        targetHolder = Ui.column();
        content.addView(targetHolder);

        content.addView(Ui.spacer(24));
        content.addView(Ui.section("脱壳方式"));
        content.addView(Ui.spacer(10));
        engineHolder = Ui.column();
        content.addView(engineHolder);

        content.addView(Ui.spacer(20));
        runBtn = Ui.primaryButton("一键脱壳");
        runBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (host.running) host.selectTab(4);
                else host.start(host.selectedEngine);
            }
        });
        content.addView(runBtn);
        runSub = Ui.mono("", 11f, Ui.FAINT);
        runSub.setGravity(Gravity.CENTER);
        runSub.setPadding(0, Ui.dp(10), 0, 0);
        content.addView(runSub);

        content.addView(Ui.spacer(10));
        LinearLayout ghostRow = Ui.row();
        TextView launch = Ui.ghostButton("启动应用");
        LinearLayout.LayoutParams g1 = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
        g1.setMargins(0, 0, Ui.dp(4), 0);
        launch.setLayoutParams(g1);
        launch.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { host.launchTarget(); }
        });
        TextView detect = Ui.ghostButton("识别加固");
        LinearLayout.LayoutParams g2 = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
        g2.setMargins(Ui.dp(4), 0, Ui.dp(4), 0);
        detect.setLayoutParams(g2);
        detect.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { host.identifyPacker(); }
        });
        TextView attach = Ui.ghostButton("附加抓取");
        LinearLayout.LayoutParams g3 = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
        g3.setMargins(Ui.dp(4), 0, 0, 0);
        attach.setLayoutParams(g3);
        attach.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { host.startAttach(); }
        });
        ghostRow.addView(launch);
        ghostRow.addView(detect);
        ghostRow.addView(attach);
        content.addView(ghostRow);
        TextView attachHint = Ui.mono("官方 App 建议先登录 / 进入首页，再点「附加抓取」", 10.5f, Ui.FAINT);
        attachHint.setPadding(Ui.dp(2), Ui.dp(10), 0, 0);
        content.addView(attachHint);

        content.addView(Ui.spacer(26));
        resultHolder = Ui.column();
        content.addView(resultHolder);

        content.addView(Ui.spacer(26));
        content.addView(Ui.divider());
        content.addView(Ui.spacer(14));
        TextView foot = Ui.mono("v1.4.0  ·  DEXFORGE LAB\n仅用于自有应用与已授权安全研究", 10f, Ui.FAINT);
        foot.setLineSpacing(Ui.dp(4), 1f);
        content.addView(foot);

        refresh();
    }

    private LinearLayout stat(String num, String label) {
        LinearLayout c = new LinearLayout(host);
        c.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
        c.setLayoutParams(lp);
        TextView n = Ui.mono(num, 16f, Ui.TEXT);
        n.setTypeface(android.graphics.Typeface.create("monospace", android.graphics.Typeface.BOLD));
        n.setLetterSpacing(0.05f);
        c.addView(n);
        c.addView(Ui.spacer(4));
        c.addView(Ui.mono(label, 10f, Ui.FAINT));
        return c;
    }

    public void refresh() {
        if (rootCard != null) buildRootCard();
        if (targetHolder != null) buildTarget();
        if (engineHolder != null) buildEngine();
        if (runBtn != null) {
            runBtn.setText(host.running ? "任务运行中 · 查看日志" : "开始脱壳");
            runBtn.setAlpha(host.running ? 0.55f : 1f);
            runSub.setText(host.running
                    ? "引擎已锁定 · 请保持目标应用在前台"
                    : host.selectedEngine.title + " · " + host.selectedEngine.code);
        }
        if (resultHolder != null) buildResult();
    }

    private void buildRootCard() {
        rootCard.removeAllViews();
        LinearLayout row = Ui.row();

        View dot = new View(host);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(9), Ui.dp(9));
        dlp.setMargins(0, 0, Ui.dp(12), 0);
        dot.setLayoutParams(dlp);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(host.rootOk ? Ui.ACCENT : Ui.FAINT);
        gd.setStroke(1, host.rootOk ? Ui.ACCENT : Ui.LINE_HI);
        dot.setBackground(gd);
        row.addView(dot);

        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        TextView t = Ui.text("ROOT 权限", 15.5f, Ui.TEXT);
        t.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        col.addView(t);
        TextView s = Ui.mono(host.rootState, 10.8f, host.rootOk ? Ui.DIM : Ui.FAINT);
        s.setPadding(0, Ui.dp(4), 0, 0);
        col.addView(s);
        row.addView(col);

        TextView btn = Ui.miniButton(host.rootChecked ? "重新检测" : "检测中…");
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                host.checkRoot(true);
            }
        });
        row.addView(btn);
        rootCard.addView(row);

        if (!host.rootChecked || !host.rootOk) {
            rootCard.addView(Ui.spacer(12));
            rootCard.addView(Ui.mono("需要 Magisk / KernelSU / APatch 授权，所有内存操作都在 su 下执行。",
                    10f, Ui.FAINT));
        }
    }

    private void buildTarget() {
        targetHolder.removeAllViews();
        LinearLayout card;
        if (host.target == null) {
            card = Ui.bareCard();
            LinearLayout row = Ui.row();
            FrameLayout plus = new FrameLayout(host);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44));
            plp.setMargins(0, 0, Ui.dp(14), 0);
            plus.setLayoutParams(plp);
            plus.setBackground(Ui.shape(0x00000000, Ui.LINE, 6));
            TextView p = Ui.text("+", 20f, Ui.DIM);
            p.setGravity(Gravity.CENTER);
            plus.addView(p);
            row.addView(plus);

            LinearLayout col = new LinearLayout(host);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
            col.addView(Ui.text("选择目标应用", 15.5f, Ui.TEXT));
            TextView hint = Ui.mono("从已安装应用中挑选", 10.8f, Ui.FAINT);
            hint.setPadding(0, Ui.dp(4), 0, 0);
            col.addView(hint);
            row.addView(col);
            row.addView(Ui.mono("›", 18f, Ui.FAINT));
            card.addView(row);
        } else {
            card = Ui.bareCard();
            LinearLayout row = Ui.row();
            FrameLayout box = new FrameLayout(host);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44));
            blp.setMargins(0, 0, Ui.dp(14), 0);
            box.setLayoutParams(blp);
            box.setBackground(Ui.shape(Ui.BG, Ui.LINE, 8));
            if (host.target.icon != null) {
                ImageView iv = new ImageView(host);
                iv.setImageDrawable(host.target.icon);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                int pad = Ui.dp(4);
                iv.setPadding(pad, pad, pad, pad);
                box.addView(iv, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
            }
            row.addView(box);

            LinearLayout col = new LinearLayout(host);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
            TextView name = Ui.text(host.target.label, 16f, Ui.TEXT);
            name.setMaxLines(1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(name);
            TextView pkg = Ui.mono(host.target.pkg, 10.8f, Ui.FAINT);
            pkg.setMaxLines(1);
            pkg.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            pkg.setPadding(0, Ui.dp(4), 0, 0);
            col.addView(pkg);
            row.addView(col);
            row.addView(Ui.mono("更换 ›", 11f, Ui.DIM));
            card.addView(row);
        }
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { host.pickTarget(); }
        });
        Ui.ripple(card, Ui.SURFACE, Ui.LINE, 6, Ui.softRipple());
        targetHolder.addView(card);
    }

    private void buildEngine() {
        engineHolder.removeAllViews();
        final EngineType e = host.selectedEngine;
        LinearLayout card = Ui.card();
        LinearLayout row = Ui.row();

        View bar = new View(host);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.dp(3), Ui.dp(52));
        blp.setMargins(0, 0, Ui.dp(14), 0);
        bar.setLayoutParams(blp);
        bar.setBackground(Ui.shape(Ui.ACCENT, 0, 2));
        row.addView(bar);

        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        TextView title = Ui.text(e.title, 17f, Ui.TEXT);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        col.addView(title);
        TextView desc = Ui.body(e.desc);
        desc.setTextSize(12.8f);
        desc.setPadding(0, Ui.dp(6), Ui.dp(10), 0);
        col.addView(desc);
        TextView meta = Ui.mono(e.code + "  ·  " + (e.root ? "ROOT" : "NO ROOT")
                + "  ·  " + (e.needsLaunch ? "启动进程" : "静态"), 10f, Ui.FAINT);
        meta.setPadding(0, Ui.dp(6), 0, 0);
        col.addView(meta);
        row.addView(col);

        TextView change = Ui.miniButton("更换");
        change.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showEnginePicker(); }
        });
        row.addView(change);
        card.addView(row);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showEnginePicker(); }
        });
        Ui.ripple(card, Ui.SURFACE, Ui.LINE, 8, Ui.softRipple());
        engineHolder.addView(card);

        TextView hint = Ui.mono("共 8 种引擎 · 点击查看全部 ›", 10.5f, Ui.FAINT);
        hint.setPadding(Ui.dp(4), Ui.dp(10), 0, 0);
        hint.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { host.selectTab(MainActivity.TAB_ENGINES); }
        });
        engineHolder.addView(hint);
    }

    private void showEnginePicker() {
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
        head.setPadding(Ui.dp(22), Ui.dp(14), Ui.dp(22), Ui.dp(8));
        head.addView(Ui.kicker("ENGINE"));
        head.addView(Ui.spacer(8));
        head.addView(Ui.h2("选择脱壳方式"));
        head.addView(Ui.spacer(6));
        head.addView(Ui.body("全部 8 种引擎，选择后会同步到首页和「引擎」页。"));
        panel.addView(head);

        ScrollView scroll = new ScrollView(host);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f);
        slp.setMargins(Ui.dp(18), Ui.dp(4), Ui.dp(18), Ui.dp(8));
        scroll.setLayoutParams(slp);
        LinearLayout list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        panel.addView(scroll);

        final Dialog dlg = DialogKit.sheet(host, panel, 0.84f);
        int i = 1;
        for (final EngineType e : EngineType.values()) {
            LinearLayout card = new LinearLayout(host);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(Ui.dp(14), Ui.dp(13), Ui.dp(14), Ui.dp(13));
            boolean selected = e == host.selectedEngine;
            card.setBackground(Ui.shape(selected ? Ui.SURFACE2 : Ui.SURFACE,
                    selected ? Ui.ACCENT : Ui.LINE, 6));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP);
            clp.setMargins(0, 0, 0, Ui.dp(9));
            card.setLayoutParams(clp);

            LinearLayout top = Ui.row();
            top.addView(Ui.mono(String.format(Locale.US, "%02d", i++), 10.5f, Ui.FAINT));
            top.addView(Ui.spacer(10));
            TextView name = Ui.text(e.title, 16f, Ui.TEXT);
            name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
            top.addView(name, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
            top.addView(selected ? Ui.badgeActive("当前") : Ui.badge(e.code));
            card.addView(top);
            card.addView(Ui.spacer(6));
            TextView d = Ui.body(e.desc);
            d.setTextSize(12.5f);
            card.addView(d);

            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    host.selectedEngine = e;
                    dlg.dismiss();
                    refresh();
                    host.engines.refresh();
                }
            });
            list.addView(card);
        }

        LinearLayout footer = new LinearLayout(host);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(Ui.dp(22), 0, Ui.dp(22), Ui.dp(18));
        TextView cancel = Ui.ghostButton("取消");
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        footer.addView(cancel);
        panel.addView(footer);
        dlg.show();
    }

    private void buildResult() {
        resultHolder.removeAllViews();
        Runner.Result r = host.lastResult;
        if (r == null) {
            LinearLayout hint = Ui.card();
            hint.addView(Ui.section("最近结果"));
            hint.addView(Ui.spacer(10));
            hint.addView(Ui.body("还没有脱壳记录。选择目标后开始，提取结果会同时写入 "
                    + host.prefs.outDir() + "。"));
            resultHolder.addView(hint);
            return;
        }

        LinearLayout card = Ui.card();
        LinearLayout top = Ui.row();
        top.addView(Ui.section("最近结果"));
        top.addView(Ui.spaceWeight());
        top.addView(Ui.mono(r.prettyDuration() + " · " + r.engine, 10.8f, Ui.FAINT));
        card.addView(top);
        card.addView(Ui.spacer(12));

        TextView big = Ui.text(r.dexes.size() + " 个 DEX", 26f, Ui.TEXT);
        big.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        card.addView(big);
        card.addView(Ui.spacer(6));
        card.addView(Ui.mono(r.prettyTotal() + (r.packer != null ? "  ·  " + r.packer.summary() : ""),
                10.8f, Ui.DIM));
        card.addView(Ui.spacer(14));

        int shown = Math.min(3, r.dexes.size());
        for (int i = 0; i < shown; i++) {
            DexCarver.Dex d = r.dexes.get(i);
            LinearLayout line = Ui.row();
            TextView nm = Ui.mono(d.file == null ? "?" : d.file.getName(), 11f, Ui.TEXT);
            nm.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
            nm.setMaxLines(1);
            nm.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            line.addView(nm);
            line.addView(Ui.mono(d.prettySize(), 10.8f, Ui.FAINT));
            line.addView(Ui.mono("  " + d.classes + " 类", 10.8f, Ui.FAINT));
            card.addView(line);
            card.addView(Ui.spacer(7));
        }
        if (r.dexes.size() > shown) {
            card.addView(Ui.mono("+" + (r.dexes.size() - shown) + " 个文件", 10.8f, Ui.FAINT));
        }
        if (r.dexes.isEmpty()) {
            card.addView(Ui.body("本次没有提取到 DEX。打开日志查看原因，可改用深度内存扫描。"));
        }

        card.addView(Ui.spacer(14));
        TextView report = Ui.ghostButton("查看完整报告");
        report.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { host.showReport(); }
        });
        card.addView(report);

        if (r.destDir != null && r.destDir.length() > 0) {
            card.addView(Ui.spacer(12));
            TextView path = Ui.mono(r.destDir, 10.8f, Ui.FAINT);
            path.setMaxLines(2);
            path.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            card.addView(path);
        }
        resultHolder.addView(card);
    }
}
