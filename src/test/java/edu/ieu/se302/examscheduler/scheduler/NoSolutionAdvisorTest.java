package edu.ieu.se302.examscheduler.scheduler;

import edu.ieu.se302.examscheduler.io.ClassroomReader;
import edu.ieu.se302.examscheduler.io.CourseStudentReader;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoSolutionAdvisorTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 9);
    private static final List<SlotHours> FOUR_SLOTS = List.of(
            new SlotHours(LocalTime.of(9, 0), LocalTime.of(11, 0)),
            new SlotHours(LocalTime.of(11, 30), LocalTime.of(13, 30)),
            new SlotHours(LocalTime.of(14, 0), LocalTime.of(16, 0)),
            new SlotHours(LocalTime.of(16, 30), LocalTime.of(18, 30)));

    private final GreedyScheduler scheduler = new GreedyScheduler();
    private final NoSolutionAdvisor advisor = new NoSolutionAdvisor();

    @Test
    void sampleDataNeedsTenDays() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(resource("/sample/sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = new CourseStudentReader().read(resource("/sample/sampleData_AllAttendanceLists.csv"));
        ExamPeriod fiveDays = period(5);
        ScheduleResult result = scheduler.schedule(courses, rooms, fiveDays, List.of());

        NoSolutionAdvisor.Advice advice = advisor.advise(result, courses, rooms, fiveDays, List.of());

        assertEquals(10, advice.unplaced().size());
        assertEquals(List.of(), advice.tooBig());
        assertEquals(10, advice.suggestedDays());
        assertTrue(advice.message().startsWith("No solution for 10 courses (of 20): CourseCode_11"), advice.message());
        assertTrue(advice.message().contains("Add days or slots and try again."), advice.message());
        assertTrue(advice.message().contains("With 10 exam days (5 more days) every course can be placed"),
                advice.message());
    }

    @Test
    void completeResultNeedsNoAdvice() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(resource("/sample/sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = new CourseStudentReader().read(resource("/sample/sampleData_AllAttendanceLists.csv"));
        ScheduleResult result = scheduler.schedule(courses, rooms, period(10), List.of());

        NoSolutionAdvisor.Advice advice = advisor.advise(result, courses, rooms, period(10), List.of());

        assertTrue(advice.unplaced().isEmpty());
        assertFalse(advice.hasSuggestedDays());
        assertEquals("All 20 courses are placed.", advice.message());
    }

    @Test
    void courseBiggerThanAllClassroomsCannotBeHelpedByMoreDays() throws Exception {
        Path folder = resource("/scenarios/no_solution_course_too_big");
        List<Classroom> rooms = new ClassroomReader().read(folder.resolve("classrooms.csv"));
        List<Course> courses = new CourseStudentReader().read(folder.resolve("courses.csv"));
        ScheduleResult result = scheduler.schedule(courses, rooms, period(5), List.of());

        NoSolutionAdvisor.Advice advice = advisor.advise(result, courses, rooms, period(5), List.of());

        assertEquals(List.of("MATH153"), advice.tooBig().stream().map(Course::getCode).toList());
        assertFalse(advice.hasSuggestedDays());
        assertTrue(advice.message().contains("MATH153 has 500 students, but all classrooms together have only 445 seats"),
                advice.message());
        assertTrue(advice.message().contains("More days do not help"), advice.message());
    }

    /** For each no-solution scenario that more days can fix, the suggestion is the smallest number that works. */
    @Test
    void suggestedDaysIsTheSmallestNumberThatWorks() throws Exception {
        for (String name : List.of("no_solution_student_overload", "no_solution_not_enough_rooms",
                "no_solution_conflict_clique", "no_solution_back_to_back")) {
            Path folder = resource("/scenarios/" + name);
            List<Classroom> rooms = new ClassroomReader().read(folder.resolve("classrooms.csv"));
            List<Course> courses = new CourseStudentReader().read(folder.resolve("courses.csv"));
            ExamPeriod start = name.equals("no_solution_back_to_back") ? threeSlotPeriod(1)
                    : name.equals("no_solution_not_enough_rooms") ? period(2) : period(5);
            ScheduleResult result = scheduler.schedule(courses, rooms, start, List.of());
            assertFalse(result.isComplete(), name);

            NoSolutionAdvisor.Advice advice = advisor.advise(result, courses, rooms, start, List.of());

            assertTrue(advice.hasSuggestedDays(), name + ": " + advice.message());
            int days = advice.suggestedDays();
            assertTrue(scheduler.schedule(courses, rooms, withDays(start, days), List.of()).isComplete(), name);
            assertFalse(scheduler.schedule(courses, rooms, withDays(start, days - 1), List.of()).isComplete(), name);
        }
    }

    @Test
    void saysSoWhenEvenThirtyMoreDaysDoNotHelp() {
        // 40 courses share student X and a day has only one slot, so every course needs its own
        // day: 40 days are needed, more than 1 + 30.
        List<Course> courses = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            courses.add(new Course("C" + i, List.of("X")));
        }
        List<Classroom> rooms = List.of(new Classroom("M302", 10));
        ExamPeriod oneSlot = new ExamPeriod(MONDAY, 1, List.of(FOUR_SLOTS.getFirst()));
        ScheduleResult result = scheduler.schedule(courses, rooms, oneSlot, List.of());

        NoSolutionAdvisor.Advice advice = advisor.advise(result, courses, rooms, oneSlot, List.of());

        assertFalse(advice.hasSuggestedDays());
        assertTrue(advice.message().contains("Even with 30 more days"), advice.message());
    }

    /** In the sample data every two courses share a student, so only more days help (at most 2 exams a day). */
    @Test
    void moreSlotsDoNotHelpTheSampleData() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(resource("/sample/sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = new CourseStudentReader().read(resource("/sample/sampleData_AllAttendanceLists.csv"));
        ScheduleResult result = scheduler.schedule(courses, rooms, period(5), List.of());

        NoSolutionAdvisor.Advice advice = advisor.advise(result, courses, rooms, period(5), List.of());

        assertFalse(advice.hasSuggestedSlots());
        assertEquals(0, advice.suggestedSlots());
        assertTrue(advice.message().contains("Adding slots to each day does not help here."), advice.message());
    }

    /** Four courses without common students but only one classroom: each course needs its own slot. */
    @Test
    void suggestsTheSmallestNumberOfSlotsADayThatWorks() {
        List<Course> courses = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            courses.add(new Course("C" + i, List.of("S" + i)));
        }
        List<Classroom> rooms = List.of(new Classroom("M302", 10));
        ExamPeriod twoSlots = new ExamPeriod(MONDAY, 1, FOUR_SLOTS.subList(0, 2));
        ScheduleResult result = scheduler.schedule(courses, rooms, twoSlots, List.of());
        assertFalse(result.isComplete());

        NoSolutionAdvisor.Advice advice = advisor.advise(result, courses, rooms, twoSlots, List.of());

        assertTrue(advice.hasSuggestedSlots(), advice.message());
        assertEquals(4, advice.suggestedSlots());
        assertEquals(FOUR_SLOTS, advice.suggestedSlotHours());
        assertTrue(advice.message().contains("Or keep 1 day and add 2 slots a day (14:00-16:00, 16:30-18:30): "
                + "with 4 slots a day every course can be placed."), advice.message());
        assertTrue(scheduler.schedule(courses, rooms, new ExamPeriod(MONDAY, 1, advice.suggestedSlotHours()), List.of())
                .isComplete());
        assertFalse(scheduler.schedule(courses, rooms, new ExamPeriod(MONDAY, 1, FOUR_SLOTS.subList(0, 3)), List.of())
                .isComplete());
    }

    @Test
    void newSlotsHaveTheSameLengthAndBreakAndNeverPassMidnight() {
        List<SlotHours> six = NoSolutionAdvisor.withMoreSlots(FOUR_SLOTS, 2);
        assertEquals(new SlotHours(LocalTime.of(19, 0), LocalTime.of(21, 0)), six.get(4));
        assertEquals(new SlotHours(LocalTime.of(21, 30), LocalTime.of(23, 30)), six.get(5));
        assertEquals("19:00-21:00, 21:30-23:30", NoSolutionAdvisor.newSlotsText(FOUR_SLOTS, six));
        assertEquals(null, NoSolutionAdvisor.withMoreSlots(FOUR_SLOTS, 3));

        List<SlotHours> one = List.of(new SlotHours(LocalTime.of(10, 0), LocalTime.of(12, 0)));
        assertEquals(new SlotHours(LocalTime.of(12, 30), LocalTime.of(14, 30)), NoSolutionAdvisor.withMoreSlots(one, 1).get(1));
    }

    // ------------------------------------------------------------ helpers

    private static ExamPeriod period(int days) {
        return new ExamPeriod(MONDAY, days, FOUR_SLOTS);
    }

    private static ExamPeriod threeSlotPeriod(int days) {
        return new ExamPeriod(MONDAY, days, FOUR_SLOTS.subList(0, 3));
    }

    private static ExamPeriod withDays(ExamPeriod period, int days) {
        return new ExamPeriod(period.getStartDate(), days, period.getSlotHours());
    }

    private static Path resource(String name) throws Exception {
        return Path.of(NoSolutionAdvisorTest.class.getResource(name).toURI());
    }
}
