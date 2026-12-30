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

import java.io.File;
import java.util.List;

import kienzle.garbage.GarbageCan;

public class Calendar {

    /**
     * Configuration of the garbage cans collected by a municipality. It is read from the current
     * working directory, so an installed application can be adjusted without changing the code.
     */
    private static final String GARBAGE_CAN_CONFIG = "garbageCans.xml";

    public static void main(String[] args) {
        List<GarbageCan> garbageCans = GarbageCan.loadOrDefault(GARBAGE_CAN_CONFIG);

        // A missing configuration is created, an existing one is never overwritten.
        if (!new File(GARBAGE_CAN_CONFIG).isFile()) {
            try {
                GarbageCan.saveToXML(garbageCans, GARBAGE_CAN_CONFIG);
            } catch (Exception e) {
                System.err.println("The configuration " + GARBAGE_CAN_CONFIG + " could not be written: " + e.getMessage());
            }
        }

        try {
            CalendarGUI calendarGUI = new CalendarGUI(garbageCans);
            calendarGUI.setVisible(true);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
