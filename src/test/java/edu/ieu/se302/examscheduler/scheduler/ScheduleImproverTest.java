package edu.ieu.se302.examscheduler.scheduler;

import edu.ieu.se302.examscheduler.io.ClassroomReader;
import edu.ieu.se302.examscheduler.io.CourseStudentReader;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;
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
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleImproverTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 9);
    private static final List<SlotHours> FOUR_SLOTS = List.of(
            new SlotHours(LocalTime.of(9, 0), LocalTime.of(11, 0)),
            new SlotHours(LocalTime.of(11, 30), LocalTime.of(13, 30)),
            new SlotHours(LocalTime.of(14, 0), LocalTime.of(16, 0)),
            new SlotHours(LocalTime.of(16, 30), LocalTime.of(18, 30)));

    /** A short time limit keeps the tests fast; the program uses 2 seconds. */
    private final ScheduleImprover improver = new ScheduleImprover(300);
    /** For the tests about the quality of the result: a long limit, so a slow or busy computer gives
     *  the same result. These runs still end early (good enough result, or {@link ScheduleImprover#MAX_RUNS}). */
    private final ScheduleImprover patient = new ScheduleImprover(10_000);
    private final GreedyScheduler v1 = new GreedyScheduler();
    private final ScheduleValidator validator = new ScheduleValidator();

    // ------------------------------------------------------------ never worse than version 1, always valid

    static Stream<String> scenarios() throws Exception {
        try (Stream<Path> folders = Files.list(resource("scenarios"))) {
            return folders.filter(Files::isDirectory).map(p -> p.getFileName().toString()).sorted().toList().stream();
        }
    }

    @ParameterizedTest
    @MethodSource("scenarios")
    void everyScenarioIsValidAndNotWorseThanVersion1(String name) throws Exception {
        Path folder = resource("scenarios").resolve(name);
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(folder.resolve("scenario.properties"), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        List<Classroom> rooms = new ClassroomReader().read(folder.resolve("classrooms.csv"));
        List<Course> courses = new CourseStudentReader().read(folder.resolve("courses.csv"));
        ExamPeriod period = new ExamPeriod(MONDAY, Integer.parseInt(properties.getProperty("days")),
                slots(properties.getProperty("slotHours")));

        ScheduleResult first = v1.schedule(courses, rooms, period, List.of());
        ScheduleResult improved = improver.schedule(courses, rooms, period, List.of());

        assertEquals(List.of(), validator.validate(improved, courses, rooms), name);
        assertTrue(improved.getUnplacedCourses().size() <= first.getUnplacedCourses().size(),
                name + ": improved left out " + improved.getUnplacedCourses().size()
                        + ", version 1 left out " + first.getUnplacedCourses().size());
        if ("solvable".equals(properties.getProperty("expected")) && first.isComplete()) {
            assertTrue(improved.isComplete(), name);
        }
    }

    // ------------------------------------------------------------ better results

    @Test
    void sampleDataInTenDaysHasTwoExamsEveryDay() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(resource("sample/sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = new CourseStudentReader().read(resource("sample/sampleData_AllAttendanceLists.csv"));
        ExamPeriod period = new ExamPeriod(MONDAY, 10, FOUR_SLOTS);

        ScheduleResult result = patient.schedule(courses, rooms, period, List.of());

        assertTrue(result.isComplete());
        assertEquals("[2, 2, 2, 2, 2, 2, 2, 2, 2, 2]", Arrays.toString(ScheduleImprover.examsPerDay(result, period)));
    }

    @Test
    void hardScenarioInTenDaysIsSpreadMoreEvenly() throws Exception {
        Path folder = resource("scenarios/hard_solvable");
        List<Classroom> rooms = new ClassroomReader().read(folder.resolve("classrooms.csv"));
        List<Course> courses = new CourseStudentReader().read(folder.resolve("courses.csv"));
        ExamPeriod period = new ExamPeriod(MONDAY, 10, FOUR_SLOTS);

        ScheduleResult first = v1.schedule(courses, rooms, period, List.of());
        ScheduleResult improved = patient.schedule(courses, rooms, period, List.of());

        assertTrue(improved.isComplete());
        // version 1 leaves the last days almost empty (8,9,9,9,9,6,6,3,0,0)
        assertTrue(ScheduleImprover.spread(first, period) >= 8);
        assertTrue(ScheduleImprover.spread(improved, period) <= 3,
                Arrays.toString(ScheduleImprover.examsPerDay(improved, period)));
    }

    @Test
    void realisticDataPlacesAtLeastAsManyAsVersion1() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(resource("realistic/classrooms_realistic.csv"));
        List<Course> courses = new CourseStudentReader().read(resource("realistic/courses_realistic.csv"));
        for (int days : new int[]{5, 10}) {
            ExamPeriod period = new ExamPeriod(MONDAY, days, FOUR_SLOTS);
            ScheduleResult first = v1.schedule(courses, rooms, period, List.of());
            ScheduleResult improved = improver.schedule(courses, rooms, period, List.of());

            assertEquals(List.of(), validator.validate(improved, courses, rooms));
            assertTrue(improved.getSchedule().size() >= first.getSchedule().size(), days + " days");
        }
    }

    @Test
    void tightDataInFiveDaysPlacesMoreCoursesThanVersion1() throws Exception {
        List<Classroom> realRooms = new ClassroomReader().read(resource("realistic/classrooms_realistic.csv"));
        List<Course> realCourses = new CourseStudentReader().read(resource("realistic/courses_realistic.csv"));
        Path hard = resource("scenarios/hard_solvable");
        List<Classroom> hardRooms = new ClassroomReader().read(hard.resolve("classrooms.csv"));
        List<Course> hardCourses = new CourseStudentReader().read(hard.resolve("courses.csv"));
        ExamPeriod fiveDays = new ExamPeriod(MONDAY, 5, FOUR_SLOTS);

        ScheduleResult real = patient.schedule(realCourses, realRooms, fiveDays, List.of());
        ScheduleResult tight = patient.schedule(hardCourses, hardRooms, fiveDays, List.of());

        // version 1 places 15 of 31 and 44 of 59 here
        assertTrue(real.getSchedule().size() >= 20, real.getSchedule().size() + " of 31");
        assertTrue(tight.getSchedule().size() >= 46, tight.getSchedule().size() + " of 59");
        assertEquals(List.of(), validator.validate(real, realCourses, realRooms));
        assertEquals(List.of(), validator.validate(tight, hardCourses, hardRooms));
    }

    @Test
    void stopsSoonAfterTheTimeLimit() throws Exception {
        Path folder = resource("scenarios/hard_solvable");
        List<Classroom> rooms = new ClassroomReader().read(folder.resolve("classrooms.csv"));
        List<Course> courses = new CourseStudentReader().read(folder.resolve("courses.csv"));
        ExamPeriod period = new ExamPeriod(MONDAY, 5, FOUR_SLOTS);

        long start = System.currentTimeMillis();
        new ScheduleImprover(500).schedule(courses, rooms, period, List.of());
        long took = System.currentTimeMillis() - start;

        // one greedy run takes well under 100 ms here, so the limit is passed by very little
        assertTrue(took < 3000, "took " + took + " ms");
    }

    @Test
    void fewestChoicesFirstStillGivesAResultWhenTheTimeIsOver() throws Exception {
        Path folder = resource("scenarios/hard_solvable");
        List<Classroom> rooms = new ClassroomReader().read(folder.resolve("classrooms.csv"));
        List<Course> courses = new CourseStudentReader().read(folder.resolve("courses.csv"));
        ExamPeriod period = new ExamPeriod(MONDAY, 10, FOUR_SLOTS);

        // the time limit is already over (for example on a slow computer): the courses are still
        // placed, in version 1 order, and the rules are kept
        ScheduleResult result = improver.fewestChoicesFirst(courses, rooms, period, List.of(),
                System.currentTimeMillis() - 1);

        assertEquals(courses.size(), result.getSchedule().size() + result.getUnplacedCourses().size());
        assertEquals(List.of(), validator.validate(result, courses, rooms));
    }

    @Test
    void exactlyTheSameNumberOfExamsForEveryCourse() throws Exception {
        List<Classroom> rooms = new ClassroomReader().read(resource("sample/sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = new CourseStudentReader().read(resource("sample/sampleData_AllAttendanceLists.csv"));
        ExamPeriod period = new ExamPeriod(MONDAY, 5, FOUR_SLOTS);

        ScheduleResult result = improver.schedule(courses, rooms, period, List.of());

        // each course is either placed once or listed as not placed
        assertEquals(courses.size(), result.getSchedule().size() + result.getUnplacedCourses().size());
    }

    // ------------------------------------------------------------ exams entered by hand

    @Test
    void manualExamWithItsOwnTimesIsNotFollowedByABackToBackExam() {
        // 09:00-12:00 by hand; 14:00-16:00 would be back-to-back (no normal slot fits between 12:00 and 14:00)
        Course a = new Course("CE215", List.of("s1", "s2"));
        Course b = new Course("SE302", List.of("s1"));
        List<Classroom> rooms = List.of(new Classroom("M302", 45), new Classroom("M303", 45));
        ExamPeriod period = new ExamPeriod(MONDAY, 1, FOUR_SLOTS);
        ExamAssignment manual = new ExamAssignment(a,
                new TimeSlot(MONDAY, 0, 0, LocalTime.of(9, 0), LocalTime.of(12, 0)), List.of(rooms.get(0)), true);

        for (ScheduleResult result : List.of(
                v1.schedule(List.of(a, b), rooms, period, List.of(manual)),
                improver.schedule(List.of(a, b), rooms, period, List.of(manual)))) {
            assertEquals(List.of(), validator.validate(result, List.of(a, b), rooms));
            ExamAssignment exam = result.getSchedule().findByCourse("SE302").orElseThrow();
            assertEquals(LocalTime.of(16, 30), exam.getTimeSlot().getStart());
        }
    }

    // ------------------------------------------------------------ helpers

    private static List<SlotHours> slots(String text) {
        List<SlotHours> slots = new ArrayList<>();
        for (String part : text.split(",")) {
            String[] times = part.split("-");
            slots.add(new SlotHours(LocalTime.parse(times[0]), LocalTime.parse(times[1])));
        }
        return slots;
    }

    private static Path resource(String name) throws Exception {
        return Path.of(ScheduleImproverTest.class.getResource("/" + name).toURI());
    }
}
