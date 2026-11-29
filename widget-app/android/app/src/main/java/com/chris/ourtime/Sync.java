package com.chris.ourtime;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

/** One sync: send Chris's busy/sleep times, fetch her time zone, redraw the widget. */
public class Sync {
    static final long HOURS_AHEAD = 48;

    public static synchronized String run(Context ctx) {
        Store s = new Store(ctx);
        String result;
        try {
            long now = System.currentTimeMillis();
            JSONArray blocks = new JSONArray();
            boolean cal = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
            if (cal) addCalendar(ctx, now, blocks);
            addSleep(s, blocks);
            JSONObject me = new JSONObject()
                    .put("tz", TimeZone.getDefault().getID())
                    .put("offset_min", TimeZone.getDefault().getOffset(now) / 60000)
                    .put("blocks", blocks)
                    .put("calendar", cal)
                    .put("contract_end", s.contractEnd())
                    .put("updated_ms", now);
            Api.put(s.pairCode(), "chris", me);

            JSONObject all = Api.get(s.pairCode());
            JSONObject her = all.optJSONObject("her");
            if (her != null) {
                s.put("her_tz", her.optString("tz", ""));
                s.putLong("her_offset_min", her.optLong("offset_min", 0));
                s.putLong("her_updated_ms", her.optLong("updated_ms", 0));
            }
            result = "OK" + (cal ? "" : " (calendar not allowed yet)") + (her == null ? ", her widget not connected yet" : "");
        } catch (Exception e) {
            result = "Failed: " + e.getMessage();
        }
        s.put("last_sync", java.text.DateFormat.getDateTimeInstance().format(new java.util.Date()) + " - " + result);
        Updater.render(ctx);
        return result;
    }

    private static void addCalendar(Context ctx, long now, JSONArray out) throws Exception {
        Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(b, now - 6 * 3600_000L);
        ContentUris.appendId(b, now + HOURS_AHEAD * 3600_000L);
        String[] cols = {CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.AVAILABILITY,
                CalendarContract.Instances.SELF_ATTENDEE_STATUS, CalendarContract.Instances.VISIBLE};
        try (Cursor c = ctx.getContentResolver().query(b.build(), cols, null, null, CalendarContract.Instances.BEGIN)) {
            if (c == null) return;
            while (c.moveToNext()) {
                long st = c.getLong(0), en = c.getLong(1);
                boolean allDay = c.getInt(2) == 1;
                boolean freeEvent = c.getInt(3) == CalendarContract.Events.AVAILABILITY_FREE;
                boolean declined = c.getInt(4) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED;
                boolean visible = c.getInt(5) == 1;
                if (allDay || freeEvent || declined || !visible || en <= now) continue;
                out.put(new JSONObject().put("s", st).put("e", en).put("k", "busy"));
            }
        }
    }

    private static void addSleep(Store s, JSONArray out) throws Exception {
        ZoneId z = ZoneId.systemDefault();
        LocalTime from = LocalTime.parse(s.sleepFrom()), to = LocalTime.parse(s.sleepTo());
        LocalDate today = LocalDate.now(z);
        for (int i = -1; i <= 2; i++) {
            ZonedDateTime st = today.plusDays(i).atTime(from).atZone(z);
            ZonedDateTime en = today.plusDays(i).atTime(to).atZone(z);
            if (!en.isAfter(st)) en = en.plusDays(1);
            out.put(new JSONObject().put("s", st.toInstant().toEpochMilli()).put("e", en.toInstant().toEpochMilli()).put("k", "sleep"));
        }
    }
}
