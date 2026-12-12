import app.mounir.prayer.CalculationMethod;
import app.mounir.prayer.PrayerTimes;
import com.ibm.icu.util.IslamicCalendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

/** How long one whole Hijri month costs: 30 Umm al-Qura dates plus 30 x 5 prayer times. */
public final class BenchHijri {
    public static void main(String[] a) {
        Locale locale = new Locale("ar");
        TimeZone zone = TimeZone.getTimeZone("Africa/Cairo");
        PrayerTimes.Settings s = PrayerTimes.Settings.of(CalculationMethod.byId("egypt"), 1, null);
        IslamicCalendar ic = new IslamicCalendar(com.ibm.icu.util.TimeZone.getTimeZone("UTC"), locale);
        ic.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        GregorianCalendar g = new GregorianCalendar(TimeZone.getTimeZone("UTC"), locale);
        long sink = 0;
        for (int round = 0; round < 200; round++) {
            long started = System.nanoTime();
            for (int day = 1; day <= 30; day++) {
                ic.clear();
                ic.set(1448, 6, day);
                g.setTimeInMillis(ic.getTimeInMillis());
                int y = g.get(GregorianCalendar.YEAR);
                int m = g.get(GregorianCalendar.MONTH) + 1;
                int d = g.get(GregorianCalendar.DAY_OF_MONTH);
                long[] t = PrayerTimes.times(s, 30.06263, 31.24967, y, m, d, zone);
                sink += t[0];
            }
            long elapsed = System.nanoTime() - started;
            if (round >= 190) {
                System.out.printf(Locale.US, "month build: %.2f ms%n", elapsed / 1e6);
            }
        }
        if (sink == 42) {
            System.out.println();
        }
    }
}
