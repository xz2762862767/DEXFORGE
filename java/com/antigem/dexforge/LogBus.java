package com.antigem.dexforge;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/** Thread-safe run log, shared by all pages. */
public final class LogBus {

    public interface Listener { void onLog(String line); }

    private static final List<Listener> listeners = new CopyOnWriteArrayList<Listener>();
    private static final List<String> lines = new ArrayList<String>();
    private static final int MAX = 1200;

    private LogBus() {}

    public static void add(Listener l) {
        if (l != null && !listeners.contains(l)) listeners.add(l);
    }

    public static void remove(Listener l) { listeners.remove(l); }

    public static void info(String msg) { log("··", msg); }
    public static void ok(String msg) { log("++", msg); }
    public static void warn(String msg) { log("!!", msg); }
    public static void err(String msg) { log("--", msg); }

    public static void log(String tag, String msg) {
        String stamp = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        emit(stamp + "  " + tag + "  " + msg);
    }

    /** Logs an already-formatted line (no tag prefix). */
    public static void raw(String line) {
        String stamp = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        emit(stamp + "  " + line);
    }

    private static void emit(String line) {
        synchronized (lines) {
            lines.add(line);
            while (lines.size() > MAX) lines.remove(0);
        }
        for (Listener l : listeners) {
            try { l.onLog(line); } catch (Throwable ignored) {}
        }
    }

    public static String dump() {
        synchronized (lines) {
            StringBuilder b = new StringBuilder();
            for (String s : lines) b.append(s).append('\n');
            return b.toString();
        }
    }

    public static int size() {
        synchronized (lines) { return lines.size(); }
    }

    public static void clear() {
        synchronized (lines) { lines.clear(); }
        for (Listener l : listeners) {
            try { l.onLog(""); } catch (Throwable ignored) {}
        }
    }
}
