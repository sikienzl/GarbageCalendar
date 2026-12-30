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

import kienzle.garbage.GarbageCan;
import kienzle.holiday.Holiday;
import kienzle.holiday.GermanHolidays;
import kienzle.holiday.GermanState;
import kienzle.holiday.OptionalHoliday;
import kienzle.month.Month;
import kienzle.type.GarbageType;
import kienzle.calendar.CustomTableCellRenderer;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

public class CalendarGUI extends JFrame {

    private CardLayout cardLayout;
    private JPanel cardPanel;
    private List<GarbageCan> garbageCans;
    private Map<String, Color> reasonColorMap;
    private JComboBox<Integer> yearComboBox;
    private JComboBox<GermanState> stateComboBox;
    private JLabel titleLabel;
    private JTable table;
    private JLabel monthLabel;
    private JPanel optionalHolidayPanel;
    private final Set<String> enabledOptionalHolidayKeys = new HashSet<>();
    private final Map<String, LocalDate> appliedOptionalHolidayDates = new HashMap<>();
    private Map<LocalDate, Holiday> holidaysMap = new HashMap<>();
    private final Set<LocalDate> automaticHolidayDates = new HashSet<>();
    //private Map<YearMonth, List<String>> calendarData = new HashMap<>();
    private Map<YearMonth, Map<Integer, String>> calendarData = new HashMap<>();


    public CalendarGUI(List<GarbageCan> garbageCans) {
        super("Kalender");
        this.garbageCans = garbageCans;
        reasonColorMap = new HashMap<>();
        for (GarbageCan gc : garbageCans) {
            reasonColorMap.put(gc.getType().toString(), gc.getColorObject());
        }

        setTitle("Kalender");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 600);

        JPanel mainPanel = new JPanel(new BorderLayout());

        JPanel headerPanel = new JPanel(new BorderLayout());
        JButton prevButton = new JButton("<");
        JButton nextButton = new JButton(">");
        titleLabel = new JLabel("Kalender", SwingConstants.CENTER);

        yearComboBox = new JComboBox<>();
        fillYearComboBox(); // Methode zum Füllen der Jahre
        yearComboBox.addActionListener(new YearSelectionListener());

        stateComboBox = new JComboBox<>(GermanState.values());
        stateComboBox.addActionListener(new YearSelectionListener());

        JPanel titlePanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        titlePanel.add(titleLabel);
        titlePanel.add(yearComboBox);
        titlePanel.add(stateComboBox);

