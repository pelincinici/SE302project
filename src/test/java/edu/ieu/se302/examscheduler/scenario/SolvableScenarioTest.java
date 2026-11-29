package edu.ieu.se302.examscheduler.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.ieu.se302.examscheduler.model.Course;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * For every solvable scenario, solution.csv is a schedule that keeps all the rules.
 * This proves the data can be solved, so the algorithm must find a schedule for it.
 */
class SolvableScenarioTest {

    static Stream<String> solvable() throws Exception {
        return Scenario.namesExpected("solvable");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("solvable")
    void solutionKeepsAllRules(String name) throws Exception {
        Scenario s = Scenario.load(name);

        List<String> problems = RuleChecker.check(s.courses, s.classrooms, s.days(), s.slotsPerDay(), s.solution);

        assertEquals(List.of(), problems);
    }

    @Test
    void hardScenarioIsReallyHard() throws Exception {
        Scenario s = Scenario.load("hard_solvable");

        long biggerThanEveryRoom = s.courses.stream().filter(c -> c.getStudentCount() > s.biggestRoom()).count();
        Map<String, Integer> examsOfStudent = new HashMap<>();
        s.courses.forEach(c -> c.getStudentIds().forEach(id -> examsOfStudent.merge(id, 1, Integer::sum)));
        int busiestStudent = examsOfStudent.values().stream().mapToInt(Integer::intValue).max().orElseThrow();
        Map<String, Integer> studentsInSlot = new HashMap<>();
        for (Scenario.SolutionRow row : s.solution) {
            studentsInSlot.merge(row.day() + "/" + row.slot(), s.course(row.course()).getStudentCount(), Integer::sum);
        }
        int fullestSlot = studentsInSlot.values().stream().mapToInt(Integer::intValue).max().orElseThrow();

        assertTrue(s.courses.size() >= 50, "at least 50 courses");
        assertTrue(biggerThanEveryRoom >= 5, biggerThanEveryRoom + " courses must be split");
        assertTrue(busiestStudent >= 8, "busiest student has " + busiestStudent + " exams");
        assertTrue(fullestSlot >= 0.85 * s.totalSeats(), "fullest slot uses " + fullestSlot + " of " + s.totalSeats());
    }

    // ---- the checker itself must catch broken schedules ----

    private static List<Scenario.SolutionRow> moved(List<Scenario.SolutionRow> rows, String course, int day, int slot) {
        List<Scenario.SolutionRow> copy = new ArrayList<>();
        for (Scenario.SolutionRow r : rows) {
            copy.add(r.course().equals(course) ? new Scenario.SolutionRow(course, day, slot, r.classrooms()) : r);
        }
        return copy;
    }

    @Test
    void checkerFindsBackToBackExams() throws Exception {
        Scenario s = Scenario.load("hard_solvable");
        // find two courses that share a student and put the second right after the first
        for (Course a : s.courses) {
            for (Course b : s.courses) {
                if (a == b || a.getStudentIds().stream().noneMatch(b.getStudentIds()::contains)) {
                    continue;
                }
                Scenario.SolutionRow rowA = s.solution.stream().filter(r -> r.course().equals(a.getCode())).findFirst().orElseThrow();
                if (rowA.slot() + 1 >= s.slotsPerDay()) {
                    continue;
                }
                List<String> problems = RuleChecker.check(s.courses, s.classrooms, s.days(), s.slotsPerDay(),
                        moved(s.solution, b.getCode(), rowA.day(), rowA.slot() + 1));
                assertTrue(problems.stream().anyMatch(p -> p.contains("back-to-back")), problems.toString());
                return;
            }
        }
        throw new AssertionError("no pair of courses with a common student found");
    }

    @Test
    void checkerFindsMissingSeatsAndDoubleBookedRooms() throws Exception {
        Scenario s = Scenario.load("edge_boundaries");
        List<Scenario.SolutionRow> broken = new ArrayList<>();
        for (Scenario.SolutionRow r : s.solution) {
            // OVER46 gets only one room, EMPTY0 is moved into the room and slot of EXACT45
            if (r.course().equals("OVER46")) {
                broken.add(new Scenario.SolutionRow("OVER46", r.day(), r.slot(), List.of(r.classrooms().getFirst())));
            } else if (r.course().equals("EMPTY0")) {
                broken.add(new Scenario.SolutionRow("EMPTY0", 0, 0, List.of("M302")));
            } else {
                broken.add(r);
            }
        }

        List<String> problems = RuleChecker.check(s.courses, s.classrooms, s.days(), s.slotsPerDay(), broken);

        assertTrue(problems.stream().anyMatch(p -> p.contains("OVER46 has 46 students but only 45 seats")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("M302 has two exams")), problems.toString());
    }

    @Test
    void checkerFindsMissingCourse() throws Exception {
        Scenario s = Scenario.load("edge_single_room");

        List<String> problems = RuleChecker.check(s.courses, s.classrooms, s.days(), s.slotsPerDay(),
                s.solution.subList(1, s.solution.size()));

        assertFalse(problems.isEmpty());
        assertTrue(problems.getFirst().endsWith("has no exam"), problems.toString());
    }
}
