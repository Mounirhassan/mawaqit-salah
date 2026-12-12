package app.mounir.prayer;

/**
 * Supported calculation methods. Angles follow the conventions published by each
 * authority and used by the PrayTimes reference implementation.
 */
public final class CalculationMethod {

    public final String id;
    public final double fajrAngle;
    public final double ishaAngle;
    public final int ishaMinutes;      // > 0: fixed interval after Maghrib instead of an angle
    public final double maghribAngle;  // > 0: Maghrib is not plain sunset (Tehran)
    public final int maghribMinutes;
    /** Fixed minute offsets the authority publishes on top of the computed times. */
    public final int[] temkin;

    private CalculationMethod(String id, double fajrAngle, double ishaAngle, int ishaMinutes,
                              double maghribAngle, int maghribMinutes) {
        this(id, fajrAngle, ishaAngle, ishaMinutes, maghribAngle, maghribMinutes, null);
    }

    private CalculationMethod(String id, double fajrAngle, double ishaAngle, int ishaMinutes,
                              double maghribAngle, int maghribMinutes, int[] temkin) {
        this.temkin = temkin;
        this.id = id;
        this.fajrAngle = fajrAngle;
        this.ishaAngle = ishaAngle;
        this.ishaMinutes = ishaMinutes;
        this.maghribAngle = maghribAngle;
        this.maghribMinutes = maghribMinutes;
    }

    public static final CalculationMethod UMM_AL_QURA =
            new CalculationMethod("umm_al_qura", 18.5, 0, 90, 0, 0);
    public static final CalculationMethod EGYPT =
            new CalculationMethod("egypt", 19.5, 17.5, 0, 0, 0);
    public static final CalculationMethod MWL =
            new CalculationMethod("mwl", 18.0, 17.0, 0, 0, 0);
    public static final CalculationMethod ISNA =
            new CalculationMethod("isna", 15.0, 15.0, 0, 0, 0);
    public static final CalculationMethod KARACHI =
            new CalculationMethod("karachi", 18.0, 18.0, 0, 0, 0);
    public static final CalculationMethod DUBAI =
            new CalculationMethod("dubai", 18.2, 18.2, 0, 0, 0);
    public static final CalculationMethod KUWAIT =
            new CalculationMethod("kuwait", 18.0, 17.5, 0, 0, 0);
    public static final CalculationMethod QATAR =
            new CalculationMethod("qatar", 18.0, 0, 90, 0, 0);
    public static final CalculationMethod SINGAPORE =
            new CalculationMethod("singapore", 20.0, 18.0, 0, 0, 0);
    // Diyanet publishes its times with a small safety margin (temkin): Dhuhr +5,
    // Asr +4 and Maghrib +7 minutes over the plain angle calculation.
    public static final CalculationMethod ISTANBUL =
            new CalculationMethod("istanbul", 18.0, 17.0, 0, 0, 0, new int[]{0, 5, 4, 7, 0});
    public static final CalculationMethod TEHRAN =
            new CalculationMethod("tehran", 17.7, 14.0, 0, 4.5, 0);

    /** Order used by the settings picker. */
    public static final CalculationMethod[] ALL = {
            UMM_AL_QURA, EGYPT, MWL, ISNA, KARACHI, DUBAI, KUWAIT, QATAR,
            SINGAPORE, ISTANBUL, TEHRAN
    };

    public static CalculationMethod byId(String id) {
        for (CalculationMethod m : ALL) {
            if (m.id.equals(id)) {
                return m;
            }
        }
        return EGYPT;
    }

    /** Asr shadow length factor: 1 = Shafi'i / Maliki / Hanbali, 2 = Hanafi. */
    public static final int MADHHAB_SHAFII = 1;
    public static final int MADHHAB_HANAFI = 2;
}
