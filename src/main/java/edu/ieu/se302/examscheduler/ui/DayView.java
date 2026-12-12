package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;
import edu.ieu.se302.examscheduler.service.ScheduleService;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Day View (FR-8): choose a day of the exam period and see its exams slot by slot, with the time
 * range, course, classroom(s) and number of students.
 * Layout as in docs/ui/SE302_Day_View_EN.png.
 */
public class DayView implements ScheduleView {

    private final ComboBox<LocalDate> dayBox = new ComboBox<>();
    private final TableView<ExamAssignment> table = ViewSupport.table();
    private final Label footer = ViewSupport.footer();
    private final VBox root;
    private ScheduleResult result;

    public DayView() {
        dayBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return date == null ? "" : I18n.dayTitle(date);
            }

            @Override
            public LocalDate fromString(String text) {
                return null;
            }
        });
        dayBox.setPrefWidth(280);
        dayBox.setOnAction(e -> showDay());

        table.getColumns().add(ViewSupport.column(I18n.t("column.time"), e -> I18n.hours(e.getTimeSlot())));
        table.getColumns().add(ViewSupport.column(I18n.t("column.course"), e -> e.getCourse().getCode()));
        table.getColumns().add(ViewSupport.column(I18n.t("column.classrooms"), ViewSupport::roomsWithMarks));
        table.getColumns().add(ViewSupport.column(I18n.t("column.students"), e -> String.valueOf(e.getCourse().getStudentCount())));

        HBox chooser = new HBox(10, new Label(I18n.t("day.select")), dayBox);
        chooser.setAlignment(Pos.CENTER_LEFT);
        root = ViewSupport.page(ViewSupport.heading(I18n.t("day.title")), chooser, table, footer);
    }

    @Override
    public Node getNode() {
        return root;
    }

    @Override
    public void refresh(ScheduleService service) {
        result = service.getLastResult();
        LocalDate selected = dayBox.getValue();
        dayBox.getItems().setAll(result == null ? List.of() : days(result.getSchedule().getPeriod()));
        if (selected != null && dayBox.getItems().contains(selected)) {
            dayBox.setValue(selected);
        } else {
            dayBox.setValue(dayBox.getItems().isEmpty() ? null : dayBox.getItems().get(0));
        }
        showDay();
    }

    private void showDay() {
        LocalDate day = dayBox.getValue();
        if (result == null || day == null) {
            table.getItems().clear();
            footer.setText("");
            return;
        }
        List<ExamAssignment> exams = rows(result.getSchedule(), day);
        table.getItems().setAll(exams);
        ExamPeriod period = result.getSchedule().getPeriod();
        int dayNumber = (int) ChronoUnit.DAYS.between(period.getStartDate(), day) + 1;
        footer.setText(I18n.t("day.footer", dayNumber, period.getNumberOfDays(), I18n.count("count.exams", exams.size())));
    }

    /** All days of the exam period. */
    static List<LocalDate> days(ExamPeriod period) {
        List<LocalDate> days = new ArrayList<>();
        for (int i = 0; i < period.getNumberOfDays(); i++) {
            days.add(period.getDate(i));
        }
        return days;
    }

    /** The exams of one day, sorted by time and then by course code. */
    static List<ExamAssignment> rows(Schedule schedule, LocalDate day) {
        return schedule.getByDate(day);
    }
}
