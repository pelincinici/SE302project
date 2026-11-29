package edu.ieu.se302.examscheduler.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.ieu.se302.examscheduler.model.Course;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * For every unsolvable scenario, the test proves why no valid schedule can exist.
 * The algorithm must answer "no solution" for these files (FR-15) and not run forever (NFR-3).
 */
class NoSolutionScenarioTest {

    @Test
    void studentWithMoreExamsThanAllowed() throws Exception {
        Scenario s = Scenario.load("no_solution_student_overload");
        String student = s.properties.getProperty("overloadedStudent");

        long exams = s.courses.stream().filter(c -> c.getStudentIds().contains(student)).count();

        assertEquals(11, exams);
        assertTrue(exams > 2L * s.days(), "at most 2 exams a day in " + s.days() + " days");
    }

    @Test
    void courseBiggerThanAllClassroomsTogether() throws Exception {
        Scenario s = Scenario.load("no_solution_course_too_big");
        Course big = s.course(s.properties.getProperty("tooBigCourse"));

        assertEquals(445, s.totalSeats());
        assertTrue(big.getStudentCount() > s.totalSeats());
    }

    @Test
    void moreConflictingCoursesThanSlots() throws Exception {
        Scenario s = Scenario.load("no_solution_conflict_clique");

        for (int i = 0; i < s.courses.size(); i++) {
            Set<String> a = new HashSet<>(s.courses.get(i).getStudentIds());
            for (int j = i + 1; j < s.courses.size(); j++) {
                boolean shared = s.courses.get(j).getStudentIds().stream().anyMatch(a::contains);
                assertTrue(shared, s.courses.get(i).getCode() + " and " + s.courses.get(j).getCode());
            }
        }
        assertTrue(s.courses.size() > s.days() * s.slotsPerDay(), "each course needs its own slot");
    }

    @Test
    void moreExamsThanClassroomSlots() throws Exception {
        Scenario s = Scenario.load("no_solution_not_enough_rooms");

        int places = s.classrooms.size() * s.days() * s.slotsPerDay();

        assertEquals(16, places);
        assertTrue(s.courses.size() > places);
    }

    @Test
    void backToBackRuleMakesItImpossible() throws Exception {
        Scenario s = Scenario.load("no_solution_back_to_back");

        // no student has more than 2 exams and there are as many slots as courses...
        assertTrue(s.courses.stream().allMatch(c -> c.getStudentCount() == 2));
        assertEquals(s.courses.size(), s.days() * s.slotsPerDay());
        // ...but trying every placement shows no valid one exists
        assertFalse(RuleChecker.anyValidPlacement(s.courses, s.days(), s.slotsPerDay()));
    }

    @Test
    void backToBackScenarioBecomesSolvableWithoutOneSharedStudent() throws Exception {
        Scenario s = Scenario.load("no_solution_back_to_back");
        List<Course> relaxed = new ArrayList<>();
        for (Course c : s.courses) {
            // remove the student that links SE311 and SE322
            List<String> ids = new ArrayList<>(c.getStudentIds());
            if (c.getCode().equals("SE322")) {
                ids.removeIf(id -> s.course("SE311").getStudentIds().contains(id));
            }
            relaxed.add(new Course(c.getCode(), ids));
        }

        assertTrue(RuleChecker.anyValidPlacement(relaxed, s.days(), s.slotsPerDay()));
    }
}
