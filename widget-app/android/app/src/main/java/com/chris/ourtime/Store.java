package com.chris.ourtime;

import android.content.Context;
import android.content.SharedPreferences;
import java.security.SecureRandom;

/** All settings, saved on the phone. Easy-to-change values live here. */
public class Store {
    public static final String SUPABASE_URL = "https://dzdqplblyxpdzmtnwqab.supabase.co";
    public static final String SUPABASE_KEY = "sb_publishable_OW-fL59WYIxEnSa-rIfSuA_wtqo-H55";

    public static final String DEFAULT_CONTRACT_END = "2027-04-05";
    public static final String DEFAULT_SLEEP_FROM = "00:00";
    public static final String DEFAULT_SLEEP_TO = "08:00";
    public static final String DEFAULT_SCHEDULE =
            "# Her schedule, in HER local time.\n" +
            "# Each line: days  start-end  work or sleep\n" +
            "# Anything not listed counts as Free.\n" +
            "Mon-Sun  08:00-12:00  work   # morning shift\n" +
            "Mon-Fri  13:00-17:00  work   # overtime\n" +
            "Sat      13:00-15:00  work   # overtime\n" +
            "Mon-Sun  20:00-24:00  work   # night shift\n" +
            "Mon-Sun  00:00-07:00  sleep\n";

    private final SharedPreferences p;

    public Store(Context c) { p = c.getSharedPreferences("ourtime", Context.MODE_PRIVATE); }

    public String get(String k, String def) { return p.getString(k, def); }
    public long getLong(String k, long def) { return p.getLong(k, def); }
    public void put(String k, String v) { p.edit().putString(k, v).apply(); }
    public void putLong(String k, long v) { p.edit().putLong(k, v).apply(); }

    public String contractEnd() { return get("contract_end", DEFAULT_CONTRACT_END); }
    public String sleepFrom() { return get("sleep_from", DEFAULT_SLEEP_FROM); }
    public String sleepTo() { return get("sleep_to", DEFAULT_SLEEP_TO); }
    public String schedule() { return get("schedule", DEFAULT_SCHEDULE); }

    /** Secret code that links this app with her widget. Made once, on first start. */
    public String pairCode() {
        String c = p.getString("pair_code", null);
        if (c == null || c.length() < 16) {
            String abc = "abcdefghjkmnpqrstuvwxyz23456789";
            SecureRandom r = new SecureRandom();
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 24; i++) b.append(abc.charAt(r.nextInt(abc.length())));
            c = b.toString();
            p.edit().putString("pair_code", c).apply();
        }
        return c;
    }
}
