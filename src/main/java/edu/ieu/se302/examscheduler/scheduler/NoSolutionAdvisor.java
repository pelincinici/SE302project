package edu.ieu.se302.examscheduler.scheduler;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;

import java.time.LocalTime;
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
 *   <li>if even that does not help, it suggests more slots per day or more classrooms;</li>
 *   <li>runs the scheduler again with the same days and 1, 2, 3 ... more slots a day (at most
 *       {@link #MAX_EXTRA_SLOTS}, never past midnight) and gives the smallest number of slots that
 *       places all the other courses. When every pair of courses shares a student, more slots do not
 *       help (at most 2 exams a day), and the advice says so.</li>
 * </ol>
 * Each extra run is one greedy run (courses x slots checks), so the advice is ready quickly (NFR-3).
 */
public final class NoSolutionAdvisor {

    /** The advisor tries at most this many extra days. */
    public static final int MAX_EXTRA_DAYS = 30;

    /** The advisor tries at most this many extra slots a day (and never past midnight). */
    public static final int MAX_EXTRA_SLOTS = 6;

    /**
     * The advice for the user.
     *
     * @param unplaced           courses the scheduler could not place
     * @param tooBig             courses with more students than all classrooms together
     * @param suggestedDays      the smallest number of days that places every course that is not too big;
     *                           0 if no such number was found (or nothing was missing)
     * @param suggestedSlotHours with the same number of days, the slots of a day (the old ones and the
     *                           fewest new ones after them) that place every course that is not too big;
     *                           empty if no such slots were found (or nothing was missing)
     * @param message            the text shown to the user
     */
    public record Advice(List<Course> unplaced, List<Course> tooBig, int suggestedDays,
                         List<SlotHours> suggestedSlotHours, String message) {

        public Advice {
            unplaced = List.copyOf(unplaced);
            tooBig = List.copyOf(tooBig);
            suggestedSlotHours = List.copyOf(suggestedSlotHours);
        }

        /** True if a longer exam period was found that places every course that is not too big. */
        public boolean hasSuggestedDays() {
            return suggestedDays > 0;
        }

        /** True if more slots a day (same number of days) place every course that is not too big. */
        public boolean hasSuggestedSlots() {
            return !suggestedSlotHours.isEmpty();
        }

        /** The suggested number of slots a day; 0 if there is no suggestion. */
        public int suggestedSlots() {
            return suggestedSlotHours.size();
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
            return new Advice(List.of(), List.of(), 0, List.of(), "All " + courses.size() + " courses are placed.");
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
        // with the same days, try 1, 2, 3 ... more slots a day
        List<SlotHours> suggestedSlotHours = List.of();
        if (othersUnplaced) {
            for (int extra = 1; extra <= MAX_EXTRA_SLOTS; extra++) {
                List<SlotHours> hours = withMoreSlots(period.getSlotHours(), extra);
                if (hours == null) {
                    break;
                }
                ExamPeriod moreSlots = new ExamPeriod(period.getStartDate(), period.getNumberOfDays(), hours);
                if (scheduler.schedule(canFit, classrooms, moreSlots, manualExams).isComplete()) {
                    suggestedSlotHours = hours;
                    break;
                }
            }
        }
        String message = message(result.getUnplacedCourses(), courses.size(), tooBig, allSeats,
                othersUnplaced, suggestedDays, suggestedSlotHours, period);
        return new Advice(result.getUnplacedCourses(), tooBig, suggestedDays, suggestedSlotHours, message);
    }

    /**
     * The slots of a day with some new slots after the last one. A new slot is as long as the last
     * slot and starts after the same break as between the last two slots (30 minutes if the day
     * has one slot). Returns null if the new slots would go past midnight.
     */
    static List<SlotHours> withMoreSlots(List<SlotHours> hours, int extra) {
        SlotHours last = hours.getLast();
        int length = minutes(last.end()) - minutes(last.start());
        int gap = hours.size() >= 2 ? Math.max(0, minutes(last.start()) - minutes(hours.get(hours.size() - 2).end())) : 30;
        List<SlotHours> result = new ArrayList<>(hours);
        int end = minutes(last.end());
        for (int i = 0; i < extra; i++) {
            int start = end + gap;
            end = start + length;
            if (end > 23 * 60 + 59) {
                return null;
            }
            result.add(new SlotHours(LocalTime.of(start / 60, start % 60), LocalTime.of(end / 60, end % 60)));
        }
        return result;
    }

    private static int minutes(LocalTime time) {
        return time.getHour() * 60 + time.getMinute();
    }

    /** The new slots, for example "18:30-20:30, 21:00-23:00". */
    public static String newSlotsText(List<SlotHours> oldHours, List<SlotHours> newHours) {
        return newHours.subList(oldHours.size(), newHours.size()).stream()
                .map(h -> h.start() + "-" + h.end()).collect(Collectors.joining(", "));
    }

    private static String message(List<Course> unplaced, int courseCount, List<Course> tooBig, int allSeats,
                                  boolean othersUnplaced, int suggestedDays, List<SlotHours> suggestedSlotHours,
                                  ExamPeriod period) {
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
            text.append("\n");
            if (!suggestedSlotHours.isEmpty()) {
                int extra = suggestedSlotHours.size() - period.getSlotsPerDay();
                text.append("Or keep ").append(period.getNumberOfDays()).append(period.getNumberOfDays() == 1 ? " day" : " days")
                        .append(" and add ").append(extra).append(extra == 1 ? " slot" : " slots")
                        .append(" a day (").append(newSlotsText(period.getSlotHours(), suggestedSlotHours)).append("): with ")
                        .append(suggestedSlotHours.size()).append(" slots a day ")
                        .append(tooBig.isEmpty() ? "every course" : "every other course").append(" can be placed.");
            } else {
                text.append("Adding slots to each day does not help here.");
            }
        }
        text.append("\n\nThe rules are never relaxed: no exams in back-to-back slots and at most 2 exams a day.");
        return text.toString();
    }

    private static String codes(List<Course> courses) {
        return courses.stream().map(Course::getCode).collect(Collectors.joining(", "));
    }
}
