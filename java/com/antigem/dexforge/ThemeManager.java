package com.antigem.dexforge;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;

/** Theme palettes: dark / light / follow system + accent color (default, random, custom). */
public final class ThemeManager {

    public static final int MODE_AUTO = 0;
    public static final int MODE_DARK = 1;
    public static final int MODE_LIGHT = 2;
    public static final int MODE_RANDOM = 3;

    public static final int ACCENT_DEFAULT = 0;
    public static final int ACCENT_RANDOM = 1;
    public static final int ACCENT_CUSTOM = 2;

    /** Curated accent palette, readable on both dark and light canvas. */
    public static final int[] SWATCHES = {
            0xFF4F8DF7, 0xFF2FB344, 0xFFE8A33D, 0xFFE5534B,
            0xFF9B7BF0, 0xFF21B7C4, 0xFFD96BC4, 0xFF8CB83A,
            0xFFF2793D, 0xFF5C7A99
    };

    private static Integer sessionRandom;
    private static Boolean sessionLight;

    private ThemeManager() {}

    public static boolean isLight(Context c, Prefs p) {
        int mode = p.appearance();
        if (mode == MODE_LIGHT) return true;
        if (mode == MODE_DARK) return false;
        if (mode == MODE_RANDOM) {
            if (sessionLight == null) sessionLight = Math.random() < 0.5;
            return sessionLight;
        }
        int ui = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return ui != Configuration.UI_MODE_NIGHT_YES;
    }

    public static int defaultAccent(boolean light) {
        return light ? 0xFF101010 : 0xFFFFFFFF;
    }

    public static int resolveAccent(Prefs p, boolean light) {
        int mode = p.accentMode();
        if (mode == ACCENT_CUSTOM) {
            int c = p.accentColor();
            return c == 0 ? defaultAccent(light) : c;
        }
        if (mode == ACCENT_RANDOM) {
            if (sessionRandom == null) {
                sessionRandom = SWATCHES[(int) (Math.random() * SWATCHES.length)];
            }
            return sessionRandom;
        }
        return defaultAccent(light);
    }

    public static void rerollRandom() { sessionRandom = null; sessionLight = null; }

    public static void apply(Context c, Prefs p) {
        boolean light = isLight(c, p);
        int accent = resolveAccent(p, light);
        int onAccent = contrastOn(accent);
        if (light) {
            Ui.apply(0xFFF6F6F2, 0xFFFFFFFF, 0xFFEFEFE9, 0xFFDEDED7, 0xFFC6C6BE,
                    0xFF101010, 0xFF5B5B56, 0xFF8D8D86, accent, onAccent, true);
        } else {
            Ui.apply(0xFF070707, 0xFF0D0D0D, 0xFF121212, 0xFF242424, 0xFF3A3A3A,
                    0xFFF4F4F4, 0xFF8E8E8E, 0xFF5C5C5C, accent, onAccent, false);
        }
    }

    public static int contrastOn(int color) {
        double lum = luminance(color);
        return lum > 0.55 ? 0xFF0A0A0A : 0xFFFFFFFF;
    }

    public static double luminance(int color) {
        double r = Color.red(color) / 255.0;
        double g = Color.green(color) / 255.0;
        double b = Color.blue(color) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    public static String modeName(int mode) {
        if (mode == MODE_DARK) return "深色";
        if (mode == MODE_LIGHT) return "浅色";
        if (mode == MODE_RANDOM) return "随机";
        return "跟随系统";
    }
}
