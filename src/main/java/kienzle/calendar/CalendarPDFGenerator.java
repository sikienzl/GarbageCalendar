package kienzle.calendar;

import kienzle.holiday.Holiday;
import kienzle.type.GarbageType;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.common.PDRectangle;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;

public class CalendarPDFGenerator {
    private static final PDType1Font FONT_REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDType1Font FONT_BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    public void generatePDF(File file, int year, Map<YearMonth, Map<Integer, String>> calendarData, Map<LocalDate, Holiday> holidaysMap) throws IOException {
        try (PDDocument document = new PDDocument()) {
            // Erste Seite: Januar - Juni
            PDRectangle landscape = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
            PDPage page1 = new PDPage(landscape);
            document.addPage(page1);
            // Die Methode wird jetzt mit der Map<YearMonth, Map<Integer, String>> aufgerufen
            addCalendarToPage(document, page1, year, 1, 6, calendarData, holidaysMap);

            // Zweite Seite: Juli - Dezember
            PDPage page2 = new PDPage(landscape);
            document.addPage(page2);
            // Auch hier die angepasste Map verwenden
            addCalendarToPage(document, page2, year, 7, 12, calendarData, holidaysMap);

            document.save(file);
        }
    }


    private List<String> splitReasons(List<String> reasons) {
        List<String> newReasons = new LinkedList<>();

        for (String reason : reasons) {
            if (reason.contains("\n")) {
                // Split the string by \n and add each part to the list
                String[] splitParts = reason.split("\n");
                Collections.addAll(newReasons, splitParts);
            } else {
                // Add the reason directly if it does not contain \n
                newReasons.add(reason);
            }
        }

        return newReasons;
    }


