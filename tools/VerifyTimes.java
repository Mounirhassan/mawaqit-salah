import app.mounir.prayer.CalculationMethod;
import app.mounir.prayer.PrayerTimes;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Prints the five times for a place and method, for cross checking against published tables. */
public final class VerifyTimes {
    public static void main(String[] a) {
        String tzId = a[0];
        double lat = Double.parseDouble(a[1]);
        double lon = Double.parseDouble(a[2]);
        int y = Integer.parseInt(a[3]);
        int mo = Integer.parseInt(a[4]);
        int d = Integer.parseInt(a[5]);
        String methodId = a[6];
        int madhhab = a.length > 7 ? Integer.parseInt(a[7]) : 1;
        TimeZone tz = TimeZone.getTimeZone(tzId);
        CalculationMethod m = CalculationMethod.byId(methodId);
        PrayerTimes.Settings s = PrayerTimes.Settings.of(m, madhhab, null);
        long[] t = PrayerTimes.times(s, lat, lon, y, mo, d, tz);
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        f.setTimeZone(tz);
        String[] names = {"Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            sb.append(names[i]).append('=').append(f.format(new Date(t[i]))).append(' ');
        }
        System.out.println(tzId + " " + methodId + " " + y + "-" + mo + "-" + d + " " + sb);
    }
}
