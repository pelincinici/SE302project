package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.io.ClassroomReader;
import edu.ieu.se302.examscheduler.io.CourseStudentReader;
import edu.ieu.se302.examscheduler.io.ExamPeriodReader;
import edu.ieu.se302.examscheduler.io.FileFormatException;
import edu.ieu.se302.examscheduler.service.ScheduleService;
import edu.ieu.se302.examscheduler.service.ScheduleService.ImportCheck;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Issue #3: file error messages are shown in the language of the interface (NFR-6, FR-16). */
class FileErrorTextTest {

    @TempDir
    Path folder;

    @AfterEach
    void englishAgain() {
        I18n.use(I18n.ENGLISH);
    }

    @Test
    void wrongCapacityInTurkishAndInEnglish() throws Exception {
        FileFormatException e = classroomError("classrooms.csv", "Classroom;Capacity\nM302;45\nM303;12O\n");

        I18n.use(I18n.TURKISH);
        assertEquals("classrooms.csv, satır 3: kapasite bir tam sayı olmalı ama \"12O\" bulundu", FileErrorText.of(e));

        I18n.use(I18n.ENGLISH);
        assertEquals(e.getMessage(), FileErrorText.of(e));
    }

    @Test
    void courseAndPeriodErrorsInTurkish() throws Exception {
        I18n.use(I18n.TURKISH);

        Path courses = write("courses.csv", "SE302\n['S1', 'S2', 'S1']\n");
        FileFormatException course = assertThrows(FileFormatException.class, () -> new CourseStudentReader().read(courses));
        assertEquals("courses.csv, satır 2: \"S1\" öğrencisi birden fazla kez yazılmış", FileErrorText.of(course));

        Path period = write("period.txt", "START_DATE;2026-11-09\nDAYS;5\nSLOT;09.00;11:00\n");
        FileFormatException time = assertThrows(FileFormatException.class, () -> new ExamPeriodReader().read(period));
        assertEquals("period.txt, satır 3: saat saat:dakika (09:00) biçiminde yazılmalı ama \"09.00\" bulundu",
                FileErrorText.of(time));
    }

    /**
     * Every wrong file of the test data gives a key that is in both language files: the English
     * text is the same as before, and the Turkish text has no English words of the message.
     */
    @Test
    void everyErrorOfTheTestDataHasATextInBothLanguages() throws Exception {
        List<FileFormatException> errors = new ArrayList<>();
        try (Stream<Path> files = Files.list(Path.of(getClass().getResource("/invalid").toURI()))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".csv")).toList()) {
                boolean classrooms = file.getFileName().toString().startsWith("classrooms");
                errors.add(assertThrows(FileFormatException.class, () -> {
                    if (classrooms) {
                        new ClassroomReader().read(file);
                    } else {
                        new CourseStudentReader().read(file);
                    }
                }, file.toString()));
            }
        }
        assertEquals(19, errors.size());
        for (FileFormatException e : errors) {
            assertNotNull(e.getProblemKey(), e.getMessage());
            I18n.use(I18n.ENGLISH);
            assertEquals(e.getMessage(), FileErrorText.of(e));
            I18n.use(I18n.TURKISH);
            String turkish = FileErrorText.of(e);
            assertTrue(turkish.contains(", satır " + e.getLineNumber() + ": "), turkish);
            assertFalse(turkish.contains("fileError."), turkish);
            assertFalse(turkish.matches(".*\\b(found|expected|must|listed|empty)\\b.*"), turkish);
        }
    }

    /** Every problem key in the three readers has a text in both language files. */
    @Test
    void everyKeyOfTheReadersIsInBothLanguageFiles() throws Exception {
        Pattern key = Pattern.compile("\"((classroom|course|period)\\.[A-Za-z]+)\"");
        List<String> missing = new ArrayList<>();
        int found = 0;
        for (String reader : List.of("ClassroomReader", "CourseStudentReader", "ExamPeriodReader")) {
            String source = Files.readString(Path.of("src/main/java/edu/ieu/se302/examscheduler/io/" + reader + ".java"));
            for (MatchResult m : key.matcher(source).results().toList()) {
                found++;
                for (Locale language : List.of(I18n.ENGLISH, I18n.TURKISH)) {
                    I18n.use(language);
                    String k = "fileError." + m.group(1);
                    if (I18n.t(k).equals(k)) {
                        missing.add(language + " " + k);
                    }
                }
            }
        }
        assertTrue(found >= 29, "keys found: " + found);
        assertEquals(List.of(), missing);
    }

    @Test
    void importWindowShowsTheProblemInTurkish() throws Exception {
        Path rooms = write("classrooms.csv", "M302;45\nM302;60\n");
        Path courses = write("courses.csv", "SE302\n['S1']\n");
        ImportCheck check = new ScheduleService().importFiles(rooms, courses);
        I18n.use(I18n.TURKISH);

        assertEquals("classrooms.csv, satır 2: \"M302\" dersliği birden fazla kez yazılmış", FileErrorText.of(check.classrooms()));
        assertEquals(null, FileErrorText.of(check.courses()));
    }

    @Test
    void missingFileInTurkish() {
        ImportCheck check = new ScheduleService().importFiles(folder.resolve("gone.csv"), folder.resolve("courses.csv"));
        I18n.use(I18n.TURKISH);

        assertEquals("gone.csv: dosya bulunamadı", FileErrorText.of(check.classrooms()));
    }

    private FileFormatException classroomError(String name, String text) throws Exception {
        Path file = write(name, text);
        return assertThrows(FileFormatException.class, () -> new ClassroomReader().read(file));
    }

    private Path write(String name, String text) throws Exception {
        Path file = folder.resolve(name);
        Files.writeString(file, text);
        return file;
    }
}
