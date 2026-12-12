package edu.ieu.se302.examscheduler.scenario;

import edu.ieu.se302.examscheduler.io.ExamPeriodReader;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;
import edu.ieu.se302.examscheduler.scheduler.NoSolutionAdvisor;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;
import edu.ieu.se302.examscheduler.scheduler.ScheduleValidator;
import edu.ieu.se302.examscheduler.service.ScheduleService;
import edu.ieu.se302.examscheduler.service.ScheduleService.ImportCheck;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The test scenarios (a) to (g) of week 6, run through ScheduleService in the same way as the
 * screens do. docs/testing/test_scenarios.md has the same scenarios as steps in the application,
 * with the expected result of each one.
 */
class H6TestScenariosTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 9);
    private final ScheduleValidator validator = new ScheduleValidator();

    @Test
    void a_sampleDataWithTenDaysPlacesEveryCourse() throws Exception {
        ScheduleService service = load("sample/sampleData_AllClassroomsAndTheirCapacities.csv", "sample/sampleData_AllAttendanceLists.csv");
        service.setPeriod(period(10));

        ScheduleResult result = service.createSchedule();

        assertTrue(result.isComplete());
        assertEquals(20, result.getSchedule().size());
        assertValid(service, result);
    }

    @Test
    void b_classroomsWithVeryDifferentCapacities() throws Exception {
        ScheduleService service = load("scenarios/edge_extreme_capacities/classrooms.csv", "scenarios/edge_extreme_capacities/courses.csv");
        service.setPeriod(period(1));

        ScheduleResult result = service.createSchedule();

        assertTrue(result.isComplete());
        assertValid(service, result);
        // a small course does not take the 500-seat room when a small room is free
        int smallest = service.getClassrooms().stream().mapToInt(Classroom::getCapacity).min().orElseThrow();
        assertTrue(smallest <= 10);
    }

    @Test
    void c_courseBiggerThanEveryClassroomIsSplit() throws Exception {
        ScheduleService service = load("scenarios/edge_boundaries/classrooms.csv", "scenarios/edge_boundaries/courses.csv");
        service.setPeriod(period(1));

        ScheduleResult result = service.createSchedule();

        assertTrue(result.isComplete());
        int biggestRoom = service.getClassrooms().stream().mapToInt(Classroom::getCapacity).max().orElseThrow();
        List<ExamAssignment> split = result.getSchedule().getAssignments().stream().filter(ExamAssignment::isSplit).toList();
        assertFalse(split.isEmpty());
        for (ExamAssignment exam : split) {
            assertTrue(exam.getCourse().getStudentCount() > biggestRoom);
            assertTrue(exam.hasEnoughSeats());
        }
        assertValid(service, result);
    }

    @Test
    void d_tooFewDaysGivesNoSolutionAndAdvice() throws Exception {
        ScheduleService service = load("sample/sampleData_AllClassroomsAndTheirCapacities.csv", "sample/sampleData_AllAttendanceLists.csv");
        service.setPeriod(period(5));

        ScheduleResult result = service.createSchedule();

        assertFalse(result.isComplete());
        assertValid(service, result); // the courses that were placed still keep every rule
        NoSolutionAdvisor.Advice advice = service.getLastAdvice().orElseThrow();
        assertTrue(advice.hasSuggestedDays());
        service.setPeriod(period(advice.suggestedDays()));
        assertTrue(service.createSchedule().isComplete());
    }

    @Test
    void d_courseBiggerThanAllClassroomsTogether() throws Exception {
        ScheduleService service = load("scenarios/no_solution_course_too_big/classrooms.csv", "scenarios/no_solution_course_too_big/courses.csv");
        service.setPeriod(period(5));

        service.createSchedule();

        NoSolutionAdvisor.Advice advice = service.getLastAdvice().orElseThrow();
        assertEquals(List.of("MATH153"), advice.tooBig().stream().map(Course::getCode).toList());
    }

    @Test
    void e_brokenFileShowsTheLineAndKeepsTheOldData() throws Exception {
        ScheduleService service = load("sample/sampleData_AllClassroomsAndTheirCapacities.csv", "sample/sampleData_AllAttendanceLists.csv");

        ImportCheck check = service.importFiles(resource("invalid/classrooms_letter_o.csv"),
                resource("sample/sampleData_AllAttendanceLists.csv"));

        assertFalse(check.isOk());
        assertTrue(check.classrooms().error().contains("line 3"), check.classrooms().error());
        assertEquals(10, service.getClassrooms().size()); // the sample data is still used
    }

    @Test
    void f_emptyFilesAreNotLoaded() throws Exception {
        ScheduleService service = new ScheduleService(MONDAY);

        ImportCheck check = service.importFiles(resource("empty/classrooms_empty.csv"), resource("empty/courses_empty.csv"));

        assertFalse(check.isOk());
        assertTrue(check.classrooms().error().contains("no classrooms found"), check.classrooms().error());
        assertTrue(check.courses().error().contains("no courses found"), check.courses().error());
        assertFalse(service.hasFiles());
    }

    @Test
    void g_longSlotsAndAThreeHourExamEnteredByHand() throws Exception {
        ScheduleService service = load("realistic/classrooms_realistic.csv", "realistic/courses_realistic.csv");
        ExamPeriod longSlots = new ExamPeriodReader().read(resource("period/period_long_slots.txt"));
        service.setPeriod(new ExamPeriod(longSlots.getStartDate(), 10, longSlots.getSlotHours()));

        Course crowded = service.getCourses().stream().max(Comparator.comparingInt(Course::getStudentCount)).orElseThrow();
        List<Classroom> rooms = new ArrayList<>(service.getClassrooms());
        rooms.sort(Comparator.comparingInt(Classroom::getCapacity).reversed());
        List<Classroom> enough = new ArrayList<>();
        int seats = 0;
        for (Classroom room : rooms) {
            if (seats >= crowded.getStudentCount()) {
                break;
            }
            enough.add(room);
            seats += room.getCapacity();
        }
        // a 3.5-hour exam that does not match the slots (09:00-12:00 and 13:30-16:30)
        List<String> problems = service.addManualExam(service.manualExam(crowded, MONDAY.plusDays(2),
                LocalTime.of(9, 30), LocalTime.of(13, 0), enough));
        assertEquals(List.of(), problems);

        ScheduleResult result = service.createSchedule();

        assertValid(service, result);
        ExamAssignment manual = result.getSchedule().findByCourse(crowded.getCode()).orElseThrow();
        assertEquals(Duration.ofMinutes(210), Duration.between(manual.getTimeSlot().getStart(), manual.getTimeSlot().getEnd()));
        for (ExamAssignment exam : result.getSchedule().getAssignments()) {
            if (!exam.isEnteredByUser()) {
                assertEquals(Duration.ofHours(3), Duration.between(exam.getTimeSlot().getStart(), exam.getTimeSlot().getEnd()));
            }
        }
    }

    // ------------------------------------------------------------ helpers

    private void assertValid(ScheduleService service, ScheduleResult result) {
        assertEquals(List.of(), validator.validate(result, service.getCourses(), service.getClassrooms()));
    }

    private static ScheduleService load(String classrooms, String courses) throws Exception {
        ScheduleService service = new ScheduleService(MONDAY);
        ImportCheck check = service.importFiles(resource(classrooms), resource(courses));
        assertTrue(check.isOk(), String.valueOf(check));
        return service;
    }

    private static ExamPeriod period(int days) {
        return new ExamPeriod(MONDAY, days, List.of(
                new SlotHours(LocalTime.of(9, 0), LocalTime.of(11, 0)),
                new SlotHours(LocalTime.of(11, 30), LocalTime.of(13, 30)),
                new SlotHours(LocalTime.of(14, 0), LocalTime.of(16, 0)),
                new SlotHours(LocalTime.of(16, 30), LocalTime.of(18, 30))));
    }

    private static Path resource(String name) throws Exception {
        return Path.of(H6TestScenariosTest.class.getResource("/" + name).toURI());
    }
}
