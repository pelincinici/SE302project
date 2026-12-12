package edu.ieu.se302.examscheduler.scheduler;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.TimeSlot;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Checks a finished schedule on its own, without trusting the scheduler.
 * It returns every broken rule as a message; an empty list means the schedule is valid.
 * <ul>
 *   <li>every exam is inside the exam period: a normal exam is on one of the slots of the
 *       period, an exam entered by hand (FR-18) is on one of the days of the period</li>
 *   <li>every classroom of an exam exists, and the classrooms of an exam together have a seat
 *       for every student; this also covers exams split over several classrooms (FR-14)</li>
 *   <li>a classroom has only one exam at a time</li>
 *   <li>a student has no two exams at the same time</li>
 *   <li>a student has no exams in back-to-back slots of the same day (FR-11)</li>
 *   <li>a student has at most 2 exams a day (FR-12)</li>
 * </ul>
 * Exams entered by hand are checked with the same rules as the others.
 * <p>
 * "Back-to-back" is decided from the clock times, not from the slot numbers: two exams on the
 * same day are back-to-back if no normal slot of the period fits between them. For normal
 * slots this is the same as "slot n and slot n+1"; for an exam entered by hand with its own
 * times (for example 09:30-12:30) it still gives a clear answer. The last slot of a day and
 * the first slot of the next day are never back-to-back.
 */
public final class ScheduleValidator {

    public static final int MAX_EXAMS_PER_DAY = 2;

    /**
     * Checks the result of the scheduler: the schedule itself, and that every course is
     * either in the schedule or in the list of unplaced courses (but not in both).
     */
    public List<String> validate(ScheduleResult result, List<Course> courses, List<Classroom> classrooms) {
        List<String> problems = validate(result.getSchedule(), classrooms);
        Set<String> unplaced = new HashSet<>();
        for (Course course : result.getUnplacedCourses()) {
            unplaced.add(course.getCode());
        }
        for (Course course : courses) {
            boolean inSchedule = result.getSchedule().findByCourse(course.getCode()).isPresent();
            boolean inUnplaced = unplaced.contains(course.getCode());
            if (!inSchedule && !inUnplaced) {
                problems.add(course.getCode() + " has no exam and is not in the list of unplaced courses");
            }
            if (inSchedule && inUnplaced) {
                problems.add(course.getCode() + " has an exam but is also in the list of unplaced courses");
            }
        }
        return problems;
    }

    /** Checks all rules on one schedule. */
    public List<String> validate(Schedule schedule, List<Classroom> classrooms) {
        List<String> problems = new ArrayList<>();
        ExamPeriod period = schedule.getPeriod();
        List<ExamAssignment> exams = schedule.getAssignments();

        Map<String, Classroom> roomByName = new HashMap<>();
        for (Classroom room : classrooms) {
            roomByName.put(room.getName(), room);
        }
        Set<TimeSlot> slotsOfPeriod = new HashSet<>(period.getAllTimeSlots());

        // rules for each exam alone
        for (ExamAssignment exam : exams) {
            String code = exam.getCourse().getCode();
            TimeSlot slot = exam.getTimeSlot();
            if (exam.isEnteredByUser()) {
                if (!isInPeriod(slot.getDate(), period)) {
                    problems.add(code + " (entered by hand) is on " + slot.getDate()
                            + ", which is not in the exam period");
                }
            } else if (!slotsOfPeriod.contains(slot)) {
                problems.add(code + " is at " + slot + ", which is not a slot of the exam period");
            }
            int seats = 0;
            for (Classroom room : exam.getClassrooms()) {
                Classroom known = roomByName.get(room.getName());
                if (known == null) {
                    problems.add(code + " uses classroom " + room.getName() + ", which is not in the classroom list");
                } else {
                    seats += known.getCapacity();
                }
            }
            if (seats < exam.getCourse().getStudentCount()) {
                problems.add(code + " has " + exam.getCourse().getStudentCount() + " students but only "
                        + seats + " seats");
            }
        }

        // a classroom has one exam at a time
        for (int i = 0; i < exams.size(); i++) {
            for (int j = i + 1; j < exams.size(); j++) {
                ExamAssignment a = exams.get(i);
                ExamAssignment b = exams.get(j);
                if (!a.getTimeSlot().overlaps(b.getTimeSlot())) {
                    continue;
                }
                for (Classroom room : a.getClassrooms()) {
                    if (b.usesClassroom(room.getName())) {
                        problems.add(room.getName() + " has two exams at the same time: "
                                + a.getCourse().getCode() + " and " + b.getCourse().getCode());
                    }
                }
            }
        }

        // student rules
        Map<String, List<ExamAssignment>> examsOfStudent = new HashMap<>();
        for (ExamAssignment exam : exams) {
            for (String id : exam.getCourse().getStudentIds()) {
                examsOfStudent.computeIfAbsent(id, k -> new ArrayList<>()).add(exam);
            }
        }
        List<String> students = new ArrayList<>(examsOfStudent.keySet());
        students.sort(null);
        for (String student : students) {
            checkStudent(student, examsOfStudent.get(student), period, problems);
        }
        return problems;
    }

    private static void checkStudent(String student, List<ExamAssignment> exams, ExamPeriod period,
                                     List<String> problems) {
        Map<LocalDate, Integer> perDay = new HashMap<>();
        for (int i = 0; i < exams.size(); i++) {
            ExamAssignment a = exams.get(i);
            perDay.merge(a.getTimeSlot().getDate(), 1, Integer::sum);
            for (int j = i + 1; j < exams.size(); j++) {
                ExamAssignment b = exams.get(j);
                if (a.getTimeSlot().overlaps(b.getTimeSlot())) {
                    problems.add("student " + student + " has two exams at the same time: "
                            + a.getCourse().getCode() + " and " + b.getCourse().getCode());
                } else if (areBackToBack(a.getTimeSlot(), b.getTimeSlot(), period)) {
                    problems.add("student " + student + " has back-to-back exams: "
                            + a.getCourse().getCode() + " and " + b.getCourse().getCode()
                            + " on " + a.getTimeSlot().getDate());
                }
            }
        }
        List<LocalDate> days = new ArrayList<>(perDay.keySet());
        days.sort(null);
        for (LocalDate day : days) {
            int count = perDay.get(day);
            if (count > MAX_EXAMS_PER_DAY) {
                problems.add("student " + student + " has " + count + " exams on " + day
                        + " (at most " + MAX_EXAMS_PER_DAY + " are allowed)");
            }
        }
    }

    /**
     * Two exams on the same day that do not overlap are back-to-back if no normal slot of the
     * period fits completely in the time between them. The scheduler and the Student View use
     * this too.
     */
    public static boolean areBackToBack(TimeSlot a, TimeSlot b, ExamPeriod period) {
        if (!a.isSameDay(b) || a.overlaps(b)) {
            return false;
        }
        TimeSlot first = a.getStart().isBefore(b.getStart()) ? a : b;
        TimeSlot second = first == a ? b : a;
        for (ExamPeriod.SlotHours hours : period.getSlotHours()) {
            boolean fitsBetween = !hours.start().isBefore(first.getEnd()) && !hours.end().isAfter(second.getStart());
            if (fitsBetween) {
                return false;
            }
        }
        return true;
    }

    private static boolean isInPeriod(LocalDate date, ExamPeriod period) {
        return !date.isBefore(period.getStartDate()) && !date.isAfter(period.getEndDate());
    }
}
