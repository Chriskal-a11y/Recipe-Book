package com.chris.ourtime;

import android.Manifest;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.provider.CalendarContract;

/** Background sync: every 15 minutes, right away when asked, and whenever the calendar changes. */
public class SyncJob extends JobService {
    static final int PERIODIC = 1, NOW = 2, CALENDAR = 3;

    @Override public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            Sync.run(getApplicationContext());
            if (params.getJobId() == CALENDAR) scheduleCalendarWatch(getApplicationContext());
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return true; }

    static void schedule(Context ctx) {
        JobScheduler js = ctx.getSystemService(JobScheduler.class);
        if (js.getPendingJob(PERIODIC) == null) {
            js.schedule(new JobInfo.Builder(PERIODIC, new ComponentName(ctx, SyncJob.class))
                    .setPeriodic(15 * 60 * 1000L)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build());
        }
        scheduleCalendarWatch(ctx);
    }

    static void scheduleCalendarWatch(Context ctx) {
        if (ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return;
        ctx.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(CALENDAR, new ComponentName(ctx, SyncJob.class))
                .addTriggerContentUri(new JobInfo.TriggerContentUri(CalendarContract.Events.CONTENT_URI,
                        JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS))
                .setTriggerContentUpdateDelay(20_000)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build());
    }

    static void runNow(Context ctx) {
        ctx.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(NOW, new ComponentName(ctx, SyncJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build());
    }
}
