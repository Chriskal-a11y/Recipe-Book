package com.chris.ourtime;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

public class WidgetProvider extends AppWidgetProvider {
    @Override public void onUpdate(Context ctx, AppWidgetManager m, int[] ids) {
        Updater.render(ctx);
        SyncJob.schedule(ctx);
        SyncJob.runNow(ctx);
    }
    @Override public void onEnabled(Context ctx) { SyncJob.schedule(ctx); }
}
