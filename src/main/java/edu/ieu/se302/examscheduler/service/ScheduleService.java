package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.io.ClassroomReader;
import edu.ieu.se302.examscheduler.io.CourseStudentReader;
import edu.ieu.se302.examscheduler.io.FileFormatException;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.scheduler.NoSolutionAdvisor;
import edu.ieu.se302.examscheduler.scheduler.ScheduleImprover;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Connects the screens with the rest of the program. It keeps the data of the current session:
 * the imported classrooms and courses, the students built from the courses and the exams
 * entered by hand.
 * <p>
 * {@link #importFiles(Path, Path)} reads both files (as in Sequence 1 of the Design Document) and
 * returns a result for each file, so the Import Files window can show it. The data is kept only if
 * both files are correct (FR-1, FR-2, FR-16); if one file is wrong, the data that was imported
 * before stays as it was.
 * <p>
 * {@link #createSchedule()} runs the scheduling algorithm and keeps the result. Until the user
 * sets the exam period, a default period of 5 days x 4 slots from the next Monday is used.
 */
public class ScheduleService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    /** The result of reading one file: either the items or an error message for the user. */
    public record FileCheck<T>(Path file, List<T> items, String error) {

        public FileCheck {
            items = items == null ? List.of() : List.copyOf(items);
        }

        public boolean isOk() {
            return error == null;
        }
    }

    /** The result of reading both input files. */
    public record ImportCheck(FileCheck<Classroom> classrooms, FileCheck<Course> courses) {

        public boolean isOk() {
            return classrooms.isOk() && courses.isOk();
        }

        /** Total number of seats in all classrooms, for example "755 seats". */
        public int totalSeats() {
            return classrooms.items().stream().mapToInt(Classroom::getCapacity).sum();
        }

        /** Number of different students in the course file. */
        public int studentCount() {
            return Student.fromCourses(courses.items()).size();
        }
    }

    /** Slot times used until the user sets the exam period (FR-3). */
    public static final List<SlotHours> DEFAULT_SLOTS = List.of(
            new SlotHours(LocalTime.of(9, 0), LocalTime.of(11, 0)),
            new SlotHours(LocalTime.of(11, 30), LocalTime.of(13, 30)),
            new SlotHours(LocalTime.of(14, 0), LocalTime.of(16, 0)),
            new SlotHours(LocalTime.of(16, 30), LocalTime.of(18, 30)));

    /** Number of days used until the user sets the exam period. */
    public static final int DEFAULT_DAYS = 5;

    private Path classroomFile;
    private Path courseFile;
    private List<Classroom> classrooms = List.of();
    private List<Course> courses = List.of();
    private List<Student> students = List.of();
    private final List<ExamAssignment> manualExams = new ArrayList<>();

    private final ExamPeriod defaultPeriod;
    private ExamPeriod period;
    private ScheduleResult lastResult;
    private NoSolutionAdvisor.Advice lastAdvice;

    public ScheduleService() {
        this(LocalDate.now());
    }

    /** @param today the date used to find the default exam period (the next Monday) */
    public ScheduleService(LocalDate today) {
        this.defaultPeriod = defaultPeriod(today);
    }

    /** The exam period used until the user sets one: 5 days x 4 slots from the next Monday. */
    public static ExamPeriod defaultPeriod(LocalDate today) {
        return new ExamPeriod(today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)), DEFAULT_DAYS, DEFAULT_SLOTS);
    }

    // ---------------------------------------------------------------- import

    /**
     * Reads the classroom file and the course-student file. If both are correct, their data is
     * kept and the students are built from the courses; otherwise nothing changes.
     * The result tells, for each file, how many items were read or what the error is.
     */
    public ImportCheck importFiles(Path classroomFile, Path courseFile) {
        ImportCheck check = check(classroomFile, courseFile);
        if (check.isOk()) {
            use(check);
        }
        return check;
    }

    /** Reads both files and reports the result of each one. Nothing is changed. */
    private static ImportCheck check(Path classroomFile, Path courseFile) {
        FileCheck<Classroom> rooms = read(classroomFile, () -> new ClassroomReader().read(classroomFile));
        FileCheck<Course> list = read(courseFile, () -> new CourseStudentReader().read(courseFile));
        return new ImportCheck(rooms, list);
    }

    /**
     * Keeps the data of a correct check. Exams entered by hand are kept if their course and
     * classrooms are still in the new files; the others are removed.
     */
    private void use(ImportCheck check) {
        this.classroomFile = check.classrooms().file();
        this.courseFile = check.courses().file();
        this.classrooms = check.classrooms().items();
        this.courses = check.courses().items();
        this.students = Student.fromCourses(courses);
        keepManualExamsThatStillFit();
        clearSchedule();
    }

    /**
     * Reads the same two files again, for example after the user changed them in a text editor (FR-9).
     * The new data is used only if both files are correct.
     *
     * @throws IllegalStateException if no files were imported yet
     */
    public ImportCheck reloadFiles() {
        if (!hasFiles()) {
            throw new IllegalStateException("no files were imported yet");
        }
        return importFiles(classroomFile, courseFile);
    }

    public boolean hasFiles() {
        return classroomFile != null && courseFile != null;
    }

    public Path getClassroomFile() {
        return classroomFile;
    }

    public Path getCourseFile() {
        return courseFile;
    }

    public List<Classroom> getClassrooms() {
        return classrooms;
    }

    public List<Course> getCourses() {
        return courses;
    }

    public List<Student> getStudents() {
        return students;
    }

    /** Exams entered by hand (FR-18). The Manual Exams window adds to this list. */
    public List<ExamAssignment> getManualExams() {
        return manualExams;
    }

    /** For example "Imported (10 classrooms, 20 courses, 250 students)", as in the status line of the main window. */
    public String describeFiles() {
        if (!hasFiles()) {
            return "Not imported";
        }
        return "Imported (" + classrooms.size() + " classrooms, " + courses.size() + " courses, " + students.size() + " students)";
    }

    // ---------------------------------------------------------------- exam period and schedule

    /** The exam period set by the user, or the default one if the user has not set it yet. */
    public ExamPeriod getPeriod() {
        return period != null ? period : defaultPeriod;
    }

    public boolean isDefaultPeriod() {
        return period == null;
    }

    /** Sets the exam period (the Exam Period Settings window uses this). The old schedule is cleared. */
    public void setPeriod(ExamPeriod period) {
        this.period = period;
        clearSchedule();
    }

    /** For example "9 November 2026, 5 days x 4 slots (default)". */
    public String describePeriod() {
        ExamPeriod p = getPeriod();
        return p.getStartDate().format(DATE_FORMAT) + ", " + p.getNumberOfDays() + " days x "
                + p.getSlotsPerDay() + " slots" + (isDefaultPeriod() ? " (default)" : "");
    }

    /**
     * Runs the scheduling algorithm with the imported data, the exam period and the exams
     * entered by hand, and keeps the result. {@link ScheduleImprover} runs the greedy algorithm
     * several times (at most about 2 seconds) and keeps the best result. If not every course could be placed, the advice
     * for the user (FR-15) is kept too.
     *
     * @throws IllegalStateException if no files were imported yet
     */
    public ScheduleResult createSchedule() {
        if (!hasFiles()) {
            throw new IllegalStateException("Import the classroom file and the course file first.");
        }
        ExamPeriod used = getPeriod();
        lastResult = new ScheduleImprover().schedule(courses, classrooms, used, manualExams);
        lastAdvice = lastResult.isComplete() ? null
                : new NoSolutionAdvisor().advise(lastResult, courses, classrooms, used, manualExams);
        return lastResult;
    }

    /** The last schedule that was created, or null if there is none (or the data changed since). */
    public ScheduleResult getLastResult() {
        return lastResult;
    }

    /** What to do when the last schedule is not complete; empty if every course was placed. */
    public Optional<NoSolutionAdvisor.Advice> getLastAdvice() {
        return Optional.ofNullable(lastAdvice);
    }

    private void clearSchedule() {
        lastResult = null;
        lastAdvice = null;
    }

    // ---------------------------------------------------------------- helpers

    private interface FileRead<T> {
        List<T> read() throws IOException, FileFormatException;
    }

    private static <T> FileCheck<T> read(Path file, FileRead<T> reader) {
        if (file == null) {
            return new FileCheck<>(null, List.of(), "No file selected.");
        }
        String name = file.getFileName().toString();
        try {
            return new FileCheck<>(file, reader.read(), null);
        } catch (FileFormatException e) {
            return new FileCheck<>(file, List.of(), e.getMessage());
        } catch (NoSuchFileException e) {
            return new FileCheck<>(file, List.of(), name + ": file not found");
        } catch (IOException e) {
            return new FileCheck<>(file, List.of(), name + ": the file cannot be read (" + e.getMessage() + ")");
        }
    }

    private void keepManualExamsThatStillFit() {
        Map<String, Course> courseByCode = new HashMap<>();
        courses.forEach(c -> courseByCode.put(c.getCode(), c));
        Map<String, Classroom> roomByName = new HashMap<>();
        classrooms.forEach(r -> roomByName.put(r.getName(), r));

        List<ExamAssignment> kept = new ArrayList<>();
        for (ExamAssignment exam : manualExams) {
            Course course = courseByCode.get(exam.getCourse().getCode());
            List<Classroom> rooms = new ArrayList<>();
            for (Classroom room : exam.getClassrooms()) {
                Classroom now = roomByName.get(room.getName());
                if (now != null) {
                    rooms.add(now);
                }
            }
            if (course != null && rooms.size() == exam.getClassrooms().size()) {
                kept.add(new ExamAssignment(course, exam.getTimeSlot(), rooms, true));
            }
        }
        manualExams.clear();
        manualExams.addAll(kept);
    }
}
