package com.froglauncher;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.PrintWriter;
import java.io.StringWriter;

/** If the launcher ever crashes, the error is saved and shown on screen the next time it opens,
 *  so it can be read and fixed (no cable or developer tools needed). */
public final class CrashCatcher {
    private CrashCatcher() {}

    public static void install(Context c) {
        Context app = c.getApplicationContext();
        Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            StringWriter sw = new StringWriter();
            e.printStackTrace(new PrintWriter(sw));
            app.getSharedPreferences("crash", Context.MODE_PRIVATE).edit().putString("last", sw.toString()).commit();
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    /** Shows the last crash instead of the launcher. Returns true if it did. Tap the text to clear it. */
    public static boolean showIfAny(Activity a) {
        String last = a.getSharedPreferences("crash", Context.MODE_PRIVATE).getString("last", null);
        if (last == null) return false;
        TextView tv = new TextView(a);
        tv.setText("Frog Launcher crashed. Tap to try again.\n\n" + last);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(13);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setPadding(30, 30, 30, 30);
        tv.setOnClickListener(v -> {
            a.getSharedPreferences("crash", Context.MODE_PRIVATE).edit().remove("last").commit();
            a.recreate();
        });
        ScrollView sv = new ScrollView(a);
        sv.setBackgroundColor(0xFF200000);
        sv.addView(tv);
        a.setContentView(sv);
        return true;
    }
}
