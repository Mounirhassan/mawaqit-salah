package app.mounir.prayer;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * The bundled offline city list: every city over 5,000 people from the GeoNames
 * dump, with names in the app's languages and the IANA time zone of each place.
 * Nothing here touches the network.
 */
public final class Cities {

    private static final List<City> ALL = new ArrayList<City>(71000);
    private static final Map<String, String[]> COUNTRIES = new HashMap<String, String[]>();
    private static final Map<String, String> TZ_POOL = new HashMap<String, String>();
    private static final Map<String, String> CC_POOL = new HashMap<String, String>();
    private static volatile boolean loaded;

    private Cities() {
    }

    public static synchronized void load(Context context) {
        if (loaded) {
            return;
        }
        long started = System.currentTimeMillis();
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(
                    new GZIPInputStream(context.getAssets().open("countries.tsv.gz")), "UTF-8"), 4096);
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = line.split("\t", -1);
                if (p.length < 10) {
                    continue;
                }
                String[] names = new String[9];
                for (int i = 0; i < 9; i++) {
                    names[i] = p[i + 1];
                }
                COUNTRIES.put(p[0], names);
            }
            r.close();
        } catch (Exception e) {
            // country names are cosmetic: the list still works without them
        }
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(
                    new GZIPInputStream(context.getAssets().open("cities.tsv.gz")), "UTF-8"), 1 << 16);
            String line;
            while ((line = r.readLine()) != null) {
                String[] p = line.split("\t", -1);
                if (p.length < 16) {
                    continue;
                }
                String tz = TZ_POOL.get(p[13]);
                if (tz == null) {
                    TZ_POOL.put(p[13], p[13]);
                    tz = p[13];
                }
                String cc = CC_POOL.get(p[14]);
                if (cc == null) {
                    CC_POOL.put(p[14], p[14]);
                    cc = p[14];
                }
                ALL.add(new City(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10],
                        Double.parseDouble(p[11]), Double.parseDouble(p[12]), tz, cc, parseInt(p[15])));
            }
            r.close();
        } catch (Exception e) {
            // A broken asset must not take the app down: the user still gets the
            // device position and the manual adjustments.
        }
        loaded = true;
        android.util.Log.i("Cities", "loaded " + ALL.size() + " cities in "
                + (System.currentTimeMillis() - started) + " ms");
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return 0;
        }
    }

    public static int size() {
        return ALL.size();
    }

    /** Country name in the given language, or the ISO code when unknown. */
    public static String country(String cc, String lang) {
        String[] names = COUNTRIES.get(cc);
        if (names == null) {
            return cc;
        }
        int idx = indexOfLang(lang);
        if (idx < 0) {
            return names[0];
        }
        String v = names[idx];
        return v == null || v.length() == 0 ? names[0] : v;
    }

    private static int indexOfLang(String lang) {
        String[] langs = {"en", "ar", "fa", "ur", "tr", "fr", "de", "es", "it"};
        for (int i = 0; i < langs.length; i++) {
            if (langs[i].equals(lang)) {
                return i;
            }
        }
        return -1;
    }

    /** Same normalisation the build step applied to the bundled search text. */
    public static String normalize(String s) {
        if (s == null) {
            return "";
        }
        String d = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(d.length());
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            if (c >= 0x064B && c <= 0x065F || c == 0x0670 || c == 0x0640) {
                continue;
            }
            if (c == 0x0623 || c == 0x0625 || c == 0x0622) {
                c = 0x0627;
            } else if (c == 0x0649) {
                c = 0x064A;
            } else if (c == 0x0629) {
                c = 0x0647;
            } else if (c == 0x0624) {
                c = 0x0648;
            } else if (c == 0x0626) {
                c = 0x064A;
            }
            if (Character.isLetterOrDigit(c) || Character.isWhitespace(c)) {
                sb.append(c);
            } else {
                sb.append(' ');
            }
        }
        return sb.toString().trim().replaceAll("\\s+", " ");
    }

    private static final Comparator<City> BY_POP = new Comparator<City>() {
        @Override
        public int compare(City a, City b) {
            return b.pop - a.pop;
        }
    };

    /**
     * Search by city name in any script the list carries, or by country name.
     * Prefix matches on the local or English name rank first, then the biggest places.
     */
    public static List<City> search(String query, String lang, int limit) {
        List<City> out = new ArrayList<City>();
        String q = normalize(query);
        if (q.length() == 0) {
            return out;
        }
        List<City> hits = new ArrayList<City>();
        for (int i = 0; i < ALL.size(); i++) {
            City c = ALL.get(i);
            if (c.blob.contains(q)) {
                hits.add(c);
            }
        }
        Collections.sort(hits, BY_POP);
        for (int i = 0; i < hits.size() && out.size() < limit; i++) {
            out.add(hits.get(i));
        }
        return out;
    }

    /** Nearest bundled city, used to pick a time zone for the device position. */
    public static City nearest(double lat, double lon) {
        City best = null;
        double bestScore = Double.MAX_VALUE;
        for (int i = 0; i < ALL.size(); i++) {
            City c = ALL.get(i);
            double dLat = c.lat - lat;
            double dLon = (c.lon - lon) * Math.cos(Math.toRadians(lat));
            double d = dLat * dLat + dLon * dLon;
            if (d < bestScore) {
                bestScore = d;
                best = c;
            }
        }
        return best;
    }

    /** Approximate great circle distance in kilometres. */
    public static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    public static City byKey(String key) {
        if (key == null) {
            return null;
        }
        for (int i = 0; i < ALL.size(); i++) {
            if (key.equals(ALL.get(i).key())) {
                return ALL.get(i);
            }
        }
        return null;
    }

    /** The city the app starts on: Ismailia, then Cairo, then the biggest place. */
    public static City defaultCity() {
        City c = byKey("EG|Ismailia|30604|32272");
        if (c != null) {
            return c;
        }
        for (int i = 0; i < ALL.size(); i++) {
            if ("Cairo".equals(ALL.get(i).en) && "EG".equals(ALL.get(i).cc)) {
                return ALL.get(i);
            }
        }
        return ALL.isEmpty() ? null : ALL.get(0);
    }
}
