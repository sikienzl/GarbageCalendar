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
  Pfingstmontag, Fronleichnam) and weekday rules such as Buß- und Bettag.
  Ostersonntag and Pfingstsonntag are shown in every state, but they are statutory holidays in
  Brandenburg only, so they never change the number of statutory holidays of a state
- **Daily garbage assignment** to specific waste types
- **Special collections** ("Sonderfall") with a free text, e.g. a club paper collection
- **Manual public holiday configuration** for local exceptions such as the Augsburger Friedensfest
- **Optional regional holidays** offered as a check box when the state is selected, e.g. the
  Augsburger Friedensfest or Mariä Himmelfahrt in parts of Bavaria
- **Automatic save** - every entry, every ticked holiday, the last selected year, the state and the
  selected PDF style are stored immediately, a save button is not needed
- **Platform specific data directory** so the entries survive regardless of where the application
  is started from
- **Single instance** - a second window refuses to start, because both windows would write the same
  file

### Export Options
- **PDF export** of the whole year on two landscape pages
- **Two versions** - `Schwarz-Weiß` for a printer without colour and `Farbig` with the colour of
  every waste bin, taken from `garbageCans.xml`. The selected version is remembered, the public
  holidays and the Sundays keep their gray in both versions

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
| `src/main/resources/observance-german-holidays.csv` | days that are shown in every state without being a statutory holiday there |

All files use a `states` column (`ALL` or a list of state codes such as `BW,BY`). Holidays that
only apply to a single city or municipality are not contained in the first three files - the fourth
file offers them as a check box, and anything else can be entered with the context menu.
Heiligabend is not a statutory holiday, but it is listed with `allowsGarbageCollection=true` because
no waste is collected there.

## 💾 Where the data is stored

The application keeps these files in the configuration directory of the current user:

| File | Content |
| --- | --- |
| `garbageCans.xml` | the waste bins of a municipality, created with the four typical German bins on the first start |
| `calendar-data.xml` | the reasons of the "Grund" column, the manually entered holidays, the ticked regional holidays, the last selected year and state and the selected PDF style |
| `application.lock` | marks that the application is running, empty and managed by the operating system |

| Operating system | Directory |
| --- | --- |
| Linux | `~/.config/garbagecalendar` (or `$XDG_CONFIG_HOME/garbagecalendar`) |
| Windows | `%APPDATA%\GarbageCalendar` |
| macOS | `~/Library/Application Support/GarbageCalendar` |

An own directory can be selected with `-Dgarbagecalendar.dir=/path/to/directory`.

`application.lock` belongs to the running instance and is released by the operating system as soon as
the process ends, so a lock of a crashed instance never has to be removed by hand. While the file is
locked, a second instance shows a message instead of opening a window - without that rule the second
window would overwrite the entries of the first one, because every change is saved immediately.

`garbageCans.xml` is never overwritten automatically: a broken file is reported and the four typical
bins are used instead, so a typing error can be repaired by hand. A `garbageCans.xml` that still
lies in the working directory of the application - the location used before version 1.2.0 - is
copied into the configuration directory once and kept where it is. `calendar-data.xml` is written
through a temporary file and moved afterwards, and a file that cannot be read is never replaced.

## 🧪 Testing
`./gradlew test` runs the regression suite, which pins the parts that are easy to get wrong and
impossible to see in the GUI:

- the Easter computus and therefore every movable holiday
- the officially published number of statutory holidays of each of the 16 federal states
- weekday rules such as Buß- und Bettag, and the states a holiday is restricted to
- the encoding of the "Grund" column, so a re-opened reason dialog cannot lose an entry
- writing and reading `garbageCans.xml`, including the migration of an old file and a broken file
- the data directory of every operating system, so no launcher can move the data by accident
- writing and reading `calendar-data.xml`, so umlauts, line breaks and deleted entries survive
- the editability of a month table, so a holiday without waste collection cannot be edited and every
  real edit triggers exactly one save
- the lock of the running instance, so a second window is noticed instead of overwriting the entries
- the colour of a PDF cell, so a waste bin cannot be printed in the wrong colour and a dark bin
  cannot swallow its text
- the remembered PDF style, so an unknown value in the data file cannot break the calendar

## 🤝 Support & Donations
For questions or support, contact: <sikienzl.github@t-online.de>

💙 Support the project via bunq: [bunq](https://bunq.me/DEsikienzl)

## 🛠️ Contributing
Contributions are welcome! Please open an issue or submit a pull request.

📄 License
This project is licensed under the **[Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt)**
