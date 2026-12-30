package kienzle.calendar;

import kienzle.holiday.Holiday;
import kienzle.type.GarbageType;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.common.PDRectangle;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;

public class CalendarPDFGenerator {
    private static final PDType1Font FONT_REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDType1Font FONT_BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    /** Gray of a public holiday and of a Sunday. */
    static final Color HOLIDAY_COLOR = new Color(192, 192, 192);
    /** Gray of a day that is a holiday and is collected on anyway, e.g. Heiligabend. */
    static final Color COLLECTED_HOLIDAY_COLOR = new Color(165, 165, 165);
    /** Gray of a regular waste collection in the grayscale version. */
    static final Color COLLECTION_COLOR = new Color(128, 128, 128);
    /** Gray of a cell that only carries a special collection ("Sonderfall"). */
    static final Color SPECIAL_COLOR = new Color(220, 220, 220);

    /**
     * @param reasonColors colour of every waste bin type, used by {@link PdfStyle#COLOR} only
     * @param style        grayscale cells or the colour of the waste bins
     */
    public void generatePDF(File file, int year, Map<YearMonth, Map<Integer, String>> calendarData,
                            Map<LocalDate, Holiday> holidaysMap, Map<String, Color> reasonColors,
                            PdfStyle style) throws IOException {
        try (PDDocument document = new PDDocument()) {
            // first page: January - June
            PDRectangle landscape = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
            PDPage page1 = new PDPage(landscape);
            document.addPage(page1);
            addCalendarToPage(document, page1, year, 1, 6, calendarData, holidaysMap, reasonColors, style);

            // second page: July - December
            PDPage page2 = new PDPage(landscape);
            document.addPage(page2);
            addCalendarToPage(document, page2, year, 7, 12, calendarData, holidaysMap, reasonColors, style);

            document.save(file);
        }
    }


    private void addCalendarToPage(PDDocument document, PDPage page, int year, int startMonth, int endMonth,
                                   Map<YearMonth, Map<Integer, String>> calendarData,
                                   Map<LocalDate, Holiday> holidaysMap, Map<String, Color> reasonColors,
                                   PdfStyle style) throws IOException {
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

                    String weekday = getWeekdayName(YearMonth.of(year, month).atDay(day).getDayOfWeek().getValue());
                    boolean isSunday = "Sonntag".equalsIgnoreCase(weekday) || "So".equalsIgnoreCase(weekday);

                    // background of the cell, the same rule the table of the application uses
                    Color background = backgroundOf(rawReason, holiday, isSunday, reasonColors, style);
                    contentStream.setNonStrokingColor(background);

                    contentStream.addRect(cellX, cellY, cellWidth, -cellHeight);
                    contentStream.fill();
                    contentStream.stroke();

                    // text of the cell
                    String text = String.format("%02d", day); // only the day number
                    String weekdayText = weekday; // weekday name

                    // one line per reason of the cell
                    String[] reasonLines = reason.split("\n");

                    // black on a light cell, white on a dark bin colour
                    Color textColor = textOn(background);
                    contentStream.setNonStrokingColor(textColor);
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
     * Background of a cell. A holiday or a Sunday keeps its gray in both versions, so the colours of
     * the waste bins stay the only colour of the page. In the grayscale version every collection has
     * the same dark gray, in the colour version it is the colour of its bin.
     */
    static Color backgroundOf(String rawReason, Holiday holiday, boolean isSunday,
                              Map<String, Color> reasonColors, PdfStyle style) {
        if (holiday != null || isSunday) {
            boolean collectedOnAHoliday = holiday != null && holiday.allowsGarbageCollection()
                    && !ReasonEncoder.display(rawReason).isEmpty();
            return collectedOnAHoliday ? COLLECTED_HOLIDAY_COLOR : HOLIDAY_COLOR;
        }

        GarbageType garbageType = firstGarbageType(rawReason);
        if (garbageType != null) {
            Color binColor = style == PdfStyle.COLOR && reasonColors != null
                    ? reasonColors.get(garbageType.toString())
                    : null;
            return binColor != null ? softenForPrint(binColor) : COLLECTION_COLOR;
        }

        if (ReasonEncoder.hasSpecial(rawReason)) {
            return SPECIAL_COLOR;
        }
        return Color.WHITE;
    }

    /**
     * Colour of a waste bin as it is printed. A pure yellow floods the page and a pure black turns
     * the row into a bar, so the saturation is capped and very dark bins are lifted to a dark gray.
     * The hue stays recognisable, only the harshness of the configured colour is reduced.
     */
    static Color softenForPrint(Color color) {
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        float saturation = Math.min(hsb[1], 0.45f);
        float brightness = hsb[2] < 0.35f ? 0.45f : hsb[2];
        return Color.getHSBColor(hsb[0], saturation, brightness);
    }

    /**
     * Colour of the text of a cell. A dark bin colour, such as the black of the residual waste, would
     * swallow black text.
     */
    static Color textOn(Color background) {
        double brightness = (background.getRed() * 299.0
                + background.getGreen() * 587.0
                + background.getBlue() * 114.0) / 1000.0;
        return brightness < 128 ? Color.WHITE : Color.BLACK;
    }

    /**
     * The regular waste type a cell was filled with, {@code null} when it only carries a public
     * holiday or a special collection (marked text).
     */
    private static GarbageType firstGarbageType(String rawReason) {
        for (String line : ReasonEncoder.splitLines(rawReason)) {
            if (ReasonEncoder.isHoliday(line) || ReasonEncoder.isSpecial(line)) {
                continue;
            }
            for (GarbageType type : GarbageType.values()) {
                if (type.toString().equals(line)) {
                    return type;
                }
            }
        }
        return null;
    }

    // returns the short name of a weekday, the same abbreviation the table of the application uses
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

