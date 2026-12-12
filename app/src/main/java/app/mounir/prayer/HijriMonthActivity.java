package app.mounir.prayer;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.icu.util.IslamicCalendar;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The optional Hijri month view: one row per Hijri day, with the Gregorian date
 * beside it and that day's five prayer times for the chosen city and method.
 *
 * Dates come from the Umm al-Qura calendar that ships with Android (ICU), with a
 * user chosen shift of minus one, zero or plus one day, because the date seen
 * locally can differ from the printed Umm al-Qura calendar by a day.
 */
public class HijriMonthActivity extends Activity {

    private final List<Row> rows = new ArrayList<Row>();
    private Adapter adapter;
    private TextView monthTitle;
    private TextView monthRange;
    private IslamicCalendar islamic;
    private int hijriYear;
    private int hijriMonth;
    private Locale locale;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_hijri);

        locale = getResources().getConfiguration().getLocales().get(0);
        islamic = new IslamicCalendar(android.icu.util.TimeZone.getTimeZone("UTC"), locale);
        islamic.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);

        monthTitle = (TextView) findViewById(R.id.month_title);
        monthRange = (TextView) findViewById(R.id.month_range);

        findViewById(R.id.back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        findViewById(R.id.prev_month).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                step(-1);
            }
        });
        findViewById(R.id.next_month).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                step(1);
            }
        });
        findViewById(R.id.today_button).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goToday();
            }
        });

        int[] heads = {R.id.head_0, R.id.head_1, R.id.head_2, R.id.head_3, R.id.head_4};
        for (int i = 0; i < PrayerTimes.COUNT; i++) {
            ((TextView) findViewById(heads[i])).setText(Methods.prayerName(this, i));
        }

        ListView list = (ListView) findViewById(R.id.days);
        adapter = new Adapter();
        list.setAdapter(adapter);

        Spinner adjust = (Spinner) findViewById(R.id.adjust_spinner);
        String[] options = {getString(R.string.hijri_adjust_minus), getString(R.string.hijri_adjust_zero),
                getString(R.string.hijri_adjust_plus)};
        adjust.setAdapter(new ArrayAdapter<String>(this, R.layout.spinner_item, options));
        adjust.setSelection(Prefs.hijriOffset(this) + 1);
        adjust.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Prefs.setHijriOffset(HijriMonthActivity.this, position - 1);
                loadMonth();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        goToday();
    }

    private void goToday() {
        IslamicCalendar today = new IslamicCalendar(android.icu.util.TimeZone.getTimeZone("UTC"), locale);
        today.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        today.setTimeInMillis(System.currentTimeMillis() + Prefs.hijriOffset(this) * 86400000L);
        hijriYear = today.get(android.icu.util.Calendar.YEAR);
        hijriMonth = today.get(android.icu.util.Calendar.MONTH);
        loadMonth();
    }

    private void step(int months) {
        int index = hijriYear * 12 + hijriMonth + months;
        hijriYear = Math.floorDiv(index, 12);
        hijriMonth = Math.floorMod(index, 12);
        loadMonth();
    }

    private void loadMonth() {
        Place place = Place.current(this);
        PrayerTimes.Settings settings = Prefs.settings(this);
        TimeZone zone = place.zone();
        int offset = Prefs.hijriOffset(this);

        // The calendar keyword is what makes ICU print Hijri month names rather than
        // falling back to the Gregorian ones.
        android.icu.util.ULocale hijriLocale = new android.icu.util.ULocale(
                locale.getLanguage() + "@calendar=islamic-umalqura");
        android.icu.text.SimpleDateFormat monthFormat =
                new android.icu.text.SimpleDateFormat("MMMM yyyy", hijriLocale);
        android.icu.text.SimpleDateFormat monthOnly =
                new android.icu.text.SimpleDateFormat("MMMM", hijriLocale);
        IslamicCalendar monthCalendar = new IslamicCalendar(android.icu.util.TimeZone.getTimeZone("UTC"), locale);
        monthCalendar.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        monthCalendar.clear();
        monthCalendar.set(hijriYear, hijriMonth, 1);
        monthTitle.setText(monthFormat.format(monthCalendar.getTime()));

        int daysInMonth = monthCalendar.getActualMaximum(android.icu.util.Calendar.DAY_OF_MONTH);

        GregorianCalendar gregorian = new GregorianCalendar(TimeZone.getTimeZone("UTC"), locale);
        GregorianCalendar display = new GregorianCalendar(zone, locale);
        java.text.SimpleDateFormat weekdayFormat = new java.text.SimpleDateFormat("EEEE", locale);
        java.text.SimpleDateFormat dateFormat = new java.text.SimpleDateFormat("d MMM yyyy", locale);
        dateFormat.setTimeZone(zone);
        weekdayFormat.setTimeZone(zone);

        long todayHijri = todayKey();

        rows.clear();
        long firstDay = 0;
        long lastDay = 0;
        for (int day = 1; day <= daysInMonth; day++) {
            monthCalendar.clear();
            monthCalendar.set(hijriYear, hijriMonth, day);
            gregorian.setTimeInMillis(monthCalendar.getTimeInMillis());
            gregorian.add(GregorianCalendar.DAY_OF_MONTH, offset);
            int year = gregorian.get(GregorianCalendar.YEAR);
            int month = gregorian.get(GregorianCalendar.MONTH) + 1;
            int dayOfMonth = gregorian.get(GregorianCalendar.DAY_OF_MONTH);

            display.clear();
            display.set(year, month - 1, dayOfMonth, 12, 0, 0);
            long[] times = PrayerTimes.times(settings, place.lat, place.lon, year, month, dayOfMonth, zone);

            Row row = new Row();
            row.hijriDay = day;
            row.hijriMonthName = monthOnly.format(monthCalendar.getTime());
            row.weekday = weekdayFormat.format(display.getTime());
            row.gregorian = dateFormat.format(display.getTime());
            row.times = times;
            row.timeLabels = new String[PrayerTimes.COUNT];
            for (int i = 0; i < PrayerTimes.COUNT; i++) {
                row.timeLabels[i] = TimeFormat.format(HijriMonthActivity.this, times[i], zone);
            }
            row.today = hijriYear * 10000L + hijriMonth * 100L + day == todayHijri;
            if (day == 1) {
                firstDay = display.getTimeInMillis();
            }
            lastDay = display.getTimeInMillis();
            rows.add(row);
        }
        monthRange.setText(dateFormat.format(new Date(firstDay)) + " – " + dateFormat.format(new Date(lastDay)));
        adapter.notifyDataSetChanged();
        ((ListView) findViewById(R.id.days)).setSelection(0);
    }

    private long todayKey() {
        IslamicCalendar today = new IslamicCalendar(android.icu.util.TimeZone.getTimeZone("UTC"), locale);
        today.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        today.setTimeInMillis(System.currentTimeMillis() + Prefs.hijriOffset(this) * 86400000L);
        return today.get(android.icu.util.Calendar.YEAR) * 10000L
                + today.get(android.icu.util.Calendar.MONTH) * 100L
                + today.get(android.icu.util.Calendar.DAY_OF_MONTH);
    }

    private static final class Row {
        int hijriDay;
        String hijriMonthName;
        String weekday;
        String gregorian;
        long[] times;
        String[] timeLabels;
        boolean today;
    }

    private class Adapter extends BaseAdapter {
        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public Object getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView != null ? convertView
                    : LayoutInflater.from(HijriMonthActivity.this)
                    .inflate(R.layout.item_hijri_row, parent, false);
            Row row = rows.get(position);

            TextView day = (TextView) view.findViewById(R.id.day_number);
            TextView weekday = (TextView) view.findViewById(R.id.row_weekday);
            TextView gregorian = (TextView) view.findViewById(R.id.row_gregorian);
            day.setText(String.format(locale, "%d", row.hijriDay));
            weekday.setText(row.weekday);
            gregorian.setText(row.gregorian);

            int[] cells = {R.id.t0, R.id.t1, R.id.t2, R.id.t3, R.id.t4};
            for (int i = 0; i < PrayerTimes.COUNT; i++) {
                TextView cell = (TextView) view.findViewById(cells[i]);
                cell.setText(row.timeLabels[i]);
                cell.setTextColor(getColor(row.today ? R.color.gold : R.color.text));
            }

            view.setBackgroundResource(row.today ? R.drawable.row_next
                    : (position % 2 == 1 ? R.drawable.row_stripe : 0));
            day.setTextColor(getColor(R.color.gold));
            weekday.setTextColor(getColor(row.today ? R.color.gold : R.color.text));
            gregorian.setTextColor(getColor(row.today ? R.color.gold : R.color.muted));
            return view;
        }
    }
}
