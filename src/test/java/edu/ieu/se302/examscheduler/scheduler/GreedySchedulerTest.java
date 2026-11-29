package edu.ieu.se302.examscheduler.scheduler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.ieu.se302.examscheduler.io.ClassroomReader;
import edu.ieu.se302.examscheduler.io.CourseStudentReader;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.TimeSlot;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class GreedySchedulerTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 9);
    private final GreedyScheduler scheduler = new GreedyScheduler();

    private static ExamPeriod period(int days, int slots) {
        String[][] hours = {{"09:00", "11:00"}, {"11:30", "13:30"}, {"14:00", "16:00"}, {"16:30", "18:30"}};
        List<SlotHours> list = new ArrayList<>();
        for (int i = 0; i < slots; i++) {
            list.add(new SlotHours(LocalTime.parse(hours[i][0]), LocalTime.parse(hours[i][1])));
        }
        return new ExamPeriod(MONDAY, days, list);
    }

    private static Course course(String code, String... students) {
        return new Course(code, List.of(students));
    }

    private static Course courseWith(String code, int students) {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < students; i++) {
            ids.add(code + "_S" + i);
        }
        return new Course(code, ids);
    }

    private static Path resource(String name) throws Exception {
        return Path.of(GreedySchedulerTest.class.getResource(name).toURI());
    }

    /** Checks every rule on a finished schedule, independent of the scheduler code. */
    private static void assertAllRulesKept(Schedule schedule) {
        Map<String, List<TimeSlot>> examsOfStudent = new HashMap<>();
        for (ExamAssignment exam : schedule.getAssignments()) {
            assertTrue(exam.hasEnoughSeats(), exam + " has not enough seats");
            for (String id : exam.getCourse().getStudentIds()) {
                examsOfStudent.computeIfAbsent(id, k -> new ArrayList<>()).add(exam.getTimeSlot());
            }
        }
        examsOfStudent.forEach((student, slots) -> {
            Map<LocalDate, Integer> perDay = new HashMap<>();
            for (int i = 0; i < slots.size(); i++) {
                perDay.merge(slots.get(i).getDate(), 1, Integer::sum);
                for (int j = i + 1; j < slots.size(); j++) {
                    assertFalse(slots.get(i).overlaps(slots.get(j)), student + " has two exams at the same time");
                    assertFalse(slots.get(i).isNextTo(slots.get(j)), student + " has back-to-back exams");
                }
            }
            perDay.forEach((day, count) -> assertTrue(count <= 2, student + " has " + count + " exams on " + day));
        });
    }

    /*
     * In the sample data every pair of the 20 courses shares students, so every exam needs
     * its own slot. With 4 slots a day only 2 slots are not back-to-back (1-3, 1-4 or 2-4),
     * so at most 2 exams fit in a day: 5 days give 10 exams, 10 days are needed for 20.
     */

    @Test
    void everyPairOfSampleCoursesSharesStudents() throws Exception {
        List<Course> courses = new CourseStudentReader().read(resource("/sample/sampleData_AllAttendanceLists.csv"));

        Map<String, Integer> conflicts = GreedyScheduler.countConflicts(courses);

        conflicts.values().forEach(n -> assertEquals(19, n));
    }

    @Test
    void placesAllCoursesOfTheSampleDataInTenDays() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(resource("/sample/sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = new CourseStudentReader().read(resource("/sample/sampleData_AllAttendanceLists.csv"));

        ScheduleResult result = assertTimeout(Duration.ofSeconds(2),
                () -> scheduler.schedule(courses, rooms, period(10, 4), List.of()));

        assertTrue(result.isComplete(), "not placed: " + result.getUnplacedCourses());
        assertEquals(20, result.getSchedule().size());
        assertAllRulesKept(result.getSchedule());
    }

    @Test
    void sampleDataInFiveDaysPlacesTenAndReportsTheRest() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(resource("/sample/sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = new CourseStudentReader().read(resource("/sample/sampleData_AllAttendanceLists.csv"));

        ScheduleResult result = scheduler.schedule(courses, rooms, period(5, 4), List.of());

        assertFalse(result.isComplete());
        assertEquals(10, result.getSchedule().size());
        assertEquals(10, result.getUnplacedCourses().size());
        assertAllRulesKept(result.getSchedule());
    }

    @Test
    void manualExamStaysWhereTheUserPutIt() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(resource("/sample/sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = new CourseStudentReader().read(resource("/sample/sampleData_AllAttendanceLists.csv"));
        Course fixedCourse = courses.get(4);
        TimeSlot longExam = new TimeSlot(MONDAY.plusDays(1), 1, 0, LocalTime.of(9, 30), LocalTime.of(12, 30));
        ExamAssignment manual = new ExamAssignment(fixedCourse, longExam, List.of(rooms.getFirst()), true);

        ScheduleResult result = scheduler.schedule(courses, rooms, period(10, 4), List.of(manual));

        assertTrue(result.isComplete());
        ExamAssignment kept = result.getSchedule().findByCourse(fixedCourse.getCode()).orElseThrow();
        assertTrue(kept.isEnteredByUser());
        assertEquals(longExam, kept.getTimeSlot());
        assertAllRulesKept(result.getSchedule());
    }

    @Test
    void bigCourseIsSplitOverClassrooms() {
        List<Classroom> rooms = List.of(new Classroom("M302", 45), new Classroom("M303", 45), new Classroom("E101", 35));

        ScheduleResult result = scheduler.schedule(List.of(courseWith("MATH153", 100)), rooms, period(1, 4), List.of());

        ExamAssignment exam = result.getSchedule().findByCourse("MATH153").orElseThrow();
        assertTrue(exam.isSplit());
        assertEquals(3, exam.getClassrooms().size());
        assertTrue(exam.hasEnoughSeats());
    }

    @Test
    void sharedStudentsAreNotPutInBackToBackSlots() {
        Course a = course("SE302", "S1", "S2");
        Course b = course("SE311", "S1", "S3");

        ScheduleResult result = scheduler.schedule(List.of(a, b), List.of(new Classroom("M302", 45)), period(1, 3), List.of());

        assertTrue(result.isComplete());
        int slotA = result.getSchedule().findByCourse("SE302").orElseThrow().getTimeSlot().getSlotIndex();
        int slotB = result.getSchedule().findByCourse("SE311").orElseThrow().getTimeSlot().getSlotIndex();
        assertEquals(2, Math.abs(slotA - slotB));
    }

    @Test
    void lastSlotOfADayAndFirstOfTheNextDayAreAllowed() {
        // a student with 3 exams needs two days (at most 2 a day); day 1 slot 4 and day 2 slot 1 are fine together
        Course a = course("A", "S1");
        Course b = course("B", "S1");
        Course c = course("C", "S1");

        ScheduleResult result = scheduler.schedule(List.of(a, b, c), List.of(new Classroom("M302", 45)), period(2, 4), List.of());

        assertTrue(result.isComplete());
        assertAllRulesKept(result.getSchedule());
    }

    @Test
    void studentWithTooManyExamsGivesNoSolution() {
        // 1 day: at most 2 exams a day, so the third course cannot be placed
        Course a = course("A", "S1");
        Course b = course("B", "S1");
        Course c = course("C", "S1");

        ScheduleResult result = scheduler.schedule(List.of(a, b, c), List.of(new Classroom("M302", 45)), period(1, 4), List.of());

        assertFalse(result.isComplete());
        assertEquals(1, result.getUnplacedCourses().size());
        assertEquals(2, result.getSchedule().size());
        assertAllRulesKept(result.getSchedule());
    }

    @Test
    void courseBiggerThanAllRoomsGivesNoSolution() {
        ScheduleResult result = scheduler.schedule(List.of(courseWith("BIG", 500)),
                List.of(new Classroom("M302", 45), new Classroom("C601", 200)), period(5, 4), List.of());

        assertFalse(result.isComplete());
        assertEquals("BIG", result.getUnplacedCourses().getFirst().getCode());
    }

    @Test
    void choosesTheSmallestRoomThatFits() {
        List<Classroom> free = List.of(new Classroom("C601", 200), new Classroom("M302", 45), new Classroom("C104", 120));

        assertEquals("M302", GreedyScheduler.chooseRooms(40, free).getFirst().getName());
        assertEquals("C104", GreedyScheduler.chooseRooms(100, free).getFirst().getName());
        assertEquals(List.of("C601", "C104"),
                GreedyScheduler.chooseRooms(250, free).stream().map(Classroom::getName).toList());
        assertNull(GreedyScheduler.chooseRooms(400, free));
    }

    @Test
    void countsConflictsBetweenCourses() {
        List<Course> courses = List.of(course("A", "S1", "S2"), course("B", "S2"), course("C", "S1"), course("D", "S9"));

        Map<String, Integer> conflicts = GreedyScheduler.countConflicts(courses);

        assertEquals(2, conflicts.get("A"));
        assertEquals(1, conflicts.get("B"));
        assertEquals(0, conflicts.get("D"));
    }
}
