package app.mounir.prayer;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.format.DateFormat;

import java.util.Date;
import java.util.Locale;

/**
 * The optional floating countdown: a quiet, ongoing notification that keeps the
 * time to the next prayer in the status bar, with the minutes left as the small icon.
 */
public class PrayerService extends Service {

    private static final String CHANNEL = "countdown";
    /** Sent when the app language changes, so the notification and its channel redraw. */
    public static final String ACTION_REFRESH = "app.mounir.prayer.REFRESH_COUNTDOWN";
    private static final int NOTIFICATION_ID = 1;
    private static final long JUST_STARTED = 300000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Bitmap[] numberIcons = new Bitmap[31];

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            update();
        }
    };

    private final BroadcastReceiver wake = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            update();
        }
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    /**
     * A service keeps the configuration it was created with, so the language is
     * resolved again on every render. Everything a person can read is built from
     * this context, never from the resources the service was born with.
     */
    private Context localized() {
        return LocaleHelper.wrap(getApplicationContext());
    }

    /** Recreates the channel so its name and description follow the app language. */
    private void ensureChannel(Context context) {
        NotificationChannel channel = new NotificationChannel(CHANNEL,
                context.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(context.getString(R.string.notif_channel_desc));
        channel.setShowBadge(false);
        channel.setSound(null, null);
        channel.enableVibration(false);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        NotificationManager nm = (NotificationManager) getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.createNotificationChannel(channel);
        }
    }

    /** Called by the screens after the language changes. */
    public static void refresh(Context context) {
        if (!Prefs.floating(context)) {
            return;
        }
        try {
            Intent intent = new Intent(context.getApplicationContext(), PrayerService.class);
            intent.setAction(ACTION_REFRESH);
            context.getApplicationContext().startForegroundService(intent);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        ensureChannel(localized());
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(wake, filter);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!Prefs.floating(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Context context = localized();
        ensureChannel(context);
        Notification first = build(context, context.getString(R.string.notif_channel), null, -1);
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, first);
        }
        update();
        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent intent) {
        scheduleAlarm(System.currentTimeMillis() + 5000L);
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tick);
        try {
            unregisterReceiver(wake);
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }

    private Notification build(Context context, String title, String text, int iconIndex) {
        PendingIntent content = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(content);
        if (text != null) {
            b.setContentText(text);
        }
        if (iconIndex >= 0) {
            b.setSmallIcon(numberIcon(iconIndex));
        }
        return b.build();
    }

    private Icon numberIcon(int minutes) {
        int index = Math.max(NOTIFICATION_ID, Math.min(30, minutes));
        if (numberIcons[index] == null) {
            numberIcons[index] = digits(index);
        }
        return Icon.createWithBitmap(numberIcons[index]);
    }

    private Bitmap digits(int value) {
        int size = Math.round(getResources().getDisplayMetrics().density * 24.0f);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(-1);
        paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        String text = String.valueOf(value);
        float box = size;
        paint.setTextSize(box);
        float width = paint.measureText(text);
        Paint.FontMetrics fm = paint.getFontMetrics();
        float height = fm.descent - fm.ascent;
        float target = 0.94f * box;
        paint.setTextSize(Math.min(target / width, target / height) * box);
        float w = paint.measureText(text);
        Paint.FontMetrics fm2 = paint.getFontMetrics();
        canvas.drawText(text, (box - w) / 2.0f, (box / 2.0f) - ((fm2.ascent + fm2.descent) / 2.0f), paint);
        return bitmap;
    }

    private void update() {
        handler.removeCallbacks(tick);
        if (!Prefs.floating(this)) {
            stopSelf();
            return;
        }
        long now = System.currentTimeMillis();
        Context context = localized();
        ensureChannel(context);
        Place place = Place.current(this);
        PrayerTimes.Settings settings = Prefs.settings(this);
        long[][] window = PrayerTimes.window(settings, place.lat, place.lon, place.zone(), now);
        int prevIndex = PrayerTimes.previousIndex(window, now);
        int nextIndex = PrayerTimes.nextIndex(window, now);
        if (nextIndex < 0) {
            stopSelf();
            return;
        }
        long nextAt = window[nextIndex][0];
        String nextName = Methods.prayerName(context, (int) window[nextIndex][1]);
        String clock = TimeFormat.format(context, nextAt, place.zone());

        int windowMinutes = Prefs.countdownWindow(this);
        long windowMillis = windowMinutes * 60000L;
        long remaining = nextAt - now;

        int iconIndex = -1;
        String title = context.getString(R.string.notif_next_title, nextName, clock);
        String text = null;
        long nextTick;

        if (prevIndex >= 0 && now - window[prevIndex][0] < JUST_STARTED) {
            title = context.getString(R.string.notif_now,
                    Methods.prayerName(context, (int) window[prevIndex][1]));
            nextTick = window[prevIndex][0] + JUST_STARTED;
        } else if (remaining <= windowMillis) {
            text = context.getString(R.string.notif_countdown, formatCountdown(remaining));
            iconIndex = (int) Math.min(30L, Math.max(1L, (59999L + remaining) / 60000L));
            nextTick = now + 1000L;
        } else {
            nextTick = nextAt - windowMillis + 1000L;
        }

        NotificationManager nm = (NotificationManager) getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.notify(NOTIFICATION_ID, build(context, title, text, iconIndex));
        }

        long delay = Math.max(1000L, Math.min(nextTick - now, 600000L));
        handler.postDelayed(tick, delay);
        scheduleAlarm(now + delay + 1000L);
    }

    private String formatCountdown(long millis) {
        long total = Math.max(0L, millis) / 1000L;
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        return String.format(locale, "%d:%02d:%02d", total / 3600L, (total % 3600L) / 60L, total % 60L);
    }

    private void scheduleAlarm(long at) {
        try {
            AlarmManager am = (AlarmManager) getSystemService(AlarmManager.class);
            PendingIntent pi = PendingIntent.getForegroundService(this, 7,
                    new Intent(this, PrayerService.class), PendingIntent.FLAG_IMMUTABLE);
            if (am == null) {
                return;
            }
            if (am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (Exception ignored) {
        }
    }
}
