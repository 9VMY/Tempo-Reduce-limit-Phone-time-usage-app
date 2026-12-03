package com.tempo.app;

import android.content.Context;

import java.util.Calendar;
import java.util.Map;

/** Decides whether an app or website is allowed right now. */
public class Rules {

    public static final int K_NONE = 0, K_BLOCKED_APP = 1, K_DOWNTIME = 2, K_APP_LIMIT = 3, K_CAT_LIMIT = 4,
            K_SITE_BLOCK = 5, K_SITE_LIMIT = 6, K_STORE = 7, K_TAMPER = 8, K_SHORTS = 9, K_SESSION = 10;

    public static class Decision {
        public boolean block;
        public int kind = K_NONE;
        public String key = "", title = "", msg = "", target = "";
        public int action = Store.ACT_STRICT;
        public long remainingMs = Long.MAX_VALUE;  // smallest remaining budget when not blocked
        public String remainingKey = "", remainingLabel = "";
    }

    /** Packages that are never blocked, even in downtime. */
    public static boolean essential(Context c, String pkg) {
        return pkg.equals(c.getPackageName())
                || pkg.equals("com.android.settings")
                || pkg.equals("com.android.systemui")
                || pkg.contains("dialer") || pkg.equals("com.android.phone") || pkg.contains("incallui")
                || pkg.contains("emergency") || pkg.contains("permissioncontroller")
                || Usage.ignored(c).contains(pkg);
    }

    public static boolean downtimeActive(Store s, Calendar now) {
        if (!s.dtOn || s.dtStart == s.dtEnd) return false;
        int m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int today = Store.dayIndex(now);
        int yesterday = (today + 6) % 7;
        if (s.dtStart < s.dtEnd) {
            return (s.dtDays & (1 << today)) != 0 && m >= s.dtStart && m < s.dtEnd;
        }
        // overnight, e.g. 22:00 -> 07:00
        if (m >= s.dtStart) return (s.dtDays & (1 << today)) != 0;
        if (m < s.dtEnd) return (s.dtDays & (1 << yesterday)) != 0;
        return false;
    }

