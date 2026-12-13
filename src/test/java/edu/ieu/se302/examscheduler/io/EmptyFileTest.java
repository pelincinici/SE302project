package edu.ieu.se302.examscheduler.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** An empty file (or one with only empty lines) gives "line 1: the file is empty", not "line 0". */
class EmptyFileTest {

    @TempDir
    Path folder;

    @Test
    void emptyClassroomFile() throws Exception {
        Path file = Files.writeString(folder.resolve("classrooms.csv"), "");
        FileFormatException e = assertThrows(FileFormatException.class, () -> new ClassroomReader().read(file));
        assertEquals(1, e.getLineNumber());
        assertEquals("classrooms.csv, line 1: the file is empty; no classrooms found in the file", e.getMessage());
    }

    @Test
    void courseFileWithOnlyEmptyLines() throws Exception {
        Path file = Files.writeString(folder.resolve("courses.csv"), "\n\n   \n");
        FileFormatException e = assertThrows(FileFormatException.class, () -> new CourseStudentReader().read(file));
        assertEquals(1, e.getLineNumber());
        assertEquals("courses.csv, line 1: the file is empty; no courses found in the file", e.getMessage());
    }
}
