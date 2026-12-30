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
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import kienzle.holiday.Holiday;
import kienzle.month.Month;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Saving is triggered by the table of a month, so the listener has to be called for real edits only
 * and never for a day the user may not change.
 */
class CalendarMonthTableModelTest {

    private static final YearMonth APRIL = YearMonth.of(2026, 4);
    private static final Object[] COLUMN_NAMES = {"Tag", "Wochentag", "Grund"};

    @Test
    void buildingTheModelNeverSavesAnything() {
        AtomicInteger saves = new AtomicInteger();
        CalendarMonthTableModel model = model(new HashMap<>(), (date, reason) -> saves.incrementAndGet());

        assertEquals(30, model.getRowCount());
        assertEquals(0, saves.get());
    }

    @Test
    void onlyTheReasonColumnIsEditable() {
        CalendarMonthTableModel model = model(new HashMap<>(), (date, reason) -> { });

        assertFalse(model.isCellEditable(0, 0));
        assertFalse(model.isCellEditable(14, 1));
        assertTrue(model.isCellEditable(14, CalendarMonthTableModel.REASON_COLUMN));
    }

    @Test
    void aHolidayWithoutWasteCollectionStaysReadOnly() {
        Map<LocalDate, Holiday> holidays = new HashMap<>();
        holidays.put(LocalDate.of(2026, 4, 3), new Holiday(3, Month.APRIL, 2026, "Karfreitag"));
        holidays.put(LocalDate.of(2026, 4, 6), new Holiday(6, Month.APRIL, 2026, "Ostermontag", true));

        CalendarMonthTableModel model = model(holidays, (date, reason) -> { });

        assertFalse(model.isCellEditable(2, CalendarMonthTableModel.REASON_COLUMN), "row 2 is the 3rd of April");
        assertTrue(model.isCellEditable(5, CalendarMonthTableModel.REASON_COLUMN), "row 5 is the 6th of April");
    }

    @Test
    void anEditIsReportedExactlyOnceWithTheRightDate() {
        Map<LocalDate, String> saved = new HashMap<>();
        AtomicInteger saves = new AtomicInteger();
        CalendarMonthTableModel model = model(new HashMap<>(), (date, reason) -> {
            saves.incrementAndGet();
            saved.put(date, reason);
        });

        model.setValueAt("gelbe Tonne", 16, CalendarMonthTableModel.REASON_COLUMN);

        assertEquals(1, saves.get());
        assertEquals("gelbe Tonne", saved.get(LocalDate.of(2026, 4, 17)));
        assertEquals("gelbe Tonne", model.getValueAt(16, CalendarMonthTableModel.REASON_COLUMN));
    }

    @Test
    void clearingACellIsReportedAsAnEmptyReason() {
        Map<LocalDate, String> saved = new HashMap<>();
        CalendarMonthTableModel model = model(new HashMap<>(), saved::put);

        model.setValueAt("", 0, CalendarMonthTableModel.REASON_COLUMN);

        assertEquals("", saved.get(LocalDate.of(2026, 4, 1)));
    }

    @Test
    void aRemovedCellIsReportedAndNotForwardedAsNull() {
        Map<LocalDate, String> saved = new HashMap<>();
        CalendarMonthTableModel model = model(new HashMap<>(), saved::put);

        model.setValueAt("braune Tonne", 4, CalendarMonthTableModel.REASON_COLUMN);
        model.setValueAt(null, 4, CalendarMonthTableModel.REASON_COLUMN);

        assertEquals("", saved.get(LocalDate.of(2026, 4, 5)));
        assertNull(model.getValueAt(4, CalendarMonthTableModel.REASON_COLUMN));
    }

    @Test
    void editingTheDayOrTheWeekdayNeverSaves() {
        AtomicInteger saves = new AtomicInteger();
        CalendarMonthTableModel model = model(new HashMap<>(), (date, reason) -> saves.incrementAndGet());

        model.setValueAt("17", 16, 0);
        model.setValueAt("Montag", 16, 1);

        assertEquals(0, saves.get());
    }

    private static CalendarMonthTableModel model(Map<LocalDate, Holiday> holidays,
                                                 java.util.function.BiConsumer<LocalDate, String> listener) {
        Object[][] data = new Object[APRIL.lengthOfMonth()][3];
        for (int day = 1; day <= APRIL.lengthOfMonth(); day++) {
            data[day - 1][0] = day;
            data[day - 1][1] = "";
            data[day - 1][2] = "";
        }
        return new CalendarMonthTableModel(data, COLUMN_NAMES, APRIL, holidays, listener);
    }
}
