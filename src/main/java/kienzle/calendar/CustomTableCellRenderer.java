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

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

public class CustomTableCellRenderer extends DefaultTableCellRenderer {

    /** Background of a day that only carries a special collection ("Sonderfall"). */
    private static final Color SPECIAL_COLOR = new Color(220, 220, 220);

    private final Map<LocalDate, Holiday> holidaysMap;
    private final Map<String, Color> reasonColorMap;
    private final YearMonth yearMonth;

    public CustomTableCellRenderer(Map<LocalDate, Holiday> holidaysMap, Map<String, Color> reasonColorMap,
                                   YearMonth yearMonth) {
        this.holidaysMap = holidaysMap;
        this.reasonColorMap = reasonColorMap;
        this.yearMonth = yearMonth;
    }

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                   boolean hasFocus, int row, int column) {
        Component component = super.getTableCellRendererComponent(
                table, value, isSelected, hasFocus, row, column);

        LocalDate date = yearMonth.atDay(row + 1);
        Holiday holiday = holidaysMap.get(date);
        String rawReason = String.valueOf(table.getValueAt(row, 2));
        String collectionReason = ReasonEncoder.display(rawReason);
        boolean hasSpecial = ReasonEncoder.hasSpecial(rawReason);
        String reason = holiday == null ? collectionReason
                : collectionReason.isEmpty() ? holiday.getName()
                : holiday.getName() + "\n" + collectionReason;
        String dayOfWeek = String.valueOf(table.getValueAt(row, 1));
        boolean isSunday = "Sonntag".equalsIgnoreCase(dayOfWeek) || "So.".equalsIgnoreCase(dayOfWeek);

        component.setBackground(Color.WHITE);
        component.setForeground(Color.BLACK);
        Color reasonColor = findGarbageColor(rawReason);

        if (holiday != null || isSunday) {
            component.setBackground(Color.LIGHT_GRAY);
            if (holiday != null && holiday.allowsGarbageCollection() && !collectionReason.isEmpty()) {
                component.setBackground(new Color(165, 165, 165));
            }
        } else if (reasonColor != null) {
            component.setBackground(reasonColor);
            component.setForeground(reasonColor.equals(Color.BLACK) ? Color.WHITE : Color.BLACK);
        } else if (hasSpecial) {
            component.setBackground(SPECIAL_COLOR);
        } else if (!collectionReason.isEmpty()) {
            component.setBackground(Color.LIGHT_GRAY);
        }

        if (column == 2) {
            ((JLabel) component).setText("<html>" + reason.replace("\n", "<br/>") + "</html>");
        }

        return component;
    }

    /**
     * Colour of the first regular garbage type contained in the cell, ignoring holidays
     * and special collections.
     */
    private Color findGarbageColor(String rawReason) {
        for (String line : ReasonEncoder.splitLines(rawReason)) {
            if (ReasonEncoder.isHoliday(line) || ReasonEncoder.isSpecial(line)) {
                continue;
            }
            Color color = reasonColorMap.get(line);
            if (color != null) {
                return color;
            }
        }
        return null;
    }

}
