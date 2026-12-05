package edu.ieu.se302.examscheduler.scheduler;

import edu.ieu.se302.examscheduler.io.ClassroomReader;
import edu.ieu.se302.examscheduler.io.CourseStudentReader;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleValidatorTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 9);
    private static final List<SlotHours> FOUR_SLOTS = List.of(
            new SlotHours(LocalTime.of(9, 0), LocalTime.of(11, 0)),
            new SlotHours(LocalTime.of(11, 30), LocalTime.of(13, 30)),
            new SlotHours(LocalTime.of(14, 0), LocalTime.of(16, 0)),
            new SlotHours(LocalTime.of(16, 30), LocalTime.of(18, 30)));

    private final ScheduleValidator validator = new ScheduleValidator();

    // ------------------------------------------------------------ output of the scheduler

    @Test
    void sampleDataWithTenDaysIsValid() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(sample("sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = new CourseStudentReader().read(sample("sampleData_AllAttendanceLists.csv"));
        ScheduleResult result = new GreedyScheduler().schedule(courses, rooms, period(10), List.of());

        assertTrue(result.isComplete());
        assertEquals(List.of(), validator.validate(result, courses, rooms));
    }

    @Test
    void partResultOfSampleDataWithFiveDaysIsValid() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(sample("sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = new CourseStudentReader().read(sample("sampleData_AllAttendanceLists.csv"));
        ScheduleResult result = new GreedyScheduler().schedule(courses, rooms, period(5), List.of());

        assertFalse(result.isComplete());
        assertEquals(List.of(), validator.validate(result, courses, rooms));
    }

    @Test
    void sampleDataWithLongManualExamIsValid() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(sample("sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = new CourseStudentReader().read(sample("sampleData_AllAttendanceLists.csv"));
        TimeSlot longExam = new TimeSlot(MONDAY.plusDays(1), 1, 1, LocalTime.of(9, 30), LocalTime.of(12, 30));
        ExamAssignment manual = new ExamAssignment(courses.get(4), longExam, List.of(rooms.getFirst()), true);

        ScheduleResult result = new GreedyScheduler().schedule(courses, rooms, period(10), List.of(manual));

        assertTrue(result.isComplete());
        assertEquals(List.of(), validator.validate(result, courses, rooms));
    }

    /** Every scenario of the project (solvable or not): whatever the scheduler places must keep all rules. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("scenarioNames")
    void schedulerOutputForEveryScenarioIsValid(String name) throws Exception {
        Path folder = scenarios().resolve(name);
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(folder.resolve("scenario.properties"), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        List<Classroom> rooms = new ClassroomReader().read(folder.resolve("classrooms.csv"));
        List<Course> courses = new CourseStudentReader().read(folder.resolve("courses.csv"));
        List<SlotHours> hours = new ArrayList<>();
        for (String part : properties.getProperty("slotHours").split(",")) {
            String[] times = part.split("-");
            hours.add(new SlotHours(LocalTime.parse(times[0]), LocalTime.parse(times[1])));
        }
        ExamPeriod period = new ExamPeriod(MONDAY, Integer.parseInt(properties.getProperty("days")), hours);

        ScheduleResult result = new GreedyScheduler().schedule(courses, rooms, period, List.of());

        assertEquals(List.of(), validator.validate(result, courses, rooms));
    }

    static Stream<String> scenarioNames() throws Exception {
        try (Stream<Path> folders = Files.list(scenarios())) {
            return folders.filter(Files::isDirectory).map(p -> p.getFileName().toString()).sorted().toList().stream();
        }
    }

    // ------------------------------------------------------------ broken schedules are found

    @Test
    void backToBackExamsAreFound() {
        Classroom room = new Classroom("M302", 40);
        Course se302 = new Course("SE302", List.of("S1", "S2"));
        Course ce215 = new Course("CE215", List.of("S2", "S3"));
        Schedule schedule = new Schedule(period(5));
        schedule.add(exam(se302, 0, 0, room));
        schedule.add(exam(ce215, 0, 1, room));

        List<String> problems = validator.validate(schedule, List.of(room));

        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("back-to-back"), problems.toString());
        assertTrue(problems.getFirst().contains("S2"), problems.toString());
    }

    @Test
    void lastSlotOfADayAndFirstSlotOfTheNextDayAreFine() {
        Classroom room = new Classroom("M302", 40);
        Course se302 = new Course("SE302", List.of("S1"));
        Course ce215 = new Course("CE215", List.of("S1"));
        Schedule schedule = new Schedule(period(5));
        schedule.add(exam(se302, 0, 3, room));
        schedule.add(exam(ce215, 1, 0, room));

        assertEquals(List.of(), validator.validate(schedule, List.of(room)));
    }

    @Test
    void twoExamsAtTheSameTimeAreFound() {
        Classroom m302 = new Classroom("M302", 40);
        Classroom m303 = new Classroom("M303", 40);
        Course se302 = new Course("SE302", List.of("S1"));
        Course ce215 = new Course("CE215", List.of("S1"));
        Schedule schedule = new Schedule(period(5));
        schedule.add(exam(se302, 0, 0, m302));
        schedule.add(exam(ce215, 0, 0, m303));

        List<String> problems = validator.validate(schedule, List.of(m302, m303));

        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("same time"), problems.toString());
    }

    @Test
    void threeExamsInOneDayAreFound() {
        // with 5 slots a student can have slots 1, 3 and 5 without back-to-back exams
        List<SlotHours> fiveSlots = new ArrayList<>(FOUR_SLOTS);
        fiveSlots.add(new SlotHours(LocalTime.of(19, 0), LocalTime.of(21, 0)));
        ExamPeriod period = new ExamPeriod(MONDAY, 3, fiveSlots);
        Classroom room = new Classroom("M302", 40);
        Schedule schedule = new Schedule(period);
        schedule.add(new ExamAssignment(new Course("A", List.of("S1")), period.getTimeSlot(0, 0), List.of(room), false));
        schedule.add(new ExamAssignment(new Course("B", List.of("S1")), period.getTimeSlot(0, 2), List.of(room), false));
        schedule.add(new ExamAssignment(new Course("C", List.of("S1")), period.getTimeSlot(0, 4), List.of(room), false));

        List<String> problems = validator.validate(schedule, List.of(room));

        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("3 exams"), problems.toString());
    }

    @Test
    void notEnoughSeatsIsFound() {
        Classroom small = new Classroom("E101", 30);
        Course big = new Course("MATH153", ids(40));
        Schedule schedule = new Schedule(period(5));
        schedule.add(exam(big, 0, 0, small));

        List<String> problems = validator.validate(schedule, List.of(small));

        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("40 students but only 30 seats"), problems.toString());
    }

    @Test
    void splitExamWithEnoughSeatsIsFine() {
        Classroom a = new Classroom("C104", 30);
        Classroom b = new Classroom("C105", 20);
        Course big = new Course("MATH153", ids(50));
        Schedule schedule = new Schedule(period(5));
        schedule.add(new ExamAssignment(big, period(5).getTimeSlot(0, 0), List.of(a, b), false));

        assertEquals(List.of(), validator.validate(schedule, List.of(a, b)));
    }

    @Test
    void splitExamWithTooFewSeatsIsFound() {
        Classroom a = new Classroom("C104", 30);
        Classroom b = new Classroom("C105", 20);
        Course big = new Course("MATH153", ids(51));
        Schedule schedule = new Schedule(period(5));
        schedule.add(new ExamAssignment(big, period(5).getTimeSlot(0, 0), List.of(a, b), false));

        List<String> problems = validator.validate(schedule, List.of(a, b));

        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("51 students but only 50 seats"), problems.toString());
    }

    @Test
    void manualExamMustAlsoKeepTheStudentRules() {
        // the manual exam 09:30-12:30 overlaps slot 2 (11:30-13:30)
        Classroom m302 = new Classroom("M302", 40);
        Classroom m303 = new Classroom("M303", 40);
        Course manualCourse = new Course("CE215", List.of("S1"));
        Course other = new Course("SE302", List.of("S1"));
        TimeSlot longExam = new TimeSlot(MONDAY, 0, 1, LocalTime.of(9, 30), LocalTime.of(12, 30));
        Schedule schedule = new Schedule(period(5));
        schedule.add(new ExamAssignment(manualCourse, longExam, List.of(m302), true));
        schedule.add(exam(other, 0, 1, m303));

        List<String> problems = validator.validate(schedule, List.of(m302, m303));

        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("same time"), problems.toString());
    }

    @Test
    void manualExamAndTheNextNormalSlotAreBackToBack() {
        // 09:30-12:30 and 14:00-16:00: no normal slot fits between them
        Classroom room = new Classroom("M302", 40);
        TimeSlot longExam = new TimeSlot(MONDAY, 0, 1, LocalTime.of(9, 30), LocalTime.of(12, 30));
        Schedule schedule = new Schedule(period(5));
        schedule.add(new ExamAssignment(new Course("CE215", List.of("S1")), longExam, List.of(room), true));
        schedule.add(exam(new Course("SE302", List.of("S1")), 0, 2, room));

        List<String> problems = validator.validate(schedule, List.of(room));

        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("back-to-back"), problems.toString());
    }

    @Test
    void manualExamOutsideThePeriodIsFound() {
        Classroom room = new Classroom("M302", 40);
        TimeSlot afterPeriod = new TimeSlot(MONDAY.plusDays(7), 7, 0, LocalTime.of(9, 0), LocalTime.of(12, 0));
        Schedule schedule = new Schedule(period(5));
        schedule.add(new ExamAssignment(new Course("CE215", List.of("S1")), afterPeriod, List.of(room), true));

        List<String> problems = validator.validate(schedule, List.of(room));

        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("not in the exam period"), problems.toString());
    }

    @Test
    void normalExamThatIsNotOnASlotIsFound() {
        Classroom room = new Classroom("M302", 40);
        TimeSlot wrong = new TimeSlot(MONDAY, 0, 0, LocalTime.of(10, 0), LocalTime.of(12, 0));
        Schedule schedule = new Schedule(period(5));
        schedule.add(new ExamAssignment(new Course("CE215", List.of("S1")), wrong, List.of(room), false));

        List<String> problems = validator.validate(schedule, List.of(room));

        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("not a slot of the exam period"), problems.toString());
    }

    @Test
    void unknownClassroomIsFound() {
        Classroom known = new Classroom("M302", 40);
        Classroom unknown = new Classroom("Z999", 40);
        Schedule schedule = new Schedule(period(5));
        schedule.add(exam(new Course("CE215", List.of("S1")), 0, 0, unknown));

        List<String> problems = validator.validate(schedule, List.of(known));

        assertTrue(problems.getFirst().contains("Z999"), problems.toString());
    }

    @Test
    void courseThatIsNeitherPlacedNorReportedIsFound() {
        Classroom room = new Classroom("M302", 40);
        Course placed = new Course("SE302", List.of("S1"));
        Course lost = new Course("CE215", List.of("S2"));
        Schedule schedule = new Schedule(period(5));
        schedule.add(exam(placed, 0, 0, room));
        ScheduleResult result = new ScheduleResult(schedule, List.of());

        List<String> problems = validator.validate(result, List.of(placed, lost), List.of(room));

        assertEquals(List.of("CE215 has no exam and is not in the list of unplaced courses"), problems);
    }

    @Test
    void courseThatIsPlacedAndReportedIsFound() {
        Classroom room = new Classroom("M302", 40);
        Course course = new Course("SE302", List.of("S1"));
        Schedule schedule = new Schedule(period(5));
        schedule.add(exam(course, 0, 0, room));
        ScheduleResult result = new ScheduleResult(schedule, List.of(course));

        List<String> problems = validator.validate(result, List.of(course), List.of(room));

        assertEquals(1, problems.size());
        assertTrue(problems.getFirst().contains("also in the list of unplaced"), problems.toString());
    }

    // ------------------------------------------------------------ helpers

    private static ExamPeriod period(int days) {
        return new ExamPeriod(MONDAY, days, FOUR_SLOTS);
    }

    private static ExamAssignment exam(Course course, int day, int slot, Classroom room) {
        return new ExamAssignment(course, period(10).getTimeSlot(day, slot), List.of(room), false);
    }

    private static List<String> ids(int count) {
        List<String> ids = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            ids.add("S" + i);
        }
        return ids;
    }

    private static Path sample(String name) throws Exception {
        return Path.of(ScheduleValidatorTest.class.getResource("/sample/" + name).toURI());
    }

    private static Path scenarios() throws Exception {
        return Path.of(ScheduleValidatorTest.class.getResource("/scenarios").toURI());
    }
}
