package com.antigem.dexforge;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Enumerates launchable third-party apps. */
public final class AppRepo {

    private AppRepo() {}

    public static List<Target> load(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN, null);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(main, 0);
        Map<String, Target> map = new HashMap<String, Target>();
        String self = ctx.getPackageName();
        for (ResolveInfo ri : ris) {
            if (ri.activityInfo == null || ri.activityInfo.applicationInfo == null) continue;
            ApplicationInfo ai = ri.activityInfo.applicationInfo;
            String pkg = ai.packageName;
            if (self.equals(pkg)) continue;
            if (map.containsKey(pkg)) continue;
            CharSequence label = ai.loadLabel(pm);
            Drawable icon = null;
            try { icon = ai.loadIcon(pm); } catch (Throwable ignored) {}
            map.put(pkg, new Target(pkg, label == null ? pkg : label.toString(), icon,
                    (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0));
        }
        List<Target> list = new ArrayList<Target>(map.values());
        final Collator collator = Collator.getInstance(Locale.CHINA);
        Collections.sort(list, new Comparator<Target>() {
            @Override public int compare(Target a, Target b) {
                return collator.compare(a.label, b.label);
            }
        });
        return list;
    }
}
