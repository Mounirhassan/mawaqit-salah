package app.mounir.prayer;

import android.content.Context;
import android.text.format.DateFormat;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Every clock the app shows goes through here: the next prayer time, the five
 * times, the month view rows and the notification.
 *
 * The zone is always the zone of the place the time belongs to, never the phone's,
 * and the before/after noon marker is the app language's own word rather than
 * whatever Latin AM/PM the platform data happens to carry for that language.
 */
public final class TimeFormat {

    private TimeFormat() {
    }

    public static String format(Context context, long millis, TimeZone zone) {
        return format(context, millis, zone,
                context.getResources().getConfiguration().getLocales().get(0),
                DateFormat.is24HourFormat(context));
    }

    public static String format(Context context, long millis, TimeZone zone, Locale locale, boolean use24Hour) {
        Calendar calendar = Calendar.getInstance(zone, locale);
        calendar.setTimeInMillis(millis);
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        int minute = calendar.get(Calendar.MINUTE);
        if (use24Hour) {
            return String.format(locale, "%02d:%02d", hour, minute);
        }
        int hour12 = hour % 12;
        if (hour12 == 0) {
            hour12 = 12;
        }
        String clock = String.format(locale, "%d:%02d", hour12, minute);
        String marker = context.getString(hour < 12 ? R.string.time_am : R.string.time_pm);
        return clock + " " + marker;
    }
}
