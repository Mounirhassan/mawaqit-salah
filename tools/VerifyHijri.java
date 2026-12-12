import app.mounir.prayer.CalculationMethod;
import app.mounir.prayer.PrayerTimes;
import com.ibm.icu.util.IslamicCalendar;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Mirrors HijriMonthActivity: the same ICU calls, the same offset, the same
 * formatting, run on the desktop ICU so the conversion can be checked against a
 * published Umm al-Qura reference.
 */
public final class VerifyHijri {
    private static final String[][] MARKERS = {
            {"en", "AM", "PM"}, {"ar", "\u0635", "\u0645"}, {"fa", "\u0642.\u0638", "\u0628.\u0638"},
            {"ur", "\u0635", "\u0645"}, {"tr", "\u00d6\u00d6", "\u00d6S"}, {"fr", "AM", "PM"},
            {"it", "AM", "PM"}, {"es", "a. m.", "p. m."}, {"de", "vorm.", "nachm."}};

    /** Same rule as TimeFormat: the language's own before/after noon marker. */
    static String fmtTime(Locale locale, TimeZone zone, long millis, boolean use24) {
        java.util.Calendar c = java.util.Calendar.getInstance(zone, locale);
        c.setTimeInMillis(millis);
        int hour = c.get(java.util.Calendar.HOUR_OF_DAY);
        int minute = c.get(java.util.Calendar.MINUTE);
        if (use24) {
            return String.format(locale, "%02d:%02d", hour, minute);
        }
        int h12 = hour % 12;
        if (h12 == 0) {
            h12 = 12;
        }
        String marker = "AM";
        for (String[] row : MARKERS) {
            if (row[0].equals(locale.getLanguage())) {
                marker = hour < 12 ? row[1] : row[2];
            }
        }
        return String.format(locale, "%d:%02d", h12, minute) + " " + marker;
    }

    public static void main(String[] a) {
        String lang = a[0];
        String tzId = a[1];
        double lat = Double.parseDouble(a[2]);
        double lon = Double.parseDouble(a[3]);
        String methodId = a[4];
        int offset = Integer.parseInt(a[5]);
        int year = Integer.parseInt(a[6]);
        int month = Integer.parseInt(a[7]);

        Locale locale = new Locale(lang);
        TimeZone zone = TimeZone.getTimeZone(tzId);
        IslamicCalendar ic = new IslamicCalendar(com.ibm.icu.util.TimeZone.getTimeZone("UTC"), locale);
        ic.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        ic.clear();
        ic.set(year, month, 1);

        com.ibm.icu.util.ULocale ulocale =
                new com.ibm.icu.util.ULocale(locale.getLanguage() + "@calendar=islamic-umalqura");
        com.ibm.icu.text.SimpleDateFormat mf = new com.ibm.icu.text.SimpleDateFormat("MMMM yyyy", ulocale);
        com.ibm.icu.text.SimpleDateFormat mo = new com.ibm.icu.text.SimpleDateFormat("MMMM", ulocale);
        System.out.println("TITLE|" + mf.format(ic.getTime()));

        int days = ic.getActualMaximum(com.ibm.icu.util.Calendar.DAY_OF_MONTH);
        GregorianCalendar g = new GregorianCalendar(TimeZone.getTimeZone("UTC"), locale);
        GregorianCalendar display = new GregorianCalendar(zone, locale);
        SimpleDateFormat weekday = new SimpleDateFormat("EEEE", locale);
        SimpleDateFormat date = new SimpleDateFormat("d MMM yyyy", locale);
        date.setTimeZone(zone);
        boolean use24 = false;
        PrayerTimes.Settings s = PrayerTimes.Settings.of(CalculationMethod.byId(methodId),
                CalculationMethod.MADHHAB_SHAFII, null);

        for (int d = 1; d <= days; d++) {
            ic.clear();
            ic.set(year, month, d);
            g.setTimeInMillis(ic.getTimeInMillis());
            g.add(GregorianCalendar.DAY_OF_MONTH, offset);
            int gy = g.get(GregorianCalendar.YEAR);
            int gm = g.get(GregorianCalendar.MONTH) + 1;
            int gd = g.get(GregorianCalendar.DAY_OF_MONTH);
            display.clear();
            display.set(gy, gm - 1, gd, 12, 0, 0);
            long[] t = PrayerTimes.times(s, lat, lon, gy, gm, gd, zone);
            StringBuilder sb = new StringBuilder();
            sb.append("ROW|").append(d).append('|').append(weekday.format(display.getTime()))
              .append('|').append(date.format(display.getTime()));
            for (int i = 0; i < 5; i++) {
                sb.append('|').append(fmtTime(locale, zone, t[i], use24));
            }
            System.out.println(sb);
        }
        System.out.println("DAYS|" + days);
        System.out.println("MONTHNAME|" + mo.format(ic.getTime()));
    }
}
