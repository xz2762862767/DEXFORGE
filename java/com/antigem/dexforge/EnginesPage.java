package com.antigem.dexforge;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** List of every unpacking strategy with a one-tap runner. */
public class EnginesPage {

    private final MainActivity host;
    public final ScrollView root;
    private final LinearLayout list;
    private TextView paramsText;
    private TextView outText;

    public EnginesPage(MainActivity host) {
        this.host = host;
        root = new ScrollView(host);
        root.setBackgroundColor(Ui.BG);
        root.setFillViewport(true);
        root.setLayoutParams(new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        LinearLayout content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(22), Ui.dp(16), Ui.dp(22), Ui.dp(30));
        root.addView(content, new ScrollView.LayoutParams(Ui.MATCH, Ui.WRAP));

        content.addView(Ui.kicker("02 / STRATEGIES"));
        content.addView(Ui.spacer(10));
        content.addView(Ui.rule());
        content.addView(Ui.spacer(12));
        TextView t = Ui.h1("引擎");
        t.setTextSize(38);
        content.addView(t);
        content.addView(Ui.spacer(8));
        content.addView(Ui.body("每种策略对应一条独立的内存取证链路，可单独运行，也可交给「智能一键」自动编排。"));
        content.addView(Ui.spacer(20));

        list = Ui.column();
        content.addView(list);

        content.addView(Ui.spacer(22));
        LinearLayout params = Ui.card();
        params.addView(Ui.section("当前参数"));
        params.addView(Ui.spacer(10));
        paramsText = Ui.mono("", 10.2f, Ui.DIM);
        params.addView(paramsText);
        params.addView(Ui.spacer(6));
        outText = Ui.mono("", 10.2f, Ui.FAINT);
        outText.setMaxLines(1);
        outText.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        params.addView(outText);
        params.addView(Ui.spacer(14));
        TextView btn = Ui.ghostButton("前往设置调整");
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { host.selectTab(5); }
        });
        params.addView(btn);
        content.addView(params);

        content.addView(Ui.spacer(16));
        LinearLayout note = Ui.card();
        note.addView(Ui.section("说明"));
        note.addView(Ui.spacer(10));
        note.addView(Ui.body("冻结进程期间目标应用会短暂无响应，扫描结束后自动恢复。"
                + "若壳带反调试，请在「脚本」页先导出反检测脚本配合使用。"));
        content.addView(note);

        refresh();
    }

    public void refresh() {
        if (paramsText != null) {
            paramsText.setText("等待 " + host.prefs.waitSeconds() + "s  ·  上限 "
                    + host.prefs.maxScanMb() + "MB  ·  自动导出 "
                    + (host.prefs.autoExport() ? "开" : "关"));
        }
        if (outText != null) outText.setText(host.prefs.outDir());
        if (list == null) return;
        list.removeAllViews();
        int i = 1;
        for (final EngineType e : EngineType.values()) {
            LinearLayout card = Ui.card();
            LinearLayout top = Ui.row();

            TextView idx = Ui.mono(String.format("%02d", i++), 11f, Ui.FAINT);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(30), Ui.WRAP);
            idx.setLayoutParams(ilp);
            top.addView(idx);

            LinearLayout col = new LinearLayout(host);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
            LinearLayout nameRow = Ui.row();
            TextView et = Ui.text(e.title, 16.5f, Ui.TEXT);
            et.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
            nameRow.addView(et);
            nameRow.addView(Ui.spacer(8));
            nameRow.addView(Ui.badge(e.code));
            col.addView(nameRow);
            col.addView(Ui.spacer(7));
            TextView d = Ui.body(e.desc);
            d.setTextSize(12.2f);
            col.addView(d);
            top.addView(col);

            TextView run = Ui.miniButton(host.running ? "…" : "运行");
            run.setAlpha(host.running ? 0.4f : 1f);
            run.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!host.running) host.start(e);
                }
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.WRAP, Ui.WRAP);
            rlp.setMargins(Ui.dp(12), 0, 0, 0);
            run.setLayoutParams(rlp);
            top.addView(run);
            card.addView(top);

            card.addView(Ui.spacer(12));
            LinearLayout meta = Ui.row();
            meta.addView(Ui.badge(e.root ? "ROOT" : "NO ROOT"));
            meta.addView(Ui.spacer(6));
            meta.addView(Ui.badge(e.needsLaunch ? "启动进程" : "静态"));
            meta.addView(Ui.spaceWeight());
            if (e == host.selectedEngine) {
                meta.addView(Ui.badgeActive("当前选择"));
            }
            card.addView(meta);

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP);
            clp.setMargins(0, 0, 0, Ui.dp(10));
            list.addView(card, clp);
        }
    }
}
