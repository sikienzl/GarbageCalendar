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

import kienzle.holiday.Holiday;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;
import java.util.function.BiConsumer;

import javax.swing.table.DefaultTableModel;

/**
 * The table of a single month: day, weekday and the reason of the "Grund" column.
 * <p>
 * Only the reason column is editable, and a holiday without waste collection stays read only. Every
 * user edit is reported to the listener exactly once, which is the single place the application
 * saves its data from. Building the model never reports anything, only real edits do.
 */
class CalendarMonthTableModel extends DefaultTableModel {

    /** Index of the "Grund" column, the only column that holds user data. */
    static final int REASON_COLUMN = 2;

    private final YearMonth yearMonth;
    private final Map<LocalDate, Holiday> holidays;
    private final BiConsumer<LocalDate, String> reasonListener;

    CalendarMonthTableModel(Object[][] data, Object[] columnNames, YearMonth yearMonth,
                            Map<LocalDate, Holiday> holidays, BiConsumer<LocalDate, String> reasonListener) {
        super(data, columnNames);
        this.yearMonth = yearMonth;
        this.holidays = holidays;
        this.reasonListener = reasonListener;
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        if (column != REASON_COLUMN) {
            return false;
        }
        Holiday holiday = holidays.get(yearMonth.atDay(row + 1));
        return holiday == null || holiday.allowsGarbageCollection();
    }

    @Override
    public void setValueAt(Object value, int row, int column) {
        super.setValueAt(value, row, column);

        if (column == REASON_COLUMN && reasonListener != null) {
            reasonListener.accept(yearMonth.atDay(row + 1), value == null ? "" : value.toString());
        }
    }
}
