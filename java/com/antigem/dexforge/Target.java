package com.antigem.dexforge;

import android.graphics.drawable.Drawable;

/** A launchable app the user can target. */
public class Target {
    public String pkg;
    public String label;
    public Drawable icon;
    public boolean system;

    public Target(String pkg, String label, Drawable icon, boolean system) {
        this.pkg = pkg;
        this.label = label;
        this.icon = icon;
        this.system = system;
    }
}
