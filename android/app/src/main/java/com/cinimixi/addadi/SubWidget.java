package com.cinimixi.addadi;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;

import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.google.androidbrowserhelper.trusted.LauncherActivity;

import java.io.File;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class SubWidget extends AppWidgetProvider {

    public static final String ACTION_REFRESH = "com.cinimixi.addadi.REFRESH";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) render(ctx, mgr, id, false);
        schedulePeriodic(ctx);
        refreshNow(ctx, -1);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (ACTION_REFRESH.equals(intent.getAction())) {
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            if (id != -1) render(ctx, AppWidgetManager.getInstance(ctx), id, true);
            refreshNow(ctx, id);
        }
    }

    @Override
    public void onEnabled(Context ctx) { schedulePeriodic(ctx); }

    @Override
    public void onDisabled(Context ctx) {
        WorkManager.getInstance(ctx).cancelUniqueWork("addadi_periodic");
    }

    @Override
    public void onDeleted(Context ctx, int[] ids) {
        for (int id : ids) Store.delete(ctx, id);
    }

    // ===== التحديث =====
    static Constraints netConstraint() {
        return new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
    }

    public static void schedulePeriodic(Context ctx) {
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(RefreshWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(netConstraint()).build();
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("addadi_periodic", ExistingPeriodicWorkPolicy.KEEP, req);
    }

    public static void refreshNow(Context ctx, int widgetId) {
        OneTimeWorkRequest req = new OneTimeWorkRequest.Builder(RefreshWorker.class)
                .setConstraints(netConstraint())
                .setInputData(new Data.Builder().putInt("id", widgetId).build())
                .build();
        WorkManager.getInstance(ctx).enqueueUniqueWork("addadi_now_" + widgetId, ExistingWorkPolicy.REPLACE, req);
    }

    public static int[] allIds(Context ctx) {
        return AppWidgetManager.getInstance(ctx).getAppWidgetIds(new ComponentName(ctx, SubWidget.class));
    }

    // ===== الرسم =====
    static int piFlags() {
        int f = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) f |= PendingIntent.FLAG_IMMUTABLE;
        return f;
    }

    public static void render(Context ctx, AppWidgetManager mgr, int id, boolean refreshing) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget);
        NumberFormat nf = NumberFormat.getIntegerInstance(Locale.US);

        String cid = Store.channelId(ctx, id);
        long count = Store.count(ctx, id);
        String err = Store.error(ctx, id);

        if (cid == null) {
            v.setTextViewText(R.id.w_name, "عدّادي");
            v.setTextViewText(R.id.w_count, "—");
            v.setTextViewText(R.id.w_delta, "");
            v.setTextViewText(R.id.w_status, refreshing ? "عم يحدّث..." : (err != null ? err : "كبّس 🔄"));
            v.setImageViewResource(R.id.w_avatar, R.mipmap.ic_launcher);
        } else {
            v.setTextViewText(R.id.w_name, Store.title(ctx, id));
            if (Store.hidden(ctx, id)) {
                v.setTextViewText(R.id.w_count, "مخفي");
            } else {
                v.setTextViewText(R.id.w_count, count >= 0 ? nf.format(count) : "—");
            }

            long base = Store.dayBase(ctx, id);
            long day = (base >= 0 && count >= 0) ? count - base : 0;
            String dayTxt = "اليوم " + (day > 0 ? "+" : "") + nf.format(day);
            v.setTextViewText(R.id.w_delta, dayTxt);
            v.setTextColor(R.id.w_delta, day > 0 ? Color.parseColor("#22C55E")
                    : day < 0 ? Color.parseColor("#EF4444") : Color.parseColor("#9A9AAB"));

            long ld = Store.lastDelta(ctx, id);
            v.setViewVisibility(R.id.w_arrow, ld == 0 ? View.GONE : View.VISIBLE);
            v.setTextViewText(R.id.w_arrow, ld > 0 ? "▲" : "▼");
            v.setTextColor(R.id.w_arrow, ld > 0 ? Color.parseColor("#22C55E") : Color.parseColor("#EF4444"));

            String status;
            if (refreshing) status = "عم يحدّث...";
            else if (err != null) status = err;
            else {
                long t = Store.time(ctx, id);
                status = t > 0 ? "آخر تحديث " + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(t)) : "";
            }
            v.setTextViewText(R.id.w_status, status);

            File av = Yt.avatarFile(ctx, cid);
            Bitmap bmp = av.exists() ? BitmapFactory.decodeFile(av.getAbsolutePath()) : null;
            if (bmp != null) v.setImageViewBitmap(R.id.w_avatar, bmp);
            else v.setImageViewResource(R.id.w_avatar, R.mipmap.ic_launcher);
        }

        // زرّ التحديث
        Intent r = new Intent(ctx, SubWidget.class);
        r.setAction(ACTION_REFRESH);
        r.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        v.setOnClickPendingIntent(R.id.w_refresh, PendingIntent.getBroadcast(ctx, id, r, piFlags()));

        // كبسة عالويدجت بتفتح الأبليكيشن
        Intent open = new Intent(ctx, LauncherActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(ctx, 10000 + id, open, piFlags()));

        mgr.updateAppWidget(id, v);
    }
}
