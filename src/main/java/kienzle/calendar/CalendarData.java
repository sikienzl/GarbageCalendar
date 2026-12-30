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

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Everything a user enters into the calendar and what has to survive a restart:
 * <ul>
 *   <li>the reasons of the "Grund" column, keyed by date because the waste plan of a municipality
 *       does not depend on the selected federal state</li>
 *   <li>the holidays entered with "Als Feiertag markieren"</li>
 *   <li>the regional holidays that were enabled by check box, scoped by year and federal state
 *       because their date is resolved per year</li>
 *   <li>the year, the federal state and the PDF style the user has selected last</li>
 * </ul>
 * The reasons keep the internal encoding of {@link ReasonEncoder}, including the line breaks that
 * separate several reasons of one day.
 */
public class CalendarData {

    private final Map<YearMonth, Map<Integer, String>> reasons = new TreeMap<>();
    private final Map<LocalDate, String> manualHolidayNames = new TreeMap<>();
    private final Map<Integer, Map<GermanState, Set<String>>> optionalHolidayKeys = new TreeMap<>();

    private Integer preferredYear;
    private GermanState preferredState;
    private PdfStyle preferredPdfStyle;

    /** The live map of the reasons, so that the PDF generator can read it without a copy. */
    public Map<YearMonth, Map<Integer, String>> getReasons() {
        return reasons;
    }

    /**
     * Stores the value of one day. An empty value removes the day again, so that deleting an entry
     * also disappears from the saved file.
     */
    public void setReason(LocalDate date, String reason) {
        YearMonth yearMonth = YearMonth.from(date);
        if (reason == null || reason.trim().isEmpty()) {
            Map<Integer, String> month = reasons.get(yearMonth);
            if (month != null) {
                month.remove(date.getDayOfMonth());
                if (month.isEmpty()) {
                    reasons.remove(yearMonth);
                }
            }
            return;
        }
        reasons.computeIfAbsent(yearMonth, key -> new TreeMap<>()).put(date.getDayOfMonth(), reason);
    }

    /** The reason of a day, or an empty string when the day has none. */
    public String getReason(LocalDate date) {
        Map<Integer, String> month = reasons.get(YearMonth.from(date));
        if (month == null) {
            return "";
        }
        return month.getOrDefault(date.getDayOfMonth(), "");
    }

    /** The live map of the manually entered holidays, date to display name. */
    public Map<LocalDate, String> getManualHolidayNames() {
        return manualHolidayNames;
    }

    public void setManualHoliday(LocalDate date, String name) {
        if (name == null || name.trim().isEmpty()) {
            manualHolidayNames.remove(date);
            return;
        }
        // A name is stored in a single XML attribute, so it must not contain line breaks.
        manualHolidayNames.put(date, name.trim().replaceAll("\\s+", " "));
    }

    /**
     * The keys of the regional holidays the user has enabled for one year and federal state.
     * Reading never creates an entry, so browsing a year does not change the saved data.
     */
    public Set<String> getEnabledOptionalHolidayKeys(int year, GermanState state) {
        Map<GermanState, Set<String>> byState = optionalHolidayKeys.get(year);
        if (byState == null) {
            return Collections.emptySet();
        }
        Set<String> keys = byState.get(state);
        return keys == null ? Collections.emptySet() : Collections.unmodifiableSet(keys);
    }

    /** The live map of the enabled regional holidays, year to federal state to option keys. */
    public Map<Integer, Map<GermanState, Set<String>>> getOptionalHolidayKeys() {
        return optionalHolidayKeys;
    }

    public void setOptionalHoliday(int year, GermanState state, String key, boolean enabled) {
        if (!enabled) {
            removeOptionalHoliday(year, state, key);
            return;
        }
        optionalHolidayKeys
                .computeIfAbsent(year, yearKey -> new TreeMap<>())
                .computeIfAbsent(state, stateKey -> new TreeSet<>())
                .add(key);
    }

    /**
     * Adds an already enabled option without cleaning up empty containers, used while reading a file.
     */
    void addOptionalHoliday(int year, GermanState state, String key) {
        setOptionalHoliday(year, state, key, true);
    }

    private void removeOptionalHoliday(int year, GermanState state, String key) {
        Map<GermanState, Set<String>> byState = optionalHolidayKeys.get(year);
        if (byState == null) {
            return;
        }
        Set<String> keys = byState.get(state);
        if (keys == null) {
            return;
        }
        keys.remove(key);
        if (keys.isEmpty()) {
            byState.remove(state);
        }
        if (byState.isEmpty()) {
            optionalHolidayKeys.remove(year);
        }
    }

    public Integer getPreferredYear() {
        return preferredYear;
    }

    public void setPreferredYear(Integer preferredYear) {
        this.preferredYear = preferredYear;
    }

    public GermanState getPreferredState() {
        return preferredState;
    }

    public void setPreferredState(GermanState preferredState) {
        this.preferredState = preferredState;
    }

    /** The PDF style of the last export, {@code null} while the user never chose one. */
    public PdfStyle getPreferredPdfStyle() {
        return preferredPdfStyle;
    }

    public void setPreferredPdfStyle(PdfStyle preferredPdfStyle) {
        this.preferredPdfStyle = preferredPdfStyle;
    }

    /**
     * Every year that holds saved data, so that the year combo box can offer a year of a previous
     * session again.
     */
    public SortedSet<Integer> getStoredYears() {
        Set<Integer> years = new HashSet<>();
        for (YearMonth yearMonth : reasons.keySet()) {
            years.add(yearMonth.getYear());
        }
        for (LocalDate date : manualHolidayNames.keySet()) {
            years.add(date.getYear());
        }
        years.addAll(optionalHolidayKeys.keySet());
        return new TreeSet<>(years);
    }

    /** Replaces the reasons of a month, used by {@link CalendarDataStore} while reading a file. */
    Map<Integer, String> reasonMapOf(YearMonth yearMonth) {
        return reasons.computeIfAbsent(yearMonth, key -> new TreeMap<>());
    }

    /** Replaces the options of a year and state, used by {@link CalendarDataStore} while reading. */
    Set<String> optionalHolidayKeySetOf(int year, GermanState state) {
        return optionalHolidayKeys
                .computeIfAbsent(year, yearKey -> new TreeMap<>())
                .computeIfAbsent(state, stateKey -> new TreeSet<>());
    }
}
