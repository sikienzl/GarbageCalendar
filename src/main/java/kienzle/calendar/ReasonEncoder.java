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

import java.util.ArrayList;
import java.util.List;

/**
 * Encodes the free form content of the "Grund" column of a calendar day.
 * A single cell can hold several reasons separated by a line break:
 * <ul>
 *   <li>a plain garbage type, e.g. {@code Papiermuell}</li>
 *   <li>a manually entered holiday, wrapped in {@code #}, e.g. {@code #Firmenjubilaeum#}</li>
 *   <li>a special collection ("Sonderfall"), wrapped in {@code ~}, e.g. {@code ~Christbaumsammlung~}</li>
 * </ul>
 * The markers keep the free text apart from the regular garbage types so that a cell can be
 * re-opened in the reason dialog without losing any of the entries.
 */
public final class ReasonEncoder {

    private static final String HOLIDAY_MARKER = "#";
    private static final String SPECIAL_MARKER = "~";

    private ReasonEncoder() {
    }

    public static String encodeHoliday(String name) {
        return HOLIDAY_MARKER + name.trim() + HOLIDAY_MARKER;
    }

    public static String encodeSpecial(String text) {
        return SPECIAL_MARKER + text.trim() + SPECIAL_MARKER;
    }

    public static boolean isHoliday(String line) {
        return wrappedIn(line, HOLIDAY_MARKER);
    }

    public static boolean isSpecial(String line) {
        return wrappedIn(line, SPECIAL_MARKER);
    }

    /**
     * Removes the marker of a single reason line, if present.
     */
    public static String unwrap(String line) {
        if (isHoliday(line) || isSpecial(line)) {
            return line.substring(1, line.length() - 1);
        }
        return line;
    }

    /**
     * Splits a raw cell value into its non-empty reason lines.
     */
    public static List<String> splitLines(String reason) {
        List<String> lines = new ArrayList<>();
        if (reason == null || reason.trim().isEmpty()) {
            return lines;
        }
        for (String line : reason.split("\\R")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                lines.add(trimmed);
            }
        }
        return lines;
    }

    /**
     * Returns the text of the first manually entered holiday of a cell value, or {@code null}.
     */
    public static String findHoliday(String reason) {
        for (String line : splitLines(reason)) {
            if (isHoliday(line)) {
                return unwrap(line);
            }
        }
        return null;
    }

    /**
     * Returns the text of the first special collection of a cell value, or {@code null}.
     */
    public static String findSpecial(String reason) {
        for (String line : splitLines(reason)) {
            if (isSpecial(line)) {
                return unwrap(line);
            }
        }
        return null;
    }

    public static boolean hasSpecial(String reason) {
        return findSpecial(reason) != null;
    }

    /**
     * Builds the human readable representation of a cell value: one reason per line,
     * without the internal markers.
     */
    public static String display(String reason) {
        List<String> lines = splitLines(reason);
        List<String> visible = new ArrayList<>(lines.size());
        for (String line : lines) {
            visible.add(unwrap(line));
        }
        return String.join("\n", visible);
    }

    private static boolean wrappedIn(String line, String marker) {
        return line != null && line.length() > 2 && line.startsWith(marker) && line.endsWith(marker);
    }
}
