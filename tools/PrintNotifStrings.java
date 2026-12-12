import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Prints the pieces the notification is built from, formatted the way the app
 * formats them: the clock in the city zone and the countdown digits, both in the
 * app language. Used to render notification previews from real values.
 */
public final class PrintNotifStrings {
    public static void main(String[] a) {
        Locale locale = new Locale(a[0]);
        TimeZone zone = TimeZone.getTimeZone(a[1]);
        long instant = Long.parseLong(a[2]);
        boolean use24 = false;
        long seconds = Long.parseLong(a[3]) / 1000L;
        System.out.println("clock=" + VerifyHijri.fmtTime(locale, zone, instant, use24));
        System.out.println("countdown=" + String.format(locale, "%d:%02d:%02d",
                seconds / 3600L, (seconds % 3600L) / 60L, seconds % 60L));
    }
}
