package edu.ieu.se302.examscheduler.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.ieu.se302.examscheduler.io.ClassroomReader;
import edu.ieu.se302.examscheduler.io.CourseStudentReader;
import edu.ieu.se302.examscheduler.io.FileFormatException;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Real files in src/test/resources/messy (valid but untidy) and
 * src/test/resources/invalid (broken). Each folder has an expected.txt with the
 * expected result of every file.
 */
class MessyAndInvalidFilesTest {

    private static Path folder(String name) throws Exception {
        return Path.of(MessyAndInvalidFilesTest.class.getResource("/" + name).toURI());
    }

    /** Lines of expected.txt without comments, each split at ';'. */
    private static Stream<String[]> expected(String name) throws Exception {
        return Files.readAllLines(folder(name).resolve("expected.txt"), StandardCharsets.UTF_8).stream()
                .filter(line -> !line.isBlank() && !line.startsWith("#"))
                .map(line -> line.split(";"));
    }

    static Stream<String[]> messyFiles() throws Exception {
        return expected("messy");
    }

    static Stream<String[]> invalidFiles() throws Exception {
        return expected("invalid");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("messyFiles")
    void messyFileIsReadCorrectly(String file, String reader, String count, String total) throws Exception {
        Path path = folder("messy").resolve(file);
        if (reader.equals("classroom")) {
            List<Classroom> rooms = new ClassroomReader().read(path);
            assertEquals(Integer.parseInt(count), rooms.size());
            assertEquals(Integer.parseInt(total), rooms.stream().mapToInt(Classroom::getCapacity).sum());
        } else {
            List<Course> courses = new CourseStudentReader().read(path);
            assertEquals(Integer.parseInt(count), courses.size());
            assertEquals(Integer.parseInt(total), courses.stream().mapToInt(Course::getStudentCount).sum());
        }
    }

    @ParameterizedTest(name = "{0} -> line {2}")
    @MethodSource("invalidFiles")
    void invalidFileGivesTheRightLine(String file, String reader, String line, String message) throws Exception {
        Path path = folder("invalid").resolve(file);

        FileFormatException e = assertThrows(FileFormatException.class, () -> {
            if (reader.equals("classroom")) {
                new ClassroomReader().read(path);
            } else {
                new CourseStudentReader().read(path);
            }
        });

        assertEquals(Integer.parseInt(line), e.getLineNumber(), e.getMessage());
        assertEquals(file, e.getFileName());
        assertTrue(e.getMessage().contains(message), e.getMessage());
    }

    @Test
    void messyFilesKeepTheirBytes() throws Exception {
        // .gitattributes must stop Git from changing these files, or the tests lose their meaning
        byte[] bomCrlf = Files.readAllBytes(folder("messy").resolve("classrooms_bom_crlf.csv"));
        String text = new String(bomCrlf, StandardCharsets.UTF_8);

        assertEquals((byte) 0xEF, bomCrlf[0]);
        assertEquals((byte) 0xBB, bomCrlf[1]);
        assertEquals((byte) 0xBF, bomCrlf[2]);
        assertTrue(text.contains("\r\n"), "Windows line endings are kept");
        assertTrue(new String(Files.readAllBytes(folder("messy").resolve("classrooms_mixed_endings.csv")),
                StandardCharsets.UTF_8).contains("30\rLAB"), "old Mac line ending is kept");
    }

    @Test
    void everyFileInTheFoldersIsListedInExpected() throws Exception {
        for (String name : List.of("messy", "invalid")) {
            long files;
            try (Stream<Path> list = Files.list(folder(name))) {
                files = list.filter(p -> p.toString().endsWith(".csv")).count();
            }
            assertEquals(expected(name).count(), files, name);
        }
    }
}
