<!-- Logo (replace with your actual logo path) -->
<h1 style="display: flex; align-items: center; background-color: #f6f8fa; padding: 5px;">
  <img src="GarbageCalendar.png" alt="GarbageCalendar Logo" width="100" style="margin-right: 10px; background-color: #f6f8fa;">
  GarbageCalendar
</h1>

[![Java CI with Gradle](https://github.com/sikienzl/GarbageCalendar/actions/workflows/main.yml/badge.svg)](https://github.com/sikienzl/GarbageCalendar/actions/workflows/main.yml)

**GarbageCalendar** is a Java-based tool for creating and managing waste collection schedules for German municipalities. The current version provides core functionality for scheduling and exporting garbage collection calendars.

## ✨ Features

### Core Functionality
- **Year selection** for calendar creation
- **Federal state selection** for the statutory public holidays of that state
- **Automatic public holidays** for the selected state: fixed dates, the movable ones calculated
  from Easter (Karfreitag, Ostersonntag, Ostermontag, Christi Himmelfahrt, Pfingstsonntag,
  Pfingstmontag, Fronleichnam) and weekday rules such as Buß- und Bettag
- **Daily garbage assignment** to specific waste types
- **Special collections** ("Sonderfall") with a free text, e.g. a club paper collection
- **Manual public holiday configuration** for local exceptions such as the Augsburger Friedensfest
- **Optional regional holidays** offered as a check box when the state is selected, e.g. the
  Augsburger Friedensfest or Mariä Himmelfahrt in parts of Bavaria

### Export Options
- **PDF export** (grayscale version available)

### Upcoming Features (Planned)
- Autosave functionality
- Dedicated save button
- Color PDF export option

## 📦 Installation

Ready installers are available on the [releases page](https://github.com/sikienzl/GarbageCalendar/releases)
(deb, rpm, dmg, pkg, msi, exe). To build the application yourself:

1. Clone the repository:
   ```bash
   git clone https://github.com/sikienzl/GarbageCalendar.git
   cd GarbageCalendar
   ```
2. Ensure JDK 17 or newer is installed. Verify it with `java -version`.
3. Build the application with `./gradlew clean build` (this also runs the tests).
4. Run it with `./gradlew run`.

## 🖥️ Usage
1. Launch the application
2. Select the target year and the federal state
3. Tick the optional regional holidays that apply to your municipality, e.g. the Augsburger
   Friedensfest in Bavaria
4. Assign garbage types to specific days
5. Add local exceptions with the right click menu ("Als Feiertag markieren") or a
   "Sonderfall" text in the reason dialog
6. Export your calendar as PDF

The holiday lists are plain resources and can be edited without touching the code:

| File | Content |
| --- | --- |
| `src/main/resources/fixed-german-holidays.csv` | holidays on a constant calendar date |
| `src/main/resources/movable-german-holidays.csv` | holidays as a day offset from Easter Sunday |
| `src/main/resources/relative-german-holidays.csv` | holidays following a weekday rule, e.g. `wednesdayBefore(11-23)` |
| `src/main/resources/optional-german-holidays.csv` | holidays of parts of a state only, offered as a check box |

All files use a `states` column (`ALL` or a list of state codes such as `BW,BY`). Holidays that
only apply to a single city or municipality are not contained in the first three files - the fourth
file offers them as a check box, and anything else can be entered with the context menu.
Heiligabend is not a statutory holiday, but it is listed with `allowsGarbageCollection=true` because
no waste is collected there.

The garbage cans of a municipality are configured in `garbageCans.xml` next to the application. On
the first start the file is created with the four typical bins (yellow, brown, black, blue) and it
is never overwritten afterwards.

## 🧪 Testing
`./gradlew test` runs the regression suite, which pins the parts that are easy to get wrong and
impossible to see in the GUI:

- the Easter computus and therefore every movable holiday
- the officially published number of statutory holidays of each of the 16 federal states
- weekday rules such as Buß- und Bettag, and the states a holiday is restricted to
- the encoding of the "Grund" column, so a re-opened reason dialog cannot lose an entry
- writing and reading `garbageCans.xml`

## 🤝 Support & Donations
For questions or support, contact: <sikienzl.github@t-online.de>

💙 Support the project via bunq: [bunq](https://bunq.me/DEsikienzl)

## 🛠️ Contributing
Contributions are welcome! Please open an issue or submit a pull request.

📄 License
This project is licensed under the **[Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt)**
