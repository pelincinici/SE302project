package edu.ieu.se302.examscheduler.scheduler;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.TimeSlot;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Improves the result of the greedy algorithm (week 6, "Improvement").
 * <p>
 * Version 1 of {@link GreedyScheduler} takes the first slot that keeps the rules and never goes
 * back, so it can leave out courses that could be placed, and it puts most exams at the start of
 * the exam period. This class runs the greedy algorithm several times and keeps the best result:
 * <ol>
 *   <li>version 1 itself, so the result is never worse than version 1;</li>
 *   <li>"fewest choices first": the next course is always the one with the fewest slots left,
 *       and it goes to the day with the fewest exams;</li>
 *   <li>many runs with a slightly changed order: the priority of each course (the number of
 *       courses it shares students with) gets a random extra of 0 to 60 percent, so hard courses
 *       still come early but the order is different in each run.</li>
 * </ol>
 * The best result is the one with the fewest courses left out; if two results leave out the same
 * number of courses, the one that spreads the exams more evenly over the days wins (NFR-5).
 * All runs keep the rules, because they all use the same checks as version 1.
 * <p>
 * The work stops at the time limit (2 seconds by default) or after {@link #MAX_RUNS} runs, so
 * Create Schedule stays well under the 10 seconds of NFR-3. The mixing uses a fixed seed, so the
 * same data gives the same order of runs.
 */
public final class ScheduleImprover {

    /** Default time limit in milliseconds. */
    public static final long DEFAULT_TIME_LIMIT_MS = 2000;

    /** The mixed runs stop after this many runs even if there is time left. */
    public static final int MAX_RUNS = 400;

    private static final long SEED = 302;

    /** The random extra on the priority of a course: up to 60 percent. */
    static final double NOISE = 0.6;

    private final GreedyScheduler greedy = new GreedyScheduler();
    private final long timeLimitMs;

    public ScheduleImprover() {
        this(DEFAULT_TIME_LIMIT_MS);
    }

    /** @param timeLimitMs how long the mixed runs may take, in milliseconds */
    public ScheduleImprover(long timeLimitMs) {
        this.timeLimitMs = timeLimitMs;
    }

    /** Makes a schedule; the parameters are the same as in {@link GreedyScheduler#schedule}. */
    public ScheduleResult schedule(List<Course> courses, List<Classroom> classrooms, ExamPeriod period,
                                   List<ExamAssignment> manualExams) {
        long deadline = System.currentTimeMillis() + timeLimitMs;

        // 1) version 1
        ScheduleResult best = greedy.schedule(courses, classrooms, period, manualExams);
        Map<String, Integer> conflicts = GreedyScheduler.countConflicts(courses);

        // 2) fewest choices first
        ScheduleResult fewest = fewestChoicesFirst(courses, classrooms, period, manualExams, deadline);
        best = better(best, fewest, period);

        // 3) changed orders
        Random random = new Random(SEED);
        for (int run = 0; run < MAX_RUNS && System.currentTimeMillis() < deadline; run++) {
            if (best.isComplete() && spread(best, period) <= 1) {
                break; // cannot be better: every course placed, days differ by at most one exam
            }
            List<Course> order = changedOrder(courses, conflicts, random);
            ScheduleResult next = greedy.scheduleInOrder(order, classrooms, period, manualExams, false);
            best = better(best, next, period);
        }
        return best;
    }

    /**
     * The version 1 order (most conflicts first, then most students), but each course gets a random
     * extra of up to {@link #NOISE} on its priority. Courses with many conflicts still come early,
     * but courses with similar priority change places, and the order is different in each run.
     */
    static List<Course> changedOrder(List<Course> courses, Map<String, Integer> conflicts, Random random) {
        Map<String, Double> priority = new HashMap<>();
        for (Course course : courses) {
            double base = conflicts.getOrDefault(course.getCode(), 0) + course.getStudentCount() / 10000.0;
            priority.put(course.getCode(), base * (1 + NOISE * random.nextDouble()));
        }
        List<Course> order = new ArrayList<>(courses);
        order.sort(Comparator.comparing((Course c) -> priority.get(c.getCode())).reversed()
                .thenComparing(Course::getCode));
        return order;
    }

    /**
     * "Fewest choices first": at every step, counts for each course left how many slots it can still
     * use, and places the course with the fewest on the day with the fewest exams.
     * If the time limit is reached before the end (very big data or a slow computer), the counting
     * stops and the courses left are placed in version 1 order, so the work done so far is not lost.
     */
    ScheduleResult fewestChoicesFirst(List<Course> courses, List<Classroom> classrooms, ExamPeriod period,
                                      List<ExamAssignment> manualExams, long deadline) {
        Set<String> fixed = new HashSet<>();
        manualExams.forEach(e -> fixed.add(e.getCourse().getCode()));
        List<Course> left = new ArrayList<>();
        for (Course course : GreedyScheduler.defaultOrder(courses)) {
            if (!fixed.contains(course.getCode())) {
                left.add(course);
            }
        }

        // place one course, then count the choices of the others again
        Schedule schedule = new Schedule(period);
        Map<String, List<TimeSlot>> examsOfStudent = new HashMap<>();
        int[] examsOfDay = new int[period.getNumberOfDays()];
        for (ExamAssignment exam : manualExams) {
            schedule.add(exam);
            GreedyScheduler.remember(exam.getCourse(), exam.getTimeSlot(), examsOfStudent);
            GreedyScheduler.countDay(exam.getTimeSlot(), period, examsOfDay);
        }
        List<TimeSlot> slots = period.getAllTimeSlots();
        List<Course> unplaced = new ArrayList<>();
        while (!left.isEmpty()) {
            Course next = left.get(0); // after the time limit there is no counting: version 1 order
            if (System.currentTimeMillis() <= deadline) {
                int fewest = Integer.MAX_VALUE;
                for (Course course : left) {
                    int choices = 0;
                    for (TimeSlot slot : slots) {
                        if (GreedyScheduler.studentsCanTake(course, slot, period, examsOfStudent)
                                && GreedyScheduler.chooseRooms(course.getStudentCount(),
                                GreedyScheduler.freeRooms(classrooms, slot, schedule)) != null) {
                            choices++;
                        }
                    }
                    if (choices < fewest) { // the list is in version 1 order, so ties keep that order
                        fewest = choices;
                        next = course;
                    }
                }
            }
            left.remove(next);
            if (!GreedyScheduler.placeOne(next, slots, classrooms, schedule, examsOfStudent, examsOfDay, true)) {
                unplaced.add(next);
            }
        }
        return new ScheduleResult(schedule, unplaced);
    }

    /** The better of two results: fewer courses left out, then more even days. */
    static ScheduleResult better(ScheduleResult a, ScheduleResult b, ExamPeriod period) {
        int leftA = a.getUnplacedCourses().size();
        int leftB = b.getUnplacedCourses().size();
        if (leftA != leftB) {
            return leftB < leftA ? b : a;
        }
        return unevenness(b, period) < unevenness(a, period) ? b : a;
    }

    /** Number of exams on each day of the period. */
    public static int[] examsPerDay(ScheduleResult result, ExamPeriod period) {
        int[] perDay = new int[period.getNumberOfDays()];
        for (ExamAssignment exam : result.getSchedule().getAssignments()) {
            int day = (int) ChronoUnit.DAYS.between(period.getStartDate(), exam.getTimeSlot().getDate());
            if (day >= 0 && day < perDay.length) {
                perDay[day]++;
            }
        }
        return perDay;
    }

    /** Difference between the busiest and the quietest day. */
    static int spread(ScheduleResult result, ExamPeriod period) {
        int[] perDay = examsPerDay(result, period);
        int max = Integer.MIN_VALUE;
        int min = Integer.MAX_VALUE;
        for (int n : perDay) {
            max = Math.max(max, n);
            min = Math.min(min, n);
        }
        return max - min;
    }

    /** Sum of the squares of the exams per day: smaller means the exams are spread more evenly. */
    static long unevenness(ScheduleResult result, ExamPeriod period) {
        long sum = 0;
        for (int n : examsPerDay(result, period)) {
            sum += (long) n * n;
        }
        return sum;
    }
}
