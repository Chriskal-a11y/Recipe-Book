package com.chris.ourtime;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Her weekly schedule (her local time) and what it says for a given moment. */
public class Schedule {
    public enum Status { WORK, SLEEP, FREE }

    static class Rule { boolean[] days = new boolean[8]; LocalTime from; int toMin; Status kind; }

    final List<Rule> rules = new ArrayList<>();
    public final List<String> errors = new ArrayList<>();

    public Schedule(String text) {
        int n = 0;
        for (String raw : text.split("\n")) {
            n++;
            String line = raw.replaceAll("#.*", "").trim();
            if (line.isEmpty()) continue;
            try {
                String[] t = line.split("\\s+");
                if (t.length != 3) throw new IllegalArgumentException();
                Rule r = new Rule();
                parseDays(t[0], r.days);
                String[] tt = t[1].split("-");
                r.from = LocalTime.parse(pad(tt[0]));
                r.toMin = tt[1].trim().equals("24:00") ? 1440 : LocalTime.parse(pad(tt[1])).toSecondOfDay() / 60;
                String k = t[2].toLowerCase();
                if (k.startsWith("work")) r.kind = Status.WORK;
                else if (k.startsWith("sleep")) r.kind = Status.SLEEP;
                else if (k.startsWith("free")) r.kind = Status.FREE;
                else throw new IllegalArgumentException();
                rules.add(r);
            } catch (Exception e) {
                errors.add("Line " + n + " not understood: " + raw.trim());
            }
        }
    }

    private static String pad(String s) { s = s.trim(); return s.length() == 4 ? "0" + s : s; }

    private static int day(String s) {
        String[] names = {"mon", "tue", "wed", "thu", "fri", "sat", "sun"};
        String x = s.toLowerCase();
        for (int i = 0; i < 7; i++) if (x.startsWith(names[i])) return i + 1;
        throw new IllegalArgumentException();
    }

    private static void parseDays(String s, boolean[] out) {
        if (s.equalsIgnoreCase("daily")) { for (int i = 1; i <= 7; i++) out[i] = true; return; }
        for (String part : s.split(",")) {
            if (part.contains("-")) {
                String[] ab = part.split("-");
                int a = day(ab[0]), b = day(ab[1]);
                for (int i = a; ; i = i % 7 + 1) { out[i] = true; if (i == b) break; }
            } else out[day(part)] = true;
        }
    }

    /** Time blocks (start, end, kind) that touch the days around {@code t}. */
    private List<Object[]> blocks(LocalDateTime t, int daysAhead) {
        List<Object[]> out = new ArrayList<>();
        LocalDate d0 = t.toLocalDate().minusDays(1);
        for (int i = 0; i <= daysAhead + 1; i++) {
            LocalDate d = d0.plusDays(i);
            int dow = d.getDayOfWeek().getValue();
            for (Rule r : rules) {
                if (!r.days[dow]) continue;
                LocalDateTime s = d.atTime(r.from);
                LocalDateTime e = d.atStartOfDay().plusMinutes(r.toMin);
                if (!e.isAfter(s)) e = e.plusDays(1); // e.g. 22:00-02:00
                out.add(new Object[]{s, e, r.kind});
            }
        }
        return out;
    }

    public Status statusAt(LocalDateTime t) {
        boolean sleep = false, free = false;
        for (Object[] b : blocks(t, 0)) {
            if (!t.isBefore((LocalDateTime) b[0]) && t.isBefore((LocalDateTime) b[1])) {
                if (b[2] == Status.WORK) return Status.WORK;
                if (b[2] == Status.SLEEP) sleep = true; else free = true;
            }
        }
        return sleep && !free ? Status.SLEEP : Status.FREE;
    }

    private TreeSet<LocalDateTime> boundaries(LocalDateTime t) {
        TreeSet<LocalDateTime> set = new TreeSet<>();
        for (Object[] b : blocks(t, 8)) { set.add((LocalDateTime) b[0]); set.add((LocalDateTime) b[1]); }
        return set;
    }

    /** Next moment the status changes, or null. */
    public LocalDateTime nextChange(LocalDateTime t) {
        Status now = statusAt(t);
        for (LocalDateTime b : boundaries(t)) if (b.isAfter(t) && statusAt(b) != now) return b;
        return null;
    }

    /** Next moment a work block starts, or null. */
    public LocalDateTime nextWorkStart(LocalDateTime t) {
        for (LocalDateTime b : boundaries(t))
            if (b.isAfter(t) && statusAt(b) == Status.WORK && statusAt(b.minusSeconds(1)) != Status.WORK) return b;
        return null;
    }
}
