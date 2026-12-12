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
import java.util.Set;

/**
 * Version 1 of the scheduling algorithm (greedy, no backtracking).
 * <ol>
 *   <li>Put the exams entered by the user into the schedule first; they never move (FR-18).</li>
 *   <li>Find which courses share students (conflicts).</li>
 *   <li>Sort the other courses: most conflicts first, then most students first.</li>
 *   <li>For each course try the time slots in order and take the first one where
 *       <ul>
 *         <li>no student of the course has an exam at the same time or in the slot right
 *             before or after it on the same day, and</li>
 *         <li>no student of the course already has 2 exams that day, and</li>
 *         <li>the free classrooms of that slot have enough seats. One classroom is used if
 *             one is big enough, otherwise the exam is split over several (FR-14).</li>
 *       </ul></li>
 *   <li>If no slot works, the course is reported as not placed (FR-15).</li>
 * </ol>
 * Every course is tried at most once in every slot, so the work is at most
 * (courses x slots) checks and the algorithm always finishes quickly (NFR-3).
 * <p>
 * The program uses {@link ScheduleImprover}, which runs this algorithm several times with
 * different course orders and keeps the best result.
 */
public class GreedyScheduler {

    private static final int MAX_EXAMS_PER_DAY = 2;

    /**
     * Makes a schedule (version 1: the order above, the first slot that keeps the rules).
     *
     * @param courses     all courses read from the file
     * @param classrooms  all classrooms read from the file
     * @param period      the exam period
     * @param manualExams exams entered by the user; may be empty
     */
    public ScheduleResult schedule(List<Course> courses, List<Classroom> classrooms, ExamPeriod period,
                                   List<ExamAssignment> manualExams) {
        return scheduleInOrder(defaultOrder(courses), classrooms, period, manualExams, false);
    }

    /** Step 3: most conflicts first, then most students first, then by course code. */
    static List<Course> defaultOrder(List<Course> courses) {
        Map<String, Integer> conflicts = countConflicts(courses);
        List<Course> order = new ArrayList<>(courses);
        order.sort(Comparator
                .comparing((Course c) -> conflicts.getOrDefault(c.getCode(), 0)).reversed()
                .thenComparing(Comparator.comparingInt(Course::getStudentCount).reversed())
                .thenComparing(Course::getCode));
        return order;
    }

    /**
     * Places the courses in the given order (the improvement in {@link ScheduleImprover} tries
     * several orders). Steps 1, 4 and 5 are the same as in version 1.
     *
     * @param evenDays if false, a course gets the first slot that keeps the rules; if true, it gets
     *                 a slot on the day that has the fewest exams so far (NFR-5)
     */
    ScheduleResult scheduleInOrder(List<Course> order, List<Classroom> classrooms, ExamPeriod period,
                                   List<ExamAssignment> manualExams, boolean evenDays) {
        Schedule schedule = new Schedule(period);
        Map<String, List<TimeSlot>> examsOfStudent = new HashMap<>();
        int[] examsOfDay = new int[period.getNumberOfDays()];

        // 1) manual exams first, they are fixed
        Set<String> fixed = new HashSet<>();
        for (ExamAssignment exam : manualExams) {
            schedule.add(exam);
            fixed.add(exam.getCourse().getCode());
            remember(exam.getCourse(), exam.getTimeSlot(), examsOfStudent);
            countDay(exam.getTimeSlot(), period, examsOfDay);
        }

        // 4) try the slots
        List<TimeSlot> slots = period.getAllTimeSlots();
        List<Course> unplaced = new ArrayList<>();
        for (Course course : order) {
            if (fixed.contains(course.getCode())) {
                continue;
            }
            if (!placeOne(course, slots, classrooms, schedule, examsOfStudent, examsOfDay, evenDays)) {
                // 5) no slot worked
                unplaced.add(course);
            }
        }
        return new ScheduleResult(schedule, unplaced);
    }

