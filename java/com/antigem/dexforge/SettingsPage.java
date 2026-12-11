package com.antigem.dexforge;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

/** Parameters, export path and legal notes. */
public class SettingsPage {

    private final MainActivity host;
    public final ScrollView root;
    private final LinearLayout content;

    public SettingsPage(MainActivity host) {
        this.host = host;
        root = new ScrollView(host);
        root.setBackgroundColor(Ui.BG);
        root.setFillViewport(true);
        root.setLayoutParams(new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(22), Ui.dp(16), Ui.dp(22), Ui.dp(30));
        root.addView(content, new ScrollView.LayoutParams(Ui.MATCH, Ui.WRAP));

        build();
    }

    public void refresh() {
        content.removeAllViews();
        build();
    }

    private void build() {
        content.addView(Ui.kicker("06 / SETTINGS"));
        content.addView(Ui.spacer(10));
        content.addView(Ui.rule());
        content.addView(Ui.spacer(12));
        TextView t = Ui.h1("设置");
        t.setTextSize(34);
        content.addView(t);
        content.addView(Ui.spacer(8));
        content.addView(Ui.body("所有参数只影响脱壳流程，不会修改目标应用。"));

        content.addView(Ui.spacer(22));
        content.addView(Ui.section("外观"));
        content.addView(Ui.spacer(10));

        LinearLayout look = Ui.card();
        look.addView(appearanceSeg());
        look.addView(Ui.spacer(16));
        look.addView(Ui.section("主题色"));
        look.addView(Ui.spacer(10));
        HorizontalScrollView hs = new HorizontalScrollView(host);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(accentRow());
        look.addView(hs);
        look.addView(Ui.spacer(10));
        look.addView(Ui.mono("当前  " + ThemeManager.modeName(host.prefs.appearance())
                + "  ·  " + accentName(), 10.8f, Ui.FAINT));
        content.addView(look);

        content.addView(Ui.spacer(22));
        content.addView(Ui.section("输出"));
        content.addView(Ui.spacer(10));

        LinearLayout outCard = Ui.card();
        outCard.addView(row("输出目录", "提取结果与报告的落盘位置", host.prefs.outDir(),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        editText("输出目录", host.prefs.outDir(), new Callback() {
                            @Override public void onValue(String s) {
                                if (s.trim().length() > 0) {
                                    host.prefs.setOutDir(s.trim());
                                    refresh();
                                }
                            }
                        });
                    }
                }));
        outCard.addView(Ui.divider());
        outCard.addView(toggle("自动导出到存储", "完成后把 DEX 与报告复制到输出目录",
                host.prefs.autoExport(), new Runnable() {
                    @Override public void run() {
                        host.prefs.setAutoExport(!host.prefs.autoExport());
                        refresh();
                    }
                }));
        outCard.addView(Ui.divider());
        outCard.addView(toggle("保留原始内存镜像", "调试用，单次可能占用上百 MB",
                host.prefs.keepTemp(), new Runnable() {
                    @Override public void run() {
                        host.prefs.setKeepTemp(!host.prefs.keepTemp());
                        refresh();
                    }
                }));
        content.addView(outCard);

        content.addView(Ui.spacer(22));
        content.addView(Ui.section("采集"));
        content.addView(Ui.spacer(10));
        LinearLayout scanCard = Ui.card();
        scanCard.addView(stepper("加载等待", "启动后等待壳解密的最长时间", host.prefs.waitSeconds(), "s",
                3, 60, 1, new IntCallback() {
                    @Override public void onValue(int v) { host.prefs.setWaitSeconds(v); refresh(); }
                }));
        scanCard.addView(Ui.divider());
        scanCard.addView(stepper("扫描上限", "单个进程最多镜像的内存字节数", host.prefs.maxScanMb(), "MB",
                64, 2048, 64, new IntCallback() {
                    @Override public void onValue(int v) { host.prefs.setMaxScanMb(v); refresh(); }
                }));
        scanCard.addView(Ui.divider());
        scanCard.addView(toggle("强力捕获", "短冻结 + 多轮增量抓取，对抗反调试与延迟解密",
                host.prefs.strongMode(), new Runnable() {
                    @Override public void run() {
                        host.prefs.setStrongMode(!host.prefs.strongMode());
                        refresh();
                    }
                }));
        if (host.prefs.strongMode()) {
            scanCard.addView(Ui.divider());
            scanCard.addView(stepper("捕获轮数", "至少扫描几轮，轮数越多越稳", host.prefs.captureRounds(), "轮",
                    1, 6, 1, new IntCallback() {
                        @Override public void onValue(int v) { host.prefs.setCaptureRounds(v); refresh(); }
                    }));
            scanCard.addView(Ui.divider());
            scanCard.addView(stepper("轮询间隔", "每轮之间让目标继续解密", host.prefs.captureGapMs(), "ms",
                    300, 3000, 100, new IntCallback() {
                        @Override public void onValue(int v) { host.prefs.setCaptureGapMs(v); refresh(); }
                    }));
        }
        content.addView(scanCard);

        content.addView(Ui.spacer(22));
        content.addView(Ui.section("对抗检测"));
        content.addView(Ui.spacer(10));
        LinearLayout eva = Ui.card();
        eva.addView(row("ROOT 隐藏建议", "Magisk DenyList / Shamiko / KernelSU", "查看",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { showRootHideHelp(); }
                }));
        eva.addView(Ui.divider());
        eva.addView(row("Magisk 隐藏目标", "DenyList · 需要开启 Zygisk", "执行",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        DialogKit.message(host, "STEALTH", "写入 Magisk DenyList",
                                "将把当前目标应用加入 Magisk DenyList，让壳看不到 ROOT。\n\n"
                                        + "需要 Magisk 已开启 Zygisk；部分设备还需要 Shamiko。\n"
                                        + "执行后会强行停止目标应用，随后重新脱壳。",
                                "执行", new Runnable() {
                                    @Override public void run() { host.magiskDenyList(true); }
                                });
                    }
                }));
        eva.addView(Ui.divider());
        eva.addView(row("解除目标隐藏", "从 DenyList 中移除", "恢复",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { host.magiskDenyList(false); }
                }));
        eva.addView(Ui.divider());
        eva.addView(row("反调试说明", "检测到 ptrace / Frida 特征时自动脉冲捕获", "说明",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        DialogKit.message(host, "CAPTURE", "脉冲捕获怎么工作",
                                "1. 启动后 120–500ms 内冻结目标，缩短反调试代码的运行窗口\n"
                                        + "2. 每轮只冻结完成一次内存镜像，随后立刻恢复\n"
                                        + "3. 默认 3 轮流式抓取；识别到反调试特征时自动提升到 4 轮、350ms 间隔\n"
                                        + "4. 进程被杀会自动重启一次，抢在退出前抓取已解密的 DEX\n"
                                        + "5. 壳若检测 ROOT 后拒绝解密，需要先在系统层隐藏 ROOT",
                                "知道了", null);
                    }
                }));
        content.addView(eva);

        content.addView(Ui.spacer(22));
        content.addView(Ui.section("关于"));
        content.addView(Ui.spacer(10));
        LinearLayout about = Ui.card();
        about.addView(Ui.mono("DEXFORGE  ·  v1.3.1  ·  Release", 13f, Ui.TEXT));
        about.addView(Ui.spacer(8));
        about.addView(Ui.body("多引擎 Android 脱壳工作台。读取目标进程内存，定位运行时解密后的 DEX，"
                + "重算 SHA-1 与 Adler32 头部后输出，可直接交给 jadx / apktool。"));
        about.addView(Ui.spacer(12));
        about.addView(Ui.mono("引擎 08  ·  脚本 06  ·  壳特征 14", 10.8f, Ui.FAINT));
        about.addView(Ui.spacer(6));
        about.addView(Ui.mono("ROOT REQUIRED  ·  SELinux 需允许 su", 10.8f, Ui.FAINT));
        content.addView(about);

        content.addView(Ui.spacer(22));
        content.addView(Ui.section("开源 / 社群"));
        content.addView(Ui.spacer(10));
        LinearLayout contact = Ui.card();
        contact.addView(row("开源作者", "问题反馈与功能建议", "738631760",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { host.copy("作者", "738631760"); }
                }));
        contact.addView(Ui.divider());
        contact.addView(row("官方交流群", "QQ 群 · 欢迎反馈问题", "925920038",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { host.copy("交流群", "925920038"); }
                }));
        contact.addView(Ui.divider());
        contact.addView(row("项目仓库", "github.com/xz2762862767/DEXFORGE", "打开",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        host.openUrl("https://github.com/xz2762862767/DEXFORGE");
                    }
                }));
        contact.addView(Ui.divider());
        contact.addView(row("发布页面", "Releases · 最新 APK 与更新日志", "打开",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        host.openUrl("https://github.com/xz2762862767/DEXFORGE/releases");
                    }
                }));
        contact.addView(Ui.divider());
        contact.addView(row("问题反馈", "Issues · 识别遗漏 / 脱壳异常", "打开",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        host.openUrl("https://github.com/xz2762862767/DEXFORGE/issues");
                    }
                }));
        contact.addView(Ui.divider());
        contact.addView(row("开源协议", "MIT License · 可自由修改与分发", "MIT",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { host.copy("License", "MIT"); }
                }));
        content.addView(contact);

        content.addView(Ui.spacer(18));
        TextView reset = Ui.ghostButton("恢复默认设置");
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                host.prefs.reset();
                refresh();
                host.toast("已恢复默认设置");
            }
        });
        content.addView(reset);

        content.addView(Ui.spacer(18));
        TextView law = Ui.mono("本工具仅用于自有应用的安全研究、加固效果验证与授权测试。\n"
                + "请勿用于破解他人应用或规避版权保护。", 10.8f, Ui.FAINT);
        law.setLineSpacing(Ui.dp(5), 1f);
        content.addView(law);
    }


    private View appearanceSeg() {
        LinearLayout row = Ui.row();
        row.setLayoutParams(new LinearLayout.LayoutParams(Ui.WRAP, Ui.WRAP));
        int mode = host.prefs.appearance();
        String[] names = {"跟随系统", "随机", "深色", "浅色"};
        int[] modes = {ThemeManager.MODE_AUTO, ThemeManager.MODE_RANDOM,
                ThemeManager.MODE_DARK, ThemeManager.MODE_LIGHT};
        for (int i = 0; i < names.length; i++) {
            final int m = modes[i];
            TextView chip = Ui.chip(names[i], mode == m);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    host.prefs.setAppearance(m);
                    host.applyThemeChange();
                }
            });
            row.addView(chip);
        }
        HorizontalScrollView hs = new HorizontalScrollView(host);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(row);
        return hs;
    }

    private LinearLayout accentRow() {
        LinearLayout row = Ui.row();
        row.setLayoutParams(new LinearLayout.LayoutParams(Ui.WRAP, Ui.WRAP));
        boolean light = ThemeManager.isLight(host, host.prefs);
        int mode = host.prefs.accentMode();
        row.addView(swatch(ThemeManager.defaultAccent(light), "默认", "", mode == ThemeManager.ACCENT_DEFAULT,
                new Runnable() {
                    @Override public void run() {
                        host.prefs.setAccentMode(ThemeManager.ACCENT_DEFAULT);
                        host.applyThemeChange();
                    }
                }));
        row.addView(randomSwatch(mode == ThemeManager.ACCENT_RANDOM, new Runnable() {
            @Override public void run() {
                host.prefs.setAccentMode(ThemeManager.ACCENT_RANDOM);
                ThemeManager.rerollRandom();
                host.applyThemeChange();
            }
        }));
        for (final int c : ThemeManager.SWATCHES) {
            boolean selected = mode == ThemeManager.ACCENT_CUSTOM && host.prefs.accentColor() == c;
            row.addView(swatch(c, "", "", selected, new Runnable() {
                @Override public void run() {
                    host.prefs.setAccentMode(ThemeManager.ACCENT_CUSTOM);
                    host.prefs.setAccentColor(c);
                    host.applyThemeChange();
                }
            }));
        }
        return row;
    }

    private View randomSwatch(boolean selected, final Runnable click) {
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.WRAP, Ui.WRAP);
        clp.setMargins(0, 0, Ui.dp(14), 0);
        col.setLayoutParams(clp);

        FrameLayout ring = new FrameLayout(host);
        ring.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40)));
        ring.setBackground(circle(0x00000000, selected ? Ui.ACCENT : Ui.LINE_HI, selected ? 2 : 1));

        int[] dots = {ThemeManager.SWATCHES[0], ThemeManager.SWATCHES[1],
                ThemeManager.SWATCHES[2], ThemeManager.SWATCHES[3]};
        int[][] pos = {{0, 0}, {1, 0}, {0, 1}, {1, 1}};
        for (int i = 0; i < 4; i++) {
            View d = new View(host);
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(Ui.dp(11), Ui.dp(11));
            dlp.gravity = Gravity.CENTER;
            d.setLayoutParams(dlp);
            d.setTranslationX(pos[i][0] == 0 ? -Ui.dp(7) : Ui.dp(7));
            d.setTranslationY(pos[i][1] == 0 ? -Ui.dp(7) : Ui.dp(7));
            d.setBackground(circle(dots[i], 0, 0));
            ring.addView(d);
        }
        col.addView(ring);
        TextView l = Ui.mono("随机", 8.6f, selected ? Ui.TEXT : Ui.FAINT);
        l.setPadding(0, Ui.dp(6), 0, 0);
        col.addView(l);
        col.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { click.run(); }
        });
        return col;
    }

    private View swatch(int color, String label, String glyph, boolean selected, final Runnable click) {
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(Ui.WRAP, Ui.WRAP);
        clp.setMargins(0, 0, Ui.dp(14), 0);
        col.setLayoutParams(clp);

        FrameLayout ring = new FrameLayout(host);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40));
        ring.setLayoutParams(rlp);
        ring.setBackground(circle(0x00000000, selected ? Ui.ACCENT : Ui.LINE_HI, selected ? 2 : 1));
        if (glyph.length() > 0) {
            TextView q = Ui.mono(glyph, 12f, Ui.DIM);
            q.setGravity(Gravity.CENTER);
            ring.addView(q, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        } else {
            View inner = new View(host);
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Ui.dp(28), Ui.dp(28));
            ilp.gravity = Gravity.CENTER;
            inner.setLayoutParams(ilp);
            inner.setBackground(circle(color, Ui.LINE, 1));
            ring.addView(inner);
        }
        col.addView(ring);
        if (label.length() > 0) {
            TextView l = Ui.mono(label, 8.6f, selected ? Ui.TEXT : Ui.FAINT);
            l.setPadding(0, Ui.dp(6), 0, 0);
            col.addView(l);
        }
        col.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { click.run(); }
        });
        return col;
    }

    private android.graphics.drawable.GradientDrawable circle(int fill, int stroke, int width) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        d.setColor(fill);
        if (stroke != 0) d.setStroke(Ui.dp(width), stroke);
        return d;
    }

    private String accentName() {
        int mode = host.prefs.accentMode();
        if (mode == ThemeManager.ACCENT_RANDOM) return "随机";
        if (mode == ThemeManager.ACCENT_CUSTOM) {
            return String.format(Locale.US, "#%06X", 0xFFFFFF & host.prefs.accentColor());
        }
        return "默认";
    }

    private void showRootHideHelp() {
        DialogKit.message(host, "STEALTH", "隐藏 ROOT 建议",
                "Magisk：\n"
                        + "1. 设置里开启 Zygisk\n"
                        + "2. 配置 DenyList，勾选目标应用及其子进程\n"
                        + "3. 安装 Shamiko（黑名单模式无需勾选 Enforce）\n\n"
                        + "KernelSU / APatch：\n"
                        + "在超级用户列表里对目标关闭“显示 ROOT”/ 使用隐藏功能\n\n"
                        + "隐藏后先强行停止目标，再回到 DEXFORGE 重新脱壳。",
                "知道了", null);
    }

    private View row(String title, String desc, String value, View.OnClickListener click) {
        LinearLayout row = Ui.row();
        row.setPadding(Ui.dp(4), Ui.dp(14), Ui.dp(4), Ui.dp(14));
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        TextView tt = Ui.text(title, 15.5f, Ui.TEXT);
        tt.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        col.addView(tt);
        TextView d = Ui.mono(desc, 11f, Ui.FAINT);
        d.setPadding(0, Ui.dp(4), Ui.dp(12), 0);
        col.addView(d);
        row.addView(col);
        TextView v = Ui.mono(value, 12f, Ui.DIM);
        v.setMaxLines(2);
        v.setGravity(Gravity.END);
        v.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(120), Ui.WRAP));
        row.addView(v);
        row.addView(Ui.mono("›", 14f, Ui.FAINT));
        row.setClickable(true);
        row.setOnClickListener(click);
        return row;
    }

    private View toggle(String title, String desc, boolean on, final Runnable toggle) {
        LinearLayout row = Ui.row();
        row.setPadding(Ui.dp(4), Ui.dp(14), Ui.dp(4), Ui.dp(14));
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        TextView tt = Ui.text(title, 15.5f, Ui.TEXT);
        tt.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        col.addView(tt);
        TextView d = Ui.mono(desc, 11f, Ui.FAINT);
        d.setPadding(0, Ui.dp(4), Ui.dp(12), 0);
        col.addView(d);
        row.addView(col);
        row.addView(on ? Ui.badgeActive("开启") : Ui.badge("关闭"));
        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggle.run(); }
        });
        return row;
    }

    private View stepper(String title, String desc, final int value, final String unit,
                         final int min, final int max, final int step, final IntCallback cb) {
        LinearLayout row = Ui.row();
        row.setPadding(Ui.dp(4), Ui.dp(12), Ui.dp(4), Ui.dp(12));
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        TextView tt = Ui.text(title, 15.5f, Ui.TEXT);
        tt.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        col.addView(tt);
        TextView d = Ui.mono(desc, 11f, Ui.FAINT);
        d.setPadding(0, Ui.dp(4), Ui.dp(12), 0);
        col.addView(d);
        row.addView(col);

        TextView minus = Ui.miniButton("−");
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cb.onValue(Math.max(min, value - step)); }
        });
        TextView val = Ui.mono(value + " " + unit, 11.5f, Ui.TEXT);
        val.setGravity(Gravity.CENTER);
        val.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(64), Ui.WRAP));
        TextView plus = Ui.miniButton("+");
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cb.onValue(Math.min(max, value + step)); }
        });
        row.addView(minus);
        row.addView(val);
        row.addView(plus);
        return row;
    }

    private interface Callback { void onValue(String s); }
    private interface IntCallback { void onValue(int v); }

    private void editText(String title, String initial, final Callback cb) {
        LinearLayout panel = DialogKit.panel(false);
        panel.setPadding(Ui.dp(22), Ui.dp(20), Ui.dp(22), Ui.dp(18));
        panel.addView(Ui.kicker("CONFIG"));
        panel.addView(Ui.spacer(10));
        panel.addView(Ui.h2(title));
        panel.addView(Ui.spacer(14));

        final EditText input = new EditText(host);
        input.setText(initial);
        input.setSingleLine(true);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.FAINT);
        input.setTextSize(14f);
        input.setBackground(Ui.shape(Ui.SURFACE2, Ui.LINE, 4));
        input.setPadding(Ui.dp(14), Ui.dp(11), Ui.dp(14), Ui.dp(11));
        panel.addView(input);

        panel.addView(Ui.spacer(18));
        LinearLayout actions = Ui.row();
        TextView cancel = Ui.ghostButton("取消");
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
        l1.setMargins(0, 0, Ui.dp(5), 0);
        cancel.setLayoutParams(l1);
        TextView save = Ui.primaryButton("保存");
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
        l2.setMargins(Ui.dp(5), 0, 0, 0);
        save.setLayoutParams(l2);
        actions.addView(cancel);
        actions.addView(save);
        panel.addView(actions);

        final Dialog d = new Dialog(host);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(panel);
        d.show();
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.dimAmount = 0.7f;
            w.setAttributes(lp);
            int width = (int) (host.getResources().getDisplayMetrics().widthPixels * 0.86f);
            w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                cb.onValue(input.getText().toString());
            }
        });
    }
}
