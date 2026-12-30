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

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;

import kienzle.holiday.Holiday;
import kienzle.month.Month;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The colour of a PDF cell is decided by the waste type, the holiday and the weekday - none of that
 * is visible in a compiler, and a wrong colour only shows up on paper.
 */
class CalendarPDFGeneratorTest {

    /** The colours of the four typical German bins, as they are configured in garbageCans.xml. */
    private static final Map<String, Color> BINS = Map.of(
            "Restmuell", Color.BLACK,
            "Papiermuell", new Color(0, 0, 255),
            "Biomuell", new Color(139, 69, 19),
            "Plastikmuell", Color.YELLOW);

    private static final Holiday TAG_DER_ARBEIT = new Holiday(1, Month.MAI, 2027, "Tag der Arbeit");
    private static final Holiday HEILIGABEND = new Holiday(24, Month.DEZEMBER, 2027, "Heiligabend", true);

    @Test
    void grayscaleKeepsEveryCollectionOnTheSameGray() {
        for (String type : BINS.keySet()) {
            assertEquals(new Color(128, 128, 128),
                    CalendarPDFGenerator.backgroundOf(type, null, false, BINS, PdfStyle.GRAYSCALE), type);
        }
    }

    @Test
    void colourUsesASoftenedVersionOfTheConfiguredBinColour() {
        assertEquals(new Color(115, 115, 115),
                CalendarPDFGenerator.backgroundOf("Restmuell", null, false, BINS, PdfStyle.COLOR));
        assertEquals(new Color(140, 140, 255),
                CalendarPDFGenerator.backgroundOf("Papiermuell", null, false, BINS, PdfStyle.COLOR));
        assertEquals(new Color(139, 103, 76),
                CalendarPDFGenerator.backgroundOf("Biomuell", null, false, BINS, PdfStyle.COLOR));
        assertEquals(new Color(255, 255, 140),
                CalendarPDFGenerator.backgroundOf("Plastikmuell", null, false, BINS, PdfStyle.COLOR));
    }

    @Test
    void softeningKeepsTheHueButTamesSaturationAndBlack() {
        assertEquals(new Color(255, 255, 140), CalendarPDFGenerator.softenForPrint(Color.YELLOW),
                "the yellow of the yellow bin becomes a light print yellow");
        assertEquals(new Color(115, 115, 115), CalendarPDFGenerator.softenForPrint(Color.BLACK),
                "the black of the residual bin becomes a dark gray");
        assertEquals(new Color(255, 175, 175), CalendarPDFGenerator.softenForPrint(new Color(255, 175, 175)),
                "an already soft colour is kept as it is");
    }

    @Test
    void aBinWithoutAConfiguredColourFallsBackToTheCollectionGray() {
        assertEquals(new Color(128, 128, 128),
                CalendarPDFGenerator.backgroundOf("Restmuell", null, false, Map.of(), PdfStyle.COLOR));
    }

    @Test
    void severalReasonsUseTheColourOfTheFirstWasteType() {
        assertEquals(new Color(140, 140, 255), CalendarPDFGenerator.backgroundOf(
                "~Christbaumsammlung~\nPapiermuell\nRestmuell", null, false, BINS, PdfStyle.COLOR));
    }

    @Test
    void aPublicHolidayStaysGrayInBothVersions() {
        for (PdfStyle style : PdfStyle.values()) {
            assertEquals(new Color(192, 192, 192),
                    CalendarPDFGenerator.backgroundOf("Papiermuell", TAG_DER_ARBEIT, false, BINS, style));
        }
    }

    @Test
    void aHolidayThatIsCollectedOnIsDarker() {
        assertEquals(new Color(165, 165, 165),
                CalendarPDFGenerator.backgroundOf("Restmuell", HEILIGABEND, false, BINS, PdfStyle.COLOR));
        // without an entry the day is an ordinary holiday
        assertEquals(new Color(192, 192, 192),
                CalendarPDFGenerator.backgroundOf("", HEILIGABEND, false, BINS, PdfStyle.COLOR));
    }

    @Test
    void aSundayIsGrayEvenWithoutAPublicHoliday() {
        assertEquals(new Color(192, 192, 192),
                CalendarPDFGenerator.backgroundOf("Papiermuell", null, true, BINS, PdfStyle.COLOR));
    }

    @Test
    void aSpecialCollectionKeepsItsLightGray() {
        assertEquals(new Color(220, 220, 220), CalendarPDFGenerator.backgroundOf(
                "~Straßensammlung~", null, false, BINS, PdfStyle.COLOR));
    }

    @Test
    void anEmptyCellStaysWhite() {
        assertEquals(Color.WHITE,
                CalendarPDFGenerator.backgroundOf("", null, false, BINS, PdfStyle.COLOR));
    }

    @Test
    void darkBinColoursGetWhiteText() {
        assertEquals(Color.WHITE, CalendarPDFGenerator.textOn(Color.BLACK));
        assertEquals(Color.WHITE, CalendarPDFGenerator.textOn(new Color(0, 0, 255)));
        assertEquals(Color.WHITE, CalendarPDFGenerator.textOn(new Color(139, 69, 19)));
    }

    @Test
    void lightCellsKeepBlackText() {
        assertEquals(Color.BLACK, CalendarPDFGenerator.textOn(Color.WHITE));
        assertEquals(Color.BLACK, CalendarPDFGenerator.textOn(Color.YELLOW));
        assertEquals(Color.BLACK, CalendarPDFGenerator.textOn(new Color(192, 192, 192)));
        assertEquals(Color.BLACK, CalendarPDFGenerator.textOn(new Color(128, 128, 128)),
                "the gray of the grayscale version keeps its black text");
    }

    @ParameterizedTest
    @EnumSource(PdfStyle.class)
    void bothStylesWriteTheWholeYearOnTwoPages(PdfStyle style, @TempDir Path directory) throws IOException {
        File pdf = directory.resolve("kalender.pdf").toFile();

        Map<YearMonth, Map<Integer, String>> reasons = new HashMap<>();
        reasons.put(YearMonth.of(2027, 1), Map.of(4, "Restmuell", 15, "~Straßensammlung~"));
        reasons.put(YearMonth.of(2027, 7), Map.of(1, "Papiermuell\nPlastikmuell", 31, "Biomuell"));

        Map<LocalDate, Holiday> holidays = Map.of(
                LocalDate.of(2027, 1, 1), new Holiday(1, Month.JANUAR, 2027, "Neujahr"),
                LocalDate.of(2027, 3, 28), new Holiday(28, Month.MAERZ, 2027, "Ostersonntag"));

        new CalendarPDFGenerator().generatePDF(pdf, 2027, reasons, holidays, BINS, style);

        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertEquals(2, document.getNumberOfPages(), () -> "written with " + style);
        }
    }
}
