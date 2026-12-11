package com.antigem.dexforge;

import android.content.Context;
import android.content.SharedPreferences;

/** Persistent settings. */
public final class Prefs {

    private static final String NAME = "dexforge";
    private static Prefs inst;

    private final SharedPreferences sp;

    private Prefs(Context c) { sp = c.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE); }

    public static synchronized Prefs get(Context c) {
        if (inst == null) inst = new Prefs(c);
        return inst;
    }

    public String outDir() { return sp.getString("out_dir", "/sdcard/DEXFORGE"); }
    public void setOutDir(String v) { sp.edit().putString("out_dir", v).apply(); }

    /** 0 = follow system, 1 = dark, 2 = light. */
    public int appearance() { return sp.getInt("appearance", 1); }
    public void setAppearance(int v) { sp.edit().putInt("appearance", v).apply(); }

    /** 0 = default, 1 = random, 2 = custom swatch. */
    public int accentMode() { return sp.getInt("accent_mode", 0); }
    public void setAccentMode(int v) { sp.edit().putInt("accent_mode", v).apply(); }

    public int accentColor() { return sp.getInt("accent_color", 0); }
    public void setAccentColor(int v) { sp.edit().putInt("accent_color", v).apply(); }

    /** Multi-round freeze capture, better against anti-debug shells. */
    public boolean strongMode() { return sp.getBoolean("strong_mode", true); }
    public void setStrongMode(boolean v) { sp.edit().putBoolean("strong_mode", v).apply(); }

    public int captureRounds() { return sp.getInt("capture_rounds", 3); }
    public void setCaptureRounds(int v) { sp.edit().putInt("capture_rounds", v).apply(); }

    public int captureGapMs() { return sp.getInt("capture_gap", 800); }
    public void setCaptureGapMs(int v) { sp.edit().putInt("capture_gap", v).apply(); }

    public int waitSeconds() { return sp.getInt("wait", 12); }
    public void setWaitSeconds(int v) { sp.edit().putInt("wait", v).apply(); }

    public int maxScanMb() { return sp.getInt("max_mb", 512); }
    public void setMaxScanMb(int v) { sp.edit().putInt("max_mb", v).apply(); }

    public boolean autoExport() { return sp.getBoolean("auto_export", true); }
    public void setAutoExport(boolean v) { sp.edit().putBoolean("auto_export", v).apply(); }

    public boolean autoRepair() { return sp.getBoolean("auto_repair", true); }
    public void setAutoRepair(boolean v) { sp.edit().putBoolean("auto_repair", v).apply(); }

    public boolean keepTemp() { return sp.getBoolean("keep_temp", false); }
    public void setKeepTemp(boolean v) { sp.edit().putBoolean("keep_temp", v).apply(); }

    public String fridaPath() { return sp.getString("frida_path", ""); }
    public void setFridaPath(String v) { sp.edit().putString("frida_path", v).apply(); }

    public String targetPkg() { return sp.getString("target", ""); }
    public void setTargetPkg(String v) { sp.edit().putString("target", v).apply(); }

    public void reset() {
        sp.edit().clear().apply();
    }
}
