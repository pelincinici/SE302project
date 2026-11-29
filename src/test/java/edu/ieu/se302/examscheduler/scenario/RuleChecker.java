package edu.ieu.se302.examscheduler.scenario;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Checks a full exam schedule against all the rules of the project and returns
 * every broken rule as a message. An empty list means the schedule is valid.
 * <ul>
 *   <li>every course has exactly one exam, inside the exam period</li>
 *   <li>the classrooms of an exam have enough seats in total (an exam may be split)</li>
 *   <li>a classroom has only one exam in a slot</li>
 *   <li>a student has no two exams in the same slot</li>
 *   <li>a student has no exams in back-to-back slots of the same day</li>
 *   <li>a student has at most 2 exams a day</li>
 * </ul>
 * The same checker can be used later for the output of the scheduling algorithm.
 */
final class RuleChecker {

    private RuleChecker() {
    }

    static List<String> check(List<Course> courses, List<Classroom> classrooms, int days, int slotsPerDay,
                              List<Scenario.SolutionRow> schedule) {
        List<String> problems = new ArrayList<>();
        Map<String, Course> courseByCode = new HashMap<>();
        courses.forEach(c -> courseByCode.put(c.getCode(), c));
        Map<String, Integer> seats = new HashMap<>();
        classrooms.forEach(r -> seats.put(r.getName(), r.getCapacity()));

        Set<String> placed = new HashSet<>();
        Set<String> roomInSlot = new HashSet<>();
        Map<String, List<int[]>> examsOfStudent = new HashMap<>();

        for (Scenario.SolutionRow row : schedule) {
            Course course = courseByCode.get(row.course());
            if (course == null) {
                problems.add("unknown course " + row.course());
                continue;
            }
            if (!placed.add(row.course())) {
                problems.add(row.course() + " has more than one exam");
            }
            if (row.day() < 0 || row.day() >= days || row.slot() < 0 || row.slot() >= slotsPerDay) {
                problems.add(row.course() + " is outside the exam period: day " + row.day() + " slot " + row.slot());
            }
            int total = 0;
            Set<String> roomsOfExam = new HashSet<>();
            for (String room : row.classrooms()) {
                if (!seats.containsKey(room)) {
                    problems.add(row.course() + " uses unknown classroom " + room);
                    continue;
                }
                if (!roomsOfExam.add(room)) {
                    problems.add(row.course() + " lists classroom " + room + " twice");
                }
                total += seats.get(room);
                if (!roomInSlot.add(room + "@" + row.day() + "/" + row.slot())) {
                    problems.add(room + " has two exams on day " + row.day() + " slot " + row.slot());
                }
            }
            if (total < course.getStudentCount()) {
                problems.add(row.course() + " has " + course.getStudentCount() + " students but only " + total + " seats");
            }
            for (String student : course.getStudentIds()) {
                examsOfStudent.computeIfAbsent(student, s -> new ArrayList<>()).add(new int[]{row.day(), row.slot()});
            }
        }
        for (Course course : courses) {
            if (!placed.contains(course.getCode())) {
                problems.add(course.getCode() + " has no exam");
            }
        }

        for (Map.Entry<String, List<int[]>> entry : examsOfStudent.entrySet()) {
            String student = entry.getKey();
            List<int[]> exams = entry.getValue();
            Map<Integer, Integer> perDay = new HashMap<>();
            for (int i = 0; i < exams.size(); i++) {
                int[] a = exams.get(i);
                perDay.merge(a[0], 1, Integer::sum);
                for (int j = i + 1; j < exams.size(); j++) {
                    int[] b = exams.get(j);
                    if (a[0] == b[0] && a[1] == b[1]) {
                        problems.add(student + " has two exams in day " + a[0] + " slot " + a[1]);
                    } else if (a[0] == b[0] && Math.abs(a[1] - b[1]) == 1) {
                        problems.add(student + " has back-to-back exams on day " + a[0]);
                    }
                }
            }
            perDay.forEach((day, count) -> {
                if (count > 2) {
                    problems.add(student + " has " + count + " exams on day " + day);
                }
            });
        }
        return problems;
    }

    /**
     * Tries every way of putting the courses into slots (only for very small data)
     * and returns true if at least one way keeps all student rules.
     * Classrooms are not checked here.
     */
    static boolean anyValidPlacement(List<Course> courses, int days, int slotsPerDay) {
        int slots = days * slotsPerDay;
        int[] choice = new int[courses.size()];
        long combinations = (long) Math.pow(slots, courses.size());
        if (combinations > 2_000_000) {
            throw new IllegalArgumentException("too big to try every placement");
        }
        for (long n = 0; n < combinations; n++) {
            long rest = n;
            for (int i = 0; i < choice.length; i++) {
                choice[i] = (int) (rest % slots);
                rest /= slots;
            }
            if (studentsAreHappy(courses, choice, slotsPerDay)) {
                return true;
            }
        }
        return false;
    }

    private static boolean studentsAreHappy(List<Course> courses, int[] slotOfCourse, int slotsPerDay) {
        Map<String, List<Integer>> slotsOfStudent = new HashMap<>();
        for (int i = 0; i < courses.size(); i++) {
            for (String s : courses.get(i).getStudentIds()) {
                slotsOfStudent.computeIfAbsent(s, k -> new ArrayList<>()).add(slotOfCourse[i]);
            }
        }
        for (List<Integer> list : slotsOfStudent.values()) {
            Map<Integer, Integer> perDay = new HashMap<>();
            for (int i = 0; i < list.size(); i++) {
                int a = list.get(i);
                if (perDay.merge(a / slotsPerDay, 1, Integer::sum) > 2) {
                    return false;
                }
                for (int j = i + 1; j < list.size(); j++) {
                    int b = list.get(j);
                    if (a == b || (a / slotsPerDay == b / slotsPerDay && Math.abs(a - b) == 1)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
