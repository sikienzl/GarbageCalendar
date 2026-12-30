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

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import kienzle.type.GarbageType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The configuration of the garbage cans moved from the working directory into the directory of the
 * user, therefore an existing file has to be migrated and a broken one must never be replaced.
 */
class GarbageCanConfigTest {

    private static final String CONFIGURATION =
            "<GarbageCans>"
                    + "<GarbageCan><Colour>blue</Colour><Type>Papiermuell</Type></GarbageCan>"
                    + "</GarbageCans>";

    @Test
    void aFirstStartCreatesTheTypicalGermanBins(@TempDir Path directory) throws Exception {
        Path target = directory.resolve("garbageCans.xml");

        GarbageCanConfig.LoadResult result = GarbageCanConfig.loadOrCreate(target, directory.resolve("missing.xml"));

        assertEquals(4, result.garbageCans().size());
        assertEquals(GarbageType.Plastikmuell, result.garbageCans().get(0).getType());
        assertEquals(target, result.activeFile());
        assertTrue(result.writable());
        assertTrue(Files.exists(target), "the new configuration has to be written once");
        assertEquals(result.garbageCans().size(), GarbageCan.loadFromXML(target).size());
    }

    @Test
    void anExistingConfigurationOfTheWorkingDirectoryIsMigrated(@TempDir Path directory) throws Exception {
        Path legacy = directory.resolve("garbageCans.xml");
        Files.writeString(legacy, CONFIGURATION);
        Path target = directory.resolve("config").resolve("garbageCans.xml");

        GarbageCanConfig.LoadResult result = GarbageCanConfig.loadOrCreate(target, legacy);

        assertEquals(1, result.garbageCans().size());
        assertEquals(GarbageType.Papiermuell, result.garbageCans().get(0).getType());
        assertEquals(target, result.activeFile());
        assertTrue(Files.exists(target), "the migrated file has to live in the configuration directory");
        assertTrue(Files.exists(legacy), "the file of the user in the working directory is kept");
        assertEquals(CONFIGURATION, Files.readString(legacy));
    }

    @Test
    void theConfigurationOfTheUserWinsOverAnOldFile(@TempDir Path directory) throws Exception {
        Path legacy = directory.resolve("garbageCans.xml");
        Files.writeString(legacy, CONFIGURATION);
        Path target = directory.resolve("config").resolve("garbageCans.xml");
        String modern = "<GarbageCans>"
                + "<GarbageCan><Colour>yellow</Colour><Type>Plastikmuell</Type></GarbageCan>"
                + "<GarbageCan><Colour>brown</Colour><Type>Biomuell</Type></GarbageCan>"
                + "</GarbageCans>";
        Files.createDirectories(target.getParent());
        Files.writeString(target, modern);

        GarbageCanConfig.LoadResult result = GarbageCanConfig.loadOrCreate(target, legacy);

        assertEquals(2, result.garbageCans().size());
        assertEquals(GarbageType.Plastikmuell, result.garbageCans().get(0).getType());
        assertEquals(modern, Files.readString(target));
        assertEquals(CONFIGURATION, Files.readString(legacy));
    }

    @Test
    void aBrokenConfigurationIsReportedButNeverReplaced(@TempDir Path directory) throws Exception {
        Path target = directory.resolve("garbageCans.xml");
        Files.writeString(target, "<GarbageCans><GarbageCan>");

        GarbageCanConfig.LoadResult result = GarbageCanConfig.loadOrCreate(target, directory.resolve("missing.xml"));

        assertEquals(4, result.garbageCans().size(), "the application has to stay usable");
        assertFalse(result.warnings().isEmpty());
        assertEquals("<GarbageCans><GarbageCan>", Files.readString(target), "a human has to be able to repair the file");
    }

    @Test
    void anEmptyConfigurationFallsBackToTheDefaultBins(@TempDir Path directory) throws Exception {
        Path target = directory.resolve("garbageCans.xml");
        Files.writeString(target, "<GarbageCans></GarbageCans>");

        GarbageCanConfig.LoadResult result = GarbageCanConfig.loadOrCreate(target, directory.resolve("missing.xml"));

        assertEquals(4, result.garbageCans().size());
        assertFalse(result.warnings().isEmpty());
    }

    @Test
    void aConfigurationDirectoryThatCannotBeWrittenIsReported(@TempDir Path directory) throws Exception {
        Path readOnly = directory.resolve("read-only");
        Files.createDirectories(readOnly);
        Files.writeString(readOnly.resolve("garbageCans.xml"), CONFIGURATION);
        Assumptions.assumeTrue(readOnly.toFile().setWritable(false),
                "the file system of the tests does not honour the write permission");

        try {
            GarbageCanConfig.LoadResult result = GarbageCanConfig.loadOrCreate(
                    readOnly.resolve("garbageCans.xml"), directory.resolve("missing.xml"));

            assertEquals(1, result.garbageCans().size());
            assertFalse(result.writable());
            assertFalse(result.warnings().isEmpty());
        } finally {
            readOnly.toFile().setWritable(true);
        }
    }

    @Test
    void aLegacyFileThatCannotBeMigratedIsStillRead(@TempDir Path directory) throws Exception {
        Path legacy = directory.resolve("garbageCans.xml");
        Files.writeString(legacy, CONFIGURATION);
        Path target = directory.resolve("unusable").resolve("garbageCans.xml");
        Files.createFile(directory.resolve("unusable"));

        GarbageCanConfig.LoadResult result = GarbageCanConfig.loadOrCreate(target, legacy);

        assertEquals(1, result.garbageCans().size());
        assertEquals(legacy, result.activeFile());
        assertFalse(result.writable());
        assertFalse(result.warnings().isEmpty());
    }

    @Test
    void theDefaultBinsAreTheTypicalGermanOnes() {
        List<GarbageCan> defaults = GarbageCan.defaultGarbageCans();

        assertEquals(4, defaults.size());
        assertEquals(GarbageType.Plastikmuell, defaults.get(0).getType());
        assertEquals(GarbageType.Biomuell, defaults.get(1).getType());
        assertEquals(GarbageType.Restmuell, defaults.get(2).getType());
        assertEquals(GarbageType.Papiermuell, defaults.get(3).getType());
    }
}
