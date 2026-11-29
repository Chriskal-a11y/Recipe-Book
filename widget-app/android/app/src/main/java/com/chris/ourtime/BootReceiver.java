package com.chris.ourtime;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent i) {
        Updater.render(ctx);
        SyncJob.schedule(ctx);
        SyncJob.runNow(ctx);
    }
}
