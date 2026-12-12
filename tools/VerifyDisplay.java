import app.mounir.prayer.CalculationMethod;
import app.mounir.prayer.PrayerTimes;
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Shows what the app displays: the five times formatted in the city's own time
 * zone, in a given language. Used to prove the display zone follows the city.
 */
public final class VerifyDisplay {
    public static void main(String[] a) {
        String name = a[0];
        String tzId = a[1];
        double lat = Double.parseDouble(a[2]);
        double lon = Double.parseDouble(a[3]);
        int y = Integer.parseInt(a[4]);
        int mo = Integer.parseInt(a[5]);
        int d = Integer.parseInt(a[6]);
        String methodId = a[7];
        String lang = a[8];

        TimeZone zone = TimeZone.getTimeZone(tzId);
        CalculationMethod m = CalculationMethod.byId(methodId);
        PrayerTimes.Settings s = PrayerTimes.Settings.of(m, CalculationMethod.MADHHAB_SHAFII, null);
        long[] t = PrayerTimes.times(s, lat, lon, y, mo, d, zone);

        Locale locale = new Locale(lang);
        DateFormat f = DateFormat.getTimeInstance(DateFormat.SHORT, locale);
        f.setTimeZone(zone);
        String[] names = {"Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"};
        StringBuilder sb = new StringBuilder(name + " [" + tzId + "] " + lang + ": ");
        for (int i = 0; i < 5; i++) {
            sb.append(names[i]).append(' ').append(f.format(new Date(t[i]))).append("  ");
        }
        System.out.println(sb);
    }
}
