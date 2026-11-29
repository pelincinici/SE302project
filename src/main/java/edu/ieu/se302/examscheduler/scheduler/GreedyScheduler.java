package edu.ieu.se302.examscheduler.scheduler;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.TimeSlot;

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
 */
public class GreedyScheduler {

    private static final int MAX_EXAMS_PER_DAY = 2;

    /**
     * Makes a schedule.
     *
     * @param courses     all courses read from the file
     * @param classrooms  all classrooms read from the file
     * @param period      the exam period
     * @param manualExams exams entered by the user; may be empty
     */
    public ScheduleResult schedule(List<Course> courses, List<Classroom> classrooms, ExamPeriod period,
                                   List<ExamAssignment> manualExams) {
        Schedule schedule = new Schedule(period);
        Map<String, List<TimeSlot>> examsOfStudent = new HashMap<>();

        // 1) manual exams first, they are fixed
        Set<String> fixed = new HashSet<>();
        for (ExamAssignment exam : manualExams) {
            schedule.add(exam);
            fixed.add(exam.getCourse().getCode());
            remember(exam.getCourse(), exam.getTimeSlot(), examsOfStudent);
        }

        // 2) and 3) conflicts and order
        Map<String, Integer> conflicts = countConflicts(courses);
        List<Course> toPlace = new ArrayList<>();
        for (Course course : courses) {
            if (!fixed.contains(course.getCode())) {
                toPlace.add(course);
            }
        }
        toPlace.sort(Comparator
                .comparing((Course c) -> conflicts.getOrDefault(c.getCode(), 0)).reversed()
                .thenComparing(Comparator.comparingInt(Course::getStudentCount).reversed())
                .thenComparing(Course::getCode));

        // 4) try the slots
        List<TimeSlot> slots = period.getAllTimeSlots();
        List<Course> unplaced = new ArrayList<>();
        for (Course course : toPlace) {
            boolean placed = false;
            for (TimeSlot slot : slots) {
                if (!studentsCanTake(course, slot, examsOfStudent)) {
                    continue;
                }
                List<Classroom> rooms = chooseRooms(course.getStudentCount(), freeRooms(classrooms, slot, schedule));
                if (rooms == null) {
                    continue;
                }
                schedule.add(new ExamAssignment(course, slot, rooms, false));
                remember(course, slot, examsOfStudent);
                placed = true;
                break;
            }
            // 5) no slot worked
            if (!placed) {
                unplaced.add(course);
            }
        }
        return new ScheduleResult(schedule, unplaced);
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

    private static void remember(Course course, TimeSlot slot, Map<String, List<TimeSlot>> examsOfStudent) {
        for (String id : course.getStudentIds()) {
            examsOfStudent.computeIfAbsent(id, k -> new ArrayList<>()).add(slot);
        }
    }

    /** The student rules: no clash, no back-to-back exams, at most 2 exams a day. */
    private static boolean studentsCanTake(Course course, TimeSlot slot, Map<String, List<TimeSlot>> examsOfStudent) {
        for (String id : course.getStudentIds()) {
            List<TimeSlot> taken = examsOfStudent.get(id);
            if (taken == null) {
                continue;
            }
            int sameDay = 0;
            for (TimeSlot other : taken) {
                if (other.overlaps(slot) || other.isNextTo(slot)) {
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
    private static List<Classroom> freeRooms(List<Classroom> classrooms, TimeSlot slot, Schedule schedule) {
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
