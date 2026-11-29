# Test scenarios

Each folder is one test case for the whole program: a classroom file, a course-student
file and `scenario.properties` (exam period, expected result and the reason).
Solvable folders also have `solution.csv`: one valid schedule
(`course;day;slot;classrooms`, day and slot start from 0, split exams use `+`).
The tests in `src/test/java/.../scenario` check that every solution keeps all the rules
and prove why the unsolvable ones cannot be solved.

All slots: 09:00-11:00, 11:30-13:30, 14:00-16:00, 16:30-18:30 (3-slot days use the first three).

## Solvable

| Folder | Period | What makes it hard |
|---|---|---|
| `hard_solvable` | 5 days x 4 slots | 59 courses, 7500+ enrollments, students with up to 10 exams, busy slots almost full, many courses bigger than every classroom (must be split) |
| `edge_single_room` | 2 days x 4 slots | Only one classroom; 8 exams fill all 8 slots exactly |
| `edge_tiny_rooms` | 1 day x 4 slots | All rooms have 10 seats; 35 and 40 student courses use 4 rooms each |
| `edge_extreme_capacities` | 1 day x 4 slots | Capacities from 5 to 500; a 301-student course needs 300 + 5 seats |
| `edge_boundaries` | 1 day x 4 slots | Exactly 45 students in 45-seat rooms, 46 students (split), 0 students, 1 student |

## No solution (the program must say "no solution", FR-15)

| Folder | Why it cannot be solved |
|---|---|
| `no_solution_student_overload` | One student has 11 exams; at most 2 a day x 5 days = 10 |
| `no_solution_course_too_big` | MATH153 has 500 students; all classrooms together have 445 seats |
| `no_solution_conflict_clique` | Every pair of 21 courses shares a student, so they need 21 different slots; there are 20 |
| `no_solution_not_enough_rooms` | 17 exams, but 2 classrooms x 8 slots = 16 places |
| `no_solution_back_to_back` | 1 day x 3 slots, 3 courses linked to each other by students; every student has only 2 exams, but only slots 1 and 3 are not back-to-back |

## Other folders

- `../messy` - valid files written in an untidy way (BOM, Windows / old Mac line endings,
  tabs, Turkish characters). `.gitattributes` stops Git from changing their bytes.
- `../invalid` - broken files; `expected.txt` lists the line number and message for each.
- `../realistic` - a realistic data set of 12 classrooms and 31 courses.
- `../sample` - the sample files given with the project.
