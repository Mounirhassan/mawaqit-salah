package app.mounir.prayer;

import android.content.Context;

/** Human readable names for the calculation methods and the Asr madhhab. */
public final class Methods {

    private Methods() {
    }

    public static String label(Context c, CalculationMethod m) {
        String id = m.id;
        if ("umm_al_qura".equals(id)) {
            return c.getString(R.string.method_umm_al_qura);
        }
        if ("egypt".equals(id)) {
            return c.getString(R.string.method_egypt);
        }
        if ("mwl".equals(id)) {
            return c.getString(R.string.method_mwl);
        }
        if ("isna".equals(id)) {
            return c.getString(R.string.method_isna);
        }
        if ("karachi".equals(id)) {
            return c.getString(R.string.method_karachi);
        }
        if ("dubai".equals(id)) {
            return c.getString(R.string.method_dubai);
        }
        if ("kuwait".equals(id)) {
            return c.getString(R.string.method_kuwait);
        }
        if ("qatar".equals(id)) {
            return c.getString(R.string.method_qatar);
        }
        if ("singapore".equals(id)) {
            return c.getString(R.string.method_singapore);
        }
        if ("istanbul".equals(id)) {
            return c.getString(R.string.method_istanbul);
        }
        if ("tehran".equals(id)) {
            return c.getString(R.string.method_tehran);
        }
        return id;
    }

    public static String madhhabLabel(Context c, int madhhab) {
        return madhhab == CalculationMethod.MADHHAB_HANAFI
                ? c.getString(R.string.madhhab_hanafi) : c.getString(R.string.madhhab_shafii);
    }

    public static String prayerName(Context c, int prayer) {
        switch (prayer) {
            case PrayerTimes.FAJR:
                return c.getString(R.string.fajr);
            case PrayerTimes.DHUHR:
                return c.getString(R.string.dhuhr);
            case PrayerTimes.ASR:
                return c.getString(R.string.asr);
            case PrayerTimes.MAGHRIB:
                return c.getString(R.string.maghrib);
            default:
                return c.getString(R.string.isha);
        }
    }
}
