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
            // first page: January - June
            PDRectangle landscape = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
            PDPage page1 = new PDPage(landscape);
            document.addPage(page1);
            addCalendarToPage(document, page1, year, 1, 6, calendarData, holidaysMap);

            // second page: July - December
            PDPage page2 = new PDPage(landscape);
            document.addPage(page2);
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
            // header with the year
            contentStream.setFont(FONT_BOLD, 18);
            contentStream.beginText();
            contentStream.newLineAtOffset(300, 550);
            contentStream.showText("Kalender " + year);
            contentStream.endText();

            // table geometry
            int columns = endMonth - startMonth + 1;
            float tableWidth = page.getMediaBox().getWidth() - 100; // page width minus the margin
            float tableHeight = 400; // height of the calendar
            float cellWidth = tableWidth / columns; // width of one month column
            float cellHeight = 15; // height of one day row
            float startX = 50; // left edge of the table
            float startY = 500; // top edge of the table

            // draw the table and fill it with text
            for (int month = startMonth; month <= endMonth; month++) {
                YearMonth yearMonth = YearMonth.of(year, month);

                // the reasons of the month, empty when the month was never edited
                Map<Integer, String> reasonsMap = calendarData.get(yearMonth);

                // the month name above the column
                float monthStartX = startX + (month - startMonth) * cellWidth;
                contentStream.setFont(FONT_BOLD, 14);
                contentStream.beginText();
                contentStream.newLineAtOffset(monthStartX + 5, startY + 20);
                contentStream.showText(yearMonth.getMonth().getDisplayName(TextStyle.FULL, Locale.GERMAN).toString());
                contentStream.endText();

                // the day rows of the month
                contentStream.setFont(FONT_REGULAR, 8);

                contentStream.moveTo(monthStartX, startY - 15); // start of the line
                contentStream.lineTo(monthStartX + cellWidth, startY - 15); // end of the line
                contentStream.stroke();

                for (int day = 1; day <= yearMonth.lengthOfMonth(); day++) {
                    float cellX = monthStartX;
                    float cellY = startY - (day * cellHeight);

                    // the reason of the day, if the user entered one
                    String rawReason = "";
                    if (reasonsMap != null && reasonsMap.containsKey(day)) {
                        rawReason = reasonsMap.get(day);
                    }

                    // a public holiday is always shown, even without a garbage collection
                    Holiday holiday = holidaysMap.get(yearMonth.atDay(day));
                    String collectionReason = ReasonEncoder.display(rawReason);
                    String reason = holiday == null ? collectionReason
                            : collectionReason.isEmpty() ? holiday.getName()
                            : holiday.getName() + "\n" + collectionReason;

                    boolean hasSpecial = ReasonEncoder.hasSpecial(rawReason);
                    boolean isGarbageDay = hasGarbageType(rawReason);
                    String weekday = getWeekdayName(YearMonth.of(year, month).atDay(day).getDayOfWeek().getValue());
                    boolean isSunday = "Sonntag".equalsIgnoreCase(weekday) || "So".equalsIgnoreCase(weekday);

                    // background of the cell
                    if (holiday != null || isSunday) {
                        if (holiday != null && holiday.allowsGarbageCollection() && !collectionReason.isEmpty()) {
                            contentStream.setNonStrokingColor(165, 165, 165);
                        } else {
                            contentStream.setNonStrokingColor(192, 192, 192); // gray for public holidays
                        }
                    } else if (isGarbageDay) {
                        contentStream.setNonStrokingColor(128, 128, 128);
                    } else if (hasSpecial) {
                        contentStream.setNonStrokingColor(220, 220, 220); // light gray for special collections
                    } else {
                        contentStream.setNonStrokingColor(255, 255, 255); // white (default)
                    }

                    contentStream.addRect(cellX, cellY, cellWidth, -cellHeight);
                    contentStream.fill();
                    contentStream.stroke();

                    // text of the cell
                    String text = String.format("%02d", day); // only the day number
                    String weekdayText = weekday; // weekday name

                    // one line per reason of the cell
                    String[] reasonLines = reason.split("\n");

                    contentStream.setNonStrokingColor(0, 0, 0); // black text
                    contentStream.beginText();
                    contentStream.newLineAtOffset(cellX + 1, cellY - 12); // day number
                    contentStream.showText(text);
                    contentStream.endText();

                    contentStream.beginText();
                    contentStream.newLineAtOffset(cellX + 13, cellY - 12); // weekday
                    contentStream.showText(weekdayText);
                    contentStream.endText();

                    // the reasons are written next to the weekday
                    float reasonStartY = cellY - 7;
                    // a single reason may use the whole column, several are split into two columns
                    int elementsPerRow = reasonLines.length == 1 ? 1 : 2;

                    // number of text rows below the day number
                    int numberOfRows = (int) Math.ceil(reasonLines.length / (double) elementsPerRow);

                    float fontSize = 8;
                    if (reasonLines.length < 3) {
                        fontSize = 9;
                        contentStream.setFont(FONT_REGULAR, fontSize);
                    }

                    float xOffsetCellx = cellX + 24;
                    // usable width up to the next month column
                    float slotWidth = (cellWidth - 26) / elementsPerRow;
                    for (int i = 0; i < numberOfRows; i++) {
                        // y offset of the row, constant for every element of the row
                        float yOffset;
                        if (reasonLines.length < 3) {
                            yOffset = reasonStartY - (i * 6) - 3;
                        } else {
                            yOffset = reasonStartY - (i * 6);
                        }
                        for (int j = 0; j < elementsPerRow; j++) {
                            int index = i * elementsPerRow + j;  // element of the current row
                            if (index < reasonLines.length) {
                                contentStream.beginText();

                                // x offset of the column inside the cell
                                float xOffset = xOffsetCellx + (j * slotWidth);
                                contentStream.newLineAtOffset(xOffset, yOffset);
                                contentStream.showText(fitText(reasonLines[index], FONT_REGULAR, fontSize, slotWidth - 2));

                                contentStream.endText();
                            }
                        }
                    }

                    contentStream.setFont(FONT_REGULAR, 8);
                    // horizontal line below the day
                    contentStream.moveTo(cellX, cellY - cellHeight);
                    contentStream.lineTo(cellX + cellWidth, cellY - cellHeight);
                    contentStream.stroke();

                    // vertical separator lines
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
     * Shortens a text so that it fits into the given width. Long text is abbreviated with "..."
     * to keep a special collection name out of the column of the next month.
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
     * Checks whether the cell value contains a regular garbage type. Public holidays and special
     * collections (marked texts) are ignored.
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

