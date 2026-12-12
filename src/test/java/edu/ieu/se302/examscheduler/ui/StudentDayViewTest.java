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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The lines of the Student View and the Day View, without opening a window. */
class StudentDayViewTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 9);
    private final ExamPeriod period = new ExamPeriod(MONDAY, 3, List.of(
            new SlotHours(LocalTime.of(9, 0), LocalTime.of(11, 0)),
            new SlotHours(LocalTime.of(11, 30), LocalTime.of(13, 30)),
            new SlotHours(LocalTime.of(14, 0), LocalTime.of(16, 0))));
    private final Classroom room = new Classroom("M302", 45);
    private final Course se302 = new Course("SE302", List.of("s1", "s2"));
    private final Course ce323 = new Course("CE323", List.of("s1"));
    private final Course math153 = new Course("MATH153", List.of("s1", "s3"));
    private final Course hist101 = new Course("HIST101", List.of("s1"));

    private ScheduleResult result(boolean breakTheRules) {
        Schedule schedule = new Schedule(period);
        schedule.add(new ExamAssignment(se302, period.getTimeSlot(0, 0), List.of(room), false));
        // slot 1 would be back-to-back with slot 0; the program never does this, the test does
        schedule.add(new ExamAssignment(ce323, period.getTimeSlot(0, breakTheRules ? 1 : 2), List.of(room), false));
        schedule.add(new ExamAssignment(math153, period.getTimeSlot(1, 0), List.of(room), false));
        return new ScheduleResult(schedule, List.of(hist101));
    }

    @Test
    void studentSeesTheirExamsByTimeAndTheRulesHold() {
        ScheduleResult result = result(false);
        List<ExamAssignment> exams = result.getSchedule().getByStudent("s1");

        assertEquals(List.of("SE302", "CE323", "MATH153"), exams.stream().map(e -> e.getCourse().getCode()).toList());
        StudentView.Summary summary = StudentView.summarize(exams, result, "s1", period);
        assertEquals(3, summary.exams());
        assertFalse(summary.backToBack());
        assertEquals(2, summary.mostInADay());
        assertEquals(List.of("HIST101"), summary.notPlaced());
    }

    @Test
    void summaryShowsABrokenRule() {
        ScheduleResult result = result(true);
        StudentView.Summary summary = StudentView.summarize(result.getSchedule().getByStudent("s1"), result, "s1", period);
        assertTrue(summary.backToBack());
    }

    @Test
    void studentWithOneExam() {
        ScheduleResult result = result(false);
        StudentView.Summary summary = StudentView.summarize(result.getSchedule().getByStudent("s3"), result, "s3", period);
        assertEquals(1, summary.exams());
        assertEquals(List.of(), summary.notPlaced());
    }

    @Test
    void dayViewListsEveryDayOfThePeriodAndTheExamsOfOneDay() {
        assertEquals(List.of(MONDAY, MONDAY.plusDays(1), MONDAY.plusDays(2)), DayView.days(period));

        List<ExamAssignment> monday = DayView.rows(result(false).getSchedule(), MONDAY);
        assertEquals(List.of("SE302", "CE323"), monday.stream().map(e -> e.getCourse().getCode()).toList());
        assertEquals(List.of(), DayView.rows(result(false).getSchedule(), MONDAY.plusDays(2)));
    }
}
