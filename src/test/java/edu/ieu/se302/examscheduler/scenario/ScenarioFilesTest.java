package edu.ieu.se302.examscheduler.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.ieu.se302.examscheduler.model.Course;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Every scenario folder can be read and matches the numbers in its scenario.properties. */
class ScenarioFilesTest {

    static Stream<String> scenarios() throws Exception {
        return Scenario.allNames();
    }

    @Test
    void thereAreSolvableAndUnsolvableScenarios() throws Exception {
        assertTrue(Scenario.namesExpected("solvable").count() >= 5);
        assertTrue(Scenario.namesExpected("no-solution").count() >= 5);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenarios")
    void filesMatchTheProperties(String name) throws Exception {
        Scenario scenario = Scenario.load(name);

        assertEquals(scenario.number("classrooms"), scenario.classrooms.size(), "classrooms");
        assertEquals(scenario.number("courses"), scenario.courses.size(), "courses");
        assertEquals(scenario.number("enrollments"),
                scenario.courses.stream().mapToInt(Course::getStudentCount).sum(), "enrollments");
        assertTrue(scenario.expected().equals("solvable") || scenario.expected().equals("no-solution"));
        assertTrue(scenario.days() >= 1 && scenario.slotsPerDay() >= 1);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenarios")
    void solvableScenariosHaveASolutionFile(String name) throws Exception {
        Scenario scenario = Scenario.load(name);

        assertEquals(scenario.expected().equals("solvable"), !scenario.solution.isEmpty());
    }
}
