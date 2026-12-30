package kienzle.holiday;

/*
 * Copyright 2024 Siegfried Kienzle
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the holiday resources against the officially published German holiday lists. The
 * per state totals are the important part: a wrong Easter offset or a wrong state code changes
 * them, and the compiler cannot detect either.
 */
class GermanHolidaysTest {

    /** Heiligabend is collected on, but is not a statutory holiday - hence excluded from a count. */
    private static final String HEILIGABEND = "Heiligabend";

    private static GermanState state(String code) {
        return Arrays.stream(GermanState.values())
                .filter(state -> state.getCode().equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown state code: " + code));
    }

    private static long statutoryCount(int year, GermanState germanState) {
        return GermanHolidays.forYear(year, germanState).values().stream()
                .filter(holiday -> !HEILIGABEND.equals(holiday.getName()))
                .count();
    }

    private static String names(int year, GermanState germanState) {
        return GermanHolidays.forYear(year, germanState).values().stream()
                .map(Holiday::getName)
                .collect(Collectors.joining(", "));
    }

    @ParameterizedTest
    // official number of statutory holidays per federal state
    @CsvSource({
            "BW, 12", "BY, 12", "BE, 10", "BB, 12",
            "HB, 10", "HH, 10", "HE, 10", "MV, 11",
            "NI, 10", "NW, 11", "RP, 11", "SL, 12",
            "SN, 11", "ST, 11", "SH, 10", "TH, 11",
    })
    void everyStateHasTheOfficialNumberOfStatutoryHolidays(String code, int expected) {
        GermanState germanState = state(code);
        assertEquals(expected, statutoryCount(2027, germanState),
                () -> code + " resolved to: " + names(2027, germanState));
    }

    @Test
    void theNineFederalHolidaysApplyToEveryState() {
        Map<LocalDate, String> federal = Map.of(
                LocalDate.of(2027, 1, 1), "Neujahr",
                LocalDate.of(2027, 3, 26), "Karfreitag",
                LocalDate.of(2027, 3, 29), "Ostermontag",
                LocalDate.of(2027, 5, 6), "Christi Himmelfahrt",
                LocalDate.of(2027, 5, 17), "Pfingstmontag",
                LocalDate.of(2027, 10, 3), "Tag der Deutschen Einheit",
                LocalDate.of(2027, 12, 25), "1. Weihnachtstag",
                LocalDate.of(2027, 12, 26), "2. Weihnachtstag",
                LocalDate.of(2027, 5, 1), "Tag der Arbeit");

        for (GermanState germanState : GermanState.values()) {
            Map<LocalDate, Holiday> holidays = GermanHolidays.forYear(2027, germanState);
            federal.forEach((date, name) -> {
                Holiday holiday = holidays.get(date);
                assertNotNull(holiday, () -> name + " is missing for " + germanState.getCode());
                assertEquals(name, holiday.getName());
                assertFalse(holiday.allowsGarbageCollection(), name + " is a public holiday");
            });
        }
    }

    @Test
    void pentecostMondayIsTheDayAfterPentecostSunday() {
        // +49 from Easter is Pentecost SUNDAY, the statutory holiday is the Monday on +50
        LocalDate easter = Easter.sunday(2027);
        Map<LocalDate, Holiday> holidays = GermanHolidays.forYear(2027, GermanState.BADEN_WUERTTEMBERG);

        assertEquals(LocalDate.of(2027, 5, 16), easter.plusDays(49));
        Holiday monday = holidays.get(LocalDate.of(2027, 5, 17));
        assertNotNull(monday);
        assertEquals("Pfingstmontag", monday.getName());
        assertEquals(DayOfWeek.MONDAY, LocalDate.of(2027, 5, 17).getDayOfWeek());
    }

    @Test
    void corpusChristiOnlyExistsInTheGivenStates() {
        for (String code : new String[]{"BW", "BY", "HE", "NW", "RP", "SL"}) {
            Holiday holiday = GermanHolidays.forYear(2027, state(code)).get(LocalDate.of(2027, 5, 27));
            assertNotNull(holiday, () -> "Fronleichnam is missing for " + code);
            assertEquals("Fronleichnam", holiday.getName());
        }
        for (String code : new String[]{"BE", "BB", "HB", "HH", "MV", "NI", "SN", "ST", "SH", "TH"}) {
            assertFalse(GermanHolidays.forYear(2027, state(code)).containsKey(LocalDate.of(2027, 5, 27)),
                    "Fronleichnam must not exist in " + code);
        }
    }

    @Test
    void easterAndPentecostSundayAreStatutoryInBrandenburgOnly() {
        Map<LocalDate, Holiday> brandenburg = GermanHolidays.forYear(2027, GermanState.BRANDENBURG);
        assertEquals("Ostersonntag", brandenburg.get(LocalDate.of(2027, 3, 28)).getName());
        assertEquals("Pfingstsonntag", brandenburg.get(LocalDate.of(2027, 5, 16)).getName());

        for (GermanState germanState : GermanState.values()) {
            if (germanState == GermanState.BRANDENBURG || germanState == GermanState.FEDERAL) {
                continue;
            }
            Map<LocalDate, Holiday> holidays = GermanHolidays.forYear(2027, germanState);
            assertFalse(holidays.containsKey(LocalDate.of(2027, 3, 28)),
                    "Ostersonntag must not be a statutory holiday of " + germanState.getCode());
            assertFalse(holidays.containsKey(LocalDate.of(2027, 5, 16)),
                    "Pfingstsonntag must not be a statutory holiday of " + germanState.getCode());
        }
    }

    @ParameterizedTest
    // both Sundays are shown everywhere, only Brandenburg counts them as statutory holidays
    @ValueSource(strings = {"BW", "BY", "BE", "BB", "HB", "HH", "HE", "MV", "NI", "NW", "RP", "SL", "SN", "ST", "SH", "TH"})
    void easterAndPentecostSundayAreShownInEveryState(String code) {
        Map<LocalDate, Holiday> displayed = GermanHolidays.displayedForYear(2027, state(code));

        Holiday easterSunday = displayed.get(LocalDate.of(2027, 3, 28));
        Holiday pentecostSunday = displayed.get(LocalDate.of(2027, 5, 16));
        assertNotNull(easterSunday, () -> "Ostersonntag is missing in " + code);
        assertNotNull(pentecostSunday, () -> "Pfingstsonntag is missing in " + code);
        assertEquals("Ostersonntag", easterSunday.getName());
        assertEquals("Pfingstsonntag", pentecostSunday.getName());
        assertEquals(DayOfWeek.SUNDAY, LocalDate.of(2027, 3, 28).getDayOfWeek());
        assertFalse(easterSunday.allowsGarbageCollection(), "nothing is collected on Easter Sunday");
        assertFalse(pentecostSunday.allowsGarbageCollection(), "nothing is collected on Pentecost Sunday");
    }

    @Test
    void anObservanceNeverReplacesAStatutoryHoliday() {
        for (GermanState germanState : GermanState.values()) {
            Map<LocalDate, Holiday> statutory = GermanHolidays.forYear(2027, germanState);
            Map<LocalDate, Holiday> observances = GermanHolidays.observanceHolidaysFor(2027, germanState);
            Map<LocalDate, Holiday> displayed = GermanHolidays.displayedForYear(2027, germanState);

            statutory.forEach((date, holiday) -> {
                Holiday shown = displayed.get(date);
                assertNotNull(shown, () -> germanState.getCode() + " lost the statutory holiday of " + date);
                assertEquals(holiday.getName(), shown.getName(),
                        () -> germanState.getCode() + " replaced the statutory holiday of " + date);
            });

            long added = observances.keySet().stream().filter(date -> !statutory.containsKey(date)).count();
            assertEquals(statutory.size() + added, displayed.size(),
                    () -> "unexpected holidays in " + germanState.getCode());
        }
    }

    @Test
    void assumptionsDayIsThuringiaOnly() {
        Map<LocalDate, Holiday> thuringia = GermanHolidays.forYear(2027, GermanState.THURINGIA);
        assertEquals("Weltkindertag", thuringia.get(LocalDate.of(2027, 9, 20)).getName());
        assertFalse(GermanHolidays.forYear(2027, GermanState.SAXONY).containsKey(LocalDate.of(2027, 9, 20)));
    }

    @ParameterizedTest
    // the Wednesday before the 23. of November, never the anchor date itself
    @CsvSource({
            "2024, 2024-11-20",
            "2025, 2025-11-19",
            "2026, 2026-11-18",
            "2027, 2027-11-17",
            "2028, 2028-11-22",
            "2029, 2029-11-21",
            "2030, 2030-11-20",
    })
    void penitenceAndPrayerDayIsTheWednesdayBeforeThe23rdOfNovember(int year, String expectedDate) {
        LocalDate expected = LocalDate.parse(expectedDate);
        assertEquals(DayOfWeek.WEDNESDAY, expected.getDayOfWeek());
        assertTrue(expected.isBefore(LocalDate.of(year, 11, 23)));

        Holiday holiday = GermanHolidays.forYear(year, GermanState.SAXONY).get(expected);
        assertNotNull(holiday, () -> "Buesstag is missing in " + year);
        assertEquals("Buß- und Bettag", holiday.getName());
    }

    @ParameterizedTest
    @ValueSource(strings = {"BW", "BY", "BE", "BB", "HB", "HH", "HE", "MV", "NI", "NW", "RP", "SL", "ST", "SH", "TH"})
    void penitenceAndPrayerDayIsSaxonyOnly(String code) {
        List<String> names = GermanHolidays.forYear(2027, state(code)).values().stream()
                .map(Holiday::getName)
                .filter(name -> name.contains("Bett"))
                .collect(Collectors.toList());
        assertTrue(names.isEmpty(), "Buesstag must not exist in " + code);
    }

    @Test
    void assumptionsDayOfMaryIsStateWideOnlyInSaarland() {
        LocalDate date = LocalDate.of(2027, 8, 15);
        assertEquals("Mariä Himmelfahrt",
                GermanHolidays.forYear(2027, GermanState.SAARLAND).get(date).getName());
        assertFalse(GermanHolidays.forYear(2027, GermanState.BAVARIA).containsKey(date),
                "in Bavaria the holiday only applies to single municipalities");
    }

    @Test
    void partialStateHolidaysAreOfferedButNeverAppliedAutomatically() {
        List<OptionalHoliday> bavaria = GermanHolidays.optionalHolidaysFor(2027, GermanState.BAVARIA);
        assertEquals(2, bavaria.size());
        assertEquals("Augsburger Friedensfest", bavaria.get(0).getOptionName());
        assertEquals(LocalDate.of(2027, 8, 8), bavaria.get(0).date());
        assertEquals("nur die Stadt Augsburg", bavaria.get(0).scopeHint());
        assertEquals(LocalDate.of(2027, 8, 15), bavaria.get(1).date());
        assertFalse(bavaria.get(0).holiday().allowsGarbageCollection());

        for (GermanState germanState : GermanState.values()) {
            if (germanState == GermanState.BAVARIA) {
                continue;
            }
            assertTrue(GermanHolidays.optionalHolidaysFor(2027, germanState).isEmpty(),
                    "only Bavaria offers optional holidays");
        }

        Map<LocalDate, Holiday> statutory = GermanHolidays.forYear(2027, GermanState.BAVARIA);
        assertTrue(statutory.values().stream().noneMatch(h -> "Augsburger Friedensfest".equals(h.getName())),
                "optional holidays must not be marked without the user deciding");
    }

    @Test
    void heiligabendIsListedButKeepsTheReasonColumnEditable() {
        Holiday heiligabend = GermanHolidays.forYear(2027, GermanState.FEDERAL).get(LocalDate.of(2027, 12, 24));
        assertNotNull(heiligabend);
        assertEquals(HEILIGABEND, heiligabend.getName());
        assertTrue(heiligabend.allowsGarbageCollection());
    }
}