    static int minuteOf(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    public static String hm(int min) {
        return String.format("%02d:%02d", min / 60, min % 60);
    }

    private static int act(Store s, Store.Limit l) {
        return l.action == Store.ACT_DEFAULT ? s.defaultAction : l.action;
    }

    public static Decision checkApp(Context c, String pkg, Map<String, Long> today) {
        Store s = Store.get(c);
        Decision d = new Decision();
        d.target = pkg;
        if (pkg == null || essential(c, pkg) || s.exempt.contains(pkg)) return d;
        // Pausing lifts everything except limits set to "block without extensions".
        final boolean paused = s.paused();
        String name = Usage.label(c, pkg);

        if (!paused && s.blockedApps.contains(pkg) && !s.allowed("app:" + pkg)) {
            d.block = true; d.kind = K_BLOCKED_APP; d.key = "app:" + pkg; d.action = Store.ACT_STRICT;
            d.title = name + " is blocked";
            d.msg = "You chose to block this app.";
            return d;
        }

        // a focus session you started yourself; pausing doesn't lift it
        if (s.inSession() && !s.allowed("session")) {
            d.block = true; d.kind = K_SESSION; d.key = "session"; d.action = Store.ACT_STRICT;
            d.title = "Focus session";
            d.msg = name + " is paused until " + hm(minuteOf(s.sessionUntil)) + ". Stay focused.";
            return d;
        }

        if (!paused && downtimeActive(s, Calendar.getInstance()) && !s.allowed("downtime")) {
            d.block = true; d.kind = K_DOWNTIME; d.key = "downtime"; d.action = Store.ACT_STRICT;
            d.title = "It's downtime";
            d.msg = name + " is paused until " + hm(s.dtEnd) + ". Time to rest.";
            return d;
        }

        Store.Limit l = s.appLimits.get(pkg);
        if (l != null && (!paused || act(s, l) == Store.ACT_LOCKED)) {
            int min = l.minutesToday();
            if (min >= 0) {
                String key = "lim:" + pkg;
                long budget = (min + ext(s, l, key)) * 60000L;
                Long used = today.get(pkg);
                long u = used == null ? 0 : used;
                if (u >= budget) {
                    d.block = true; d.kind = K_APP_LIMIT; d.key = key; d.action = act(s, l);
                    d.title = min == 0 ? name + " is off today" : "Time's up for " + name;
                    d.msg = min == 0 ? "This app has no time today."
                            : "You've used " + Usage.fmt(u) + " of your " + Usage.fmtMin(min) + " daily limit.";
                    return d;
                }
                if (budget - u < d.remainingMs) {
                    d.remainingMs = budget - u; d.remainingKey = key; d.remainingLabel = name;
                }
            }
        }

        String cat = Usage.category(c, pkg);
        Store.Limit cl = s.catExcluded.contains(pkg) ? null : s.catLimits.get(cat);
        if (cl != null && (!paused || act(s, cl) == Store.ACT_LOCKED)) {
            int min = cl.minutesToday();
            if (min >= 0) {
                String key = "cat:" + cat;
                long budget = (min + ext(s, cl, key)) * 60000L;
                long u = categoryUsage(c, cat, today);
                if (u >= budget) {
                    d.block = true; d.kind = K_CAT_LIMIT; d.key = key; d.action = act(s, cl);
                    d.title = cat + " time is up";
                    d.msg = "You've used " + Usage.fmt(u) + " of your " + Usage.fmtMin(min) + " " + cat.toLowerCase()
                            + " limit today. " + name + " is in this category.";
                    return d;
                }
                if (budget - u < d.remainingMs) {
                    d.remainingMs = budget - u; d.remainingKey = key; d.remainingLabel = cat + " apps";
                }
            }
        }
        return d;
    }

    /** Extensions don't count on limits that are set to "block without extensions". */
    private static int ext(Store s, Store.Limit l, String key) {
        return act(s, l) == Store.ACT_LOCKED ? 0 : s.extMinutes(key);
    }

    /** Time today across the apps that count towards a category (not exempt, not switched off). */
    public static long categoryUsage(Context c, String cat, Map<String, Long> today) {
        Store s = Store.get(c);
        long u = 0;
        for (Map.Entry<String, Long> e : today.entrySet())
            if (!s.exempt.contains(e.getKey()) && !s.catExcluded.contains(e.getKey())
                    && cat.equals(Usage.category(c, e.getKey()))) u += e.getValue();
        return u;
    }

    /** True if a "no extensions" limit is already used up today, so it can't be loosened until midnight. */
    public static boolean lockedToday(Context c, Store.Limit l, long usedMs) {
        Store s = Store.get(c);
        if (l == null || act(s, l) != Store.ACT_LOCKED) return false;
        int min = l.minutesToday();
        return min >= 0 && usedMs >= min * 60000L;
    }

    public static int effectiveAction(Store s, Store.Limit l) { return act(s, l); }

    public static boolean domainMatches(String host, String domain) {
        return host.equals(domain) || host.endsWith("." + domain);
    }

    public static Decision checkSite(Context c, String host, Map<String, Long> siteToday) {
        Store s = Store.get(c);
        Decision d = new Decision();
        d.target = host;
        if (host == null) return d;
        final boolean paused = s.paused();
        for (String b : s.blockedSites) {
            if (!paused && domainMatches(host, b) && !s.allowed("site:" + b)) {
                d.block = true; d.kind = K_SITE_BLOCK; d.key = "site:" + b; d.action = Store.ACT_STRICT;
                d.title = b + " is blocked";
                d.msg = "You chose to block this website.";
                return d;
            }
        }
        for (Store.Limit l : s.siteLimits.values()) {
            if (!domainMatches(host, l.key)) continue;
            if (paused && act(s, l) != Store.ACT_LOCKED) continue;
            int min = l.minutesToday();
            if (min < 0) continue;
            String key = "slim:" + l.key;
            long budget = (min + ext(s, l, key)) * 60000L;
            long u = 0;
            for (Map.Entry<String, Long> e : siteToday.entrySet())
                if (domainMatches(e.getKey(), l.key)) u += e.getValue();
            if (u >= budget) {
                d.block = true; d.kind = K_SITE_LIMIT; d.key = key; d.action = act(s, l);
                d.title = "Time's up for " + l.key;
                d.msg = "You've used " + Usage.fmt(u) + " of your " + Usage.fmtMin(min) + " daily limit.";
                return d;
            }
            if (budget - u < d.remainingMs) {
                d.remainingMs = budget - u; d.remainingKey = key; d.remainingLabel = l.key;
            }
        }
        return d;
    }

    /** Normalises "https://www.m.Example.com/path" to "example.com". */
    public static String host(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase();
        if (s.isEmpty() || s.contains(" ")) return null;
        int i = s.indexOf("://");
        if (i >= 0) s = s.substring(i + 3);
        int slash = s.length();
        for (char ch : new char[]{'/', '?', '#', ':'}) {
            int j = s.indexOf(ch);
            if (j >= 0 && j < slash) slash = j;
        }
        s = s.substring(0, slash);
        if (s.startsWith("www.")) s = s.substring(4);
        if (s.startsWith("m.")) s = s.substring(2);
        if (!s.contains(".") || s.startsWith(".") || s.endsWith(".")) return null;
        return s;
    }
}
