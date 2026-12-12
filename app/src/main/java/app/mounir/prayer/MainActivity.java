package app.mounir.prayer;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** The countdown to the next prayer, with today's five times underneath. */
public class MainActivity extends Activity {

    private TextView cityLabel;
    private TextView nextLabel;
    private TextView nextName;
    private TextView countdown;
    private TextView nextTime;
    private TextView methodNote;
    private LinearLayout list;

    private final TextView[] rowNames = new TextView[PrayerTimes.COUNT];
    private final TextView[] rowTimes = new TextView[PrayerTimes.COUNT];
    private final View[] rowViews = new View[PrayerTimes.COUNT];

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            render();
            handler.postDelayed(this, 1000L);
        }
    };

    private String renderedLanguage;
    private int[] renderedAdjust = new int[PrayerTimes.COUNT];

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);

        cityLabel = (TextView) findViewById(R.id.city_label);
        nextLabel = (TextView) findViewById(R.id.next_label);
        nextName = (TextView) findViewById(R.id.next_name);
        countdown = (TextView) findViewById(R.id.countdown);
        nextTime = (TextView) findViewById(R.id.next_time);
        methodNote = (TextView) findViewById(R.id.method_note);
        list = (LinearLayout) findViewById(R.id.prayer_list);

        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < PrayerTimes.COUNT; i++) {
            View row = inflater.inflate(R.layout.item_prayer, list, false);
            rowViews[i] = row;
            rowNames[i] = (TextView) row.findViewById(R.id.prayer_name);
            rowTimes[i] = (TextView) row.findViewById(R.id.prayer_time);
            rowNames[i].setText(Methods.prayerName(this, i));
            list.addView(row);
        }

        findViewById(R.id.btn_settings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        findViewById(R.id.btn_hijri).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, HijriMonthActivity.class));
            }
        });
        findViewById(R.id.city_row).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, CityPickerActivity.class));
            }
        });

        renderedLanguage = Prefs.effectiveLang(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!renderedLanguage.equals(Prefs.effectiveLang(this))) {
            PrayerService.refresh(this);
            recreate();
            return;
        }
        handler.removeCallbacks(tick);
        handler.post(tick);
        startCountdownIfEnabled();
    }

    /** The ongoing notification is on by default; ask for the permission once. */
    private void startCountdownIfEnabled() {
        if (!Prefs.floating(this)) {
            return;
        }
        boolean needsPermission = android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED;
        if (needsPermission) {
            if (!Prefs.notifAsked(this)) {
                Prefs.setNotifAsked(this, true);
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
            }
            return;
        }
        try {
            startForegroundService(new Intent(this, PrayerService.class));
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        if (requestCode == 1) {
            startCountdownIfEnabled();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }

    private void render() {
        final Place place = Place.current(this);
        final long now = System.currentTimeMillis();
        final Locale locale = getResources().getConfiguration().getLocales().get(0);
        final PrayerTimes.Settings settings = Prefs.settings(this);

        long[][] window = PrayerTimes.window(settings, place.lat, place.lon, place.zone(), now);
        int nextIndex = PrayerTimes.nextIndex(window, now);
        if (nextIndex < 0) {
            return;
        }
        long nextAt = window[nextIndex][0];
        int nextPrayer = (int) window[nextIndex][1];

        cityLabel.setText(place.label(this));
        nextName.setText(Methods.prayerName(this, nextPrayer));
        countdown.setText(formatCountdown(nextAt - now, locale));
        nextTime.setText(getString(R.string.prayer_at, formatTime(nextAt, place.zone())));
        nextLabel.setText(R.string.next_prayer);

        long[] today = PrayerTimes.timesForDay(settings, place.lat, place.lon, place.zone(), now);
        for (int i = 0; i < PrayerTimes.COUNT; i++) {
            rowTimes[i].setText(formatTime(today[i], place.zone()));
            boolean isNext = i == nextPrayer && Math.abs(nextAt - today[i]) < 60000L;
            rowViews[i].setBackgroundResource(isNext ? R.drawable.row_next : 0);
            rowNames[i].setTypeface(isNext ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            rowTimes[i].setTypeface(isNext ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            int color = getColor(isNext ? R.color.gold : R.color.text);
            rowNames[i].setTextColor(color);
            rowTimes[i].setTextColor(color);
        }

        methodNote.setText(getString(R.string.method_note,
                Methods.label(this, Prefs.method(this)),
                Methods.madhhabLabel(this, Prefs.madhhab(this))));
    }

    /**
     * Formats in the time zone of the place the times belong to. The device zone is
     * never used: a city on the other side of the world must still show its own clock.
     */
    private String formatTime(long millis, TimeZone zone) {
        return TimeFormat.format(this, millis, zone);
    }

    private String formatCountdown(long millis, Locale locale) {
        long total = Math.max(0L, millis) / 1000L;
        return String.format(locale, "%d:%02d:%02d", total / 3600L, (total % 3600L) / 60L, total % 60L);
    }
}
