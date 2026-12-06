package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleServiceCreateTest {

    // Friday 4 December 2026, so the default period starts on Monday 7 December
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 4);

    private final ScheduleService service = new ScheduleService(TODAY);

    @Test
    void defaultPeriodIsFiveDaysFromTheNextMonday() {
        ExamPeriod period = service.getPeriod();

        assertTrue(service.isDefaultPeriod());
        assertEquals(LocalDate.of(2026, 12, 7), period.getStartDate());
        assertEquals(DayOfWeek.MONDAY, period.getStartDate().getDayOfWeek());
        assertEquals(5, period.getNumberOfDays());
        assertEquals(4, period.getSlotsPerDay());
        assertEquals("7 December 2026, 5 days x 4 slots (default)", service.describePeriod());
    }

    @Test
    void onAMondayTheDefaultPeriodStartsOnTheNextMonday() {
        ExamPeriod period = ScheduleService.defaultPeriod(LocalDate.of(2026, 12, 7));

        assertEquals(LocalDate.of(2026, 12, 14), period.getStartDate());
    }

    @Test
    void createScheduleNeedsFiles() {
        assertThrows(IllegalStateException.class, service::createSchedule);
    }

    @Test
    void sampleDataWithTheDefaultPeriodHasNoSolutionAndAdvice() throws Exception {
        importSample();

        ScheduleResult result = service.createSchedule();

        assertFalse(result.isComplete());
        assertEquals(10, result.getSchedule().size());
        assertEquals(10, result.getUnplacedCourses().size());
        assertEquals(result, service.getLastResult());
        assertTrue(service.getLastAdvice().isPresent());
        assertEquals(10, service.getLastAdvice().get().suggestedDays());
    }

    @Test
    void sampleDataWithTenDaysIsComplete() throws Exception {
        importSample();
        service.setPeriod(new ExamPeriod(LocalDate.of(2026, 11, 9), 10, ScheduleService.DEFAULT_SLOTS));

        ScheduleResult result = service.createSchedule();

        assertTrue(result.isComplete());
        assertEquals(20, result.getSchedule().size());
        assertTrue(service.getLastAdvice().isEmpty());
        assertEquals("9 November 2026, 10 days x 4 slots", service.describePeriod());
    }

    @Test
    void newPeriodOrNewFilesClearTheOldSchedule() throws Exception {
        importSample();
        service.createSchedule();

        service.setPeriod(new ExamPeriod(LocalDate.of(2026, 11, 9), 10, ScheduleService.DEFAULT_SLOTS));
        assertNull(service.getLastResult());

        service.createSchedule();
        importSample();
        assertNull(service.getLastResult());
        assertTrue(service.getLastAdvice().isEmpty());
    }

    private void importSample() throws Exception {
        service.importFiles(sample("sampleData_AllClassroomsAndTheirCapacities.csv"),
                sample("sampleData_AllAttendanceLists.csv"));
    }

    private static Path sample(String name) throws Exception {
        return Path.of(ScheduleServiceCreateTest.class.getResource("/sample/" + name).toURI());
    }
}
