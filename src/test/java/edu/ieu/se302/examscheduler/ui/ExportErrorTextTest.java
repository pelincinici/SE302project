package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.io.ScheduleCsvExporter;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.service.ScheduleService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Export CSV: a file that is open in Excel or read-only gives a clear message in both languages. */
class ExportErrorTextTest {

    @TempDir
    Path folder;

    @AfterEach
    void englishAgain() {
        I18n.use(I18n.ENGLISH);
    }

    @Test
    void fileOpenInExcelGivesAClearMessage() {
        // what Java gives on Windows when Excel has the file open (the text comes from Windows)
        FileSystemException e = new FileSystemException("C:\\exams\\schedule.csv", null,
                "The process cannot access the file because it is being used by another process");
        I18n.use(I18n.ENGLISH);

        String text = ExportErrorText.of(e, "schedule.csv");

        assertTrue(text.startsWith("The file \"schedule.csv\" cannot be written, because it is open in another program"), text);
        assertTrue(text.contains("Close the file and select Export CSV again"), text);
    }

    @Test
    void messageIsInTurkishWhenTheInterfaceIsTurkish() {
        I18n.use(I18n.TURKISH);

        String text = ExportErrorText.of(new AccessDeniedException("schedule.csv"), "schedule.csv");

        assertTrue(text.startsWith("\"schedule.csv\" dosyasına yazılamadı, çünkü dosya başka bir programda"), text);
    }

    @Test
    void otherProblemsAskForAnotherFolderOrName() {
        I18n.use(I18n.ENGLISH);

        assertEquals("The file \"schedule.csv\" cannot be written. Choose another folder or another name and try again.",
                ExportErrorText.of(new IOException("disk is full"), "schedule.csv"));
    }

    @Test
    void writingAReadOnlyFileGivesTheSameClearMessage() throws Exception {
        Path file = folder.resolve("schedule.csv");
        Files.writeString(file, "old");
        assertTrue(file.toFile().setWritable(false));
        Schedule schedule = new Schedule(new ExamPeriod(LocalDate.of(2026, 11, 9), 5, ScheduleService.DEFAULT_SLOTS));
        I18n.use(I18n.ENGLISH);
        try {
            IOException e = assertThrows(IOException.class, () -> new ScheduleCsvExporter().write(schedule, file));

            assertTrue(ExportErrorText.of(e, "schedule.csv").contains("open in another program"));
        } finally {
            file.toFile().setWritable(true);
        }
    }
}
