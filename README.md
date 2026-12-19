# SE302-Section2-Team1

SE302 Software Engineering — Section 2, Team 1 term project repository.

## Team Members

| Name | GitHub |
|------|--------|
| Berkay Kocabıyık | [@berkaykocabiyik](https://github.com/berkaykocabiyik) |
| Doğa Pazı | [@Doga-p](https://github.com/Doga-p) |
| Pelin Çinici | [@pelincinici](https://github.com/pelincinici) |
| Mert Ali Memiş | [@mertali7](https://github.com/mertali7) |
| Bilgenur Memiş | [@bilgenurmemis](https://github.com/bilgenurmemis) |
| Elif Güneş Tüzer | [@gunestuzer](https://github.com/gunestuzer) |

## Repository Structure

```
.
├── docs/
│   ├── ui/                  # Screen sketches
│   └── testing/             # Test scenarios and their results
├── src/
│   ├── main/java/edu/ieu/se302/examscheduler/
│   │   ├── App.java         # Starts the program
│   │   ├── ui/              # Screens (JavaFX)
│   │   ├── service/         # Links the screens with the rest
│   │   ├── scheduler/       # The scheduling algorithm
│   │   ├── io/              # Reading and writing files
│   │   └── model/           # Data classes
│   ├── main/resources/.../
│   │   ├── i18n/            # English and Turkish texts of the screens
│   │   └── help/            # User guide (English and Turkish)
│   └── test/
│       ├── java/...         # JUnit 5 tests (same packages as main)
│       └── resources/       # Test CSV files
├── pom.xml                  # Maven project file
├── mvnw, mvnw.cmd, .mvn/    # Maven Wrapper (no Maven install needed)
└── README.md
```

## Architecture

The program has five packages. Each package has one job, and a package only uses
the packages below it:

```
ui  ──►  service  ──►  scheduler ──┐
                  └─►  io ─────────┴─►  model
```

- **ui** – JavaFX screens: main window, dialogs, the four views (classroom, student,
  course, day) and the help window. It only shows data and passes the user's actions
  to `service`.
- **service** – loads the files with `io`, keeps the current data and exam period,
  runs `scheduler` and gives the result to `ui`.
- **scheduler** – the algorithm. Keeps manual exams fixed, places the other exams into
  slots and classrooms without breaking the student rules, and reports "no solution"
  when some exams cannot be placed. `ScheduleImprover` runs the greedy algorithm with
  several course orders for at most 2 seconds and keeps the best result.
  `ScheduleValidator` checks a finished schedule against every rule again.
- **io** – reads the classroom file, the course–student file and the exam period file,
  and writes the schedule as a CSV file. A wrong line gives an error with the file name
  and line number.
- **model** – data classes (`Classroom`, `Course`, `Student`, `ExamPeriod`, `TimeSlot`,
  `ExamAssignment`, `Schedule`). They do not use any other package.

Because `scheduler` and `io` do not know about the screens, they can be tested
without opening a window.

## Features

- Import the classroom file and the course–student file; wrong lines are shown with the
  file name and line number. Files can be changed and loaded again (File > Reload Files).
- Exam period: start date, number of days and slot times, typed in or loaded from a file.
- Exams that do not fit a slot (for example a 3-hour exam) can be entered by hand; they
  stay fixed and must keep the same rules.
- Create Schedule: no student has back-to-back exams or more than 2 exams a day, every
  classroom has one exam at a time and every student has a seat. A crowded course is
  split over several classrooms.
- If not every course fits, the program lists them and suggests how many days are enough,
  or how many slots a day are enough with the same days.
- Four views with real dates and times: classroom, student, course and day.
- Student View lists all students from the smallest ID to the largest; typing any part of
  an ID filters the list.
- In the Classroom View and the Course View, selecting an exam shows its students; for a
  split exam each student is shown with his or her classroom.
- Export the schedule as a CSV file that opens in Excel.
- English and Turkish interface; the choice is remembered. Error messages about the input
  files are shown in the chosen language too.
- If the CSV file cannot be written (for example it is open in Excel), the program says so
  clearly and asks the user to close it or choose another name.
- Help > User Guide (F1) inside the program.

Test scenarios and their results: [docs/testing/test_scenarios.md](docs/testing/test_scenarios.md).

## Known Limitations

- **The scheduler does not always find a schedule when one exists** (Issue #5). It is a
  greedy algorithm: it places the courses one by one and does not go back to change an
  earlier choice. To get a better result it tries several course orders for about
  2 seconds and keeps the best one (NFR-3). With the test data
  `src/test/resources/scenarios/hard_solvable` (59 courses, 8 classrooms, 5 days with
  4 slots) it places 46 courses, although a valid schedule for all 59 exists. The student
  rules are never broken: the courses that do not fit are listed as "not placed", and the
  program suggests more days or more slots a day. A search that can go back and change
  earlier choices (with a time limit) could fix this in a later version.
- **Setup file for Windows only** (NFR-2). On macOS and Linux the program runs from the
  source code (see Getting Started).
- **First line of the classroom file:** the first line is taken as a title if it has no ";"
  or no digit after the first ";". So "M302;forty" or "M302 45" on the first line is
  skipped as a title instead of giving an error.

## Getting Started

Requirements: **JDK 21 or newer**. You do not need to install Maven: the project uses the Maven Wrapper.

```
git clone https://github.com/pelincinici/SE302project.git
cd SE302project
.\mvnw.cmd javafx:run      (Windows)
sh mvnw javafx:run         (macOS / Linux)
```

Run the tests with `.\mvnw.cmd test`. On Windows write `.\` at the start, otherwise some computers say "is not recognized".
On macOS and Linux, if `./mvnw` says "permission denied", write `sh` at the start: `sh mvnw javafx:run`, `sh mvnw test`.
The first run takes a few minutes because Maven and JavaFX are downloaded. The window may open behind other windows.

**IntelliJ IDEA:** File → Open → choose `pom.xml` → "Open as Project". Run with the Maven tool window: Plugins → javafx → `javafx:run`.
