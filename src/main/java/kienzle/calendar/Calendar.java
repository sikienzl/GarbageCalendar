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

import java.nio.file.Path;
import java.nio.file.Paths;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import kienzle.config.AppConfigPaths;
import kienzle.config.ApplicationLock;
import kienzle.garbage.GarbageCanConfig;

public class Calendar {

    /**
     * Name of the configuration file the releases before 1.2.0 kept in the working directory. An
     * existing file of that kind is migrated into the configuration directory of the user.
     */
    private static final String LEGACY_GARBAGE_CAN_CONFIG = "garbageCans.xml";

    /**
     * Held as long as the application runs. Every change is written immediately, so a second instance
     * would overwrite the entries of this one. The reference also keeps the lock alive, the operating
     * system releases it as soon as the process ends.
     */
    private static ApplicationLock applicationLock;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Calendar::startApplication);
    }

    private static void startApplication() {
        // The working directory of a launcher is unknown, so all user data lives in the configuration
        // directory of the current user.
        AppConfigPaths paths = AppConfigPaths.resolve();

        ApplicationLock.Result lockResult = ApplicationLock.tryAcquire(paths.getDirectory());
        if (lockResult.status() == ApplicationLock.Status.ALREADY_RUNNING) {
            showAlreadyRunningMessage(paths.getCalendarDataFile());
            return;
        }
        if (lockResult.status() == ApplicationLock.Status.NOT_LOCKABLE) {
            System.err.println("The lock " + lockResult.lockFile()
                    + " could not be created, a second instance of the calendar is not detected.");
        } else {
            applicationLock = lockResult.lock();
            Runtime.getRuntime().addShutdownHook(new Thread(applicationLock::close));
        }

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

    /**
     * A second window is refused instead of writing the same file twice, so the reason has to be
     * explained to the user.
     */
    private static void showAlreadyRunningMessage(Path calendarDataFile) {
        // also written to the console, because a launcher of a desktop session gives no feedback at all
        System.err.println("The calendar is already running, the entries of that instance would be "
                + "overwritten: " + calendarDataFile);
        JOptionPane.showMessageDialog(null,
                "Der Müllkalender läuft bereits in einem anderen Fenster.\n\n"
                        + "Beide Fenster würden dieselbe Datei schreiben:\n" + calendarDataFile + "\n\n"
                        + "Bitte schließen Sie zuerst das andere Fenster.",
                "Anwendung bereits geöffnet", JOptionPane.WARNING_MESSAGE);
    }
}
