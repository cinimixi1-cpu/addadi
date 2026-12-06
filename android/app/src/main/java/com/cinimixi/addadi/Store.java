package com.cinimixi.addadi;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** بيحفظ معلومات كل ويدجت */
public class Store {
    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("addadi_widgets", Context.MODE_PRIVATE);
    }

    public static void setQuery(Context c, int id, String q) { p(c).edit().putString(id + "_q", q).apply(); }
    public static String query(Context c, int id) { return p(c).getString(id + "_q", null); }
    public static String channelId(Context c, int id) { return p(c).getString(id + "_cid", null); }
    public static String title(Context c, int id) { return p(c).getString(id + "_title", ""); }
    public static long count(Context c, int id) { return p(c).getLong(id + "_count", -1); }
    public static long lastDelta(Context c, int id) { return p(c).getLong(id + "_ldelta", 0); }
    public static long dayBase(Context c, int id) { return p(c).getLong(id + "_daybase", -1); }
    public static long time(Context c, int id) { return p(c).getLong(id + "_time", 0); }
    public static boolean hidden(Context c, int id) { return p(c).getBoolean(id + "_hidden", false); }
    public static String error(Context c, int id) { return p(c).getString(id + "_err", null); }

    public static void setError(Context c, int id, String e) { p(c).edit().putString(id + "_err", e).apply(); }

    public static void save(Context c, int id, Yt.Channel ch) {
        SharedPreferences sp = p(c);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        long old = sp.getLong(id + "_count", -1);
        SharedPreferences.Editor e = sp.edit();
        // إذا تغيّرت الشانل، منبلّش من جديد
        if (!ch.id.equals(sp.getString(id + "_cid", ""))) {
            old = -1;
            e.putLong(id + "_ldelta", 0);
        }
        if (!today.equals(sp.getString(id + "_day", "")) || old < 0) {
            e.putString(id + "_day", today);
            e.putLong(id + "_daybase", ch.subs);
        }
        if (old >= 0 && ch.subs != old) e.putLong(id + "_ldelta", ch.subs - old);
        e.putString(id + "_cid", ch.id);
        e.putString(id + "_title", ch.title);
        e.putLong(id + "_count", ch.subs);
        e.putBoolean(id + "_hidden", ch.hidden);
        e.putLong(id + "_time", System.currentTimeMillis());
        e.remove(id + "_err");
        e.apply();
    }

    public static void delete(Context c, int id) {
        SharedPreferences.Editor e = p(c).edit();
        for (String k : new String[]{"_q", "_cid", "_title", "_count", "_ldelta", "_day", "_daybase", "_time", "_hidden", "_err"})
            e.remove(id + k);
        e.apply();
    }
}