    private void addCalendarToPage(PDDocument document, PDPage page, int year, int startMonth, int endMonth,
                                   Map<YearMonth, Map<Integer, String>> calendarData, Map<LocalDate, Holiday> holidaysMap) throws IOException {
        try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
            // Header mit Jahr
            contentStream.setFont(FONT_BOLD, 18);
            contentStream.beginText();
            contentStream.newLineAtOffset(300, 550);
            contentStream.showText("Kalender " + year);
            contentStream.endText();

            // Tabellenparameter
            int columns = endMonth - startMonth + 1;
            float tableWidth = page.getMediaBox().getWidth() - 100; // Seitenbreite minus Rand
            float tableHeight = 400; // Höhe des Kalenders
            float cellWidth = tableWidth / columns; // Breite einer Zelle (pro Monat)
            float cellHeight = 15; // Höhe einer Tageszelle
            float startX = 50; // Startpunkt X
            float startY = 500; // Startpunkt Y

            // Zeichnen der Tabelle und Befüllen mit Text
            for (int month = startMonth; month <= endMonth; month++) {
                YearMonth yearMonth = YearMonth.of(year, month);

                // Holen Sie sich die Gründe für den Monat aus der Map
                Map<Integer, String> reasonsMap = calendarData.get(yearMonth);

                // Monatsnamen oben schreiben
                float monthStartX = startX + (month - startMonth) * cellWidth;
                contentStream.setFont(FONT_BOLD, 14);
                contentStream.beginText();
                contentStream.newLineAtOffset(monthStartX + 5, startY + 20);
                contentStream.showText(yearMonth.getMonth().getDisplayName(TextStyle.FULL, Locale.GERMAN).toString());
                contentStream.endText();

                // Zeichnen der Spalten (Tage)
                contentStream.setFont(FONT_REGULAR, 8);

                contentStream.moveTo(monthStartX, startY - 15); // Startpunkt der Linie
                contentStream.lineTo(monthStartX + cellWidth, startY - 15); // Endpunkt der Linie
                contentStream.stroke();

                for (int day = 1; day <= yearMonth.lengthOfMonth(); day++) {
                    float cellX = monthStartX;
                    float cellY = startY - (day * cellHeight);

                    // Überprüfen, ob es ein Feiertag oder eine Müllabfuhr gibt
                    String rawReason = "";
                    if (reasonsMap != null && reasonsMap.containsKey(day)) {
                        rawReason = reasonsMap.get(day);
                    }

                    // Feiertag prüfen
                    Holiday holiday = holidaysMap.get(yearMonth.atDay(day));
                    String collectionReason = ReasonEncoder.display(rawReason);
                    String reason = holiday == null ? collectionReason
                            : collectionReason.isEmpty() ? holiday.getName()
                            : holiday.getName() + "\n" + collectionReason;

                    boolean hasSpecial = ReasonEncoder.hasSpecial(rawReason);
                    boolean isGarbageDay = hasGarbageType(rawReason);
                    String weekday = getWeekdayName(YearMonth.of(year, month).atDay(day).getDayOfWeek().getValue());
                    boolean isSunday = "Sonntag".equalsIgnoreCase(weekday) || "So".equalsIgnoreCase(weekday);

                    // Zelle zeichnen
                    if (holiday != null || isSunday) {
                        if (holiday != null && holiday.allowsGarbageCollection() && !collectionReason.isEmpty()) {
                            contentStream.setNonStrokingColor(165, 165, 165);
                        } else {
                            contentStream.setNonStrokingColor(192, 192, 192); // Grau für Feiertage
                        }
                    } else if (isGarbageDay) {
                        contentStream.setNonStrokingColor(128, 128, 128);
                    } else if (hasSpecial) {
                        contentStream.setNonStrokingColor(220, 220, 220); // Grau für Sonderfälle
                    } else {
                        contentStream.setNonStrokingColor(255, 255, 255); // Weiß (Standard)
                    }

                    contentStream.addRect(cellX, cellY, cellWidth, -cellHeight);
                    contentStream.fill();
                    contentStream.stroke();

                    // Text in der Zelle
                    String text = String.format("%02d", day); // Nur der Tag
                    String weekdayText = weekday; // Wochentag

                    // Zeilenumbruch für reasonText: Splitte den Text an '\n' und schreibe jede Zeile
                    String[] reasonLines = reason.split("\n");

                    contentStream.setNonStrokingColor(0, 0, 0); // Schwarz für Text
                    contentStream.beginText();
                    contentStream.newLineAtOffset(cellX + 1, cellY - 12); // Tagnummer
                    contentStream.showText(text);
                    contentStream.endText();

                    contentStream.beginText();
                    contentStream.newLineAtOffset(cellX + 13, cellY - 12); // Wochentag
                    contentStream.showText(weekdayText);
                    contentStream.endText();

                    // Grund (Reason) mit Zeilenumbruch verarbeiten
                    float reasonStartY = cellY - 7;
                    // Ein einzelner Grund darf die ganze Spalte nutzen, mehrere werden aufgeteilt
                    int elementsPerRow = reasonLines.length == 1 ? 1 : 2;

                    // Berechne, wie viele Zeilen benötigt werden
                    int numberOfRows = (int) Math.ceil(reasonLines.length / (double) elementsPerRow);

                    float fontSize = 8;
                    if (reasonLines.length < 3) {
                        fontSize = 9;
                        contentStream.setFont(FONT_REGULAR, fontSize);
                    }

                    float xOffsetCellx = cellX + 24;
                    // Nutzbarer Platz bis zur nächsten Monatsspalte
                    float slotWidth = (cellWidth - 26) / elementsPerRow;
                    for (int i = 0; i < numberOfRows; i++) {
                        // Berechne den Y-Offset für diese Zeile (konstant für alle Elemente der Zeile)
                        float yOffset;
                        if (reasonLines.length < 3) {
                            yOffset = reasonStartY - (i * 6) - 3;
                        } else {
                            yOffset = reasonStartY - (i * 6);
                        }
                        for (int j = 0; j < elementsPerRow; j++) {
                            int index = i * elementsPerRow + j;  // Bestimmt den Index des aktuellen Elements
                            if (index < reasonLines.length) {
                                contentStream.beginText();

                                // Berechne den X-Offset basierend auf der Spalte (j)
                                float xOffset = xOffsetCellx + (j * slotWidth);
                                contentStream.newLineAtOffset(xOffset, yOffset);
                                contentStream.showText(fitText(reasonLines[index], FONT_REGULAR, fontSize, slotWidth - 2));

                                contentStream.endText();
                            }
                        }
                    }

                    contentStream.setFont(FONT_REGULAR, 8);
                    // Horizontale Linie unter dem Tag
                    contentStream.moveTo(cellX, cellY - cellHeight);
                    contentStream.lineTo(cellX + cellWidth, cellY - cellHeight);
                    contentStream.stroke();

                    // Vertikale Trennlinien
                    contentStream.moveTo(cellX, cellY);
                    contentStream.lineTo(cellX, cellY - cellHeight);
                    contentStream.stroke();

                    contentStream.moveTo(cellX + 11, cellY);
                    contentStream.lineTo(cellX + 11, cellY - cellHeight);
                    contentStream.stroke();

                    contentStream.moveTo(cellX + 24, cellY);
                    contentStream.lineTo(cellX + 24, cellY - cellHeight);
                    contentStream.stroke();

                    contentStream.moveTo(cellX + cellWidth, cellY);
                    contentStream.lineTo(cellX + cellWidth, cellY - cellHeight);
                    contentStream.stroke();
                }
            }
        }
    }

    /**
     * Kürzt einen Text so, dass er in die vorgegebene Breite passt. Langer Text wird mit
     * "..." abgekürzt, damit Sonderfall-Bezeichnungen nicht in die nächste Monatsspalte laufen.
     */
    private String fitText(String text, PDType1Font font, float fontSize, float maxWidth) {
        try {
            if (font.getStringWidth(text) / 1000 * fontSize <= maxWidth) {
                return text;
            }
            String ellipsis = "...";
            int end = text.length();
            while (end > 0
                    && (font.getStringWidth(text.substring(0, end) + ellipsis) / 1000 * fontSize) > maxWidth) {
                end--;
            }
            return end > 0 ? text.substring(0, end) + ellipsis : ellipsis;
        } catch (IOException e) {
            return text;
        }
    }

    /**
     * Prüft, ob der Zellwert einen regulären Müllabfuhr-Typ enthält. Feiertage und
     * Sonderfälle (markierte Texte) bleiben dabei unberücksichtigt.
     */
    private boolean hasGarbageType(String rawReason) {
        for (String line : ReasonEncoder.splitLines(rawReason)) {
            if (ReasonEncoder.isHoliday(line) || ReasonEncoder.isSpecial(line)) {
                continue;
            }
            for (GarbageType type : GarbageType.values()) {
                if (type.toString().equals(line)) {
                    return true;
                }
            }
        }
        return false;
    }

    // Hilfsmethode, um den Wochentag des Tags als String zurückzugeben
    private String getWeekdayName(int weekdayIndex) {
        switch (weekdayIndex) {
            case 1:
                return "Mo"; // Montag
            case 2:
                return "Di"; // Dienstag
            case 3:
                return "Mi"; // Mittwoch
            case 4:
                return "Do"; // Donnerstag
            case 5:
                return "Fr"; // Freitag
            case 6:
                return "Sa"; // Samstag
            case 7:
                return "So"; // Sonntag
            default:
                return "";
        }
    }
}

