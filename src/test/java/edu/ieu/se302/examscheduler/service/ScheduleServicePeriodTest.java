package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;
import edu.ieu.se302.examscheduler.scheduler.ScheduleValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exam period settings, exams entered by hand (FR-3, FR-18) and creating the schedule again. */
class ScheduleServicePeriodTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 9);

    private ScheduleService service;
    private ExamPeriod tenDays;

    @BeforeEach
    void importSampleFiles() throws Exception {
        service = new ScheduleService(LocalDate.of(2026, 11, 4));
        assertTrue(service.importFiles(sample("sampleData_AllClassroomsAndTheirCapacities.csv"),
                sample("sampleData_AllAttendanceLists.csv")).isOk());
        tenDays = new ExamPeriod(MONDAY, 10, ScheduleService.DEFAULT_SLOTS);
        service.setPeriod(tenDays);
    }

    @Test
    void manualExamIsAddedAndKeptFixedInTheSchedule() {
        Course course = service.getCourses().get(0);
        ExamAssignment exam = service.manualExam(course, MONDAY.plusDays(1), LocalTime.of(9, 30), LocalTime.of(12, 30),
                List.of(service.getClassrooms().get(0)));

        assertEquals(List.of(), service.addManualExam(exam));
        ScheduleResult result = service.createSchedule();

        ExamAssignment placed = result.getSchedule().findByCourse(course.getCode()).orElseThrow();
        assertTrue(placed.isEnteredByUser());
        assertEquals(LocalTime.of(9, 30), placed.getTimeSlot().getStart());
        assertEquals(List.of(), new ScheduleValidator().validate(result, service.getCourses(), service.getClassrooms()));
    }

    @Test
    void manualExamGetsTheDayAndTheFirstSlotItOverlaps() {
        TimeSlot slot = ScheduleService.manualTimeSlot(tenDays, MONDAY.plusDays(2), LocalTime.of(9, 30), LocalTime.of(12, 30));
        assertEquals(2, slot.getDayIndex());
        assertEquals(0, slot.getSlotIndex()); // 09:30-12:30 overlaps 09:00-11:00 first

        TimeSlot between = ScheduleService.manualTimeSlot(tenDays, MONDAY, LocalTime.of(13, 35), LocalTime.of(13, 55));
        assertEquals(1, between.getSlotIndex()); // overlaps no slot: the last slot that started before it
    }

    @Test
    void secondManualExamInTheSameRoomAtTheSameTimeIsRefused() {
        Classroom room = service.getClassrooms().get(0);
        Course a = service.getCourses().get(0);
        Course b = service.getCourses().get(1);
        service.addManualExam(service.manualExam(a, MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0), List.of(room)));

        List<String> problems = service.addManualExam(
                service.manualExam(b, MONDAY, LocalTime.of(11, 0), LocalTime.of(13, 0), List.of(room)));

        assertFalse(problems.isEmpty());
        assertEquals(1, service.getManualExams().size());
    }

    @Test
    void manualExamsThatBreakAStudentRuleAreRefused() {
        // in the sample data every pair of courses shares students
        List<Classroom> rooms = service.getClassrooms();
        Course a = service.getCourses().get(0);
        Course b = service.getCourses().get(1);
        service.addManualExam(service.manualExam(a, MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0), List.of(rooms.get(0))));

        // 14:00 is back-to-back with an exam that ends at 12:00 (no normal slot fits between)
        List<String> problems = service.addManualExam(
                service.manualExam(b, MONDAY, LocalTime.of(14, 0), LocalTime.of(16, 0), List.of(rooms.get(1))));

        assertTrue(problems.stream().anyMatch(p -> p.contains("back-to-back")), problems.toString());
    }

    @Test
    void manualExamWithTooFewSeatsIsRefused() throws Exception {
        ScheduleService realistic = new ScheduleService(LocalDate.of(2026, 11, 4));
        assertTrue(realistic.importFiles(resource("/realistic/classrooms_realistic.csv"),
                resource("/realistic/courses_realistic.csv")).isOk());
        Course biggest = realistic.getCourses().stream().max(java.util.Comparator.comparingInt(Course::getStudentCount)).orElseThrow();
        Classroom smallest = realistic.getClassrooms().stream().min(java.util.Comparator.comparingInt(Classroom::getCapacity)).orElseThrow();
        assertTrue(smallest.getCapacity() < biggest.getStudentCount());
        LocalDate start = realistic.getPeriod().getStartDate();

        List<String> problems = realistic.addManualExam(
                realistic.manualExam(biggest, start, LocalTime.of(9, 0), LocalTime.of(11, 0), List.of(smallest)));

        assertTrue(problems.stream().anyMatch(p -> p.contains("seats")), problems.toString());
        assertTrue(realistic.getManualExams().isEmpty());
    }

    @Test
    void sameCourseCannotBeEnteredTwice() {
        Course course = service.getCourses().get(0);
        List<Classroom> rooms = service.getClassrooms();
        service.addManualExam(service.manualExam(course, MONDAY, LocalTime.of(9, 0), LocalTime.of(11, 0), List.of(rooms.get(0))));

        List<String> problems = service.addManualExam(
                service.manualExam(course, MONDAY.plusDays(3), LocalTime.of(9, 0), LocalTime.of(11, 0), List.of(rooms.get(1))));

        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("remove it first"));
    }

    @Test
    void dateOutsideThePeriodIsNotAccepted() {
        Course course = service.getCourses().get(0);
        assertThrows(IllegalArgumentException.class, () -> service.manualExam(course, MONDAY.minusDays(1),
                LocalTime.of(9, 0), LocalTime.of(11, 0), List.of(service.getClassrooms().get(0))));
    }

    @Test
    void addingOrRemovingAManualExamClearsTheOldSchedule() {
        service.createSchedule();
        Course course = service.getCourses().get(0);
        service.addManualExam(service.manualExam(course, MONDAY, LocalTime.of(9, 0), LocalTime.of(11, 0),
                List.of(service.getClassrooms().get(0))));
        assertNull(service.getLastResult());

        service.createSchedule();
        assertTrue(service.removeManualExam(course.getCode()));
        assertNull(service.getLastResult());
        assertFalse(service.removeManualExam(course.getCode()));
    }

    @Test
    void newPeriodMovesManualExamsToTheirNewDayAndRemovesTheOnesOutside() {
        List<Classroom> rooms = service.getClassrooms();
        Course early = service.getCourses().get(0);
        Course late = service.getCourses().get(1);
        service.addManualExam(service.manualExam(early, MONDAY.plusDays(1), LocalTime.of(9, 30), LocalTime.of(12, 30), List.of(rooms.get(0))));
        service.addManualExam(service.manualExam(late, MONDAY.plusDays(8), LocalTime.of(9, 30), LocalTime.of(12, 30), List.of(rooms.get(0))));

        // the new period starts one day later and has 5 days: 10-14 November
        List<ExamAssignment> removed = service.setPeriod(new ExamPeriod(MONDAY.plusDays(1), 5, ScheduleService.DEFAULT_SLOTS));

        assertEquals(List.of(late.getCode()), removed.stream().map(e -> e.getCourse().getCode()).toList());
        assertEquals(1, service.getManualExams().size());
        assertEquals(0, service.getManualExams().get(0).getTimeSlot().getDayIndex());
    }

    @Test
    void reloadingTheFilesKeepsManualExamsAndTheScheduleCanBeCreatedAgain() {
        Course course = service.getCourses().get(0);
        service.addManualExam(service.manualExam(course, MONDAY, LocalTime.of(9, 0), LocalTime.of(11, 0),
                List.of(service.getClassrooms().get(0))));
        service.createSchedule();

        assertTrue(service.reloadFiles().isOk());
        assertNull(service.getLastResult());
        assertEquals(1, service.getManualExams().size());
        assertTrue(service.createSchedule().isComplete());
    }

    @Test
    void longerPeriodSuggestedByTheAdvisorPlacesEveryCourse() {
        service.setPeriod(new ExamPeriod(MONDAY, 5, ScheduleService.DEFAULT_SLOTS));
        assertFalse(service.createSchedule().isComplete());
        int days = service.getLastAdvice().orElseThrow().suggestedDays();
        assertTrue(days > 5);

        service.setPeriod(new ExamPeriod(MONDAY, days, ScheduleService.DEFAULT_SLOTS));
        assertTrue(service.createSchedule().isComplete());
    }

    private static Path sample(String name) throws Exception {
        return resource("/sample/" + name);
    }

    private static Path resource(String name) throws Exception {
        return Path.of(ScheduleServicePeriodTest.class.getResource(name).toURI());
    }
}
