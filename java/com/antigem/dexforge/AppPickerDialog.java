package com.antigem.dexforge;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Bottom sheet with a searchable list of installed apps. */
public class AppPickerDialog {

    public interface Callback { void onPick(Target t); }

    private final Activity a;
    private final Callback cb;
    private Dialog dialog;
    private final List<Target> all = new ArrayList<Target>();
    private final List<Target> shown = new ArrayList<Target>();
    private Adapter adapter;
    private LinearLayout loading;
    private ListView list;
    private TextView countLabel;

    public AppPickerDialog(Activity a, Callback cb) {
        this.a = a;
        this.cb = cb;
    }

    public void show() {
        final LinearLayout panel = DialogKit.panel(true);
        panel.setPadding(0, Ui.dp(8), 0, 0);

        View handle = new View(a);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(3));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        handle.setLayoutParams(hlp);
        handle.setBackground(Ui.shape(Ui.LINE_HI, 0, 2));
        panel.addView(handle);

        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dp(22), Ui.dp(16), Ui.dp(22), Ui.dp(12));
        head.addView(Ui.kicker("TARGET / SELECT APP"));
        head.addView(Ui.spacer(8));
        LinearLayout titleRow = Ui.row();
        TextView title = Ui.h1("选择应用");
        title.setTextSize(27);
        titleRow.addView(title);
        titleRow.addView(Ui.spaceWeight());
        countLabel = Ui.mono("—", 10.8f, Ui.FAINT);
        titleRow.addView(countLabel);
        head.addView(titleRow);
        panel.addView(head);

        final EditText search = new EditText(a);
        search.setHint("搜索应用名或包名");
        search.setHintTextColor(Ui.FAINT);
        search.setTextColor(Ui.TEXT);
        search.setTextSize(14f);
        search.setSingleLine(true);
        search.setBackground(Ui.shape(Ui.SURFACE2, Ui.LINE, 4));
        search.setPadding(Ui.dp(14), Ui.dp(11), Ui.dp(14), Ui.dp(11));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP);
        slp.setMargins(Ui.dp(22), 0, Ui.dp(22), Ui.dp(10));
        search.setLayoutParams(slp);
        panel.addView(search);

        FrameLayout body = new FrameLayout(a);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f);
        body.setLayoutParams(blp);

        list = new ListView(a);
        list.setDivider(new android.graphics.drawable.ColorDrawable(Ui.LINE));
        list.setDividerHeight(1);
        list.setCacheColorHint(0);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0x00000000));
        list.setVisibility(View.GONE);
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= shown.size()) return;
                Target t = shown.get(position);
                dialog.dismiss();
                cb.onPick(t);
            }
        });
        body.addView(list, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        loading = new LinearLayout(a);
        loading.setOrientation(LinearLayout.VERTICAL);
        loading.setGravity(Gravity.CENTER);
        ProgressBar pb = new ProgressBar(a);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.TEXT));
        loading.addView(pb);
        loading.addView(Ui.spacer(12));
        loading.addView(Ui.mono("正在读取已安装应用…", 10f, Ui.FAINT));
        body.addView(loading, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        panel.addView(body);

        dialog = DialogKit.sheet(a, panel, 0.88f);
        dialog.show();

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a1) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { filter(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });

        new Thread(new Runnable() {
            @Override public void run() {
                final List<Target> loaded = AppRepo.load(a);
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        all.clear();
                        all.addAll(loaded);
                        shown.clear();
                        shown.addAll(loaded);
                        adapter.notifyDataSetChanged();
                        countLabel.setText(all.size() + " APPS");
                        loading.setVisibility(View.GONE);
                        list.setVisibility(View.VISIBLE);
                    }
                });
            }
        }).start();
    }

    private void filter(String q) {
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.US);
        shown.clear();
        if (needle.length() == 0) {
            shown.addAll(all);
        } else {
            for (Target t : all) {
                if (t.label.toLowerCase(Locale.US).contains(needle)
                        || t.pkg.toLowerCase(Locale.US).contains(needle)) {
                    shown.add(t);
                }
            }
        }
        adapter.notifyDataSetChanged();
        countLabel.setText(shown.size() + " / " + all.size());
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int position) { return shown.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row;
            if (convertView instanceof LinearLayout) {
                row = (LinearLayout) convertView;
            } else {
                row = Ui.row();
                row.setPadding(Ui.dp(22), Ui.dp(11), Ui.dp(22), Ui.dp(11));
                row.setBackgroundColor(0x00000000);
            }
            row.removeAllViews();
            Target t = shown.get(position);

            FrameLayout iconBox = new FrameLayout(a);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(42), Ui.dp(42));
            ilp.setMargins(0, 0, Ui.dp(14), 0);
            iconBox.setLayoutParams(ilp);
            iconBox.setBackground(Ui.shape(Ui.SURFACE2, Ui.LINE, 6));
            if (t.icon != null) {
                ImageView iv = new ImageView(a);
                iv.setImageDrawable(t.icon);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                int pad = Ui.dp(3);
                iconBox.addView(iv, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
                iv.setPadding(pad, pad, pad, pad);
            }
            row.addView(iconBox);

            LinearLayout col = new LinearLayout(a);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, Ui.WRAP, 1f);
            col.setLayoutParams(clp);
            TextView label = Ui.text(t.label, 15.2f, Ui.TEXT);
            label.setMaxLines(1);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(label);
            TextView pkg = Ui.mono(t.pkg, 10.8f, Ui.FAINT);
            pkg.setMaxLines(1);
            pkg.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            col.addView(pkg);
            row.addView(col);

            if (t.system) {
                row.addView(Ui.badge("SYS"));
            }
            return row;
        }
    }
}
