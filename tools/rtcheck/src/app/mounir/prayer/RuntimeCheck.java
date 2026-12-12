package app.mounir.prayer;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Looper;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowNotificationManager;

import java.util.List;
import java.util.TimeZone;

/** Runs the real activities and service on the Android framework, headless. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RuntimeCheck {

    private static String text(android.app.Activity a, int id) {
        TextView v = a.findViewById(id);
        return v == null ? "<no view>" : String.valueOf(v.getText());
    }

    private static City findCity(String name) {
        return Cities.search(name, "en", 1).isEmpty() ? null : Cities.search(name, "en", 1).get(0);
    }

    @Test
    public void murrietaMainScreen() {
        Context app = RuntimeEnvironment.getApplication();
        Cities.load(app);
        System.out.println("CITIES=" + Cities.size());
        City murrieta = findCity("Murrieta");
        System.out.println("CITY_RECORD=" + (murrieta == null ? "none"
                : murrieta.en + " " + murrieta.lat + "," + murrieta.lon + " " + murrieta.tz));
        Prefs.setCity(app, murrieta);
        Prefs.setLang(app, "en");

        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ShadowLooper.idleMainLooper();

        System.out.println("SCREEN_CITY=" + text(activity, R.id.city_label));
        System.out.println("SCREEN_NEXT=" + text(activity, R.id.next_name)
                + " | " + text(activity, R.id.countdown) + " | " + text(activity, R.id.next_time));
        System.out.println("SCREEN_TIMES=" + text(activity, R.id.method_note));

        TimeZone zone = TimeZone.getTimeZone("America/Los_Angeles");
        long noon = 1797041280000L; // 11 Dec 2026, 18:08 Los Angeles
        System.out.println("FORMAT_EN=" + TimeFormat.format(activity, noon, zone));
        System.out.println("DIRECTION=" + activity.getWindow().getDecorView().getLayoutDirection());
        controller.pause().stop().destroy();
    }

    @Test
    public void urduIsRtl() {
        Context app = RuntimeEnvironment.getApplication();
        Cities.load(app);
        Prefs.setCity(app, findCity("Murrieta"));
        Prefs.setLang(app, "ur");
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        ShadowLooper.idleMainLooper();
        System.out.println("UR_CITY=" + text(activity, R.id.city_label));
        System.out.println("UR_NEXT=" + text(activity, R.id.next_name) + " " + text(activity, R.id.next_time));
        System.out.println("UR_RTL=" + (activity.getWindow().getDecorView().getLayoutDirection() == 1));
        controller.pause().stop().destroy();
    }

    @Test
    public void hijriMonthScreen() {
        Context app = RuntimeEnvironment.getApplication();
        Cities.load(app);
        Prefs.setCity(app, findCity("Cairo"));
        Prefs.setLang(app, "en");
        ActivityController<HijriMonthActivity> controller =
                Robolectric.buildActivity(HijriMonthActivity.class).setup();
        HijriMonthActivity activity = controller.get();
        ShadowLooper.idleMainLooper();
        System.out.println("HIJRI_TITLE=" + text(activity, R.id.month_title));
        System.out.println("HIJRI_RANGE=" + text(activity, R.id.month_range));
        android.widget.ListView list = activity.findViewById(R.id.days);
        System.out.println("HIJRI_ROWS=" + list.getAdapter().getCount());
        controller.pause().stop().destroy();
    }

    @Test
    public void languageChangeRefreshesNotification() {
        Context app = RuntimeEnvironment.getApplication();
        Cities.load(app);
        Prefs.setCity(app, findCity("Murrieta"));
        Prefs.setLang(app, "en");
        Prefs.setFloating(app, true);
        PrayerService service = Robolectric.buildService(PrayerService.class).create().get();
        service.onStartCommand(null, 0, 1);
        ShadowLooper.idleMainLooper();
        ShadowNotificationManager manager = Shadows.shadowOf(
                (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE));
        System.out.println("BEFORE_SWITCH=" + manager.getAllNotifications().get(0)
                .extras.getCharSequence(Notification.EXTRA_TITLE));
        Prefs.setLang(app, "ar");
        PrayerService restarted = Robolectric.buildService(PrayerService.class).create().get();
        restarted.onStartCommand(null, 0, 1);
        ShadowLooper.idleMainLooper();
        System.out.println("AFTER_SWITCH=" + manager.getAllNotifications().get(0)
                .extras.getCharSequence(Notification.EXTRA_TITLE));
    }

    @Test
    public void countdownInsideWindow() {
        Context app = RuntimeEnvironment.getApplication();
        Cities.load(app);
        Prefs.setCity(app, findCity("Murrieta"));
        Prefs.setLang(app, "en");
        Prefs.setFloating(app, true);
        Prefs.setCountdownWindow(app, 60);
        long now = System.currentTimeMillis();
        City imminent = null;
        long best = Long.MAX_VALUE;
        for (int lat = -60; lat <= 60 && best > 20L * 60000L; lat += 20) {
            for (int lon = -180; lon <= 150; lon += 20) {
                City c = Cities.nearest(lat, lon);
                if (c == null) {
                    continue;
                }
                long[][] w = PrayerTimes.window(Prefs.settings(app), c.lat, c.lon,
                        TimeZone.getTimeZone(c.tz), now);
                int next = PrayerTimes.nextIndex(w, now);
                if (next < 0) {
                    continue;
                }
                long gap = w[next][0] - now;
                if (gap < best) {
                    best = gap;
                    imminent = c;
                }
            }
        }
        Prefs.setCity(app, imminent);
        System.out.println("IMMINENT_CITY=" + imminent.en + " " + imminent.tz
                + " in " + (best / 60000L) + " min");
        PrayerService service = Robolectric.buildService(PrayerService.class).create().get();
        service.onStartCommand(null, 0, 1);
        ShadowLooper.idleMainLooper();
        ShadowNotificationManager manager = Shadows.shadowOf(
                (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE));
        Notification n = manager.getAllNotifications().get(0);
        System.out.println("WINDOW_TITLE=" + n.extras.getCharSequence(Notification.EXTRA_TITLE));
        System.out.println("WINDOW_TEXT=" + n.extras.getCharSequence(Notification.EXTRA_TEXT));
    }

    @Test
    public void notificationInEnglish() {
        Context app = RuntimeEnvironment.getApplication();
        Cities.load(app);
        Prefs.setCity(app, findCity("Murrieta"));
        Prefs.setLang(app, "en");
        Prefs.setFloating(app, true);
        PrayerService service = Robolectric.buildService(PrayerService.class).create().get();
        service.onStartCommand(null, 0, 1);
        ShadowLooper.idleMainLooper();
        ShadowNotificationManager manager = Shadows.shadowOf(
                (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE));
        List<Notification> all = manager.getAllNotifications();
        if (!all.isEmpty()) {
            Notification n = all.get(0);
            System.out.println("EN_NOTIF_TITLE=" + n.extras.getCharSequence(Notification.EXTRA_TITLE));
            System.out.println("EN_NOTIF_TEXT=" + n.extras.getCharSequence(Notification.EXTRA_TEXT));
            System.out.println("EN_ONGOING=" + ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0));
        }
    }

    @Test
    public void notificationInUrdu() {
        Context app = RuntimeEnvironment.getApplication();
        Cities.load(app);
        Prefs.setCity(app, findCity("Murrieta"));
        Prefs.setLang(app, "ur");
        Prefs.setFloating(app, true);
        PrayerService service = Robolectric.buildService(PrayerService.class).create().get();
        service.onStartCommand(null, 0, 1);
        ShadowLooper.idleMainLooper();
        ShadowNotificationManager manager = Shadows.shadowOf(
                (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE));
        List<Notification> all = manager.getAllNotifications();
        System.out.println("NOTIF_COUNT=" + all.size());
        if (!all.isEmpty()) {
            Notification n = all.get(0);
            System.out.println("NOTIF_TITLE=" + n.extras.getCharSequence(Notification.EXTRA_TITLE));
            System.out.println("NOTIF_TEXT=" + n.extras.getCharSequence(Notification.EXTRA_TEXT));
            System.out.println("NOTIF_CHANNEL=" + n.getChannelId());
            System.out.println("NOTIF_ONGOING=" + ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0));

        }
    }
}
