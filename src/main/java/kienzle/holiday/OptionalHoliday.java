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

/**
 * A holiday that does not apply to a whole federal state, therefore it is not marked
 * automatically but offered to the user as an option, e.g. the Augsburger Friedensfest, which is
 * a holiday only inside the city of Augsburg.
 *
 * @param date      the resolved date of the holiday
 * @param holiday   the holiday to add when the user selects the option
 * @param scopeHint explains where the holiday applies, shown as a tool tip
 */
public record OptionalHoliday(LocalDate date, Holiday holiday, String scopeHint) {

    /** Text used for the check box offering this holiday. */
    public String getOptionName() {
        return holiday.getName();
    }

    /**
     * Stable identity of the option. The holiday itself cannot be used because
     * {@link Holiday} has no value equality, while the date and name of an option never change.
     */
    public String getKey() {
        return date + "|" + holiday.getName();
    }
}
