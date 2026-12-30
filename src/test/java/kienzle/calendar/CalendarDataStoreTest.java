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
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;

import kienzle.garbage.GarbageCan;
import kienzle.holiday.GermanState;
import kienzle.type.GarbageType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every user entry is kept in {@code calendar-data.xml}, so reading and writing that file has to be
 * lossless - and a broken file must never destroy what the user has typed.
 */
class CalendarDataStoreTest {

    @Test
    void aMissingFileIsAnEmptyCalendar(@TempDir Path directory) throws Exception {
        CalendarData data = new CalendarDataStore().load(directory.resolve("calendar-data.xml"));

        assertTrue(data.getReasons().isEmpty());
        assertTrue(data.getManualHolidayNames().isEmpty());
        assertTrue(data.getOptionalHolidayKeys().isEmpty());
        assertNull(data.getPreferredYear());
        assertNull(data.getPreferredState());
    }

    @Test
    void reasonsAcrossSeveralYearsSurviveASaveAndLoadCycle(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        CalendarData data = new CalendarData();
        data.setReason(LocalDate.of(2026, 1, 3), "~Sondermuell");
        data.setReason(LocalDate.of(2026, 12, 24), "#Firmenjubiläum");
        data.setReason(LocalDate.of(2027, 6, 1), "gelbe Tonne");
        data.setReason(LocalDate.of(2025, 2, 28), "braune Tonne");

        new CalendarDataStore().save(file, data);
        CalendarData loaded = new CalendarDataStore().load(file);

        assertEquals(Map.of(3, "~Sondermuell"), loaded.getReasons().get(YearMonth.of(2026, 1)));
        assertEquals(Map.of(24, "#Firmenjubiläum"), loaded.getReasons().get(YearMonth.of(2026, 12)));
        assertEquals(Map.of(1, "gelbe Tonne"), loaded.getReasons().get(YearMonth.of(2027, 6)));
        assertEquals(Map.of(28, "braune Tonne"), loaded.getReasons().get(YearMonth.of(2025, 2)));
        assertEquals(Set.of(2025, 2026, 2027), Set.copyOf(loaded.getStoredYears()));
    }

    @Test
    void umlautsAmpersandsAndLineBreaksSurvive(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        String reason = "Müll & Papier\nzweite Zeile\tTab\tund <Tag/>";
        CalendarData data = new CalendarData();
        data.setReason(LocalDate.of(2026, 3, 7), reason);
        data.setManualHoliday(LocalDate.of(2026, 5, 17), "Firmenjubiläum & Co.");

        new CalendarDataStore().save(file, data);

        String xml = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(xml.contains("encoding=\"UTF-8\""), "the file has to declare UTF-8");

        CalendarData loaded = new CalendarDataStore().load(file);
        assertEquals(reason, loaded.getReason(LocalDate.of(2026, 3, 7)));
        assertEquals("Firmenjubiläum & Co.", loaded.getManualHolidayNames().get(LocalDate.of(2026, 5, 17)));
    }

    @Test
    void manualHolidaysKeepTheirName(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        CalendarData data = new CalendarData();
        data.setManualHoliday(LocalDate.of(2026, 7, 8), "Betriebsruhe");
        data.setManualHoliday(LocalDate.of(2026, 7, 9), "Zwischenstand");

        new CalendarDataStore().save(file, data);
        CalendarData loaded = new CalendarDataStore().load(file);

        assertEquals(2, loaded.getManualHolidayNames().size());
        assertEquals("Betriebsruhe", loaded.getManualHolidayNames().get(LocalDate.of(2026, 7, 8)));
        assertEquals("Zwischenstand", loaded.getManualHolidayNames().get(LocalDate.of(2026, 7, 9)));
    }

    @Test
    void optionalHolidaysStaySeparatedByYearAndState(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        CalendarData data = new CalendarData();
        data.setOptionalHoliday(2026, GermanState.BADEN_WUERTTEMBERG, "2026-06-04|Fronleichnam", true);
        data.setOptionalHoliday(2026, GermanState.BAVARIA, "2026-06-04|Fronleichnam", true);
        data.setOptionalHoliday(2026, GermanState.BAVARIA, "2026-08-15|Maria Himmelfahrt", true);
        data.setOptionalHoliday(2027, GermanState.BAVARIA, "2027-01-06|Heilige Drei Könige", true);

        new CalendarDataStore().save(file, data);
        CalendarData loaded = new CalendarDataStore().load(file);

        assertEquals(Set.of("2026-06-04|Fronleichnam"),
                loaded.getEnabledOptionalHolidayKeys(2026, GermanState.BADEN_WUERTTEMBERG));
        assertEquals(Set.of("2026-06-04|Fronleichnam", "2026-08-15|Maria Himmelfahrt"),
                loaded.getEnabledOptionalHolidayKeys(2026, GermanState.BAVARIA));
        assertEquals(Set.of("2027-01-06|Heilige Drei Könige"),
                loaded.getEnabledOptionalHolidayKeys(2027, GermanState.BAVARIA));
        assertTrue(loaded.getEnabledOptionalHolidayKeys(2027, GermanState.BADEN_WUERTTEMBERG).isEmpty());
    }

    @Test
    void theLastSelectedYearAndStateSurvive(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        CalendarData data = new CalendarData();
        data.setPreferredYear(2029);
        data.setPreferredState(GermanState.SAXONY);

        new CalendarDataStore().save(file, data);
        CalendarData loaded = new CalendarDataStore().load(file);

        assertEquals(2029, loaded.getPreferredYear());
        assertEquals(GermanState.SAXONY, loaded.getPreferredState());
    }

