package com.tempo.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** All settings and stored stats. One shared in-memory instance, persisted to SharedPreferences as JSON. */
public class Store {

    // What happens when a limit is reached
    public static final int ACT_DEFAULT = -1, ACT_STRICT = 0, ACT_EXTEND = 1, ACT_HOME = 2, ACT_NOTIFY = 3, ACT_LOCKED = 4;
    public static final String[] ACTION_NAMES = {
            "Block (PIN needed to extend)",
            "Block, but allow extensions",
            "Send me to the home screen",
            "Just notify me",
            "Block without extensions"};
    public static final String[] ACTION_SHORT = {"Strict block", "Block + extend", "Go home", "Notify", "No extensions"};
    public static final String[] ACTION_HELP = {
            "Only your PIN can add more time",
            "+5 or +15 minutes from the block screen",
            "Closes the app and goes to the home screen",
            "A notification, nothing is blocked",
            "Locked until midnight. No extra time, not even with the PIN, and pausing doesn't lift it"};
    /** Order the actions are listed in pickers: strictest first. */
    public static final int[] ACTION_ORDER = {ACT_LOCKED, ACT_STRICT, ACT_EXTEND, ACT_HOME, ACT_NOTIFY};

    public static final String[] CATS = {"Social", "Games", "Entertainment", "News", "Productivity", "Other"};

    public static class Limit {
        public String key;
        public int wd, we;         // minutes per day; -1 = no limit that day
        public int action = ACT_DEFAULT;

        public Limit(String key, int wd, int we, int action) {
            this.key = key; this.wd = wd; this.we = we; this.action = action;
        }

        public int minutesToday() { return isWeekend(Calendar.getInstance()) ? we : wd; }

        JSONObject json() throws Exception {
            JSONObject o = new JSONObject();
            o.put("k", key); o.put("wd", wd); o.put("we", we); o.put("a", action);
            return o;
        }

        static Limit from(JSONObject o) {
            return new Limit(o.optString("k"), o.optInt("wd", -1), o.optInt("we", -1), o.optInt("a", ACT_DEFAULT));
        }
    }

    private static Store inst;

    public static synchronized Store get(Context c) {
        if (inst == null) inst = new Store(c.getApplicationContext());
        return inst;
    }

    private final SharedPreferences sp, hist, sites;

    public final LinkedHashMap<String, Limit> appLimits = new LinkedHashMap<>();
    public final LinkedHashMap<String, Limit> catLimits = new LinkedHashMap<>();
    public final LinkedHashMap<String, Limit> siteLimits = new LinkedHashMap<>();
    public final LinkedHashSet<String> exempt = new LinkedHashSet<>();
    public final LinkedHashSet<String> blockedApps = new LinkedHashSet<>();
    public final LinkedHashSet<String> blockedSites = new LinkedHashSet<>();
    public final LinkedHashSet<String> storeTerms = new LinkedHashSet<>();
    public final HashMap<String, String> catOverride = new HashMap<>();
    /** Apps switched off in their category: they don't count towards, or get blocked by, its limit. */
    public final LinkedHashSet<String> catExcluded = new LinkedHashSet<>();

    public boolean dtOn = false;
    public int dtStart = 22 * 60, dtEnd = 7 * 60;
    public int dtDays = 0x7F;        // bit 0 = Monday ... bit 6 = Sunday

    public int theme = 0;
    public boolean reels = false;
    private String dodgeDate = "";
    private int dodges = 0;
    public boolean shorts = false, warn5 = true, tamper = false, pinChanges = true, pinPause = true;
    public int defaultAction = ACT_EXTEND;
    /** Daily screen time goal in minutes ("keep it under"); 0 = no goal. */
    public int goalMin = 0;
    public String pinHash = null, pinSalt = null;
    public long pauseUntil = 0;
    /** Focus session started from the launcher: blocks like downtime until sessionUntil. */
    public long sessionStart = 0, sessionUntil = 0;

    public boolean inSession() { return sessionUntil > System.currentTimeMillis(); }

    private String extDate = "";
    private final HashMap<String, Integer> ext = new HashMap<>();
    private final HashMap<String, Long> tempAllow = new HashMap<>();
    private final HashMap<String, String> notified = new HashMap<>();

    private Store(Context c) {
        sp = c.getSharedPreferences("cfg", 0);
        hist = c.getSharedPreferences("hist", 0);
        sites = c.getSharedPreferences("sites", 0);
        load();
    }

    // ---------- persistence ----------

