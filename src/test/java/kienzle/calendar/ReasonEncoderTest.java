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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The "Grund" column is the only place where user data is stored, so encoding and decoding must
 * be lossless - otherwise a re-opened dialog silently drops entries.
 */
class ReasonEncoderTest {

    @Test
    void markersSeparateFreeTextFromGarbageTypes() {
        assertEquals("#Firmenjubilaeum#", ReasonEncoder.encodeHoliday("  Firmenjubilaeum "));
        assertEquals("~Christbaumsammlung~", ReasonEncoder.encodeSpecial("Christbaumsammlung"));
        assertTrue(ReasonEncoder.isHoliday("#Firmenjubilaeum#"));
        assertFalse(ReasonEncoder.isHoliday("Papiermuell"));
        assertTrue(ReasonEncoder.isSpecial("~Christbaumsammlung~"));
        assertFalse(ReasonEncoder.isSpecial("#Firmenjubilaeum#"));
    }

    @Test
    void aCellWithSeveralReasonsSurvivesARoundTrip() {
        String cell = "Papiermuell\n#Firmenjubilaeum#\n~Christbaumsammlung~";

        assertEquals(List.of("Papiermuell", "#Firmenjubilaeum#", "~Christbaumsammlung~"),
                ReasonEncoder.splitLines(cell));
        assertEquals("Firmenjubilaeum", ReasonEncoder.findHoliday(cell));
        assertEquals("Christbaumsammlung", ReasonEncoder.findSpecial(cell));
        assertTrue(ReasonEncoder.hasSpecial(cell));
        assertEquals("Papiermuell\nFirmenjubilaeum\nChristbaumsammlung", ReasonEncoder.display(cell));
    }

    @Test
    void blankAndMissingValuesAreHandled() {
        assertTrue(ReasonEncoder.splitLines(null).isEmpty());
        assertTrue(ReasonEncoder.splitLines("   \n  \n").isEmpty());
        assertNull(ReasonEncoder.findHoliday("Papiermuell"));
        assertNull(ReasonEncoder.findSpecial(null));
        assertFalse(ReasonEncoder.hasSpecial("Papiermuell"));
        assertEquals("", ReasonEncoder.display(null));
    }

    @Test
    void aLoneMarkerIsNotAReason() {
        assertFalse(ReasonEncoder.isHoliday("#"));
        assertFalse(ReasonEncoder.isSpecial("~"));
        assertEquals("#", ReasonEncoder.unwrap("#"));
    }
}
