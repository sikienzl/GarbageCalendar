package kienzle.calendar;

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

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Set;

import kienzle.holiday.GermanState;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The user entries are kept in memory while the application runs, therefore clearing an entry and
 * scoping the optional holidays per state must be right before anything is written to disk.
 */
class CalendarDataTest {

    private static final LocalDate DAY = LocalDate.of(2026, 4, 17);

    @Test
    void aBlankReasonClearsTheDay() {
        CalendarData data = new CalendarData();
        data.setReason(DAY, "gelbe Tonne");

        data.setReason(DAY, "   ");

        assertEquals("", data.getReason(DAY));
        assertFalse(data.getReasons().containsKey(YearMonth.of(2026, 4)),
                "an empty month must not be kept");
    }

    @Test
    void anUnknownDayHasAnEmptyReason() {
        CalendarData data = new CalendarData();
        data.setReason(DAY, "gelbe Tonne");

        assertEquals("", data.getReason(DAY.plusDays(1)));
        assertEquals("", data.getReason(LocalDate.of(2030, 1, 1)));
    }

    @Test
    void theReasonsAreTheLiveMapOfTheData() {
        CalendarData data = new CalendarData();
        data.setReason(DAY, "gelbe Tonne");

        data.getReasons().get(YearMonth.of(2026, 4)).put(17, "blaue Tonne");

        assertEquals("blaue Tonne", data.getReason(DAY), "the table model writes through this map");
    }

    @Test
    void aManualHolidayIsStoredAsASingleLine() {
        CalendarData data = new CalendarData();
        data.setManualHoliday(DAY, "  Betriebs\n ruhe   am  Tag  ");

        assertEquals("Betriebs ruhe am Tag", data.getManualHolidayNames().get(DAY));
    }

    @Test
    void aBlankManualHolidayIsRemovedAgain() {
        CalendarData data = new CalendarData();
        data.setManualHoliday(DAY, "Betriebsruhe");

        data.setManualHoliday(DAY, "  \n ");

        assertTrue(data.getManualHolidayNames().isEmpty());
    }

    @Test
    void anOptionalHolidayNeverLeaksIntoAnotherState() {
        CalendarData data = new CalendarData();
        data.setOptionalHoliday(2026, GermanState.BADEN_WUERTTEMBERG, "2026-06-04|Fronleichnam", true);

        assertEquals(Set.of("2026-06-04|Fronleichnam"),
                data.getEnabledOptionalHolidayKeys(2026, GermanState.BADEN_WUERTTEMBERG));
        assertTrue(data.getEnabledOptionalHolidayKeys(2026, GermanState.BAVARIA).isEmpty());
        assertTrue(data.getEnabledOptionalHolidayKeys(2027, GermanState.BADEN_WUERTTEMBERG).isEmpty());
    }

    @Test
    void disablingAnOptionalHolidayRemovesIt() {
        CalendarData data = new CalendarData();
        data.setOptionalHoliday(2026, GermanState.BAVARIA, "2026-08-15|Maria Himmelfahrt", true);

        data.setOptionalHoliday(2026, GermanState.BAVARIA, "2026-08-15|Maria Himmelfahrt", false);

        assertTrue(data.getOptionalHolidayKeys().isEmpty(), "an empty scope must not be kept");
    }

    @Test
    void theEnabledKeysOfAnUnknownScopeAreReadOnly() {
        CalendarData data = new CalendarData();

        Set<String> keys = data.getEnabledOptionalHolidayKeys(2030, GermanState.THURINGIA);

        assertTrue(keys.isEmpty());
        assertTrue(data.getOptionalHolidayKeys().isEmpty(), "reading must not create an entry");
        assertThrows(UnsupportedOperationException.class, () -> keys.add("2030-04-30|Arbeitstag"));
    }

    @Test
    void everyKindOfEntryContributesItsYear() {
        CalendarData data = new CalendarData();
        data.setReason(LocalDate.of(2026, 1, 4), "gelbe Tonne");
        data.setManualHoliday(LocalDate.of(2027, 12, 30), "Betriebsruhe");
        data.setOptionalHoliday(2028, GermanState.BAVARIA, "2028-01-06|Heilige Drei Könige", true);

        assertEquals(Set.of(2026, 2027, 2028), Set.copyOf(data.getStoredYears()));
    }

    @Test
    void aYearWithoutAnyEntryDisappearsFromTheStoredYears() {
        CalendarData data = new CalendarData();
        data.setReason(LocalDate.of(2026, 5, 5), "gelbe Tonne");

        data.setReason(LocalDate.of(2026, 5, 5), "");

        assertTrue(data.getStoredYears().isEmpty());
    }

    @Test
    void thePreferencesStartEmpty() {
        CalendarData data = new CalendarData();

        assertNull(data.getPreferredYear());
        assertNull(data.getPreferredState());
    }
}
