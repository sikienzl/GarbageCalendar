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

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

/**
 * Resolves the directory of the per user configuration and of the calendar data.
 * <p>
 * The working directory cannot be used for that: the launcher of a packaged application may be
 * started from any directory and on Windows the installation directory is not writable, so the user
 * data has to live in the configuration directory of the current user.
 */
public final class AppConfigPaths {

    /**
     * System property that overrides the automatically resolved directory. It is used by the tests
     * and allows a portable installation, e.g. {@code -Dgarbagecalendar.dir=D}{@code :}{@code \Kalender}.
     */
    public static final String DIRECTORY_PROPERTY = "garbagecalendar.dir";

    /** Name of the configuration file of the garbage cans of a municipality. */
    public static final String GARBAGE_CAN_FILE = "garbageCans.xml";

    /** Name of the file that holds the entries the user has made in the calendar. */
    public static final String CALENDAR_DATA_FILE = "calendar-data.xml";

    private static final String APPLICATION_DIRECTORY_NAME = "garbagecalendar";

    private final Path directory;
    private final Path garbageCanFile;
    private final Path calendarDataFile;

    public AppConfigPaths(Path directory) {
        this.directory = directory.toAbsolutePath();
        this.garbageCanFile = this.directory.resolve(GARBAGE_CAN_FILE);
        this.calendarDataFile = this.directory.resolve(CALENDAR_DATA_FILE);
    }

    public Path getDirectory() {
        return directory;
    }

    public Path getGarbageCanFile() {
        return garbageCanFile;
    }

    public Path getCalendarDataFile() {
        return calendarDataFile;
    }

    /**
     * Resolves the directory of the running JVM: an explicit override wins, otherwise the
     * conventional location of the operating system is used.
     */
    public static AppConfigPaths resolve() {
        return resolveForTests(
                System.getProperty(DIRECTORY_PROPERTY),
                System.getProperty("os.name", ""),
                System.getProperty("user.home"),
                System.getenv("XDG_CONFIG_HOME"),
                System.getenv("APPDATA"));
    }

    /**
     * Same resolution as {@link #resolve()} but with the environment passed in, so that every
     * operating system can be tested on a single machine.
     */
    static AppConfigPaths resolveForTests(String propertyOverride, String osName, String userHome,
                                          String xdgConfigHome, String appData) {
        if (propertyOverride != null && !propertyOverride.isBlank()) {
            return new AppConfigPaths(Paths.get(propertyOverride.trim()));
        }

        Path home = Paths.get(userHome == null || userHome.isBlank() ? "." : userHome);
        String os = osName.toLowerCase(Locale.ROOT);

        if (os.contains("win")) {
            Path base = isBlank(appData) ? home.resolve("AppData").resolve("Roaming") : Paths.get(appData);
            return new AppConfigPaths(base.resolve("GarbageCalendar"));
        }

        if (os.contains("mac")) {
            return new AppConfigPaths(
                    home.resolve("Library").resolve("Application Support").resolve("GarbageCalendar"));
        }

        if (os.contains("nix") || os.contains("nux") || os.contains("aix")) {
            Path base = isBlank(xdgConfigHome) ? home.resolve(".config") : Paths.get(xdgConfigHome);
            return new AppConfigPaths(base.resolve(APPLICATION_DIRECTORY_NAME));
        }

        return new AppConfigPaths(home.resolve("." + APPLICATION_DIRECTORY_NAME));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
