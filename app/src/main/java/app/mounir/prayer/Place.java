package app.mounir.prayer;

import android.content.Context;

import java.util.TimeZone;

/** Where the times are computed for: the chosen city, or the device position. */
public final class Place {

    public final City city;      // null when the device position is used
    public final double lat;
    public final double lon;
    public final String tz;
    public final String countryCode;

    private Place(City city, double lat, double lon, String tz, String countryCode) {
        this.city = city;
        this.lat = lat;
        this.lon = lon;
        this.tz = tz;
        this.countryCode = countryCode;
    }

    public static Place current(Context c) {
        if (Prefs.useGps(c) && Prefs.hasFix(c)) {
            double lat = Prefs.fixLat(c);
            double lon = Prefs.fixLon(c);
            City near = Cities.nearest(lat, lon);
            String tz = TimeZone.getDefault().getID();
            if (near != null && Cities.distanceKm(lat, lon, near.lat, near.lon) < 300) {
                tz = near.tz;
            }
            return new Place(null, lat, lon, tz, near == null ? "" : near.cc);
        }
        City city = Cities.byKey(Prefs.cityKey(c));
        if (city == null) {
            city = Cities.defaultCity();
        }
        if (city == null) {
            return new Place(null, Prefs.cityLat(c), Prefs.cityLon(c), "Africa/Cairo", "EG");
        }
        return new Place(city, city.lat, city.lon, city.tz, city.cc);
    }

    public TimeZone zone() {
        return TimeZone.getTimeZone(tz);
    }

    /** "Cairo, Egypt" or "My location". */
    public String label(Context c) {
        String lang = Prefs.effectiveLang(c);
        if (city == null) {
            return c.getString(R.string.my_location);
        }
        String country = Cities.country(city.cc, lang);
        if (country == null || country.length() == 0 || country.equals(city.cc)) {
            return city.name(lang);
        }
        return city.name(lang) + ", " + country;
    }
}
