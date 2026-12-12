package app.mounir.prayer;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

/** Language, city, method, madhhab, minute adjustments and the floating countdown. */
public class SettingsActivity extends Activity {

    private static final int REQUEST_LOCATION = 42;

    private TextView cityValue;
    private Spinner language;
    private Spinner method;
    private Spinner madhhab;
    private Switch gps;
    private Switch floating;
    private final TextView[] adjustValues = new TextView[PrayerTimes.COUNT];

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_settings);

        findViewById(R.id.back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        cityValue = (TextView) findViewById(R.id.city_value);
        findViewById(R.id.city_row).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, CityPickerActivity.class));
            }
        });

        language = (Spinner) findViewById(R.id.language_spinner);
        final String[] labels = new String[Prefs.LANGS.length];
        for (int i = 0; i < Prefs.LANGS.length; i++) {
            labels[i] = languageName(Prefs.LANGS[i]);
        }
        language.setAdapter(new ArrayAdapter<String>(this, R.layout.spinner_item, labels));
        language.setSelection(indexOf(Prefs.LANGS, Prefs.lang(this).length() == 0
                ? Prefs.effectiveLang(this) : Prefs.lang(this)));
        language.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String chosen = Prefs.LANGS[position];
                if (chosen.equals(Prefs.lang(SettingsActivity.this))) {
                    return;
                }
                Prefs.setLang(SettingsActivity.this, chosen);
                PrayerService.refresh(SettingsActivity.this);
                recreate();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        method = (Spinner) findViewById(R.id.method_spinner);
        String[] methods = new String[CalculationMethod.ALL.length];
        for (int i = 0; i < CalculationMethod.ALL.length; i++) {
            methods[i] = Methods.label(this, CalculationMethod.ALL[i]);
        }
        method.setAdapter(new ArrayAdapter<String>(this, R.layout.spinner_item, methods));
        method.setSelection(indexOfMethod(Prefs.methodId(this)));
        method.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Prefs.setMethodId(SettingsActivity.this, CalculationMethod.ALL[position].id);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        madhhab = (Spinner) findViewById(R.id.madhhab_spinner);
        String[] madhhabs = {getString(R.string.madhhab_shafii), getString(R.string.madhhab_hanafi)};
        madhhab.setAdapter(new ArrayAdapter<String>(this, R.layout.spinner_item, madhhabs));
        madhhab.setSelection(Prefs.madhhab(this) == CalculationMethod.MADHHAB_HANAFI ? 1 : 0);
        madhhab.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Prefs.setMadhhab(SettingsActivity.this, position == 1
                        ? CalculationMethod.MADHHAB_HANAFI : CalculationMethod.MADHHAB_SHAFII);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        gps = (Switch) findViewById(R.id.gps_switch);
        gps.setChecked(Prefs.useGps(this));
        gps.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                if (checked && !hasLocationPermission()) {
                    requestPermissions(new String[]{"android.permission.ACCESS_COARSE_LOCATION"}, REQUEST_LOCATION);
                    return;
                }
                Prefs.setUseGps(SettingsActivity.this, checked);
                if (checked) {
                    Loc.request(SettingsActivity.this);
                }
                updateCityValue();
            }
        });

        floating = (Switch) findViewById(R.id.floating_switch);
        floating.setChecked(Prefs.floating(this));
        floating.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton button, boolean checked) {
                Prefs.setFloating(SettingsActivity.this, checked);
                Intent service = new Intent(SettingsActivity.this, PrayerService.class);
                if (checked) {
                    startForegroundService(service);
                } else {
                    stopService(service);
                }
            }
        });

        Spinner window = (Spinner) findViewById(R.id.window_spinner);
        String[] windows = {getString(R.string.window_60), getString(R.string.window_30)};
        window.setAdapter(new ArrayAdapter<String>(this, R.layout.spinner_item, windows));
        window.setSelection(Prefs.countdownWindow(this) == 30 ? 1 : 0);
        window.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Prefs.setCountdownWindow(SettingsActivity.this, position == 1 ? 30 : 60);
                if (Prefs.floating(SettingsActivity.this)) {
                    startForegroundService(new Intent(SettingsActivity.this, PrayerService.class));
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        LinearLayout adjustList = (LinearLayout) findViewById(R.id.adjust_list);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < PrayerTimes.COUNT; i++) {
            final int prayer = i;
            View row = inflater.inflate(R.layout.item_adjust, adjustList, false);
            ((TextView) row.findViewById(R.id.adjust_name)).setText(Methods.prayerName(this, i));
            adjustValues[i] = (TextView) row.findViewById(R.id.adjust_value);
            row.findViewById(R.id.adjust_minus).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prefs.setAdjust(SettingsActivity.this, prayer, Prefs.adjust(SettingsActivity.this, prayer) - 1);
                    updateAdjustValues();
                }
            });
            row.findViewById(R.id.adjust_plus).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prefs.setAdjust(SettingsActivity.this, prayer, Prefs.adjust(SettingsActivity.this, prayer) + 1);
                    updateAdjustValues();
                }
            });
            adjustList.addView(row);
        }
        updateAdjustValues();
    }

    private int indexOf(String[] values, String value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) {
                return i;
            }
        }
        return 0;
    }

    private int indexOfMethod(String id) {
        for (int i = 0; i < CalculationMethod.ALL.length; i++) {
            if (CalculationMethod.ALL[i].id.equals(id)) {
                return i;
            }
        }
        return 1;
    }

    private boolean hasLocationPermission() {
        return checkSelfPermission("android.permission.ACCESS_COARSE_LOCATION") == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        if (requestCode == REQUEST_LOCATION) {
            boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
            Prefs.setUseGps(this, granted);
            gps.setChecked(granted);
            if (granted) {
                Loc.request(this);
            }
            updateCityValue();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateCityValue();
    }

    private void updateCityValue() {
        Place place = Place.current(this);
        cityValue.setText(place.label(this));
    }

    private void updateAdjustValues() {
        for (int i = 0; i < PrayerTimes.COUNT; i++) {
            int v = Prefs.adjust(this, i);
            adjustValues[i].setText(String.format(getResources().getConfiguration().getLocales().get(0),
                    "%+d", v));
        }
    }

    /** Language names written in their own language, so the picker is readable for everyone. */
    private String languageName(String code) {
        if ("ar".equals(code)) {
            return "العربية";
        }
        if ("en".equals(code)) {
            return "English";
        }
        if ("fr".equals(code)) {
            return "Français";
        }
        if ("tr".equals(code)) {
            return "Türkçe";
        }
        if ("fa".equals(code)) {
            return "فارسی";
        }
        if ("ur".equals(code)) {
            return "اردو";
        }
        if ("it".equals(code)) {
            return "Italiano";
        }
        if ("es".equals(code)) {
            return "Español";
        }
        return "Deutsch";
    }
}