    /**
     * Step 4 for one course: finds a slot and classrooms that keep the rules and adds the exam.
     * Returns false if no slot works.
     */
    static boolean placeOne(Course course, List<TimeSlot> slots, List<Classroom> classrooms, Schedule schedule,
                            Map<String, List<TimeSlot>> examsOfStudent, int[] examsOfDay, boolean evenDays) {
        ExamPeriod period = schedule.getPeriod();
        ExamAssignment best = null;
        for (TimeSlot slot : slots) {
            if (best != null && examsOfDay[slot.getDayIndex()] >= examsOfDay[best.getTimeSlot().getDayIndex()]) {
                continue; // this slot cannot be better than the one already found
            }
            if (!studentsCanTake(course, slot, period, examsOfStudent)) {
                continue;
            }
            List<Classroom> rooms = chooseRooms(course.getStudentCount(), freeRooms(classrooms, slot, schedule));
            if (rooms == null) {
                continue;
            }
            best = new ExamAssignment(course, slot, rooms, false);
            if (!evenDays) {
                break;
            }
        }
        if (best == null) {
            return false;
        }
        schedule.add(best);
        remember(course, best.getTimeSlot(), examsOfStudent);
        examsOfDay[best.getTimeSlot().getDayIndex()]++;
        return true;
    }

    static void countDay(TimeSlot slot, ExamPeriod period, int[] examsOfDay) {
        int day = (int) ChronoUnit.DAYS.between(period.getStartDate(), slot.getDate());
        if (day >= 0 && day < examsOfDay.length) {
            examsOfDay[day]++;
        }
    }

    /** For every course, the number of other courses that share at least one student with it. */
    static Map<String, Integer> countConflicts(List<Course> courses) {
        Map<String, Set<String>> coursesOfStudent = new HashMap<>();
        for (Course course : courses) {
            for (String id : course.getStudentIds()) {
                coursesOfStudent.computeIfAbsent(id, k -> new HashSet<>()).add(course.getCode());
            }
        }
        Map<String, Set<String>> neighbours = new HashMap<>();
        for (Set<String> together : coursesOfStudent.values()) {
            for (String code : together) {
                Set<String> set = neighbours.computeIfAbsent(code, k -> new HashSet<>());
                set.addAll(together);
                set.remove(code);
            }
        }
        Map<String, Integer> result = new HashMap<>();
        neighbours.forEach((code, set) -> result.put(code, set.size()));
        return result;
    }

    static void remember(Course course, TimeSlot slot, Map<String, List<TimeSlot>> examsOfStudent) {
        for (String id : course.getStudentIds()) {
            examsOfStudent.computeIfAbsent(id, k -> new ArrayList<>()).add(slot);
        }
    }

    /**
     * The student rules: no clash, no back-to-back exams, at most 2 exams a day.
     * "Back-to-back" is checked with the times, in the same way as {@link ScheduleValidator}, so it
     * also works for an exam entered by hand with its own times (for example 09:30–12:30).
     */
    static boolean studentsCanTake(Course course, TimeSlot slot, ExamPeriod period,
                                   Map<String, List<TimeSlot>> examsOfStudent) {
        for (String id : course.getStudentIds()) {
            List<TimeSlot> taken = examsOfStudent.get(id);
            if (taken == null) {
                continue;
            }
            int sameDay = 0;
            for (TimeSlot other : taken) {
                if (other.overlaps(slot) || ScheduleValidator.areBackToBack(other, slot, period)) {
                    return false;
                }
                if (other.isSameDay(slot)) {
                    sameDay++;
                }
            }
            if (sameDay >= MAX_EXAMS_PER_DAY) {
                return false;
            }
        }
        return true;
    }

    /** Classrooms that have no exam at a time that overlaps the slot. */
    static List<Classroom> freeRooms(List<Classroom> classrooms, TimeSlot slot, Schedule schedule) {
        List<Classroom> free = new ArrayList<>();
        for (Classroom room : classrooms) {
            boolean busy = schedule.getByClassroom(room.getName()).stream()
                    .anyMatch(exam -> exam.getTimeSlot().overlaps(slot));
            if (!busy) {
                free.add(room);
            }
        }
        return free;
    }

    /**
     * The smallest free classroom that is big enough; if there is none, the biggest
     * free classrooms one after another until there are enough seats.
     * Returns null if all free classrooms together are not enough.
     */
    static List<Classroom> chooseRooms(int students, List<Classroom> free) {
        Classroom best = null;
        for (Classroom room : free) {
            if (room.getCapacity() >= students && (best == null || room.getCapacity() < best.getCapacity())) {
                best = room;
            }
        }
        if (best != null) {
            return List.of(best);
        }
        List<Classroom> biggestFirst = new ArrayList<>(free);
        biggestFirst.sort(Comparator.comparingInt(Classroom::getCapacity).reversed());
        List<Classroom> chosen = new ArrayList<>();
        int seats = 0;
        for (Classroom room : biggestFirst) {
            chosen.add(room);
            seats += room.getCapacity();
            if (seats >= students) {
                return chosen;
            }
        }
        return null;
    }
}
