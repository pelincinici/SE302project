package edu.ieu.se302.examscheduler.io;

import edu.ieu.se302.examscheduler.model.ExamPeriod;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExamPeriodReaderTest {

    @TempDir
    Path folder;

    private final ExamPeriodReader reader = new ExamPeriodReader();

    @Test
    void readsTheExampleOfTheDesignDocument() throws Exception {
        ExamPeriod period = reader.read(Path.of(getClass().getResource("/period/period_sample.txt").toURI()));

        assertEquals(LocalDate.of(2026, 11, 9), period.getStartDate());
        assertEquals(5, period.getNumberOfDays());
        assertEquals(4, period.getSlotsPerDay());
        assertEquals(LocalTime.of(16, 30), period.getSlotHours().get(3).start());
        assertEquals(LocalDate.of(2026, 11, 13), period.getEndDate());
    }

    @Test
    void readsLongSlots() throws Exception {
        ExamPeriod period = reader.read(Path.of(getClass().getResource("/period/period_long_slots.txt").toURI()));

        assertEquals(2, period.getSlotsPerDay());
        assertEquals(LocalTime.of(12, 0), period.getSlotHours().get(0).end());
    }

    @Test
    void acceptsBomSmallLettersSpacesEmptyLinesAndWindowsLineEndings() throws Exception {
        Path file = write("﻿start_date ; 2026-12-14\r\n\r\n  days;3\r\nslot; 9:00 ;11:00\r\nSlot;11:30;13:30\r\n");
        ExamPeriod period = reader.read(file);

        assertEquals(LocalDate.of(2026, 12, 14), period.getStartDate());
        assertEquals(3, period.getNumberOfDays());
        assertEquals(LocalTime.of(9, 0), period.getSlotHours().get(0).start());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "date with dots     | START_DATE;09.11.2026\\nDAYS;5\\nSLOT;09:00;11:00     | 1 | year-month-day",
            "days not a number  | START_DATE;2026-11-09\\nDAYS;five\\nSLOT;09:00;11:00   | 2 | whole number",
            "zero days          | START_DATE;2026-11-09\\nDAYS;0\\nSLOT;09:00;11:00      | 2 | greater than 0",
            "time with a dot    | START_DATE;2026-11-09\\nDAYS;5\\nSLOT;09.00;11:00      | 3 | hours:minutes",
            "end before start   | START_DATE;2026-11-09\\nDAYS;5\\nSLOT;11:00;09:00      | 3 | end after it starts",
            "slots overlap      | START_DATE;2026-11-09\\nDAYS;5\\nSLOT;09:00;11:00\\nSLOT;10:30;12:30 | 4 | before the previous slot ends",
            "slot without end   | START_DATE;2026-11-09\\nDAYS;5\\nSLOT;09:00            | 3 | SLOT;09:00;11:00",
            "unknown key        | START_DATE;2026-11-09\\nWEEKS;1\\nSLOT;09:00;11:00     | 2 | unknown setting",
            "date twice         | START_DATE;2026-11-09\\nSTART_DATE;2026-11-10\\nDAYS;5 | 2 | more than once",
            "no date            | DAYS;5\\nSLOT;09:00;11:00                               | 2 | START_DATE is missing",
            "no days            | START_DATE;2026-11-09\\nSLOT;09:00;11:00                | 2 | DAYS is missing",
            "no slots           | START_DATE;2026-11-09\\nDAYS;5                          | 2 | no SLOT lines",
            "classroom file     | M302;45\\nM303;45                                       | 1 | unknown setting",
    })
    void wrongLineGivesTheLineNumberAndTheProblem(String name, String text, int line, String part) throws Exception {
        Path file = write(text.replace("\\n", "\n"));
        FileFormatException e = assertThrows(FileFormatException.class, () -> reader.read(file));

        assertEquals(line, e.getLineNumber(), e.getMessage());
        assertTrue(e.getMessage().contains(part), e.getMessage());
        assertTrue(e.getMessage().startsWith("period.txt, line " + line + ": "), e.getMessage());
    }

    @Test
    void emptyFileSaysWhatIsMissing() throws Exception {
        Path file = write("");
        FileFormatException e = assertThrows(FileFormatException.class, () -> reader.read(file));
        assertTrue(e.getMessage().contains("START_DATE is missing"));
    }

    private Path write(String text) throws Exception {
        Path file = folder.resolve("period.txt");
        Files.writeString(file, text, StandardCharsets.UTF_8);
        return file;
    }
}
