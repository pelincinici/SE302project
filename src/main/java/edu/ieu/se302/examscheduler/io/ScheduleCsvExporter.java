package edu.ieu.se302.examscheduler.io;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.TimeSlot;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Writes the schedule to a CSV file (FR-10), as in section 7.4 of the Design Document:
 * <pre>
 * Course;Students;Date;Day;Start;End;Classrooms;Manual
 * SE302;52;2026-11-09;Monday;09:00;11:00;M302+M303;no
 * CE215;95;2026-11-10;Tuesday;09:30;12:30;C104;yes
 * </pre>
 * One exam per line, sorted by date and time. The columns are separated by semicolons so that
 * the file opens in Excel; the file starts with a UTF-8 BOM so that Excel shows Turkish letters
 * correctly. The column names and the day names are always in English, so the format does not
 * change with the language of the screens.
 */
public class ScheduleCsvExporter {

    public static final String HEADER = "Course;Students;Date;Day;Start;End;Classrooms;Manual";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    /** The lines of the file, the title line first. */
    public List<String> lines(Schedule schedule) {
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        for (ExamAssignment exam : schedule.getAssignments()) {
            TimeSlot slot = exam.getTimeSlot();
            lines.add(String.join(";",
                    exam.getCourse().getCode(),
                    String.valueOf(exam.getCourse().getStudentCount()),
                    slot.getDate().toString(),
                    slot.getDate().getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH),
                    slot.getStart().format(TIME),
                    slot.getEnd().format(TIME),
                    exam.getClassrooms().stream().map(Classroom::getName).collect(Collectors.joining("+")),
                    exam.isEnteredByUser() ? "yes" : "no"));
        }
        return lines;
    }

    /** Writes the schedule to the file; an existing file is replaced. */
    public void write(Schedule schedule, Path file) throws IOException {
        String text = "﻿" + String.join("\r\n", lines(schedule)) + "\r\n";
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }
}
