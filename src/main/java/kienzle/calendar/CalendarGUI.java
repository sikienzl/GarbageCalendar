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
import java.nio.file.Path;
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
    /** Grayscale or colour cells, remembered between the sessions. */
    private JComboBox<PdfStyle> pdfStyleComboBox;
    /** Holidays currently shown, rebuilt for the selected year and federal state. */
    private final Map<LocalDate, Holiday> holidaysMap = new HashMap<>();
    /** Everything the user has entered, loaded once and saved after every change. */
    private final CalendarData userData;
    /** Alias of the reasons of {@link #userData}, used by the tables and the PDF generator. */
    private final Map<YearMonth, Map<Integer, String>> calendarData;
    private final CalendarDataStore calendarDataStore = new CalendarDataStore();
    private final List<String> startupWarnings = new ArrayList<>();
    private final Path calendarDataFile;
    private boolean persistenceEnabled;


    /**
     * @param calendarDataFile file the entries of the user are read from and written to, {@code null}
     *                         disables persistence
     * @param garbageCanFile   configuration shown in the tool tip, may be {@code null}
     */
    public CalendarGUI(List<GarbageCan> garbageCans, Path calendarDataFile, Path garbageCanFile) {
        super("Kalender");
        this.garbageCans = garbageCans;
        this.calendarDataFile = calendarDataFile;
        this.persistenceEnabled = calendarDataFile != null;
        this.userData = loadUserData();
        this.calendarData = userData.getReasons();
        reasonColorMap = new HashMap<>();
        for (GarbageCan gc : garbageCans) {
            reasonColorMap.put(gc.getType().toString(), gc.getColorObject());
        }

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 600);

        JPanel mainPanel = new JPanel(new BorderLayout());

        JPanel headerPanel = new JPanel(new BorderLayout());
        JButton prevButton = new JButton("<");
        JButton nextButton = new JButton(">");
        titleLabel = new JLabel("Kalender", SwingConstants.CENTER);

        yearComboBox = new JComboBox<>();
        fillYearComboBox(); // offers the current years and the years of previous sessions
        yearComboBox.addActionListener(new YearSelectionListener());

        stateComboBox = new JComboBox<>(GermanState.values());
        GermanState preferredState = userData.getPreferredState();
        if (preferredState != null) {
            // selected before the listener is attached, so a start never writes the file
            stateComboBox.setSelectedItem(preferredState);
        }
        stateComboBox.addActionListener(new YearSelectionListener());

        titleLabel.setToolTipText(saveLocationTip(garbageCanFile));
        if (calendarDataFile != null) {
            // the user has to find the file his entries are kept in
            setTitle("Kalender - " + calendarDataFile.toAbsolutePath().getParent());
        }

        JPanel titlePanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        titlePanel.add(titleLabel);
        titlePanel.add(yearComboBox);
        titlePanel.add(stateComboBox);

        JButton exportButton = new JButton("PDF Exportieren");
        exportButton.addActionListener(e -> {
            JFileChooser fileChooser = new JFileChooser();
            fileChooser.setDialogTitle("Speichern als PDF");

            // restricts the chooser to PDF files
            FileNameExtensionFilter filter = new FileNameExtensionFilter("PDF-Dateien (*.pdf)", "pdf");
            fileChooser.setFileFilter(filter);

            if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                File selectedFile = fileChooser.getSelectedFile();
                // appends ".pdf" when the user did not enter an extension
                if (!selectedFile.getName().endsWith(".pdf")) {
                    selectedFile = new File(selectedFile.getAbsolutePath() + ".pdf");
                }

                try {
                    CalendarPDFGenerator pdfGenerator = new CalendarPDFGenerator();
                    pdfGenerator.generatePDF(selectedFile, (int) yearComboBox.getSelectedItem(),
                            calendarData, holidaysMap, reasonColorMap,
                            (PdfStyle) pdfStyleComboBox.getSelectedItem());
                    JOptionPane.showMessageDialog(this, "PDF erfolgreich gespeichert!", "Erfolg", JOptionPane.INFORMATION_MESSAGE);
                } catch (IOException ex) {
                    JOptionPane.showMessageDialog(this, "Fehler beim Speichern der PDF: " + ex.getMessage(), "Fehler", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        // Colour or grayscale cells, the choice of the previous session is selected before the
        // listener is attached, so a start never writes the file
        pdfStyleComboBox = new JComboBox<>(PdfStyle.values());
        PdfStyle preferredStyle = userData.getPreferredPdfStyle();
        if (preferredStyle != null) {
            pdfStyleComboBox.setSelectedItem(preferredStyle);
        }
        pdfStyleComboBox.addActionListener(e -> {
            userData.setPreferredPdfStyle((PdfStyle) pdfStyleComboBox.getSelectedItem());
            autosaveCalendarData();
        });

        // Offers holidays that are not statutory for the whole selected state, e.g. Augsburg
        optionalHolidayPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        JPanel southPanel = new JPanel();
        southPanel.setLayout(new BoxLayout(southPanel, BoxLayout.Y_AXIS));
        optionalHolidayPanel.setAlignmentX(Component.CENTER_ALIGNMENT);

        // the version of the export, directly beside the export button
        JPanel exportPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        exportPanel.add(new JLabel("PDF-Version:"));
        exportPanel.add(pdfStyleComboBox);
        exportPanel.add(exportButton);
        exportPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        southPanel.add(optionalHolidayPanel);
        southPanel.add(exportPanel);

        headerPanel.add(prevButton, BorderLayout.WEST);
        headerPanel.add(titlePanel, BorderLayout.CENTER);
        headerPanel.add(southPanel, BorderLayout.SOUTH);
        headerPanel.add(nextButton, BorderLayout.EAST);

        mainPanel.add(headerPanel, BorderLayout.NORTH);

        cardLayout = new CardLayout();
        cardPanel = new JPanel(cardLayout);

        updateCalendarPanel(); // builds both calendar panels for the first time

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

        showStartupWarnings();
    }

    /**
     * Reads the entries of a previous session. A file that cannot be understood is reported and kept
     * as it is, and saving is disabled for this run instead of overwriting data that was not read.
     */
    private CalendarData loadUserData() {
        if (calendarDataFile == null) {
            return new CalendarData();
        }
        try {
            return calendarDataStore.load(calendarDataFile);
        } catch (Exception e) {
            persistenceEnabled = false;
            startupWarnings.add("Die Kalenderdaten konnten nicht gelesen werden. Sie werden nicht "
                    + "überschrieben:\n" + calendarDataFile.toAbsolutePath() + "\n" + e.getMessage());
            return new CalendarData();
        }
    }

    /**
     * Saves the entries after every change. A failing save is reported once and switches the session
     * to read only, so a full disk does not open a dialog for every edited cell.
     */
    private void autosaveCalendarData() {
        if (!persistenceEnabled) {
            return;
        }
        try {
            calendarDataStore.save(calendarDataFile, userData);
        } catch (Exception e) {
            persistenceEnabled = false;
            System.err.println("The calendar data could not be saved: " + e.getMessage());
            JOptionPane.showMessageDialog(this,
                    "Die Kalenderdaten konnten nicht gespeichert werden:\n" + e.getMessage()
                            + "\n\nWeitere Änderungen werden in dieser Sitzung nicht mehr gespeichert.",
                    "Fehler", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** The only place an edit of the "Grund" column arrives. */
    private void updateReason(LocalDate date, String reason) {
        userData.setReason(date, reason);
        autosaveCalendarData();
    }

    private void showStartupWarnings() {
        if (startupWarnings.isEmpty()) {
            return;
        }
        String message = String.join("\n\n", startupWarnings);
        startupWarnings.clear();
        // queued, so the dialog appears once the frame is visible
        SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, message, "Warnung",
                JOptionPane.WARNING_MESSAGE));
    }

    private String saveLocationTip(Path garbageCanFile) {
        StringBuilder tip = new StringBuilder();
        tip.append(calendarDataFile == null
                ? "Kalenderdaten werden nicht gespeichert"
                : "Kalenderdaten: " + calendarDataFile.toAbsolutePath());
        if (garbageCanFile != null) {
            tip.append("\nMülltonnen: ").append(garbageCanFile.toAbsolutePath());
        }
        return tip.toString();
    }

    private void fillYearComboBox() {
        int currentYear = Year.now().getValue();

        TreeSet<Integer> years = new TreeSet<>();
        for (int i = currentYear; i <= currentYear + 10; i++) {
            years.add(i);
        }
        // a year that already has entries stays selectable
        years.addAll(userData.getStoredYears());
        for (int year : years) {
            yearComboBox.addItem(year);
        }

        Integer preferredYear = userData.getPreferredYear();
        if (preferredYear != null && years.contains(preferredYear)) {
            yearComboBox.setSelectedItem(preferredYear);
        } else {
            yearComboBox.setSelectedItem(currentYear); // the current year is the preselected value
        }
    }

    private void updateCalendarPanel() {
        cardPanel.removeAll();
        int selectedYear = (int) yearComboBox.getSelectedItem();

        GermanState state = (GermanState) stateComboBox.getSelectedItem();
        rebuildHolidays(selectedYear, state);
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
        JPanel panel = new JPanel(new GridLayout(1, endMonth - startMonth + 1)); // one row, one column per month

        String[] columnNames = {"Tag", "Wochentag", "Grund"};

        for (int month = startMonth; month <= endMonth; month++) {
            YearMonth yearMonth = YearMonth.of(year, month);
            int daysInMonth = yearMonth.lengthOfMonth();
            Object[][] data = new Object[daysInMonth][3];

            for (int day = 1; day <= daysInMonth; day++) {
                LocalDate date = yearMonth.atDay(day);
                data[day - 1][0] = date.getDayOfMonth(); // day of the month
                data[day - 1][1] = date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.GERMAN); // weekday name

                // reading must not create an empty month, otherwise every browsed year would appear
                // in the saved file
                Map<Integer, String> dailyReasons = calendarData.getOrDefault(yearMonth, Map.of());

                // an already assigned reason is shown in the cell
                String reason = dailyReasons.getOrDefault(day, "");
                data[day - 1][2] = reason;
            }

            CalendarMonthTableModel model = new CalendarMonthTableModel(data, columnNames, yearMonth,
                    holidaysMap, this::updateReason);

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
     * Builds the holidays that are currently visible: the statutory ones of the selected state with
     * the days that are only shown such as Easter Sunday, the regional holidays the user has enabled
     * and his own entries, which always win. The map is rebuilt from scratch, so holidays of a
     * previously selected state never stay behind.
     */
    private void rebuildHolidays(int year, GermanState state) {
        holidaysMap.clear();
        holidaysMap.putAll(GermanHolidays.displayedForYear(year, state));

        for (OptionalHoliday option : GermanHolidays.optionalHolidaysFor(year, state)) {
            if (userData.getEnabledOptionalHolidayKeys(year, state).contains(option.getKey())
                    && !holidaysMap.containsKey(option.date())) {
                holidaysMap.put(option.date(), option.holiday());
            }
        }

        for (Map.Entry<LocalDate, String> entry : userData.getManualHolidayNames().entrySet()) {
            LocalDate date = entry.getKey();
            if (date.getYear() == year) {
                holidaysMap.put(date, new Holiday(date.getDayOfMonth(),
                        Month.values()[date.getMonthValue() - 1], year, entry.getValue()));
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
            Set<String> enabledKeys = userData.getEnabledOptionalHolidayKeys(year, state);
            JCheckBox checkBox = new JCheckBox(option.getOptionName(), enabledKeys.contains(option.getKey()));
            String hint = option.scopeHint();
            checkBox.setToolTipText((hint == null || hint.isEmpty() ? "" : hint + " - ")
                    + option.date().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")));
            checkBox.addActionListener(e -> {
                userData.setOptionalHoliday(year, state, option.getKey(), checkBox.isSelected());
                autosaveCalendarData();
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
            userData.setManualHoliday(holidayDate, holidayName);
            autosaveCalendarData();
            ((DefaultTableModel) targetTable.getModel()).fireTableRowsUpdated(row, row);
        }
    }

    private class YearSelectionListener implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            // The selection is a preference of the user, therefore it is saved before the panels of
            // the new year or state are built.
            userData.setPreferredYear((Integer) yearComboBox.getSelectedItem());
            userData.setPreferredState((GermanState) stateComboBox.getSelectedItem());
            autosaveCalendarData();

            // Reloads the statutory holidays of the selected year and state, then rebuilds both halves
            updateCalendarPanel();
        }
    }

}
