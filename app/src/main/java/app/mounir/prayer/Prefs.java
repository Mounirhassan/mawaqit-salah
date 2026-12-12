package app.mounir.prayer;

import android.content.Context;
import android.content.SharedPreferences;

/** All user choices, in one place. */
public final class Prefs {

    private static final String FILE = "mawaqit";
    public static final String[] LANGS = {"ar", "en", "fr", "tr", "fa", "ur", "it", "es", "de"};

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** Empty string means "follow the phone language". */
    public static String lang(Context c) {
        return sp(c).getString("lang", "");
    }

    public static void setLang(Context c, String lang) {
        sp(c).edit().putString("lang", lang).apply();
    }

    /** The language to render in, resolved against the phone language. */
    public static String effectiveLang(Context c) {
        String l = lang(c);
        if (l != null && l.length() > 0) {
            return l;
        }
        String system = java.util.Locale.getDefault().getLanguage();
        for (String s : LANGS) {
            if (s.equals(system)) {
                return s;
            }
        }
        return "en";
    }

    public static String methodId(Context c) {
        return sp(c).getString("method", CalculationMethod.EGYPT.id);
    }

    public static void setMethodId(Context c, String id) {
        sp(c).edit().putString("method", id).apply();
    }

    public static CalculationMethod method(Context c) {
        return CalculationMethod.byId(methodId(c));
    }

    public static int madhhab(Context c) {
        return sp(c).getInt("madhhab", CalculationMethod.MADHHAB_SHAFII);
    }

    public static void setMadhhab(Context c, int m) {
        sp(c).edit().putInt("madhhab", m).apply();
    }

    public static int[] adjust(Context c) {
        int[] out = new int[PrayerTimes.COUNT];
        for (int i = 0; i < PrayerTimes.COUNT; i++) {
            out[i] = sp(c).getInt("adj" + i, 0);
        }
        return out;
    }

    public static int adjust(Context c, int prayer) {
        return sp(c).getInt("adj" + prayer, 0);
    }

    public static void setAdjust(Context c, int prayer, int minutes) {
        int v = Math.max(-60, Math.min(60, minutes));
        sp(c).edit().putInt("adj" + prayer, v).apply();
    }

    public static PrayerTimes.Settings settings(Context c) {
        return PrayerTimes.Settings.of(method(c), madhhab(c), adjust(c));
    }

    public static boolean useGps(Context c) {
        return sp(c).getBoolean("gps", false);
    }

    public static void setUseGps(Context c, boolean on) {
        sp(c).edit().putBoolean("gps", on).apply();
    }

    public static boolean hasFix(Context c) {
        return sp(c).getBoolean("has", false);
    }

    public static void saveFix(Context c, double lat, double lon) {
        sp(c).edit().putString("fixLat", String.valueOf(lat)).putString("fixLon", String.valueOf(lon))
                .putBoolean("has", true).apply();
    }

    public static double fixLat(Context c) {
        return parse(sp(c).getString("fixLat", "0"));
    }

    public static double fixLon(Context c) {
        return parse(sp(c).getString("fixLon", "0"));
    }

    private static double parse(String s) {
        try {
            return Double.parseDouble(s);
        } catch (Exception e) {
            return 0;
        }
    }

    public static void setCity(Context c, City city) {
        sp(c).edit()
                .putString("cityKey", city.key())
                .putString("cityEn", city.en)
                .putString("cityCc", city.cc)
                .putString("cityTz", city.tz)
                .putString("cityLat", String.valueOf(city.lat))
                .putString("cityLon", String.valueOf(city.lon))
                .putBoolean("gps", false)
                .apply();
    }

    public static String cityEn(Context c) {
        return sp(c).getString("cityEn", "");
    }

    public static String cityCc(Context c) {
        return sp(c).getString("cityCc", "");
    }

    public static String cityTz(Context c) {
        return sp(c).getString("cityTz", "");
    }

    public static double cityLat(Context c) {
        return parse(sp(c).getString("cityLat", "30.60427"));
    }

    public static double cityLon(Context c) {
        return parse(sp(c).getString("cityLon", "32.27225"));
    }

    public static String cityKey(Context c) {
        return sp(c).getString("cityKey", "");
    }

    /** The ongoing notification is on unless the user turns it off. */
    public static boolean floating(Context c) {
        return sp(c).getBoolean("floating", true);
    }

    public static void setFloating(Context c, boolean on) {
        sp(c).edit().putBoolean("floating", on).apply();
    }

    /** Minutes before the prayer when the notification switches to a live countdown. */
    public static int countdownWindow(Context c) {
        return sp(c).getInt("window", 60);
    }

    public static void setCountdownWindow(Context c, int minutes) {
        sp(c).edit().putInt("window", minutes == 30 ? 30 : 60).apply();
    }

    /** Shifts the Hijri date by -1, 0 or +1 day to match the local sighting. */
    public static int hijriOffset(Context c) {
        return sp(c).getInt("hijriOffset", 0);
    }

    public static void setHijriOffset(Context c, int days) {
        sp(c).edit().putInt("hijriOffset", Math.max(-1, Math.min(1, days))).apply();
    }

    public static boolean notifAsked(Context c) {
        return sp(c).getBoolean("notifAsked", false);
    }

    public static void setNotifAsked(Context c, boolean asked) {
        sp(c).edit().putBoolean("notifAsked", asked).apply();
    }
}