    private synchronized void load() {
        try {
            String raw = sp.getString("cfg", null);
            if (raw == null) { defaults(); return; }
            JSONObject o = new JSONObject(raw);
            readLimits(o.optJSONArray("appLimits"), appLimits);
            readLimits(o.optJSONArray("catLimits"), catLimits);
            readLimits(o.optJSONArray("siteLimits"), siteLimits);
            readSet(o.optJSONArray("exempt"), exempt);
            readSet(o.optJSONArray("blockedApps"), blockedApps);
            readSet(o.optJSONArray("blockedSites"), blockedSites);
            readSet(o.optJSONArray("storeTerms"), storeTerms);
            JSONObject co = o.optJSONObject("catOverride");
            if (co != null) for (Iterator<String> it = co.keys(); it.hasNext(); ) {
                String k = it.next(); catOverride.put(k, co.optString(k));
            }
            dtOn = o.optBoolean("dtOn", false);
            dtStart = o.optInt("dtStart", 22 * 60);
            dtEnd = o.optInt("dtEnd", 7 * 60);
            dtDays = o.optInt("dtDays", 0x7F);
            shorts = o.optBoolean("shorts", false);
            reels = o.optBoolean("reels", false);
            theme = o.optInt("theme", 0);
            dodgeDate = o.optString("dodgeDate", "");
            dodges = o.optInt("dodges", 0);
            warn5 = o.optBoolean("warn5", true);
            tamper = o.optBoolean("tamper", false);
            pinChanges = o.optBoolean("pinChanges", true);
            pinPause = o.optBoolean("pinPause", true);
            defaultAction = o.optInt("defaultAction", ACT_EXTEND);
            goalMin = o.optInt("goalMin", 0);
            readSet(o.optJSONArray("catExcluded"), catExcluded);
            pinHash = o.isNull("pinHash") ? null : o.optString("pinHash", null);
            pinSalt = o.isNull("pinSalt") ? null : o.optString("pinSalt", null);
            pauseUntil = o.optLong("pauseUntil", 0);
            sessionStart = o.optLong("sessionStart", 0);
            sessionUntil = o.optLong("sessionUntil", 0);
            extDate = o.optString("extDate", "");
            JSONObject e = o.optJSONObject("ext");
            if (e != null) for (Iterator<String> it = e.keys(); it.hasNext(); ) {
                String k = it.next(); ext.put(k, e.optInt(k));
            }
            JSONObject ta = o.optJSONObject("tempAllow");
            if (ta != null) for (Iterator<String> it = ta.keys(); it.hasNext(); ) {
                String k = it.next(); tempAllow.put(k, ta.optLong(k));
            }
            JSONObject nf = o.optJSONObject("notified");
            if (nf != null) for (Iterator<String> it = nf.keys(); it.hasNext(); ) {
                String k = it.next(); notified.put(k, nf.optString(k));
            }
        } catch (Exception ex) {
            defaults();
        }
    }

    private void defaults() {
        catLimits.clear();
        exempt.clear();
    }

    public synchronized void save() {
        try {
            JSONObject o = new JSONObject();
            o.put("appLimits", writeLimits(appLimits));
            o.put("catLimits", writeLimits(catLimits));
            o.put("siteLimits", writeLimits(siteLimits));
            o.put("exempt", new JSONArray(exempt));
            o.put("blockedApps", new JSONArray(blockedApps));
            o.put("blockedSites", new JSONArray(blockedSites));
            o.put("storeTerms", new JSONArray(storeTerms));
            o.put("catOverride", new JSONObject(catOverride));
            o.put("dtOn", dtOn); o.put("dtStart", dtStart); o.put("dtEnd", dtEnd); o.put("dtDays", dtDays);
            o.put("shorts", shorts); o.put("reels", reels); o.put("theme", theme);
            o.put("dodgeDate", dodgeDate); o.put("dodges", dodges);
            o.put("warn5", warn5); o.put("tamper", tamper);
            o.put("pinChanges", pinChanges); o.put("pinPause", pinPause);
            o.put("defaultAction", defaultAction); o.put("goalMin", goalMin);
            o.put("catExcluded", new JSONArray(catExcluded));
            o.put("pinHash", pinHash == null ? JSONObject.NULL : pinHash);
            o.put("pinSalt", pinSalt == null ? JSONObject.NULL : pinSalt);
            o.put("pauseUntil", pauseUntil);
            o.put("sessionStart", sessionStart);
            o.put("sessionUntil", sessionUntil);
            o.put("extDate", extDate);
            o.put("ext", new JSONObject(ext));
            o.put("tempAllow", new JSONObject(tempAllow));
            o.put("notified", new JSONObject(notified));
            sp.edit().putString("cfg", o.toString()).apply();
        } catch (Exception ignored) { }
    }