    @Test
    void theSelectedPdfStyleSurvives(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        CalendarData data = new CalendarData();
        data.setPreferredPdfStyle(PdfStyle.COLOR);

        new CalendarDataStore().save(file, data);
        CalendarData loaded = new CalendarDataStore().load(file);

        assertEquals(PdfStyle.COLOR, loaded.getPreferredPdfStyle());
        assertTrue(Files.readString(file).contains("pdfStyle=\"color\""));
    }

    @Test
    void anUnknownPdfStyleIsIgnoredInsteadOfCrashing(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        Files.writeString(file, "<GarbageCalendarData formatVersion=\"1\">"
                + "<Preferences year=\"2026\" pdfStyle=\"rainbow\"/></GarbageCalendarData>");

        CalendarData loaded = new CalendarDataStore().load(file);

        assertEquals(PdfStyle.GRAYSCALE, loaded.getPreferredPdfStyle());
        assertEquals(2026, loaded.getPreferredYear());
    }

    @Test
    void aFileWithoutThePdfStyleAttributeIsStillReadable(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        Files.writeString(file, "<GarbageCalendarData formatVersion=\"1\">"
                + "<Preferences year=\"2026\" state=\"BW\"/></GarbageCalendarData>");

        CalendarData loaded = new CalendarDataStore().load(file);

        assertNull(loaded.getPreferredPdfStyle());
        assertEquals(GermanState.BADEN_WUERTTEMBERG, loaded.getPreferredState());
    }

    @Test
    void anEmptyCalendarIsWrittenAndReadWithoutAnyEntry(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");

        new CalendarDataStore().save(file, new CalendarData());
        CalendarData loaded = new CalendarDataStore().load(file);

        assertTrue(loaded.getReasons().isEmpty());
        assertTrue(loaded.getManualHolidayNames().isEmpty());
        assertTrue(loaded.getOptionalHolidayKeys().isEmpty());
    }

    @Test
    void savingTwiceKeepsTheMostRecentContent(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        CalendarDataStore store = new CalendarDataStore();
        CalendarData first = new CalendarData();
        first.setReason(LocalDate.of(2026, 4, 1), "alt");
        store.save(file, first);

        CalendarData second = new CalendarData();
        second.setReason(LocalDate.of(2026, 4, 1), "neu");
        store.save(file, second);

        assertEquals("neu", store.load(file).getReason(LocalDate.of(2026, 4, 1)));
        try (var files = Files.list(directory)) {
            assertEquals(1, files.count(), "no temporary file may be left behind");
        }
    }

    @Test
    void aBrokenFileIsReportedAndLeftUntouched(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        Files.writeString(file, "<GarbageCalendarData><Year");

        assertThrows(IOException.class, () -> new CalendarDataStore().load(file));
        assertEquals("<GarbageCalendarData><Year", Files.readString(file));
    }

    @Test
    void aFileOfAnotherApplicationIsRejected(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        Files.writeString(file, "<GarbageCans><GarbageCan><Colour>yellow</Colour></GarbageCan></GarbageCans>");

        assertThrows(IOException.class, () -> new CalendarDataStore().load(file));
    }

    @Test
    void aNewerFormatVersionIsRejectedInsteadOfSilentlyLosingData(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        Files.writeString(file, "<GarbageCalendarData formatVersion=\"99\"><Preferences year=\"2030\"/></GarbageCalendarData>");

        assertThrows(IOException.class, () -> new CalendarDataStore().load(file));
    }

    @Test
    void anUnknownElementIsIgnored(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        CalendarDataStore store = new CalendarDataStore();
        store.save(file, reasonOf(LocalDate.of(2026, 8, 3), "grüne Tonne"));
        String xml = Files.readString(file).replace("</GarbageCalendarData>",
                "<TimeTravel year=\"2026\"/></GarbageCalendarData>");
        Files.writeString(file, xml);

        CalendarData loaded = store.load(file);

        assertEquals("grüne Tonne", loaded.getReason(LocalDate.of(2026, 8, 3)));
    }

    @Test
    void anInvalidDateIsRejected(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        Files.writeString(file, "<GarbageCalendarData formatVersion=\"1\"><Year number=\"2026\">"
                + "<Reasons><Reason date=\"2026-02-30\">Müll</Reason></Reasons></Year></GarbageCalendarData>");

        assertThrows(IOException.class, () -> new CalendarDataStore().load(file));
    }

    @Test
    void anUnknownStateIsIgnoredInsteadOfCrashing(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("calendar-data.xml");
        Files.writeString(file, "<GarbageCalendarData formatVersion=\"1\"><Year number=\"2026\">"
                + "<OptionalHolidays state=\"AT\"><Option key=\"2026-01-06|Heilige Drei Könige\"/></OptionalHolidays>"
                + "</Year></GarbageCalendarData>");

        CalendarData loaded = new CalendarDataStore().load(file);

        assertTrue(loaded.getOptionalHolidayKeys().isEmpty());
    }

    @Test
    void aConfigurationFileIsStillReadableAfterTheDataFileExists(@TempDir Path directory) throws Exception {
        Path dataFile = directory.resolve("calendar-data.xml");
        new CalendarDataStore().save(dataFile, reasonOf(LocalDate.of(2026, 9, 1), "blaue Tonne"));

        GarbageCan can = new GarbageCan("blue", GarbageType.Papiermuell);
        Path canFile = directory.resolve("garbageCans.xml");
        GarbageCan.saveToXML(List.of(can), canFile);

        assertEquals(1, GarbageCan.loadFromXML(canFile).size());
        assertEquals("blaue Tonne", new CalendarDataStore().load(dataFile).getReason(LocalDate.of(2026, 9, 1)));
    }

    private static CalendarData reasonOf(LocalDate date, String reason) {
        CalendarData data = new CalendarData();
        data.setReason(date, reason);
        return data;
    }
}
