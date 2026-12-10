package com.antigem.dexforge;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Vendor playbook: how each official enterprise shell protects and how DEXFORGE beats it. */
public class VendorsPage {

    private final MainActivity host;
    public final ScrollView root;
    private final LinearLayout list;

    public VendorsPage(MainActivity host) {
        this.host = host;

        root = new ScrollView(host);
        root.setBackgroundColor(Ui.BG);
        root.setFillViewport(true);
        root.setLayoutParams(new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        LinearLayout content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(22), Ui.dp(16), Ui.dp(22), Ui.dp(30));
        root.addView(content, new ScrollView.LayoutParams(Ui.MATCH, Ui.WRAP));

        content.addView(Ui.kicker("03 / VENDOR PLAYBOOK"));
        content.addView(Ui.spacer(10));
        content.addView(Ui.rule());
        content.addView(Ui.spacer(12));
        TextView t = Ui.h1("壳库");
        t.setTextSize(38);
        content.addView(t);
        content.addView(Ui.spacer(8));
        content.addView(Ui.body("官方企业加固逐家拆解：保护层、DEX 还原位置、推荐链路与难度。"
                + "所有商业壳最终都必须把明文 DEX 交给 ART，这就是可脱的根。"));
        content.addView(Ui.spacer(16));

        LinearLayout stats = Ui.row();
        stats.addView(stat(String.valueOf(PackerDB.SIGS.length), "厂商"));
        stats.addView(stat("06", "保护层"));
        stats.addView(stat("08", "引擎"));
        stats.addView(stat("06", "脚本"));
        content.addView(stats);

        content.addView(Ui.spacer(20));
        TextView hint = Ui.mono("逐家拆解 · 点击卡片切换到「引擎」页", 10.2f, Ui.FAINT);
        content.addView(hint);

        content.addView(Ui.spacer(14));
        list = Ui.column();
        content.addView(list);

        build();
    }

    private LinearLayout stat(String num, String label) {
        LinearLayout c = new LinearLayout(host);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        TextView n = Ui.mono(num, 15f, Ui.TEXT);
        n.setTypeface(android.graphics.Typeface.create("monospace", android.graphics.Typeface.BOLD));
        c.addView(n);
        c.addView(Ui.spacer(4));
        c.addView(Ui.mono(label, 10f, Ui.FAINT));
        return c;
    }

    private void build() {
        list.removeAllViews();
        int i = 1;
        for (final PackerDB.Sig s : PackerDB.SIGS) {
            LinearLayout card = Ui.card();
            LinearLayout top = Ui.row();
            top.addView(Ui.mono(String.format("%02d", i++), 10f, Ui.FAINT));
            top.addView(Ui.spacer(10));
            TextView name = Ui.text(s.name, 17.5f, Ui.TEXT);
            name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
            name.setMaxLines(1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            top.addView(name, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
            top.addView(Ui.badge(s.category));
            card.addView(top);

            card.addView(Ui.spacer(8));
            TextView meta = Ui.mono(s.vendor + "  ·  难度 " + s.difficulty + "  ·  "
                    + s.files.length + " 组特征", 10.2f, Ui.FAINT);
            card.addView(meta);
            card.addView(Ui.spacer(12));

            card.addView(Ui.section("保护层"));
            card.addView(Ui.spacer(6));
            TextView layers = Ui.mono(join(s.layers), 10.4f, Ui.DIM);
            layers.setLineSpacing(Ui.dp(4), 1f);
            card.addView(layers);

            card.addView(Ui.spacer(12));
            card.addView(Ui.section("DEX 还原位置"));
            card.addView(Ui.spacer(6));
            TextView rec = Ui.body(s.recovery);
            rec.setTextSize(12.4f);
            card.addView(rec);

            card.addView(Ui.spacer(12));
            card.addView(Ui.section("推荐链路"));
            card.addView(Ui.spacer(6));
            TextView chain = Ui.mono("内存映射 → 深度扫描 → 私有目录 → VDEX\n脚本  " + s.script,
                    10.4f, Ui.TEXT);
            chain.setLineSpacing(Ui.dp(4), 1f);
            card.addView(chain);

            card.addView(Ui.spacer(12));
            TextView note = Ui.mono("· " + s.note, 10.2f, Ui.FAINT);
            note.setLineSpacing(Ui.dp(4), 1f);
            card.addView(note);

            card.addView(Ui.spacer(14));
            LinearLayout actions = Ui.row();
            actions.addView(Ui.badge(s.preferDeep ? "DEEP 优先" : "MAP 优先"));
            actions.addView(Ui.spacer(6));
            actions.addView(Ui.badge("+ " + s.extraWait + "s 等待"));
            actions.addView(Ui.spaceWeight());
            TextView run = Ui.miniButton("用此厂商链路");
            run.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    host.selectedEngine = EngineType.AUTO;
                    host.selectTab(MainActivity.TAB_ENGINES);
                    host.toast("已选中 " + s.name + " 的推荐链路");
                }
            });
            actions.addView(run);
            card.addView(actions);

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP);
            clp.setMargins(0, 0, 0, Ui.dp(12));
            list.addView(card, clp);
        }
    }

    private String join(String[] arr) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < arr.length; i++) {
            if (i > 0) b.append("  ·  ");
            b.append(arr[i]);
        }
        return b.toString();
    }

    public void refresh() {
        // static playbook; nothing to refresh
    }
}