        JButton exportButton = new JButton("PDF Exportieren");
        exportButton.addActionListener(e -> {
            JFileChooser fileChooser = new JFileChooser();
            fileChooser.setDialogTitle("Speichern als PDF");

            // Setzt einen Filter für PDF-Dateien
            FileNameExtensionFilter filter = new FileNameExtensionFilter("PDF-Dateien (*.pdf)", "pdf");
            fileChooser.setFileFilter(filter);

            if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                File selectedFile = fileChooser.getSelectedFile();
                // Fügt ".pdf" hinzu, wenn der Benutzer keine Endung eingegeben hat
                if (!selectedFile.getName().endsWith(".pdf")) {
                    selectedFile = new File(selectedFile.getAbsolutePath() + ".pdf");
                }

                try {
                    CalendarPDFGenerator pdfGenerator = new CalendarPDFGenerator();
                    pdfGenerator.generatePDF(selectedFile, (int) yearComboBox.getSelectedItem(), calendarData, holidaysMap);
                    JOptionPane.showMessageDialog(this, "PDF erfolgreich gespeichert!", "Erfolg", JOptionPane.INFORMATION_MESSAGE);
                } catch (IOException ex) {
                    JOptionPane.showMessageDialog(this, "Fehler beim Speichern der PDF: " + ex.getMessage(), "Fehler", JOptionPane.ERROR_MESSAGE);
                }
            }
        });




        // Offers holidays that are not statutory for the whole selected state, e.g. Augsburg
        optionalHolidayPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        JPanel southPanel = new JPanel();
        southPanel.setLayout(new BoxLayout(southPanel, BoxLayout.Y_AXIS));
        optionalHolidayPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        exportButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        southPanel.add(optionalHolidayPanel);
        southPanel.add(exportButton);

        headerPanel.add(prevButton, BorderLayout.WEST);
        headerPanel.add(titlePanel, BorderLayout.CENTER);
        headerPanel.add(southPanel, BorderLayout.SOUTH);
        headerPanel.add(nextButton, BorderLayout.EAST);

        mainPanel.add(headerPanel, BorderLayout.NORTH);

        cardLayout = new CardLayout();
        cardPanel = new JPanel(cardLayout);

        updateCalendarPanel(); // Kalenderpanel zum ersten Mal erstellen

        mainPanel.add(cardPanel, BorderLayout.CENTER);

        add(mainPanel);

        prevButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                cardLayout.show(cardPanel, "FirstHalf");
            }
        });

        nextButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                cardLayout.show(cardPanel, "SecondHalf");
            }
        });
    }

    private void fillYearComboBox() {
        int currentYear = Year.now().getValue();
        for (int i = currentYear; i <= currentYear + 10; i++) {
            yearComboBox.addItem(i);
        }
        yearComboBox.setSelectedItem(currentYear); // Das aktuelle Jahr als Standardwert setzen
    }

    private void updateCalendarPanel() {
        cardPanel.removeAll();
        int selectedYear = (int) yearComboBox.getSelectedItem();

        for (LocalDate date : automaticHolidayDates) {
            holidaysMap.remove(date);
        }
        automaticHolidayDates.clear();

        GermanState state = (GermanState) stateComboBox.getSelectedItem();
        Map<LocalDate, Holiday> statutoryHolidays = GermanHolidays.forYear(selectedYear, state);
        holidaysMap.putAll(statutoryHolidays);
        automaticHolidayDates.addAll(statutoryHolidays.keySet());

        applyEnabledOptionalHolidays(selectedYear, state);
        updateOptionalHolidayOptions(selectedYear, state);

        titleLabel.setText("Kalender");

        JPanel firstHalfPanel = createCalendarPanel(selectedYear, 1, 6);
        JPanel secondHalfPanel = createCalendarPanel(selectedYear, 7, 12);

        cardPanel.add(firstHalfPanel, "FirstHalf");
        cardPanel.add(secondHalfPanel, "SecondHalf");

        cardPanel.revalidate();
        cardPanel.repaint();
    }

    private JPanel createCalendarPanel(int year, int startMonth, int endMonth) {
        JPanel panel = new JPanel(new GridLayout(1, endMonth - startMonth + 1)); // Eine Zeile, eine Spalte pro Monat

        String[] columnNames = {"Tag", "Wochentag", "Grund"};

        for (int month = startMonth; month <= endMonth; month++) {
            YearMonth yearMonth = YearMonth.of(year, month);
            int daysInMonth = yearMonth.lengthOfMonth();
            Object[][] data = new Object[daysInMonth][3];

            for (int day = 1; day <= daysInMonth; day++) {
                LocalDate date = yearMonth.atDay(day);
                data[day - 1][0] = date.getDayOfMonth(); // Tag (Nummer)
                data[day - 1][1] = date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.GERMAN); // Wochentag (Text)

                // Hole oder erstelle die Map von Tagen zu Gründen für diesen Monat
                Map<Integer, String> dailyReasons = calendarData.computeIfAbsent(yearMonth, k -> new HashMap<>());

                // Wenn der Tag einen Grund hat, weise diesen zu
                String reason = dailyReasons.getOrDefault(day, "");
                data[day - 1][2] = reason;
            }

            int finalMonth1 = month;
            DefaultTableModel model = new DefaultTableModel(data, columnNames) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    Holiday holiday = holidaysMap.get(YearMonth.of(year, finalMonth1).atDay(row + 1));
                    return column == 2 && (holiday == null || holiday.allowsGarbageCollection());
                }

                @Override
                public void setValueAt(Object value, int row, int column) {
                    super.setValueAt(value, row, column);

                    if (column == 2) { // Nur die "Grund"-Spalte ist editierbar
                        YearMonth currentMonth = YearMonth.of(year, finalMonth1);

                        // Stelle sicher, dass die Map für den Monat existiert
                        Map<Integer, String> dailyReasons = calendarData.computeIfAbsent(currentMonth, k -> new HashMap<>());

                        // Den geänderten Wert speichern
                        int day = row + 1; // Der Tag ist die Zeilen-Nummer + 1 (da Zeilen bei 0 beginnen)
                        dailyReasons.put(day, value != null ? value.toString() : "");  // Verhindert Null-Werte
                    }
                }
            };

            table = new JTable(model);
            table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
            table.setFillsViewportHeight(true);
            table.getColumnModel().getColumn(2).setCellEditor(
                    new ReasonCellEditor(this, getReasonTypes(), yearMonth, holidaysMap));
            table.setDefaultRenderer(Object.class, new CustomTableCellRenderer(holidaysMap, reasonColorMap, yearMonth));
            JTable monthTable = table;

            JPopupMenu popupMenu = new JPopupMenu();
            JMenuItem holidayItem = new JMenuItem("Als Feiertag markieren");
            popupMenu.add(holidayItem);

            table.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (SwingUtilities.isRightMouseButton(e) && monthTable.isShowing()) {
                        int row = monthTable.rowAtPoint(e.getPoint());
                        int column = monthTable.columnAtPoint(e.getPoint());
                        if (row >= 0 && column >= 0) {
                            monthTable.setRowSelectionInterval(row, row);
                            monthTable.setColumnSelectionInterval(column, column);
                            holidayItem.setEnabled(!holidaysMap.containsKey(yearMonth.atDay(row + 1)));
                            popupMenu.show(monthTable, e.getX(), e.getY());
                        }
                    }
                }
            });

            int finalMonth = month;
            model.addTableModelListener(e -> {
                int row = e.getFirstRow();
                int column = e.getColumn();
                if (column == 2) { // Nur bei der "Grund"-Spalte
                    Object newValue = model.getValueAt(row, column);
                    YearMonth currentMonth = YearMonth.of(year, finalMonth);
                    Map<Integer, String> dailyReasons = calendarData.computeIfAbsent(currentMonth, k -> new HashMap<>());

                    // Den neuen Wert in die Map setzen
                    int day = row + 1; // Der Tag ist die Zeilen-Nummer + 1
                    dailyReasons.put(day, newValue != null ? newValue.toString() : "");
                    System.out.println("DEBUG: Gründe-Map nach Änderung: " + dailyReasons + " Year: " + year + " month: " + finalMonth + " row: " + row + " column " + column);
                }
            });

            holidayItem.addActionListener(e -> markAsHoliday(monthTable, yearMonth, monthTable.getSelectedRow()));

            JScrollPane scrollPane = new JScrollPane(table);
            JTable currentTable = table;
            scrollPane.getViewport().addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent event) {
                    int availableHeight = scrollPane.getViewport().getHeight()
                            - currentTable.getTableHeader().getHeight();
                    int rowHeight = Math.max(16, availableHeight / currentTable.getRowCount());
                    if (currentTable.getRowHeight() != rowHeight) {
                        currentTable.setRowHeight(rowHeight);
                    }
                }
            });
            JPanel tablePanel = new JPanel(new BorderLayout());
            tablePanel.add(scrollPane, BorderLayout.CENTER);

            monthLabel = new JLabel(yearMonth.getMonth().getDisplayName(TextStyle.FULL, Locale.GERMAN), SwingConstants.CENTER);
            monthLabel.setFont(new Font("Arial", Font.BOLD, 16));
            tablePanel.add(monthLabel, BorderLayout.NORTH);

            panel.add(tablePanel);
        }

        return panel;
    }

    /**
     * Marks the optional holidays the user has enabled and removes the ones he has disabled again.
     * They are not part of {@code automaticHolidayDates}, so a manual "Als Feiertag markieren" entry
     * on the same date always wins and is never removed here.
     */
    private void applyEnabledOptionalHolidays(int year, GermanState state) {
        for (LocalDate date : appliedOptionalHolidayDates.values()) {
            holidaysMap.remove(date);
        }
        appliedOptionalHolidayDates.clear();

        for (OptionalHoliday option : GermanHolidays.optionalHolidaysFor(year, state)) {
            if (enabledOptionalHolidayKeys.contains(option.getKey())
                    && !holidaysMap.containsKey(option.date())) {
                holidaysMap.put(option.date(), option.holiday());
                appliedOptionalHolidayDates.put(option.getKey(), option.date());
            }
        }
    }

    /**
     * Rebuilds the check box row for holidays that only apply to parts of the selected state and
     * keeps the row hidden for states without such holidays.
     */
    private void updateOptionalHolidayOptions(int year, GermanState state) {
        optionalHolidayPanel.removeAll();
        List<OptionalHoliday> options = GermanHolidays.optionalHolidaysFor(year, state);

        for (OptionalHoliday option : options) {
            JCheckBox checkBox = new JCheckBox(option.getOptionName(),
                    enabledOptionalHolidayKeys.contains(option.getKey()));
            String hint = option.scopeHint();
            checkBox.setToolTipText((hint == null || hint.isEmpty() ? "" : hint + " - ")
                    + option.date().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")));
            checkBox.addActionListener(e -> {
                if (checkBox.isSelected()) {
                    enabledOptionalHolidayKeys.add(option.getKey());
                } else {
                    enabledOptionalHolidayKeys.remove(option.getKey());
                }
                updateCalendarPanel();
            });
            optionalHolidayPanel.add(checkBox);
        }

        optionalHolidayPanel.setVisible(!options.isEmpty());
        optionalHolidayPanel.revalidate();
        optionalHolidayPanel.repaint();
    }

    private List<String> getReasonTypes() {
        return garbageCans.stream()
            .map(gc -> gc.getType().toString()).collect(Collectors.toList());
    }

    private void markAsHoliday(JTable targetTable, YearMonth yearMonth, int row) {
        if (row < 0) {
            return;
        }

        String holidayName = JOptionPane.showInputDialog(this, "Name des Feiertags:");
        if (holidayName != null && !holidayName.trim().isEmpty()) {
            int day = (int) targetTable.getValueAt(row, 0);
            LocalDate holidayDate = yearMonth.atDay(day);
            Month month = Month.values()[yearMonth.getMonthValue() - 1];
            Holiday holiday = new Holiday(day, month, yearMonth.getYear(), holidayName.trim());
            holidaysMap.put(holidayDate, holiday);
            ((DefaultTableModel) targetTable.getModel()).fireTableRowsUpdated(row, row);
        }
    }

    private void setHolidayRowReadOnly(int row) {
        // Loop through all columns in the selected row and set their background color to light gray.
        for (int column = 0; column < table.getColumnCount(); column++) {
            Component c = table.getCellRenderer(row, column).getTableCellRendererComponent(
                    table, table.getValueAt(row, column), false, false, row, column);
            c.setBackground(Color.LIGHT_GRAY); // Set background color for the row
        }

        // Disable editing for this row by setting the cell editor to null
        for (int column = 0; column < table.getColumnCount(); column++) {
            table.getColumnModel().getColumn(column).setCellEditor(null);
        }

        // Refresh the table to reflect changes
        table.repaint();
    }

    private class YearSelectionListener implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            // Reloads the statutory holidays of the selected year and state, then rebuilds both halves
            updateCalendarPanel();
        }
    }

}
