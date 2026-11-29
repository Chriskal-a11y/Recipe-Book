package com.chris.ourtime;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;
import android.widget.RemoteViews;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/** Draws the home-screen widget from saved data (no internet needed). */
public class Updater {

    /** Her time zone: the name her phone reported, or her UTC offset if the name is unknown here. */
    static ZoneId herZone(Store s) {
        String tz = s.get("her_tz", "");
        try { if (!tz.isEmpty()) return ZoneId.of(tz); } catch (Exception ignored) { }
        return ZoneOffset.ofTotalSeconds((int) s.getLong("her_offset_min", 0) * 60);
    }

    static String clockZoneId(ZoneId z) {
        if (z instanceof ZoneOffset) {
            String id = ((ZoneOffset) z).getId();
            return id.equals("Z") ? "GMT" : "GMT" + id;
        }
        return z.getId();
    }

    public static void render(Context ctx) {
        Store s = new Store(ctx);
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        int[] ids = m.getAppWidgetIds(new ComponentName(ctx, WidgetProvider.class));

        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget);
        long herUpdated = s.getLong("her_updated_ms", 0);
        Long nextAlarm = null;

        // Days until contract end
        try {
            long days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(s.contractEnd()));
            v.setTextViewText(R.id.days, days > 0 ? days + " days to go" : days == 0 ? "Last day!" : "Contract ended");
        } catch (Exception e) { v.setTextViewText(R.id.days, ""); }

        if (herUpdated == 0) {
            v.setImageViewResource(R.id.bg, R.drawable.bg_grey);
            v.setTextViewText(R.id.label, "Her time");
            v.setTextViewText(R.id.status, "Waiting for her phone");
            v.setTextViewText(R.id.cdLabel, "");
            v.setChronometer(R.id.countdown, SystemClock.elapsedRealtime(), "", false);
            v.setTextViewText(R.id.updated, "");
        } else {
            ZoneId z = herZone(s);
            v.setString(R.id.clock, "setTimeZone", clockZoneId(z));
            String zoneName = z.getId().contains("/") ? z.getId().substring(z.getId().lastIndexOf('/') + 1).replace('_', ' ') : "UTC" + (z.getId().equals("Z") ? "" : z.getId());
            v.setTextViewText(R.id.label, "Her time · " + zoneName);

            Schedule sch = new Schedule(s.schedule());
            LocalDateTime now = LocalDateTime.now(z);
            Schedule.Status st = sch.statusAt(now);
            int bg = st == Schedule.Status.WORK ? R.drawable.bg_red : st == Schedule.Status.SLEEP ? R.drawable.bg_blue : R.drawable.bg_green;
            v.setImageViewResource(R.id.bg, bg);
            v.setTextViewText(R.id.status, st == Schedule.Status.WORK ? "Working" : st == Schedule.Status.SLEEP ? "Sleeping" : "Free");

            LocalDateTime target = st == Schedule.Status.WORK ? sch.nextChange(now) : sch.nextWorkStart(now);
            if (target != null) {
                long ms = target.atZone(z).toInstant().toEpochMilli() - System.currentTimeMillis();
                v.setTextViewText(R.id.cdLabel, st == Schedule.Status.WORK ? "Shift ends in" : "Next shift in");
                v.setChronometer(R.id.countdown, SystemClock.elapsedRealtime() + ms, null, true);
                v.setChronometerCountDown(R.id.countdown, true);
            } else {
                v.setTextViewText(R.id.cdLabel, "");
                v.setChronometer(R.id.countdown, SystemClock.elapsedRealtime(), "", false);
            }
            LocalDateTime change = sch.nextChange(now);
            if (change != null) nextAlarm = change.atZone(z).toInstant().toEpochMilli() + 1000;

            String when = Instant.ofEpochMilli(herUpdated).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("EEE HH:mm"));
            v.setTextViewText(R.id.updated, "her phone checked in " + when);
        }

        Intent open = new Intent(ctx, MainActivity.class);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(ids, v);

        // Redraw at the next status change, and at least every hour (for the day counter).
        long hour = System.currentTimeMillis() + 3600_000L;
        scheduleRedraw(ctx, nextAlarm == null ? hour : Math.min(nextAlarm, hour));
    }

    static void scheduleRedraw(Context ctx, long at) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 1, new Intent(ctx, AlarmReceiver.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }
}
