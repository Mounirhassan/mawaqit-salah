package app.mounir.prayer;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Prayer time computation, on the device, with no network and no external library.
 *
 * The astronomy follows the well known PrayTimes formulation (sun declination and
 * equation of time from the low precision solar coordinates of Meeus), extended with
 * the calculation methods, the Asr madhhab and the per prayer minute adjustments
 * this app needs.
 */
public final class PrayerTimes {

    public static final int FAJR = 0;
    public static final int DHUHR = 1;
    public static final int ASR = 2;
    public static final int MAGHRIB = 3;
    public static final int ISHA = 4;
    public static final int COUNT = 5;

    /** Sunrise and sunset are taken at the standard refraction corrected altitude. */
    private static final double RISE_SET_ANGLE = 0.833;

    private PrayerTimes() {
    }

    /** Everything that changes the numbers, resolved from the user's settings. */
    public static final class Settings {
        public double fajrAngle = 19.5;
        public double ishaAngle = 17.5;
        public int ishaMinutes = 0;
        public double maghribAngle = 0;
        public int maghribMinutes = 0;
        public int asrFactor = 1;
        public int dhuhrMinutes = 0;
        public final int[] adjust = new int[COUNT];
        public final int[] temkin = new int[COUNT];

        public static Settings of(CalculationMethod method, int madhhab, int[] adjustMinutes) {
            Settings s = new Settings();
            s.fajrAngle = method.fajrAngle;
            s.ishaAngle = method.ishaAngle;
            s.ishaMinutes = method.ishaMinutes;
            s.maghribAngle = method.maghribAngle;
            s.maghribMinutes = method.maghribMinutes;
            if (method.temkin != null) {
                for (int i = 0; i < COUNT && i < method.temkin.length; i++) {
                    s.temkin[i] = method.temkin[i];
                }
            }
            s.asrFactor = madhhab == CalculationMethod.MADHHAB_HANAFI ? 2 : 1;
            if (adjustMinutes != null) {
                for (int i = 0; i < COUNT && i < adjustMinutes.length; i++) {
                    s.adjust[i] = adjustMinutes[i];
                }
            }
            return s;
        }
    }

    /** Times for one civil date at a place, as epoch milliseconds. */
    public static long[] times(Settings s, double lat, double lon, int year, int month, int day,
                               TimeZone tz) {
        Calendar cal = Calendar.getInstance(tz);
        cal.clear();
        cal.set(year, month - 1, day, 12, 0, 0);
        long noon = cal.getTimeInMillis();
        double tzHours = tz.getOffset(noon) / 3600000.0;

        cal.clear();
        cal.set(year, month - 1, day, 0, 0, 0);
        long midnight = cal.getTimeInMillis();

        double jd = julianDate(year, month, day) - lon / (15.0 * 24.0);

        double fajr = 5, sunrise = 6, dhuhr = 12, asr = 13, sunset = 18, maghrib = 18, isha = 18;
        for (int i = 0; i < 3; i++) {
            double f = sunAngleTime(jd, lat, s.fajrAngle, fajr / 24.0, true);
            double sr = sunAngleTime(jd, lat, RISE_SET_ANGLE, sunrise / 24.0, true);
            double dh = midDay(jd, dhuhr / 24.0) + s.dhuhrMinutes / 60.0;
            double a = asrTime(jd, lat, s.asrFactor, asr / 24.0);
            double ss = sunAngleTime(jd, lat, RISE_SET_ANGLE, sunset / 24.0, false);
            double mg;
            if (s.maghribMinutes > 0) {
                mg = ss + s.maghribMinutes / 60.0;
            } else if (s.maghribAngle > 0) {
                mg = sunAngleTime(jd, lat, s.maghribAngle, maghrib / 24.0, false);
            } else {
                mg = ss;
            }
            double is;
            if (s.ishaMinutes > 0) {
                is = mg + s.ishaMinutes / 60.0;
            } else {
                is = sunAngleTime(jd, lat, s.ishaAngle, isha / 24.0, false);
            }
            fajr = f;
            sunrise = sr;
            dhuhr = dh;
            asr = a;
            sunset = ss;
            maghrib = mg;
            isha = is;
        }

        double night = timeDiff(sunset, sunrise);
        fajr = adjustHighLat(fajr, sunrise, s.fajrAngle, night, true);
        isha = adjustHighLat(isha, sunset, s.ishaAngle > 0 ? s.ishaAngle : 18.0, night, false);

        double[] local = new double[COUNT];
        local[FAJR] = fajr;
        local[DHUHR] = dhuhr;
        local[ASR] = asr;
        local[MAGHRIB] = maghrib;
        local[ISHA] = isha;

        long[] out = new long[COUNT];
        for (int i = 0; i < COUNT; i++) {
            double hours = fixHour(local[i] + tzHours - lon / 15.0);
            long minutes = Math.round(hours * 60.0);
            out[i] = midnight + minutes * 60000L + (s.adjust[i] + s.temkin[i]) * 60000L;
        }
        return out;
    }

