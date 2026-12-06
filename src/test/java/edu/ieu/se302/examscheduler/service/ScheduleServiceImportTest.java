package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import edu.ieu.se302.examscheduler.service.ScheduleService.ImportCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleServiceImportTest {

    @TempDir
    Path folder;

    private final ScheduleService service = new ScheduleService();

    @Test
    void sampleFilesAreImported() throws Exception {
        ImportCheck check = service.importFiles(sample("sampleData_AllClassroomsAndTheirCapacities.csv"),
                sample("sampleData_AllAttendanceLists.csv"));

        assertTrue(check.isOk());
        assertEquals(10, check.classrooms().items().size());
        assertEquals(20, check.courses().items().size());
        assertTrue(service.hasFiles());
        assertEquals(10, service.getClassrooms().size());
        assertEquals(20, service.getCourses().size());
        assertEquals(check.studentCount(), service.getStudents().size());
        assertEquals("Imported (10 classrooms, 20 courses, " + check.studentCount() + " students)", service.describeFiles());
    }

    @Test
    void wrongLineGivesFileNameAndLineNumber() throws Exception {
        Path rooms = write("rooms.csv", "Classroom;Capacity\nM302;45\nM303;4O\n");
        Path courses = write("courses.csv", "SE302\n['S1', 'S2']\n");

        ImportCheck check = service.importFiles(rooms, courses);

        assertFalse(check.isOk());
        assertTrue(check.classrooms().error().startsWith("rooms.csv, line 3:"), check.classrooms().error());
        assertTrue(check.courses().isOk());
        assertFalse(service.hasFiles(), "nothing is kept when a file has an error");
    }

    @Test
    void missingFileGivesShortMessage() throws Exception {
        Path courses = write("courses.csv", "SE302\n['S1']\n");

        ImportCheck check = service.importFiles(folder.resolve("nothere.csv"), courses);

        assertEquals("nothere.csv: file not found", check.classrooms().error());
    }

    @Test
    void noFileSelectedIsAnError() {
        ImportCheck check = service.importFiles(null, null);

        assertEquals("No file selected.", check.classrooms().error());
        assertEquals("No file selected.", check.courses().error());
    }

    @Test
    void reloadReadsTheChangedFiles() throws Exception {
        Path rooms = write("rooms.csv", "M302;45\n");
        Path courses = write("courses.csv", "SE302\n['S1', 'S2']\n");
        service.importFiles(rooms, courses);

        write("rooms.csv", "M302;45\nM303;30\n");
        ImportCheck check = service.reloadFiles();

        assertTrue(check.isOk());
        assertEquals(2, service.getClassrooms().size());
    }

    @Test
    void reloadWithAnErrorKeepsTheOldData() throws Exception {
        Path rooms = write("rooms.csv", "M302;45\n");
        Path courses = write("courses.csv", "SE302\n['S1', 'S2']\n");
        service.importFiles(rooms, courses);

        write("courses.csv", "SE302\n['S1', 'S2'\n");
        ImportCheck check = service.reloadFiles();

        assertFalse(check.isOk());
        assertTrue(check.courses().error().startsWith("courses.csv, line 2:"), check.courses().error());
        assertEquals(1, service.getCourses().size());
        assertEquals(2, service.getCourses().getFirst().getStudentCount());
    }

    @Test
    void reloadBeforeImportIsNotAllowed() {
        assertThrows(IllegalStateException.class, service::reloadFiles);
    }

    @Test
    void manualExamsStayIfTheirCourseAndRoomsAreStillThere() throws Exception {
        Path rooms = write("rooms.csv", "M302;45\nM303;30\n");
        Path courses = write("courses.csv", "SE302\n['S1']\n\nCE215\n['S2']\n");
        service.importFiles(rooms, courses);
        TimeSlot slot = new TimeSlot(LocalDate.of(2026, 11, 10), 1, 1, LocalTime.of(9, 30), LocalTime.of(12, 30));
        service.getManualExams().add(new ExamAssignment(service.getCourses().get(0), slot,
                List.of(service.getClassrooms().get(0)), true));
        service.getManualExams().add(new ExamAssignment(service.getCourses().get(1), slot,
                List.of(service.getClassrooms().get(1)), true));

        // CE215's classroom M303 is removed from the file
        write("rooms.csv", "M302;45\n");
        service.reloadFiles();

        assertEquals(1, service.getManualExams().size());
        assertEquals("SE302", service.getManualExams().getFirst().getCourse().getCode());
        assertTrue(service.getManualExams().getFirst().isEnteredByUser());
    }

    @Test
    void nothingImportedAtTheStart() {
        assertFalse(service.hasFiles());
        assertNull(service.getClassroomFile());
        assertEquals("Not imported", service.describeFiles());
    }

    // ------------------------------------------------------------ helpers

    private Path write(String name, String text) throws Exception {
        Path file = folder.resolve(name);
        Files.writeString(file, text, StandardCharsets.UTF_8);
        return file;
    }

    private static Path sample(String name) throws Exception {
        return Path.of(ScheduleServiceImportTest.class.getResource("/sample/" + name).toURI());
    }
}
