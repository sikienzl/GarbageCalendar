package kienzle.config;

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

import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The user data must not depend on the working directory of a launcher, therefore the location of
 * the configuration directory is pinned for every operating system.
 */
class AppConfigPathsTest {

    private static final String LINUX_HOME = "/home/tester";
    private static final String WINDOWS_HOME = "C:\\Users\\tester";
    private static final String WINDOWS_APP_DATA = "C:\\Users\\tester\\AppData\\Roaming";
    private static final String MAC_HOME = "/Users/tester";

    @Test
    void anExplicitPropertyWinsOnEveryPlatform() {
        AppConfigPaths paths = AppConfigPaths.resolveForTests("/opt/kalender", "Windows 11",
                WINDOWS_HOME, null, WINDOWS_APP_DATA);

        assertEquals(Paths.get("/opt/kalender").toAbsolutePath(), paths.getDirectory());
    }

    @Test
    void theFileNamesAreIndependentOfThePlatform() {
        AppConfigPaths paths = AppConfigPaths.resolveForTests("/opt/kalender", "Linux",
                LINUX_HOME, null, null);

        assertEquals(Paths.get("/opt/kalender/garbageCans.xml").toAbsolutePath(), paths.getGarbageCanFile());
        assertEquals(Paths.get("/opt/kalender/calendar-data.xml").toAbsolutePath(), paths.getCalendarDataFile());
    }

    @Test
    void linuxUsesTheXdgConfigurationDirectory() {
        AppConfigPaths paths = AppConfigPaths.resolveForTests(null, "Linux", LINUX_HOME, "/xdg/config", null);

        assertEquals(Paths.get("/xdg/config/garbagecalendar").toAbsolutePath(), paths.getDirectory());
    }

    @Test
    void linuxFallsBackToDotConfigBelowHome() {
        AppConfigPaths paths = AppConfigPaths.resolveForTests("   ", "Linux", LINUX_HOME, null, null);

        assertEquals(Paths.get(LINUX_HOME + "/.config/garbagecalendar").toAbsolutePath(), paths.getDirectory());
    }

    @Test
    void windowsUsesTheRoamingApplicationData() {
        AppConfigPaths paths = AppConfigPaths.resolveForTests(null, "Windows 11", WINDOWS_HOME, null,
                WINDOWS_APP_DATA);

        assertEquals(Paths.get(WINDOWS_APP_DATA, "GarbageCalendar").toAbsolutePath(), paths.getDirectory());
    }

    @Test
    void windowsFallsBackToRoamingApplicationDataBelowHome() {
        AppConfigPaths paths = AppConfigPaths.resolveForTests(null, "Windows 11", WINDOWS_HOME, null, "");

        assertEquals(Paths.get(WINDOWS_HOME, "AppData", "Roaming", "GarbageCalendar").toAbsolutePath(),
                paths.getDirectory());
    }

    @Test
    void macUsesTheApplicationSupportDirectory() {
        AppConfigPaths paths = AppConfigPaths.resolveForTests(null, "Mac OS X", MAC_HOME, null, null);

        assertEquals(Paths.get(MAC_HOME, "Library", "Application Support", "GarbageCalendar").toAbsolutePath(),
                paths.getDirectory());
    }

    @Test
    void anUnknownOperatingSystemGetsADotDirectory() {
        AppConfigPaths paths = AppConfigPaths.resolveForTests(null, "SunOS", LINUX_HOME, null, null);

        assertEquals(Paths.get(LINUX_HOME + "/.garbagecalendar").toAbsolutePath(), paths.getDirectory());
    }

    @Test
    void theResolvedDirectoryOfThisMachineIsUsable() {
        AppConfigPaths paths = AppConfigPaths.resolve();

        // a relative directory would depend on the launcher again, which is exactly what must not happen
        assertTrue(paths.getDirectory().isAbsolute());
        assertEquals(AppConfigPaths.GARBAGE_CAN_FILE, paths.getGarbageCanFile().getFileName().toString());
        assertEquals(AppConfigPaths.CALENDAR_DATA_FILE, paths.getCalendarDataFile().getFileName().toString());
    }
}
