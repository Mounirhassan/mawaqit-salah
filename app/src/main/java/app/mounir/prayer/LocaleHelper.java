package app.mounir.prayer;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

/** App level language choice, applied without restarting the process. */
public final class LocaleHelper {

    private LocaleHelper() {
    }

    public static Context wrap(Context base) {
        String lang = Prefs.lang(base);
        if (lang == null || lang.length() == 0) {
            return base;
        }
        Locale locale = new Locale(lang);
        Locale.setDefault(locale);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        return base.createConfigurationContext(config);
    }
}
