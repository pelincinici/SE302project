package edu.ieu.se302.examscheduler.scheduler;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Tells the user what to do when the scheduler could not place every course (FR-15).
 * <p>
 * The two student rules (no back-to-back exams, at most 2 exams a day) are never relaxed.
 * Instead the advisor
 * <ol>
 *   <li>finds the courses that can never be placed because they have more students than all
 *       classrooms together; more days do not help them, only more or bigger classrooms;</li>
 *   <li>runs the scheduler again with 1, 2, 3 ... more days (at most {@link #MAX_EXTRA_DAYS})
 *       and gives the smallest number of days that places all the other courses;</li>
 *   <li>if even that does not help, it suggests more slots per day or more classrooms.</li>
 * </ol>
 * Each extra run is one greedy run (courses x slots checks), so the advice is ready quickly (NFR-3).
 */
public final class NoSolutionAdvisor {

    /** The advisor tries at most this many extra days. */
    public static final int MAX_EXTRA_DAYS = 30;

    /**
     * The advice for the user.
     *
     * @param unplaced      courses the scheduler could not place
     * @param tooBig        courses with more students than all classrooms together
     * @param suggestedDays the smallest number of days that places every course that is not too big;
     *                      0 if no such number was found (or nothing was missing)
     * @param message       the text shown to the user
     */
    public record Advice(List<Course> unplaced, List<Course> tooBig, int suggestedDays, String message) {

        public Advice {
            unplaced = List.copyOf(unplaced);
            tooBig = List.copyOf(tooBig);
        }

        /** True if a longer exam period was found that places every course that is not too big. */
        public boolean hasSuggestedDays() {
            return suggestedDays > 0;
        }
    }

    private final GreedyScheduler scheduler = new GreedyScheduler();

    /**
     * Gives advice for a result of the scheduler.
     *
     * @param result      what the scheduler returned for these courses, classrooms and period
     * @param courses     all courses
     * @param classrooms  all classrooms
     * @param period      the exam period that was used
     * @param manualExams the exams entered by hand that were used
     */
    public Advice advise(ScheduleResult result, List<Course> courses, List<Classroom> classrooms,
                         ExamPeriod period, List<ExamAssignment> manualExams) {
        if (result.isComplete()) {
            return new Advice(List.of(), List.of(), 0, "All " + courses.size() + " courses are placed.");
        }
        int allSeats = classrooms.stream().mapToInt(Classroom::getCapacity).sum();
        List<Course> tooBig = new ArrayList<>();
        for (Course course : result.getUnplacedCourses()) {
            if (course.getStudentCount() > allSeats) {
                tooBig.add(course);
            }
        }

        // try a longer period with the courses that can fit at all
        List<Course> canFit = new ArrayList<>(courses);
        canFit.removeAll(tooBig);
        int suggestedDays = 0;
        boolean othersUnplaced = result.getUnplacedCourses().size() > tooBig.size();
        if (othersUnplaced) {
            for (int extra = 1; extra <= MAX_EXTRA_DAYS; extra++) {
                ExamPeriod longer = new ExamPeriod(period.getStartDate(), period.getNumberOfDays() + extra,
                        period.getSlotHours());
                if (scheduler.schedule(canFit, classrooms, longer, manualExams).isComplete()) {
                    suggestedDays = longer.getNumberOfDays();
                    break;
                }
            }
        }
        String message = message(result.getUnplacedCourses(), courses.size(), tooBig, allSeats,
                othersUnplaced, suggestedDays, period);
        return new Advice(result.getUnplacedCourses(), tooBig, suggestedDays, message);
    }

    private static String message(List<Course> unplaced, int courseCount, List<Course> tooBig, int allSeats,
                                  boolean othersUnplaced, int suggestedDays, ExamPeriod period) {
        StringBuilder text = new StringBuilder();
        // first two lines as in Sequence 2 of the Design Document
        text.append("No solution for ").append(unplaced.size()).append(unplaced.size() == 1 ? " course" : " courses")
                .append(" (of ").append(courseCount).append("): ").append(codes(unplaced)).append(".\n")
                .append("Add days or slots and try again.\n");
        for (Course course : tooBig) {
            text.append("\n").append(course.getCode()).append(" has ").append(course.getStudentCount())
                    .append(" students, but all classrooms together have only ").append(allSeats)
                    .append(" seats. More days do not help; add classrooms or bigger classrooms.");
        }
        if (othersUnplaced) {
            text.append("\n");
            if (suggestedDays > 0) {
                int extra = suggestedDays - period.getNumberOfDays();
                text.append("With ").append(suggestedDays).append(" exam days (").append(extra)
                        .append(extra == 1 ? " more day" : " more days").append(") ")
                        .append(tooBig.isEmpty() ? "every course" : "every other course")
                        .append(" can be placed. Change the exam period and create the schedule again.");
            } else {
                text.append("Even with ").append(MAX_EXTRA_DAYS)
                        .append(" more days not every course can be placed. Add slots to each day or add classrooms.");
            }
        }
        text.append("\n\nThe rules are never relaxed: no exams in back-to-back slots and at most 2 exams a day.");
        return text.toString();
    }

    private static String codes(List<Course> courses) {
        return courses.stream().map(Course::getCode).collect(Collectors.joining(", "));
    }
}
