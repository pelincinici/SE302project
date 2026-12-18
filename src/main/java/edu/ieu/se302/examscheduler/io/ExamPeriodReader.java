package edu.ieu.se302.examscheduler.io;

import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reads the exam period file (FR-3), as in section 7.3 of the Design Document.
 * <p>
 * One setting per line, the key and its values separated by semicolons:
 * <pre>
 * START_DATE;2026-11-09
 * DAYS;5
 * SLOT;09:00;11:00
 * SLOT;11:30;13:30
 * </pre>
 * START_DATE is the first exam day (year-month-day), DAYS the number of exam days and each SLOT
 * line the start and end time of one slot (24-hour clock). Keys may be in small or capital letters.
 * Empty lines and spaces around values are ignored; a BOM and any line ending are accepted.
 * A wrong line gives a {@link FileFormatException} with the file name and the line number.
 */
public class ExamPeriodReader {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H:mm");

    public ExamPeriod read(Path file) throws IOException, FileFormatException {
        String fileName = file.getFileName().toString();
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);

        LocalDate startDate = null;
        Integer days = null;
        List<SlotHours> slots = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {
            int lineNumber = i + 1;
            String line = clean(lines.get(i));
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split(";", -1);
            for (int p = 0; p < parts.length; p++) {
                parts[p] = parts[p].strip();
            }
            String key = parts[0].toUpperCase(Locale.ROOT);

            switch (key) {
                case "START_DATE" -> {
                    expectValues(parts, 1, "START_DATE;2026-11-09", line, fileName, lineNumber);
                    if (startDate != null) {
                        throw new FileFormatException(fileName, lineNumber, "period.startTwice",
                                "START_DATE is given more than once");
                    }
                    try {
                        startDate = LocalDate.parse(parts[1]);
                    } catch (DateTimeParseException e) {
                        throw new FileFormatException(fileName, lineNumber, "period.badDate",
                                "start date must be written as year-month-day (2026-11-09) but found \"" + parts[1] + "\"",
                                parts[1]);
                    }
                }
                case "DAYS" -> {
                    expectValues(parts, 1, "DAYS;5", line, fileName, lineNumber);
                    if (days != null) {
                        throw new FileFormatException(fileName, lineNumber, "period.daysTwice",
                                "DAYS is given more than once");
                    }
                    try {
                        days = Integer.parseInt(parts[1]);
                    } catch (NumberFormatException e) {
                        throw new FileFormatException(fileName, lineNumber, "period.daysNotNumber",
                                "number of days must be a whole number but found \"" + parts[1] + "\"", parts[1]);
                    }
                    if (days < 1) {
                        throw new FileFormatException(fileName, lineNumber, "period.daysNotPositive",
                                "number of days must be greater than 0 but found " + days, String.valueOf(days));
                    }
                }
                case "SLOT" -> {
                    expectValues(parts, 2, "SLOT;09:00;11:00", line, fileName, lineNumber);
                    LocalTime start = time(parts[1], fileName, lineNumber);
                    LocalTime end = time(parts[2], fileName, lineNumber);
                    if (!end.isAfter(start)) {
                        throw new FileFormatException(fileName, lineNumber, "period.slotEnd",
                                "slot must end after it starts but found " + parts[1] + "-" + parts[2],
                                parts[1], parts[2]);
                    }
                    if (!slots.isEmpty() && start.isBefore(slots.get(slots.size() - 1).end())) {
                        throw new FileFormatException(fileName, lineNumber, "period.slotOverlap",
                                "slot starts at " + parts[1] + ", before the previous slot ends", parts[1]);
                    }
                    slots.add(new SlotHours(start, end));
                }
                default -> throw new FileFormatException(fileName, lineNumber, "period.unknown",
                        "unknown setting \"" + parts[0] + "\" (use START_DATE, DAYS or SLOT)", parts[0]);
            }
        }

        int last = Math.max(1, lines.size());
        if (startDate == null) {
            throw new FileFormatException(fileName, last, "period.noStart", "START_DATE is missing");
        }
        if (days == null) {
            throw new FileFormatException(fileName, last, "period.noDays", "DAYS is missing");
        }
        if (slots.isEmpty()) {
            throw new FileFormatException(fileName, last, "period.noSlots", "no SLOT lines found");
        }
        return new ExamPeriod(startDate, days, slots);
    }

    private static void expectValues(String[] parts, int count, String example, String line,
                                     String fileName, int lineNumber) throws FileFormatException {
        if (parts.length != count + 1) {
            throw new FileFormatException(fileName, lineNumber, "period.expected",
                    "expected \"" + example + "\" but found \"" + line + "\"", example, line);
        }
    }

    private static LocalTime time(String text, String fileName, int lineNumber) throws FileFormatException {
        try {
            return LocalTime.parse(text, TIME);
        } catch (DateTimeParseException e) {
            throw new FileFormatException(fileName, lineNumber, "period.badTime",
                    "time must be written as hours:minutes (09:00) but found \"" + text + "\"", text);
        }
    }

    /** Removes spaces at both ends and the invisible BOM mark some editors add. */
    private static String clean(String line) {
        if (line.startsWith("﻿")) {
            line = line.substring(1);
        }
        return line.strip();
    }
}