    private static void readLimits(JSONArray a, Map<String, Limit> into) {
        into.clear();
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) { Limit l = Limit.from(o); into.put(l.key, l); }
        }
    }

    private static JSONArray writeLimits(Map<String, Limit> m) throws Exception {
        JSONArray a = new JSONArray();
        for (Limit l : m.values()) a.put(l.json());
        return a;
    }

    private static void readSet(JSONArray a, Set<String> into) {
        into.clear();
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) into.add(a.optString(i));
    }

    // ---------- dates ----------

    public static boolean isWeekend(Calendar c) {
        int d = c.get(Calendar.DAY_OF_WEEK);
        return d == Calendar.SATURDAY || d == Calendar.SUNDAY;
    }

    /** 0 = Monday ... 6 = Sunday */
    public static int dayIndex(Calendar c) {
        return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
    }

    public static String dayKey(long t) {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(t);
    }

    public static String today() { return dayKey(System.currentTimeMillis()); }

    // ---------- extensions & temporary unlocks ----------

    private void rollDay() {
        String t = today();
        if (!t.equals(extDate)) { extDate = t; ext.clear(); }
    }

    public synchronized int extMinutes(String key) {
        rollDay();
        Integer v = ext.get(key);
        return v == null ? 0 : v;
    }

    public synchronized void addExt(String key, int min) {
        rollDay();
        ext.put(key, extMinutes(key) + min);
        save();
    }

    public synchronized boolean allowed(String key) {
        Long v = tempAllow.get(key);
        return v != null && v > System.currentTimeMillis();
    }

    public synchronized long allowedUntil(String key) {
        Long v = tempAllow.get(key);
        return v == null ? 0 : v;
    }

    public synchronized void allowFor(String key, long ms) {
        tempAllow.put(key, System.currentTimeMillis() + ms);
        // drop expired
        long now = System.currentTimeMillis();
        for (Iterator<Map.Entry<String, Long>> it = tempAllow.entrySet().iterator(); it.hasNext(); )
            if (it.next().getValue() < now) it.remove();
        save();
    }

    /** True the first time it is called today for this key. */
    public synchronized boolean firstToday(String key) {
        String t = today();
        if (t.equals(notified.get(key))) return false;
        notified.put(key, t);
        // prune old entries
        for (Iterator<Map.Entry<String, String>> it = notified.entrySet().iterator(); it.hasNext(); )
            if (!t.equals(it.next().getValue())) it.remove();
        notified.put(key, t);
        save();
        return true;
    }

    /** Counts how many times short-video feeds were blocked today; returns the new count. */
    public synchronized int dodge() {
        String t = today();
        if (!t.equals(dodgeDate)) { dodgeDate = t; dodges = 0; }
        dodges++;
        save();
        return dodges;
    }

    public boolean paused() { return pauseUntil > System.currentTimeMillis(); }

    // ---------- PIN ----------

    public boolean pinSet() { return pinHash != null; }

    public synchronized void setPin(String pin) {
        if (pin == null) { pinHash = null; pinSalt = null; tamper = false; save(); return; }
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        pinSalt = hex(b);
        pinHash = hash(pinSalt + pin);
        save();
    }

    public boolean checkPin(String pin) {
        return pinHash != null && pinHash.equals(hash(pinSalt + pin));
    }

    private static String hash(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest(s.getBytes("UTF-8")));
        } catch (Exception e) { return s; }
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    // ---------- usage history cache (past days only) ----------

    public JSONObject histGet(String day) {
        String s = hist.getString(day, null);
        if (s == null) return null;
        try { return new JSONObject(s); } catch (Exception e) { return null; }
    }

    public void histPut(String day, JSONObject o) {
        hist.edit().putString(day, o.toString()).apply();
    }

    // ---------- website usage ----------

    public synchronized HashMap<String, Long> siteUsage(String day) {
        HashMap<String, Long> m = new HashMap<>();
        try {
            JSONObject o = new JSONObject(sites.getString(day, "{}"));
            for (Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next(); m.put(k, o.optLong(k));
            }
        } catch (Exception ignored) { }
        return m;
    }

    public synchronized void addSiteUsage(String domain, long ms) {
        if (domain == null || ms <= 0) return;
        String day = today();
        HashMap<String, Long> m = siteUsage(day);
        Long v = m.get(domain);
        m.put(domain, (v == null ? 0 : v) + ms);
        SharedPreferences.Editor e = sites.edit().putString(day, new JSONObject(m).toString());
        // keep 35 days
        String cutoff = dayKey(System.currentTimeMillis() - 35L * 86400000L);
        for (String k : new ArrayList<>(sites.getAll().keySet())) if (k.compareTo(cutoff) < 0) e.remove(k);
        e.apply();
    }
}