    /** Times for the date that {@code when} falls on. */
    public static long[] timesForDay(Settings s, double lat, double lon, TimeZone tz, long when) {
        Calendar cal = Calendar.getInstance(tz);
        cal.setTimeInMillis(when);
        return times(s, lat, lon, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH), tz);
    }

    /**
     * A rolling window of prayer times covering yesterday, today and tomorrow,
     * as {epochMillis, prayerIndex} pairs sorted by time.
     */
    public static long[][] window(Settings s, double lat, double lon, TimeZone tz, long when) {
        long[][] out = new long[COUNT * 3][2];
        int k = 0;
        for (int d = -1; d <= 1; d++) {
            long[] day = timesForDay(s, lat, lon, tz, when + d * 86400000L);
            for (int i = 0; i < COUNT; i++) {
                out[k][0] = day[i];
                out[k][1] = i;
                k++;
            }
        }
        java.util.Arrays.sort(out, new java.util.Comparator<long[]>() {
            @Override
            public int compare(long[] a, long[] b) {
                return Long.compare(a[0], b[0]);
            }
        });
        return out;
    }

    /** Index in the window of the next prayer strictly after {@code now}, or -1. */
    public static int nextIndex(long[][] window, long now) {
        for (int i = 0; i < window.length; i++) {
            if (window[i][0] > now) {
                return i;
            }
        }
        return -1;
    }

    /** Index in the window of the prayer that started most recently, or -1. */
    public static int previousIndex(long[][] window, long now) {
        int found = -1;
        for (int i = 0; i < window.length; i++) {
            if (window[i][0] <= now) {
                found = i;
            } else {
                break;
            }
        }
        return found;
    }

    /** H:MM:SS remaining, hours not padded. */
    public static String countdown(long millis) {
        long total = Math.max(0L, millis) / 1000L;
        long h = total / 3600L;
        long m = (total % 3600L) / 60L;
        long s = total % 60L;
        return String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s);
    }

    // ---- astronomy -------------------------------------------------------

    private static double julianDate(int year, int month, int day) {
        int y = year;
        int m = month;
        if (m <= 2) {
            y -= 1;
            m += 12;
        }
        double a = Math.floor(y / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + day + b - 1524.5;
    }

    private static double declination(double jd) {
        return sun(jd)[0];
    }

    /** {declination in degrees, equation of time in hours}. */
    private static double[] sun(double jd) {
        double d = jd - 2451545.0;
        double g = fixAngle(357.529 + 0.98560028 * d);
        double q = fixAngle(280.459 + 0.98564736 * d);
        double l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g));
        double e = 23.439 - 0.00000036 * d;
        double decl = Math.toDegrees(Math.asin(dsin(e) * dsin(l)));
        double ra = fixHour(Math.toDegrees(Math.atan2(dcos(e) * dsin(l), dcos(l))) / 15.0);
        return new double[]{decl, q / 15.0 - ra};
    }

    private static double midDay(double jd, double t) {
        return fixHour(12.0 - sun(jd + t)[1]);
    }

    private static double sunAngleTime(double jd, double lat, double angle, double t, boolean ccw) {
        double decl = declination(jd + t);
        double noon = midDay(jd, t);
        double x = (-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat));
        if (x > 1.0 || x < -1.0) {
            return Double.NaN;
        }
        double v = Math.toDegrees(Math.acos(x)) / 15.0;
        return noon + (ccw ? -v : v);
    }

    private static double asrTime(double jd, double lat, int factor, double t) {
        double decl = declination(jd + t);
        double angle = -Math.toDegrees(Math.atan(1.0 / (factor + Math.tan(Math.toRadians(Math.abs(lat - decl))))));
        return sunAngleTime(jd, lat, angle, t, false);
    }

    /**
     * Keeps Fajr and Isha inside the night when the sun never reaches the required
     * angle (high latitudes). Uses the angle based portion of the night, the rule
     * most authorities publish for those places.
     */
    private static double adjustHighLat(double time, double base, double angle, double night, boolean ccw) {
        double portion = angle / 60.0 * night;
        double diff = ccw ? timeDiff(time, base) : timeDiff(base, time);
        if (Double.isNaN(time) || diff > portion) {
            return base + (ccw ? -portion : portion);
        }
        return time;
    }

    private static double timeDiff(double a, double b) {
        return fixHour(b - a);
    }

    private static double fixHour(double h) {
        double r = h - 24.0 * Math.floor(h / 24.0);
        return r;
    }

    private static double fixAngle(double a) {
        return a - 360.0 * Math.floor(a / 360.0);
    }

    private static double dsin(double deg) {
        return Math.sin(Math.toRadians(deg));
    }

    private static double dcos(double deg) {
        return Math.cos(Math.toRadians(deg));
    }
}
