package app.mounir.prayer;

/** One bundled city: names in the app's languages, position and time zone. */
public final class City {

    public final String en;
    public final String ar;
    public final String fa;
    public final String ur;
    public final String tr;
    public final String fr;
    public final String de;
    public final String es;
    public final String it;
    public final String local;
    /** Lower case, accent free, Arabic normalised text used for search. */
    public final String blob;
    public final double lat;
    public final double lon;
    public final String tz;
    public final String cc;
    public final int pop;

    City(String en, String ar, String fa, String ur, String tr, String fr, String de, String es,
         String it, String local, String blob, double lat, double lon, String tz, String cc, int pop) {
        this.en = en;
        this.ar = ar;
        this.fa = fa;
        this.ur = ur;
        this.tr = tr;
        this.fr = fr;
        this.de = de;
        this.es = es;
        this.it = it;
        this.local = local;
        this.blob = blob;
        this.lat = lat;
        this.lon = lon;
        this.tz = tz;
        this.cc = cc;
        this.pop = pop;
    }

    private static String first(String... values) {
        for (String v : values) {
            if (v != null && v.length() > 0) {
                return v;
            }
        }
        return "";
    }

    /** Name in one of the app's languages, falling back to the local and English name. */
    public String name(String lang) {
        if ("ar".equals(lang)) {
            return first(ar, local, en);
        }
        if ("fa".equals(lang)) {
            return first(fa, ar, local, en);
        }
        if ("ur".equals(lang)) {
            return first(ur, ar, local, en);
        }
        if ("tr".equals(lang)) {
            return first(tr, local, en);
        }
        if ("fr".equals(lang)) {
            return first(fr, local, en);
        }
        if ("de".equals(lang)) {
            return first(de, local, en);
        }
        if ("es".equals(lang)) {
            return first(es, local, en);
        }
        if ("it".equals(lang)) {
            return first(it, local, en);
        }
        return first(en, local);
    }

    /** Stable key used to remember the chosen city across updates. */
    public String key() {
        return cc + "|" + en + "|" + Math.round(lat * 1000) + "|" + Math.round(lon * 1000);
    }
}
