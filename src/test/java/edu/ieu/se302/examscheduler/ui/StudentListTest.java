package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The student list of the Student View and the order of the students, without opening a window. */
class StudentListTest {

    private final ExamPeriod period = new ExamPeriod(LocalDate.of(2026, 11, 9), 2, List.of(
            new SlotHours(LocalTime.of(9, 0), LocalTime.of(11, 0)),
            new SlotHours(LocalTime.of(14, 0), LocalTime.of(16, 0))));

    @Test
    void studentListIsFilteredByAnyPartOfTheId() {
        List<String> ids = List.of("Std_ID_001", "Std_ID_010", "Std_ID_102", "Std_ID_200");

        assertEquals(ids, StudentView.matching(ids, ""));
        assertEquals(List.of("Std_ID_001", "Std_ID_010"), StudentView.matching(ids, "01"));
        assertEquals(List.of("Std_ID_200"), StudentView.matching(ids, " std_id_2 "));
        assertEquals(List.of(), StudentView.matching(ids, "999"));
    }

    @Test
    void studentIdsAreSortedFromSmallToLargeWithNumbersComparedAsNumbers() {
        assertEquals(List.of("Std_ID_2", "Std_ID_010", "Std_ID_11", "Std_ID_100"),
                ViewSupport.sortedIds(List.of("Std_ID_100", "Std_ID_11", "Std_ID_2", "Std_ID_010")));
        assertEquals(List.of("20230001", "20230002", "20240001"),
                ViewSupport.sortedIds(List.of("20240001", "20230002", "20230001")));
    }

    @Test
    void studentsOfASplitExamFillTheRoomsFromTheSmallestId() {
        Course mixed = new Course("MIX", List.of("S5", "S1", "S4", "S2", "S3"));
        ExamAssignment exam = new ExamAssignment(mixed, period.getTimeSlot(0, 0),
                List.of(new Classroom("A", 3), new Classroom("B", 3)), false);

        assertEquals(List.of("S1", "S2", "S3"), ViewSupport.studentIdsIn(exam, "A"));
        assertEquals(List.of("S4", "S5"), ViewSupport.studentIdsIn(exam, "B"));
        assertEquals(List.of(), ViewSupport.studentIdsIn(exam, "C"));
    }

    @Test
    void theNumberOfStudentsInARoomMatchesTheCountInTheTable() {
        List<String> ids = new ArrayList<>();
        for (int i = 1; i <= 52; i++) {
            ids.add("SE302_" + i);
        }
        ExamAssignment exam = new ExamAssignment(new Course("SE302", ids), period.getTimeSlot(0, 0),
                List.of(new Classroom("M302", 45), new Classroom("M303", 45)), false);

        assertEquals(ViewSupport.studentsIn(exam, "M302"), ViewSupport.studentIdsIn(exam, "M302").size());
        assertEquals(ViewSupport.studentsIn(exam, "M303"), ViewSupport.studentIdsIn(exam, "M303").size());
        assertEquals(List.of("SE302_46", "SE302_47", "SE302_48", "SE302_49", "SE302_50", "SE302_51", "SE302_52"),
                ViewSupport.studentIdsIn(exam, "M303"));
    }
}
