package edu.ieu.se302.examscheduler.io;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;
import edu.ieu.se302.examscheduler.service.ScheduleService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleCsvExporterTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 9);

    @TempDir
    Path folder;

    private final ScheduleCsvExporter exporter = new ScheduleCsvExporter();

    /** The two example lines of section 7.4 of the Design Document. */
    private Schedule designDocumentExample() {
        ExamPeriod period = new ExamPeriod(MONDAY, 5, List.of(
                new SlotHours(LocalTime.of(9, 0), LocalTime.of(11, 0)),
                new SlotHours(LocalTime.of(11, 30), LocalTime.of(13, 30))));
        Schedule schedule = new Schedule(period);
        schedule.add(new ExamAssignment(course("CE215", 95),
                new TimeSlot(MONDAY.plusDays(1), 1, 0, LocalTime.of(9, 30), LocalTime.of(12, 30)),
                List.of(new Classroom("C104", 120)), true));
        schedule.add(new ExamAssignment(course("SE302", 52), period.getTimeSlot(0, 0),
                List.of(new Classroom("M302", 45), new Classroom("M303", 45)), false));
        return schedule;
    }

    @Test
    void linesAreTheSameAsInTheDesignDocument() {
        assertEquals(List.of(
                "Course;Students;Date;Day;Start;End;Classrooms;Manual",
                "SE302;52;2026-11-09;Monday;09:00;11:00;M302+M303;no",
                "CE215;95;2026-11-10;Tuesday;09:30;12:30;C104;yes"), exporter.lines(designDocumentExample()));
    }

    @Test
    void fileStartsWithBomAndUsesWindowsLineEndings() throws Exception {
        Path file = folder.resolve("schedule.csv");
        exporter.write(designDocumentExample(), file);

        byte[] bytes = Files.readAllBytes(file);
        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);
        String text = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(text.contains("M302+M303;no\r\nCE215"));
        assertTrue(text.endsWith("\r\n"));
    }

    @Test
    void existingFileIsReplaced() throws Exception {
        Path file = folder.resolve("schedule.csv");
        Files.writeString(file, "old text that is longer than the new file ".repeat(100));
        exporter.write(designDocumentExample(), file);

        assertEquals(3, Files.readAllLines(file, StandardCharsets.UTF_8).size());
    }

    @Test
    void exportedSampleScheduleCanBeReadBackLineByLine() throws Exception {
        ScheduleService service = new ScheduleService(MONDAY);
        service.importFiles(resource("sample/sampleData_AllClassroomsAndTheirCapacities.csv"),
                resource("sample/sampleData_AllAttendanceLists.csv"));
        service.setPeriod(new ExamPeriod(MONDAY, 10, ScheduleService.DEFAULT_SLOTS));
        ScheduleResult result = service.createSchedule();

        Path file = folder.resolve("sample.csv");
        exporter.write(result.getSchedule(), file);
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);

        assertEquals(21, lines.size()); // title + 20 exams
        for (String line : lines.subList(1, lines.size())) {
            String[] parts = line.split(";", -1);
            assertEquals(8, parts.length, line);
            ExamAssignment exam = result.getSchedule().findByCourse(parts[0]).orElseThrow();
            assertEquals(exam.getTimeSlot().getDate(), LocalDate.parse(parts[2]));
            assertEquals(exam.getTimeSlot().getStart(), LocalTime.parse(parts[4]));
            assertEquals(String.valueOf(exam.getCourse().getStudentCount()), parts[1]);
        }
    }

    private static Course course(String code, int students) {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < students; i++) {
            ids.add(code + "_" + i);
        }
        return new Course(code, ids);
    }

    private static Path resource(String name) throws Exception {
        return Path.of(ScheduleCsvExporterTest.class.getResource("/" + name).toURI());
    }
}
