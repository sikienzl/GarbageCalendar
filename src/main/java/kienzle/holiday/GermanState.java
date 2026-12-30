package kienzle.holiday;

public enum GermanState {
    FEDERAL("Bundesweit", "ALL"),
    BADEN_WUERTTEMBERG("Baden-Württemberg", "BW"),
    BAVARIA("Bayern", "BY"),
    BERLIN("Berlin", "BE"),
    BRANDENBURG("Brandenburg", "BB"),
    BREMEN("Bremen", "HB"),
    HAMBURG("Hamburg", "HH"),
    HESSE("Hessen", "HE"),
    MECKLENBURG_VORPOMMERN("Mecklenburg-Vorpommern", "MV"),
    LOWER_SAXONY("Niedersachsen", "NI"),
    NORTH_RHINE_WESTPHALIA("Nordrhein-Westfalen", "NW"),
    RHINELAND_PALATINATE("Rheinland-Pfalz", "RP"),
    SAARLAND("Saarland", "SL"),
    SAXONY("Sachsen", "SN"),
    SAXONY_ANHALT("Sachsen-Anhalt", "ST"),
    SCHLESWIG_HOLSTEIN("Schleswig-Holstein", "SH"),
    THURINGIA("Thüringen", "TH");

    private final String displayName;
    private final String code;

    GermanState(String displayName, String code) {
        this.displayName = displayName;
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
