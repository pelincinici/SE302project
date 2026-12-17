package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The lines of the Classroom View and the Course View, without opening a window. */
class ViewRowsTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 9);
    private final ExamPeriod period = new ExamPeriod(MONDAY, 2, List.of(
            new SlotHours(LocalTime.of(9, 0), LocalTime.of(11, 0)),
            new SlotHours(LocalTime.of(14, 0), LocalTime.of(16, 0))));
    private final Classroom m302 = new Classroom("M302", 45);
    private final Classroom m303 = new Classroom("M303", 45);
    private final Classroom c104 = new Classroom("C104", 120);
    private final Course se302 = course("SE302", 52);
    private final Course ce323 = course("CE323", 26);
    private final Course math153 = course("MATH153", 100);
    private final Course hist101 = course("HIST101", 500);

    private ScheduleResult result() {
        Schedule schedule = new Schedule(period);
        schedule.add(new ExamAssignment(ce323, period.getTimeSlot(1, 0), List.of(m302), false));
        schedule.add(new ExamAssignment(se302, period.getTimeSlot(0, 0), List.of(m302, m303), false));
        schedule.add(new ExamAssignment(math153, period.getTimeSlot(0, 1), List.of(c104), true));
        return new ScheduleResult(schedule, List.of(hist101));
    }

    @Test
    void classroomViewListsTheExamsOfOneRoomByTime() {
        List<ClassroomView.Row> rows = ClassroomView.rows(result().getSchedule(), "M302");

        assertEquals(2, rows.size());
        assertEquals("SE302", rows.get(0).exam().getCourse().getCode());
        assertEquals(45, rows.get(0).studentsHere()); // 45 of 52 in M302
        assertEquals("CE323", rows.get(1).exam().getCourse().getCode());
        assertEquals(26, rows.get(1).studentsHere());
    }

    @Test
    void secondRoomOfASplitExamGetsTheRestOfTheStudents() {
        List<ClassroomView.Row> rows = ClassroomView.rows(result().getSchedule(), "M303");

        assertEquals(1, rows.size());
        assertEquals(7, rows.get(0).studentsHere());
    }

    @Test
    void classroomViewListsAllStudentsOfAnExamThatIsNotSplit() {
        ExamAssignment exam = result().getSchedule().findByCourse("CE323").orElseThrow();

        assertEquals(exam.getCourse().getStudentIds(), ViewSupport.studentIdsIn(exam, "M302"));
    }

    @Test
    void courseViewShowsTheClassroomOfEachStudentOfASplitExam() {
        Course mixed = new Course("MIX", List.of("S5", "S1", "S4", "S2", "S3"));
        ExamAssignment exam = new ExamAssignment(mixed, period.getTimeSlot(0, 0),
                List.of(new Classroom("A", 3), new Classroom("B", 3)), false);

        assertEquals(List.of("S1  ·  A", "S2  ·  A", "S3  ·  A", "S4  ·  B", "S5  ·  B"),
                CourseView.studentLines(new CourseView.Row(mixed, exam)));
    }

    @Test
    void courseViewListsTheStudentsInOrderWithoutRoomsIfNotSplitOrNotPlaced() {
        Course mixed = new Course("MIX", List.of("S10", "S9", "S1"));
        ExamAssignment exam = new ExamAssignment(mixed, period.getTimeSlot(0, 0), List.of(c104), false);

        assertEquals(List.of("S1", "S9", "S10"), CourseView.studentLines(new CourseView.Row(mixed, exam)));
        assertEquals(List.of("S1", "S9", "S10"), CourseView.studentLines(new CourseView.Row(mixed, null)));
    }

    @Test
    void roomWithoutExamsHasNoRows() {
        assertEquals(List.of(), ClassroomView.rows(result().getSchedule(), "E101"));
    }

    @Test
    void courseViewShowsPlacedCoursesByTimeAndThenTheOnesNotPlaced() {
        List<CourseView.Row> rows = CourseView.rows(result(), null);

        assertEquals(List.of("SE302", "MATH153", "CE323", "HIST101"),
                rows.stream().map(r -> r.course().getCode()).toList());
        assertNull(rows.get(3).exam());
    }

    @Test
    void courseViewCanShowOneCourse() {
        List<CourseView.Row> rows = CourseView.rows(result(), "MATH153");

        assertEquals(1, rows.size());
        assertEquals("C104", ViewSupport.rooms(rows.get(0).exam()));
    }

    @Test
    void roomTextsWithMarks() {
        I18n.use(I18n.ENGLISH);
        ScheduleResult result = result();
        assertEquals("M302 + M303  (split)", ViewSupport.roomsWithMarks(result.getSchedule().findByCourse("SE302").orElseThrow()));
        assertEquals("C104  (manual)", ViewSupport.roomsWithMarks(result.getSchedule().findByCourse("MATH153").orElseThrow()));
    }

    private static Course course(String code, int students) {
        List<String> ids = new ArrayList<>();
        for (int i = 1; i <= students; i++) {
            ids.add(code + "_" + i);
        }
        return new Course(code, ids);
    }
}
