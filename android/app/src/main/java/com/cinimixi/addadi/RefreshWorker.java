package com.cinimixi.addadi;

import android.appwidget.AppWidgetManager;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

public class RefreshWorker extends Worker {

    public RefreshWorker(@NonNull Context ctx, @NonNull WorkerParameters params) {
        super(ctx, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int only = getInputData().getInt("id", -1);
        int[] ids = only != -1 ? new int[]{only} : SubWidget.allIds(ctx);

        for (int id : ids) {
            String q = Store.channelId(ctx, id);
            if (q == null) q = Store.query(ctx, id);
            if (q == null) continue;
            try {
                Yt.Channel ch = Yt.fetch(ctx, q);
                boolean newChannel = !ch.id.equals(Store.channelId(ctx, id));
                Store.save(ctx, id, ch);
                if (newChannel || !Yt.avatarFile(ctx, ch.id).exists()) Yt.saveAvatar(ctx, ch);
            } catch (Yt.YtException e) {
                Store.setError(ctx, id, e.getMessage());
            } catch (Exception e) {
                Store.setError(ctx, id, "ما في نت");
            }
            SubWidget.render(ctx, mgr, id, false);
        }
        return Result.success();
    }
}
