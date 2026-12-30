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

/**
 * How the exported PDF is coloured. The grayscale version is the default, because it is the one that
 * survives a printer without a colour cartridge.
 */
public enum PdfStyle {
    /** Every waste collection on the same gray, the version that was exported before. */
    GRAYSCALE("Schwarz-Weiß", "grayscale"),
    /** Every cell carries the colour of its waste bin, as configured in {@code garbageCans.xml}. */
    COLOR("Farbig", "color");

    private final String displayName;
    private final String code;

    PdfStyle(String displayName, String code) {
        this.displayName = displayName;
        this.code = code;
    }

    /** Value written into the {@code Preferences} element of the calendar data. */
    public String getCode() {
        return code;
    }

    /** The style of a saved preference; a missing or unknown value falls back to the default. */
    public static PdfStyle fromCode(String code) {
        for (PdfStyle style : values()) {
            if (style.code.equalsIgnoreCase(code == null ? "" : code.trim())) {
                return style;
            }
        }
        return GRAYSCALE;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
