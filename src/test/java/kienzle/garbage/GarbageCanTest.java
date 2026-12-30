package kienzle.garbage;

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

import java.awt.Color;
import java.nio.file.Path;
import java.util.List;

import kienzle.type.GarbageType;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The garbage cans of a municipality are configured once in {@code garbageCans.xml}; writing and
 * reading that file must not lose or reorder any entry.
 */
class GarbageCanTest {

    @Test
    void configurationSurvivesASaveAndLoadCycle(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("garbageCans.xml");
        List<GarbageCan> cans = List.of(
                new GarbageCan("yellow", GarbageType.Plastikmuell),
                new GarbageCan("brown", GarbageType.Biomuell),
                new GarbageCan("black", GarbageType.Restmuell),
                new GarbageCan("blue", GarbageType.Papiermuell));

        GarbageCan.saveToXML(cans, file.toString());
        List<GarbageCan> loaded = GarbageCan.loadFromXML(file.toString());

        assertEquals(cans.size(), loaded.size());
        for (int i = 0; i < cans.size(); i++) {
            assertEquals(cans.get(i).getColour(), loaded.get(i).getColour());
            assertEquals(cans.get(i).getType(), loaded.get(i).getType());
        }
    }

    @Test
    void theShippedConfigurationIsReadable() throws Exception {
        List<GarbageCan> cans = GarbageCan.loadFromXML("garbageCans.xml");

        assertEquals(4, cans.size());
        assertEquals(GarbageType.Plastikmuell, cans.get(0).getType());
        assertEquals(GarbageType.Biomuell, cans.get(1).getType());
        assertEquals(GarbageType.Restmuell, cans.get(2).getType());
        assertEquals(GarbageType.Papiermuell, cans.get(3).getType());
    }

    @Test
    void everyKnownColourHasACellColour() {
        assertEquals(Color.YELLOW, new GarbageCan("yellow", GarbageType.Plastikmuell).getColorObject());
        assertEquals(new Color(0, 0, 255), new GarbageCan("BLUE", GarbageType.Papiermuell).getColorObject());
        assertEquals(new Color(139, 69, 19), new GarbageCan("brown", GarbageType.Biomuell).getColorObject());
        assertEquals(Color.BLACK, new GarbageCan("black", GarbageType.Restmuell).getColorObject());
        assertEquals(Color.WHITE, new GarbageCan("mauve", GarbageType.Restmuell).getColorObject());
        assertEquals(Color.WHITE, new GarbageCan(null, GarbageType.Restmuell).getColorObject());
    }
}
