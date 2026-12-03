package com.tempo.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;

import java.util.ArrayList;
import java.util.Calendar;

/**
 * Lets the Tempo launcher read focus/downtime state, today's screen time and which apps are blocked.
 * Only apps signed with Tempo's own key can call it.
 */
public class StateProvider extends ContentProvider {

    @Override
    public boolean onCreate() { return true; }

    private boolean trusted() {
        Context c = getContext();
        if (c == null) return false;
        int uid = Binder.getCallingUid();
        if (uid == Process.myUid()) return true;
        try {
            return c.getPackageManager().checkSignatures(uid, Process.myUid()) == PackageManager.SIGNATURE_MATCH;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if (!trusted()) return null;
        Context c = getContext();
        Store s = Store.get(c);
        Bundle b = new Bundle();
        long now = System.currentTimeMillis();
        if ("checkPin".equals(method)) {
            b.putBoolean("ok", !s.pinSet() || (arg != null && s.checkPin(arg)));
            return b;
        }
        if ("startSession".equals(method)) {
            int min = 25;
            try { min = Integer.parseInt(arg); } catch (Exception ignored) { }
            s.sessionStart = now;
            s.sessionUntil = now + Math.max(1, Math.min(600, min)) * 60000L;
            s.save();
            b.putLong("until", s.sessionUntil);
            return b;
        }
        if ("endSession".equals(method)) {
            s.sessionUntil = 0;
            s.save();
            return b;
        }
        if (!"state".equals(method)) return null;

        boolean downtime = !s.paused() && Rules.downtimeActive(s, Calendar.getInstance()) && !s.allowed("downtime");
        boolean session = s.inSession() && !s.allowed("session");
        boolean focus = downtime || session;
        b.putInt("version", 2);
        b.putBoolean("focus", focus);
        b.putBoolean("session", session && !downtime);
        b.putLong("focusStart", downtime ? focusStart(s, now) : session ? s.sessionStart : 0);
        b.putLong("focusEnd", downtime ? focusEnd(s, now) : session ? s.sessionUntil : 0);
        b.putBoolean("pin", s.pinSet());
        b.putInt("goalMin", s.goalMin);
        b.putStringArrayList("exempt", new ArrayList<>(s.exempt));

        // when the launcher should ask again (next start/end of downtime, end of a pause or a "15 more minutes")
        long re = Long.MAX_VALUE;
        long[] cands = {downtime ? focusEnd(s, now) : 0, nextStart(s, now), s.pauseUntil, s.allowedUntil("downtime"),
                s.sessionUntil, s.allowedUntil("session")};
        for (long t : cands) if (t > now && t < re) re = t;
        b.putLong("recheck", re == Long.MAX_VALUE ? 0 : re);

        if (extras != null && extras.getString("sincePkg") != null && extras.getLong("since") > 0) {
            Usage.DayStats st = Usage.compute(c, extras.getLong("since"), now, false);
            Long v = st.apps.get(extras.getString("sincePkg"));
            b.putLong("appSince", v == null ? 0 : v);
        }
        if (extras != null && extras.getBoolean("withUsage")) {
            Usage.DayStats t = Usage.today(c);
            b.putLong("todayMs", t.total());
            ArrayList<String> pk = extras.getStringArrayList("pkgs");
            ArrayList<String> blocked = new ArrayList<>();
            if (pk != null) for (String p : pk) {
                Rules.Decision d = Rules.checkApp(c, p, t.apps);
                if (d.block && d.kind != Rules.K_DOWNTIME && d.action != Store.ACT_NOTIFY) blocked.add(p);
            }
            b.putStringArrayList("blocked", blocked);
        }
        return b;
    }

    private static long at(long dayStart, int minutes) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(dayStart);
        c.set(Calendar.HOUR_OF_DAY, minutes / 60);
        c.set(Calendar.MINUTE, minutes % 60);
        return c.getTimeInMillis();
    }

    private static int minuteOfDay(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    static long focusEnd(Store s, long now) {
        long d0 = Usage.dayStart(now);
        if (s.dtStart < s.dtEnd) return at(d0, s.dtEnd);
        return minuteOfDay(now) >= s.dtStart ? at(Usage.addDays(d0, 1), s.dtEnd) : at(d0, s.dtEnd);
    }

    static long focusStart(Store s, long now) {
        long d0 = Usage.dayStart(now);
        if (s.dtStart < s.dtEnd) return at(d0, s.dtStart);
        return minuteOfDay(now) >= s.dtStart ? at(d0, s.dtStart) : at(Usage.addDays(d0, -1), s.dtStart);
    }

    static long nextStart(Store s, long now) {
        if (!s.dtOn || s.dtStart == s.dtEnd) return 0;
        long d0 = Usage.dayStart(now);
        for (int d = 0; d < 8; d++) {
            long day = Usage.addDays(d0, d);
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(day);
            long t = at(day, s.dtStart);
            if (t > now && (s.dtDays & (1 << Store.dayIndex(c))) != 0) return t;
        }
        return 0;
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
