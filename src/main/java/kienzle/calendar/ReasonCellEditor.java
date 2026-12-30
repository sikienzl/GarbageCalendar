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

import javax.swing.*;
import javax.swing.table.TableCellEditor;

import kienzle.holiday.Holiday;
import kienzle.weekday.Weekday;

import java.awt.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

public class ReasonCellEditor extends AbstractCellEditor implements TableCellEditor {

    private JFrame parentFrame;
    private List<String> reasons;
    private String selectedReasons;
    private boolean isSunday;
    private final YearMonth yearMonth;
    private final Map<LocalDate, Holiday> holidays;

    public ReasonCellEditor(JFrame parentFrame, List<String> reasons, YearMonth yearMonth,
                            Map<LocalDate, Holiday> holidays) {
        this.parentFrame = parentFrame;
        this.reasons = reasons;
        this.yearMonth = yearMonth;
        this.holidays = holidays;
    }

    @Override
    public Object getCellEditorValue() {
        return selectedReasons; // Gibt die zuletzt ausgewählten Gründe zurück
    }

    @Override
    public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
        // Setzt die ausgewählten Gründe als den aktuellen Wert der Zelle
        if (value != null) {
            selectedReasons = (String) value;
        } else {
            selectedReasons = "";
        }

        JButton button = new JButton("Select Reasons");

        //boolean isSunday = ((LocalDate) table.getValueAt(row, 0)).getDayOfWeek().equals(DayOfWeek.SUNDAY);

        Object day = table.getValueAt(row, 1);

        String strDay = day.toString();

        isSunday = false;
        if(strDay.equals(Weekday.SO.getShoString()+".")) {
            isSunday = true;
        }


        button.addActionListener(e -> {
            Holiday holiday = holidays.get(yearMonth.atDay(row + 1));
             // Erzeugt den Dialog und wartet auf die Benutzeraktion
            ReasonSelectionDialog dialog = new ReasonSelectionDialog(
                    parentFrame, reasons, isSunday && (holiday == null || !holiday.allowsGarbageCollection()),
                    holiday == null ? null : holiday.getName(), selectedReasons);
            dialog.setVisible(true);

            // Überprüft, ob Benutzer eine Auswahl getroffen hat
            List<String> dialogSelectedReasons = dialog.getSelectedReasons();
            if (dialogSelectedReasons != null) {
                selectedReasons = String.join("\n", dialogSelectedReasons);
                fireEditingStopped(); // Benachrichtigt JTable über die Bearbeitung
            } else {
                fireEditingCanceled();
            }
        });
        return button;
    }
}
