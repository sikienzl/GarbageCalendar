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

import java.nio.file.Paths;

import javax.swing.SwingUtilities;

import kienzle.config.AppConfigPaths;
import kienzle.garbage.GarbageCanConfig;

public class Calendar {

    /**
     * Name of the configuration file the releases before 1.2.0 kept in the working directory. An
     * existing file of that kind is migrated into the configuration directory of the user.
     */
    private static final String LEGACY_GARBAGE_CAN_CONFIG = "garbageCans.xml";

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Calendar::startApplication);
    }

    private static void startApplication() {
        // The working directory of a launcher is unknown, so all user data lives in the configuration
        // directory of the current user.
        AppConfigPaths paths = AppConfigPaths.resolve();

        GarbageCanConfig.LoadResult config = GarbageCanConfig.loadOrCreate(paths.getGarbageCanFile(),
                Paths.get(LEGACY_GARBAGE_CAN_CONFIG));
        for (String warning : config.warnings()) {
            System.err.println(warning);
        }

        try {
            CalendarGUI calendarGUI = new CalendarGUI(config.garbageCans(), paths.getCalendarDataFile(),
                    config.activeFile());
            calendarGUI.setVisible(true);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
