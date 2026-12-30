package kienzle.holiday;

import kienzle.month.Month;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads the statutory German public holidays of a year for a federal state.
 *
 * <p>Three resources are used:
 * <ul>
 *   <li>{@code /fixed-german-holidays.csv} - holidays on a constant calendar date</li>
 *   <li>{@code /movable-german-holidays.csv} - holidays derived from Easter Sunday</li>
 *   <li>{@code /relative-german-holidays.csv} - holidays following a weekday rule, such as the
 *       Wednesday before a fixed date (Saxon Buesstag)</li>
 * </ul>
 * A fourth resource, {@code /optional-german-holidays.csv}, contains holidays that do not apply to a
 * whole federal state. They are never marked automatically, they are only offered as an option once
 * the matching state is selected.
 *
 * <p>A fifth resource, {@code /observance-german-holidays.csv}, contains days that are not statutory
 * in every state but are still shown in the calendar, such as Easter Sunday. {@link #forYear} stays
 * the statutory list of a state, {@link #displayedForYear} is the list the calendar shows.
 *
 * <p>Lines starting with {@code #} are comments and blank lines are ignored.
 */
public final class GermanHolidays {

    private static final String FIXED_RESOURCE = "/fixed-german-holidays.csv";
    private static final String MOVABLE_RESOURCE = "/movable-german-holidays.csv";
    private static final String RELATIVE_RESOURCE = "/relative-german-holidays.csv";
    private static final String OPTIONAL_RESOURCE = "/optional-german-holidays.csv";
    private static final String OBSERVANCE_RESOURCE = "/observance-german-holidays.csv";

    /** Matches a rule like {@code wednesdayBefore(11-23)}. */
    private static final Pattern WEEKDAY_BEFORE_RULE =
            Pattern.compile("(?i)([a-z]+)Before\\((\\d{1,2})-(\\d{1,2})\\)");

    private GermanHolidays() {
    }

    public static Map<LocalDate, Holiday> forYear(int year, GermanState state) {
        Map<LocalDate, Holiday> holidays = new LinkedHashMap<>();
        HolidaySink sink = (date, name, allowsGarbageCollection, scopeHint) ->
                add(holidays, date, name, allowsGarbageCollection);
        readResource(FIXED_RESOURCE, year, state, Kind.FIXED, sink);
        readResource(MOVABLE_RESOURCE, year, state, Kind.FROM_EASTER, sink);
        readResource(RELATIVE_RESOURCE, year, state, Kind.RULE, sink);
        return holidays;
    }

    /**
     * The holidays the calendar of a year shows: the statutory ones of the state plus the days that
     * are only kept out of the statutory list, such as Easter Sunday. A statutory entry always wins,
     * so Brandenburg keeps its statutory Ostersonntag instead of the plain observance.
     */
    public static Map<LocalDate, Holiday> displayedForYear(int year, GermanState state) {
        Map<LocalDate, Holiday> displayed = new LinkedHashMap<>(forYear(year, state));
        observanceHolidaysFor(year, state).forEach(displayed::putIfAbsent);
        return displayed;
    }

    /**
     * Days that are shown in every state without being a statutory holiday there. Easter Sunday and
     * Pentecost Sunday are statutory in Brandenburg only, so the other states would otherwise show
     * two unnamed Sundays.
     */
    public static Map<LocalDate, Holiday> observanceHolidaysFor(int year, GermanState state) {
        Map<LocalDate, Holiday> holidays = new LinkedHashMap<>();
        HolidaySink sink = (date, name, allowsGarbageCollection, scopeHint) ->
                add(holidays, date, name, allowsGarbageCollection);
        readResource(OBSERVANCE_RESOURCE, year, state, Kind.FROM_EASTER, sink);
        return holidays;
    }

    /**
     * Holidays of the given state that are not statutory for the whole state, such as the Augsburger
     * Friedensfest, which is only a holiday inside the city of Augsburg. They are never applied
     * automatically - the caller decides which of them the user wants to enable.
     */
    public static List<OptionalHoliday> optionalHolidaysFor(int year, GermanState state) {
        List<OptionalHoliday> options = new ArrayList<>();
        HolidaySink sink = (date, name, allowsGarbageCollection, scopeHint) -> options.add(
                new OptionalHoliday(date, holiday(date, name, allowsGarbageCollection), scopeHint));
        readResource(OPTIONAL_RESOURCE, year, state, Kind.OPTIONAL, sink);
        return options;
    }

    /** Receives one resolved entry of a holiday resource. */
    private interface HolidaySink {
        void accept(LocalDate date, String name, boolean allowsGarbageCollection, String scopeHint);
    }

    /** Expected column layout of a holiday resource. */
    private enum Kind {
        /** day;month;name;states;allowsGarbageCollection */
        FIXED(5),
        /** offsetFromEaster;name;states;allowsGarbageCollection */
        FROM_EASTER(4),
        /** rule;name;states;allowsGarbageCollection */
        RULE(4),
        /** day;month;name;states;scopeHint;allowsGarbageCollection */
        OPTIONAL(6);

        final int fieldCount;

        Kind(int fieldCount) {
            this.fieldCount = fieldCount;
        }
    }

    private static void readResource(String resource, int year, GermanState state,
                                     Kind kind, HolidaySink sink) {
        try (InputStream input = GermanHolidays.class.getResourceAsStream(resource)) {
            if (input == null) {
                throw new IllegalStateException("Missing resource: " + resource);
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }

                    String[] fields = line.split(";", -1);
                    if (fields.length != kind.fieldCount) {
                        throw new IllegalStateException("Invalid holiday resource line: " + line);
                    }
                    if (isHeader(fields[0])) {
                        continue;
                    }

                    String name;
                    String states;
                    String scopeHint = "";
                    boolean allowsGarbageCollection;
                    LocalDate date;
                    if (kind == Kind.FIXED || kind == Kind.OPTIONAL) {
                        date = LocalDate.of(year, Integer.parseInt(fields[1].trim()),
                                Integer.parseInt(fields[0].trim()));
                        name = fields[2];
                        states = fields[3];
                        if (kind == Kind.OPTIONAL) {
                            scopeHint = fields[4];
                            allowsGarbageCollection = Boolean.parseBoolean(fields[5]);
                        } else {
                            allowsGarbageCollection = Boolean.parseBoolean(fields[4]);
                        }
                    } else {
                        name = fields[1];
                        states = fields[2];
                        allowsGarbageCollection = Boolean.parseBoolean(fields[3]);
                        date = kind == Kind.FROM_EASTER
                                ? Easter.sunday(year).plusDays(Integer.parseInt(fields[0].trim()))
                                : resolveRule(fields[0].trim(), year);
                    }

                    if (!isApplicable(states, state)) {
                        continue;
                    }
                    sink.accept(date, name, allowsGarbageCollection, scopeHint);
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to load German holidays from " + resource, ex);
        }
    }

    private static boolean isHeader(String firstField) {
        return "day".equalsIgnoreCase(firstField)
                || "offsetFromEaster".equalsIgnoreCase(firstField)
                || "rule".equalsIgnoreCase(firstField);
    }

    /**
     * Resolves a {@code <weekday>Before(MM-dd)} rule, e.g. {@code wednesdayBefore(11-23)} for the
     * Saxon Buesstag. The anchor date itself is never the result, so the rule stays correct when
     * the anchor already falls on the wanted weekday.
     */
    private static LocalDate resolveRule(String rule, int year) {
        Matcher matcher = WEEKDAY_BEFORE_RULE.matcher(rule);
        if (!matcher.matches()) {
            throw new IllegalStateException("Unsupported holiday rule: " + rule);
        }
        DayOfWeek weekday;
        try {
            weekday = DayOfWeek.valueOf(matcher.group(1).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("Unsupported holiday rule: " + rule, ex);
        }
        int month = Integer.parseInt(matcher.group(2));
        int day = Integer.parseInt(matcher.group(3));

        LocalDate date = LocalDate.of(year, month, day).minusDays(1);
        while (date.getDayOfWeek() != weekday) {
            date = date.minusDays(1);
        }
        return date;
    }

    private static Holiday holiday(LocalDate date, String name, boolean allowsGarbageCollection) {
        Month month = Month.values()[date.getMonthValue() - 1];
        return new Holiday(date.getDayOfMonth(), month, date.getYear(), name, allowsGarbageCollection);
    }

    private static void add(Map<LocalDate, Holiday> holidays, LocalDate date, String name,
                            boolean allowsGarbageCollection) {
        holidays.put(date, holiday(date, name, allowsGarbageCollection));
    }

    private static boolean isApplicable(String states, GermanState state) {
        return "ALL".equals(states)
                || Arrays.asList(states.split(",")).contains(state.getCode());
    }
}
