package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.io.ClassroomReader;
import edu.ieu.se302.examscheduler.io.CourseStudentReader;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import edu.ieu.se302.examscheduler.scheduler.GreedyScheduler;
import edu.ieu.se302.examscheduler.scheduler.NoSolutionAdvisor;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs the scheduler without the user interface and prints the schedule to the console.
 * <p>
 * Usage: ConsoleDemo [classroomFile] [courseFile] [manualCourseCode] [days]<br>
 * Without arguments it uses the sample files of the project, an exam period of
 * 10 days x 4 slots starting on 9 November 2026, and one manual exam for CourseCode_05
 * on 10 November 2026, 09:30-12:30.
 */
public final class ConsoleDemo {

    private ConsoleDemo() {
    }

    public static void main(String[] args) throws Exception {
        Path classroomFile = Path.of(args.length > 0 ? args[0]
                : "src/test/resources/sample/sampleData_AllClassroomsAndTheirCapacities.csv");
        Path courseFile = Path.of(args.length > 1 ? args[1]
                : "src/test/resources/sample/sampleData_AllAttendanceLists.csv");
        String manualCode = args.length > 2 ? args[2] : "CourseCode_05";
        // every pair of the 20 sample courses shares students, so 10 days are needed (5 days place only 10)
        int days = args.length > 3 ? Integer.parseInt(args[3]) : 10;

        List<Classroom> classrooms = new ClassroomReader().read(classroomFile);
        List<Course> courses = new CourseStudentReader().read(courseFile);
        ExamPeriod period = new ExamPeriod(LocalDate.of(2026, 11, 9), days, List.of(
                new SlotHours(LocalTime.of(9, 0), LocalTime.of(11, 0)),
                new SlotHours(LocalTime.of(11, 30), LocalTime.of(13, 30)),
                new SlotHours(LocalTime.of(14, 0), LocalTime.of(16, 0)),
                new SlotHours(LocalTime.of(16, 30), LocalTime.of(18, 30))));

        List<ExamAssignment> manual = new ArrayList<>();
        for (Course course : courses) {
            if (course.getCode().equals(manualCode)) {
                TimeSlot longExam = new TimeSlot(LocalDate.of(2026, 11, 10), 1, 0,
                        LocalTime.of(9, 30), LocalTime.of(12, 30));
                manual.add(new ExamAssignment(course, longExam, List.of(classrooms.getFirst()), true));
            }
        }

        long start = System.nanoTime();
        ScheduleResult result = new GreedyScheduler().schedule(courses, classrooms, period, manual);
        long millis = (System.nanoTime() - start) / 1_000_000;

        System.out.println(classrooms.size() + " classrooms, " + courses.size() + " courses, " + period);
        System.out.println();
        for (ExamAssignment exam : result.getSchedule().getAssignments()) {
            System.out.println(exam + (exam.isEnteredByUser() ? "   (manual)" : ""));
        }
        System.out.println();
        if (result.isComplete()) {
            System.out.println("All " + courses.size() + " courses are placed (" + millis + " ms).");
        } else {
            NoSolutionAdvisor.Advice advice = new NoSolutionAdvisor()
                    .advise(result, courses, classrooms, period, manual);
            System.out.println(advice.message());
        }
    }
}
