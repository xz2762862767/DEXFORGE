package com.antigem.dexforge;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Panel dialogs that match the app's visual language. */
public final class DialogKit {

    private DialogKit() {}

    public static LinearLayout panel(boolean topRounded) {
        LinearLayout l = new LinearLayout(Ui.ctx());
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Ui.SURFACE);
        if (topRounded) {
            float r = Ui.dp(14);
            bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        } else {
            bg.setCornerRadius(Ui.dp(8));
        }
        l.setBackground(bg);
        return l;
    }

    public static Dialog sheet(Activity a, View body, float heightRatio) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(body);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.dimAmount = 0.72f;
            w.setAttributes(lp);
            DisplayMetrics dm = a.getResources().getDisplayMetrics();
            w.setLayout(LinearLayout.LayoutParams.MATCH_PARENT,
                    (int) (dm.heightPixels * heightRatio));
            w.setGravity(Gravity.BOTTOM);
        }
        return d;
    }

    /**
     * Scrollable message sheet with a pinned footer button.
     * Long packer reports can no longer push the button off screen (the old bug).
     */
    public static Dialog message(Activity a, String kicker, String title, String body,
                                 String positive, final Runnable after) {
        final LinearLayout panel = panel(true);
        panel.setPadding(0, Ui.dp(8), 0, 0);

        View handle = new View(a);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(3));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        handle.setLayoutParams(hlp);
        handle.setBackground(Ui.shape(Ui.LINE_HI, 0, 2));
        panel.addView(handle);

        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(22), Ui.dp(14), Ui.dp(22), Ui.dp(4));
        if (kicker != null) {
            head.addView(Ui.kicker(kicker));
            head.addView(Ui.spacer(8));
        }
        head.addView(Ui.h2(title == null ? "" : title));
        panel.addView(head);

        final TextView bodyView = Ui.body(body == null ? "" : body);
        bodyView.setTextIsSelectable(true);
        bodyView.setLineSpacing(Ui.dp(5), 1f);
        bodyView.setPadding(Ui.dp(22), Ui.dp(10), Ui.dp(22), Ui.dp(10));

        ScrollView scroll = new ScrollView(a);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f);
        scroll.setLayoutParams(slp);
        scroll.addView(bodyView, new ScrollView.LayoutParams(Ui.MATCH, Ui.WRAP));
        panel.addView(scroll);

        LinearLayout footer = new LinearLayout(a);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(Ui.dp(22), Ui.dp(6), Ui.dp(22), Ui.dp(20));
        TextView ok = Ui.primaryButton(positive == null ? "好的" : positive);
        footer.addView(ok);
        panel.addView(footer);

        int len = body == null ? 0 : body.length();
        float ratio = 0.86f;
        if (len < 120) ratio = 0.42f;
        else if (len < 300) ratio = 0.58f;
        else if (len < 700) ratio = 0.74f;

        final Dialog d = sheet(a, panel, ratio);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                if (after != null) after.run();
            }
        });
        d.show();
        Window w = d.getWindow();
        if (w != null) {
            DisplayMetrics dm = a.getResources().getDisplayMetrics();
            w.setLayout(LinearLayout.LayoutParams.MATCH_PARENT, (int) (dm.heightPixels * ratio));
            w.setGravity(Gravity.BOTTOM);
        }
        return d;
    }
}
