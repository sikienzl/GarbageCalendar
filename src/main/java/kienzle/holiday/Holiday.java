package kienzle.holiday;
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

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

import kienzle.day.Day;
import kienzle.month.Month;

public class Holiday extends Day {
    
    private String name;
    private final boolean allowsGarbageCollection;

    public Holiday(int day, Month month, int year, String name) {
        this(day, month, year, name, false);
    }

    public Holiday(int day, Month month, int year, String name, boolean allowsGarbageCollection) {
        super(day, month, year);
        this.name = name;
        this.allowsGarbageCollection = allowsGarbageCollection;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean allowsGarbageCollection() {
        return allowsGarbageCollection;
    }

    @Override
    public String toString() {
        LocalDate date = LocalDate.of(super.getYear(), super.geMonth().ordinal() + 1, super.getDay());
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        return name + " am " + date.format(formatter)
                + " (" + getWeekday(super.getYear(), super.geMonth().ordinal() + 1, super.getDay()).getShoString() + ")";
    }
    
}
