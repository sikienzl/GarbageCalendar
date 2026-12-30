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

import kienzle.holiday.GermanState;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Reads and writes the entries of the user ({@link CalendarData}) as UTF-8 XML.
 * <p>
 * The file is written through a temporary file in the same directory and moved afterwards, so an
 * interrupted write can never leave a half written calendar behind. A file that cannot be parsed,
 * or that was written by a newer version of the application, is rejected with an exception and left
 * untouched - the caller must not replace data it could not read.
 */
public final class CalendarDataStore {

    /** Format of the file. Unknown elements of a known version are ignored on purpose. */
    public static final int FORMAT_VERSION = 1;

    private static final String ROOT_ELEMENT = "GarbageCalendarData";
    private static final String VERSION_ATTRIBUTE = "formatVersion";

    /**
     * Reads the saved entries. A missing file is not an error and gives empty data.
     *
     * @throws IOException when the file exists but cannot be understood
     */
    public CalendarData load(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            return new CalendarData();
        }

        Document document;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // The file is written by this application, still a foreign file must never resolve
            // external entities.
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            document = builder.parse(file.toFile());
        } catch (Exception e) {
            throw new IOException("The calendar data " + file.toAbsolutePath()
                    + " could not be read: " + e.getMessage(), e);
        }

        document.getDocumentElement().normalize();
        Element root = document.getDocumentElement();
        if (!ROOT_ELEMENT.equals(root.getTagName())) {
            throw new IOException("The file " + file.toAbsolutePath() + " is not a GarbageCalendar data file.");
        }

        int version = readVersion(root, file);
        if (version > FORMAT_VERSION) {
            throw new IOException("The calendar data " + file.toAbsolutePath() + " was written by a newer "
                    + "version of the application (format " + version + "), it is read only.");
        }

        CalendarData data = new CalendarData();
        readPreferences(root, data);
        readYears(root, data);
        return data;
    }

    /**
     * Writes the entries atomically. Empty data is written as an empty file content, so that
     * deleted entries really disappear.
     */
    public void save(Path file, CalendarData data) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document document = builder.newDocument();

            Element root = document.createElement(ROOT_ELEMENT);
            root.setAttribute(VERSION_ATTRIBUTE, String.valueOf(FORMAT_VERSION));
            document.appendChild(root);

            writePreferences(document, root, data);
            writeYears(document, root, data);

            Path directory = file.toAbsolutePath().getParent();
            if (directory == null) {
                directory = Path.of(".");
            }
            Files.createDirectories(directory);
            Path temporary = Files.createTempFile(directory, file.getFileName() + "-", ".tmp");

            try {
                Transformer transformer = TransformerFactory.newInstance().newTransformer();
                transformer.setOutputProperty(OutputKeys.INDENT, "yes");
                transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
                try (OutputStream out = Files.newOutputStream(temporary)) {
                    transformer.transform(new DOMSource(document), new StreamResult(out));
                }
                moveIntoPlace(temporary, file);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("The calendar data could not be written to " + file.toAbsolutePath()
                    + ": " + e.getMessage(), e);
        }
    }

    private int readVersion(Element root, Path file) throws IOException {
        String attribute = root.getAttribute(VERSION_ATTRIBUTE);
        if (attribute == null || attribute.isEmpty()) {
            return FORMAT_VERSION;
        }
        try {
            return Integer.parseInt(attribute.trim());
        } catch (NumberFormatException e) {
            throw new IOException("The calendar data " + file.toAbsolutePath()
                    + " has an unusable format version: " + attribute, e);
        }
    }

    private void readPreferences(Element root, CalendarData data) {
        NodeList preferences = root.getElementsByTagName("Preferences");
        if (preferences.getLength() == 0) {
            return;
        }
        Element element = (Element) preferences.item(0);

        String year = element.getAttribute("year");
        if (year != null && !year.isBlank()) {
            try {
                data.setPreferredYear(Integer.valueOf(year.trim()));
            } catch (NumberFormatException ignored) {
                // A broken preference is simply not restored.
            }
        }

        GermanState state = toState(element.getAttribute("state"));
        if (state != null) {
            data.setPreferredState(state);
        }

        String pdfStyle = element.getAttribute("pdfStyle");
        if (pdfStyle != null && !pdfStyle.isBlank()) {
            data.setPreferredPdfStyle(PdfStyle.fromCode(pdfStyle));
        }
    }

    private void readYears(Element root, CalendarData data) throws IOException {
        for (Element yearElement : children(root, "Year")) {
            int year = numberOf(yearElement);

            for (Element reasons : children(yearElement, "Reasons")) {
                for (Element reason : children(reasons, "Reason")) {
                    LocalDate date = toDate(reason.getAttribute("date"));
                    String value = reason.getTextContent();
                    if (value != null && !value.trim().isEmpty()) {
                        data.reasonMapOf(YearMonth.from(date)).put(date.getDayOfMonth(), value);
                    }
                }
            }

            for (Element holidays : children(yearElement, "ManualHolidays")) {
                for (Element holiday : children(holidays, "ManualHoliday")) {
                    LocalDate date = toDate(holiday.getAttribute("date"));
                    data.setManualHoliday(date, holiday.getAttribute("name"));
                }
            }

            for (Element options : children(yearElement, "OptionalHolidays")) {
                GermanState state = toState(options.getAttribute("state"));
                if (state == null) {
                    continue;
                }
                for (Element option : children(options, "Option")) {
                    String key = option.getAttribute("key");
                    if (key != null && !key.isBlank()) {
                        data.optionalHolidayKeySetOf(year, state).add(key.trim());
                    }
                }
            }
        }
    }

    private void writePreferences(Document document, Element root, CalendarData data) {
        Element preferences = document.createElement("Preferences");
        if (data.getPreferredYear() != null) {
            preferences.setAttribute("year", String.valueOf(data.getPreferredYear()));
        }
        if (data.getPreferredState() != null) {
            preferences.setAttribute("state", data.getPreferredState().getCode());
        }
        if (data.getPreferredPdfStyle() != null) {
            preferences.setAttribute("pdfStyle", data.getPreferredPdfStyle().getCode());
        }
        root.appendChild(preferences);
    }

    private void writeYears(Document document, Element root, CalendarData data) {
        Set<Integer> years = data.getStoredYears();

        for (Integer year : years) {
            Element yearElement = document.createElement("Year");
            yearElement.setAttribute("number", String.valueOf(year));

            Element reasons = document.createElement("Reasons");
            for (Map.Entry<YearMonth, Map<Integer, String>> month : data.getReasons().entrySet()) {
                if (month.getKey().getYear() != year) {
                    continue;
                }
                for (Map.Entry<Integer, String> day : month.getValue().entrySet()) {
                    String value = day.getValue();
                    if (value == null || value.trim().isEmpty()) {
                        continue;
                    }
                    Element reason = document.createElement("Reason");
                    LocalDate date = month.getKey().atDay(day.getKey());
                    reason.setAttribute("date", date.toString());
                    reason.setTextContent(value);
                    reasons.appendChild(reason);
                }
            }
            yearElement.appendChild(reasons);

            Element manualHolidays = document.createElement("ManualHolidays");
            for (Map.Entry<LocalDate, String> entry : data.getManualHolidayNames().entrySet()) {
                if (entry.getKey().getYear() != year) {
                    continue;
                }
                Element manualHoliday = document.createElement("ManualHoliday");
                manualHoliday.setAttribute("date", entry.getKey().toString());
                manualHoliday.setAttribute("name", entry.getValue());
                manualHolidays.appendChild(manualHoliday);
            }
            yearElement.appendChild(manualHolidays);

            Map<GermanState, Set<String>> byState = data.getOptionalHolidayKeys().get(year);
            if (byState != null) {
                for (Map.Entry<GermanState, Set<String>> entry : byState.entrySet()) {
                    Element options = document.createElement("OptionalHolidays");
                    options.setAttribute("state", entry.getKey().getCode());
                    for (String key : entry.getValue()) {
                        Element option = document.createElement("Option");
                        option.setAttribute("key", key);
                        options.appendChild(option);
                    }
                    yearElement.appendChild(options);
                }
            }

            root.appendChild(yearElement);
        }
    }

    private void moveIntoPlace(Path temporary, Path target) throws IOException {
        try {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            // Some file systems, for example network shares, cannot move atomically across
            // themselves. A plain replace is still better than losing the data.
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /**
     * @throws IOException on a date that cannot be parsed, so a damaged entry is reported instead of
     *                     silently dropping a day of the calendar
     */
    private LocalDate toDate(String value) throws IOException {
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            throw new IOException("The calendar data contains an unusable date: " + value, e);
        }
    }

    private int numberOf(Element yearElement) throws IOException {
        try {
            return Integer.parseInt(yearElement.getAttribute("number").trim());
        } catch (NumberFormatException e) {
            throw new IOException("The calendar data contains an unusable year: "
                    + yearElement.getAttribute("number"), e);
        }
    }

    private GermanState toState(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        for (GermanState state : GermanState.values()) {
            if (state.getCode().equalsIgnoreCase(code.trim())) {
                return state;
            }
        }
        return null;
    }

    /**
     * Only the direct children with the given name, so that elements of an unexpected structure
     * cannot be mixed into the wrong section.
     */
    private List<Element> children(Element parent, String name) {
        List<Element> matching = new ArrayList<>();
        NodeList childNodes = parent.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node child = childNodes.item(i);
            if (child.getNodeType() == Node.ELEMENT_NODE && name.equals(child.getNodeName())) {
                matching.add((Element) child);
            }
        }
        return matching;
    }
}
