package com.antigem.dexforge;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Live console for the running pipeline. */
public class LogsPage {

    private final MainActivity host;
    public final LinearLayout root;
    private final TextView console;
    private final ScrollView scroll;
    private final TextView status;
    private LogBus.Listener listener;

    public LogsPage(MainActivity host) {
        this.host = host;
        root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutParams(new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        LinearLayout head = new LinearLayout(host);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(22), Ui.dp(16), Ui.dp(22), Ui.dp(12));
        head.addView(Ui.kicker("05 / CONSOLE"));
        head.addView(Ui.spacer(8));
        head.addView(Ui.rule());
        head.addView(Ui.spacer(10));
        LinearLayout titleRow = Ui.row();
        TextView t = Ui.h1("日志");
        t.setTextSize(32);
        titleRow.addView(t);
        titleRow.addView(Ui.spaceWeight());
        status = Ui.mono("IDLE", 10.2f, Ui.FAINT);
        titleRow.addView(status);
        head.addView(titleRow);
        head.addView(Ui.spacer(8));
        head.addView(Ui.body("每条命令都在 su 下执行；这里的输出就是脱壳过程的完整证据链。"));
        root.addView(head);

        LinearLayout tools = Ui.row();
        tools.setPadding(Ui.dp(22), 0, Ui.dp(22), Ui.dp(12));
        TextView copy = Ui.miniButton("复制全部");
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { host.copy("DEXFORGE log", LogBus.dump()); }
        });
        TextView clear = Ui.miniButton("清空");
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                LogBus.clear();
                console.setText("");
            }
        });
        tools.addView(copy);
        tools.addView(Ui.spacer(8));
        tools.addView(clear);
        tools.addView(Ui.spaceWeight());
        TextView jump = Ui.miniButton("回到底部");
        jump.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { scrollToBottom(); }
        });
        tools.addView(jump);
        root.addView(tools);

        scroll = new ScrollView(host);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f);
        slp.setMargins(Ui.dp(16), 0, Ui.dp(16), Ui.dp(16));
        scroll.setLayoutParams(slp);
        scroll.setBackground(Ui.shape(Ui.SURFACE, Ui.LINE, 6));

        console = new TextView(host);
        console.setTextColor(Ui.TEXT);
        console.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10.5f);
        console.setTypeface(Typeface.MONOSPACE);
        console.setPadding(Ui.dp(14), Ui.dp(14), Ui.dp(14), Ui.dp(14));
        console.setLineSpacing(Ui.dp(3), 1f);
        console.setTextIsSelectable(true);
        console.setGravity(Gravity.START);
        scroll.addView(console, new ScrollView.LayoutParams(Ui.MATCH, Ui.WRAP));
        root.addView(scroll);

        console.setText(LogBus.dump());
        listener = new LogBus.Listener() {
            @Override public void onLog(final String line) {
                host.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (line.length() == 0) {
                            console.setText("");
                            return;
                        }
                        CharSequence cur = console.getText();
                        if (cur != null && cur.length() > 400000) {
                            console.setText(LogBus.dump());
                        } else {
                            console.append(line + "\n");
                        }
                        scrollToBottom();
                    }
                });
            }
        };
        LogBus.add(listener);
        scrollToBottom();
    }

    private void scrollToBottom() {
        scroll.post(new Runnable() {
            @Override public void run() {
                if (console.getLayout() != null) {
                    scroll.scrollTo(0, console.getLayout().getHeight());
                }
            }
        });
    }

    public void onShow() {
        console.setText(LogBus.dump());
        scrollToBottom();
        status.setText(host.running ? "RUNNING" : "IDLE");
        status.setTextColor(host.running ? Ui.TEXT : Ui.FAINT);
    }

    public void refreshStatus() {
        if (status != null) {
            status.setText(host.running ? "RUNNING" : "IDLE");
            status.setTextColor(host.running ? Ui.TEXT : Ui.FAINT);
        }
    }

    public void destroy() {
        if (listener != null) LogBus.remove(listener);
    }
}
