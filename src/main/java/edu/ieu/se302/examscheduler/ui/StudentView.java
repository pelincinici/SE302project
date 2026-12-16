package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;
import edu.ieu.se302.examscheduler.scheduler.ScheduleValidator;
import edu.ieu.se302.examscheduler.service.ScheduleService;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Student View (FR-6): all students are listed on the left and the text box filters the list; the
 * selected student's exams are shown with the real
 * date and time (FR-17). The line under the table shows that the two student rules hold:
 * no back-to-back exams and at most 2 exams a day.
 * Layout as in docs/ui/SE302_Student_View_EN.png.
 */
public class StudentView implements ScheduleView {

    /** What the line under the table says about one student. */
    record Summary(int exams, boolean backToBack, int mostInADay, List<String> notPlaced) {
    }

    private final TextField idField = new TextField();
    private final ObservableList<String> allIds = FXCollections.observableArrayList();
    private final FilteredList<String> shownIds = new FilteredList<>(allIds, id -> true);
    private final ListView<String> studentList = new ListView<>(shownIds);
    private final Label listCount = ViewSupport.footer();
    private final Label resultsFor = ViewSupport.footer();
    private final TableView<ExamAssignment> table = ViewSupport.table();
    private final Label footer = ViewSupport.footer();
    private final VBox root;
    private ScheduleService service;

    public StudentView() {
        idField.setPrefWidth(300);
        idField.setOnAction(e -> search());
        idField.textProperty().addListener((obs, old, text) -> filter(text));
        Button searchButton = new Button(I18n.t("student.search"));
        searchButton.setOnAction(e -> search());
        studentList.setPrefWidth(190);
        studentList.getSelectionModel().selectedItemProperty().addListener((obs, old, id) -> show(id));

        table.getColumns().add(ViewSupport.column(I18n.t("column.course"), e -> e.getCourse().getCode()));
        table.getColumns().add(ViewSupport.column(I18n.t("column.date"), e -> I18n.date(e.getTimeSlot().getDate())));
        table.getColumns().add(ViewSupport.column(I18n.t("column.time"), e -> I18n.hours(e.getTimeSlot())));
        table.getColumns().add(ViewSupport.column(I18n.t("column.classrooms"), ViewSupport::roomsWithMarks));

        HBox searchRow = new HBox(10, new Label(I18n.t("student.id")), idField, searchButton);
        searchRow.setAlignment(Pos.CENTER_LEFT);
        VBox listBox = new VBox(6, studentList, listCount);
        VBox.setVgrow(studentList, Priority.ALWAYS);
        VBox examBox = new VBox(10, resultsFor, table, footer);
        VBox.setVgrow(table, Priority.ALWAYS);
        HBox.setHgrow(examBox, Priority.ALWAYS);
        HBox body = new HBox(12, listBox, examBox);
        VBox.setVgrow(body, Priority.ALWAYS);
        root = ViewSupport.page(ViewSupport.heading(I18n.t("student.title")), searchRow, body);
    }

    @Override
    public Node getNode() {
        return root;
    }

    @Override
    public void refresh(ScheduleService service) {
        this.service = service;
        List<Student> students = service.getStudents();
        idField.setPromptText(students.isEmpty() ? "" : I18n.t("student.prompt", students.get(0).getId()));
        String selected = studentList.getSelectionModel().getSelectedItem();
        allIds.setAll(students.stream().map(Student::getId).sorted(ViewSupport.BY_ID).toList());
        filter(idField.getText());
        if (selected != null && shownIds.contains(selected)) {
            studentList.getSelectionModel().select(selected);
        }
        show(studentList.getSelectionModel().getSelectedItem());
    }

    /** The IDs that contain the typed text (any part of the ID, upper or lower case). */
    static List<String> matching(List<String> ids, String text) {
        return ids.stream().filter(id -> matches(id, text)).toList();
    }

    private static boolean matches(String id, String text) {
        String part = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        return id.toLowerCase(Locale.ROOT).contains(part);
    }

    private void filter(String text) {
        shownIds.setPredicate(id -> matches(id, text));
        listCount.setText(I18n.t("student.listCount", shownIds.size(), allIds.size()));
    }

    /** Enter or Search: selects the student with exactly this ID, or else the first one in the list. */
    private void search() {
        String id = idField.getText() == null ? "" : idField.getText().strip();
        if (id.isEmpty()) {
            return;
        }
        if (shownIds.contains(id)) {
            studentList.getSelectionModel().select(id);
        } else if (!shownIds.isEmpty()) {
            studentList.getSelectionModel().selectFirst();
        } else {
            studentList.getSelectionModel().clearSelection();
            resultsFor.setText(I18n.t("student.notFound", id));
        }
        studentList.scrollTo(studentList.getSelectionModel().getSelectedIndex());
    }

    private void show(String id) {
        table.getItems().clear();
        footer.setText("");
        ScheduleResult result = service == null ? null : service.getLastResult();
        if (id == null || result == null) {
            resultsFor.setText(result == null ? "" : I18n.t("student.typeId"));
            return;
        }
        resultsFor.setText(I18n.t("student.resultsFor", id));
        List<ExamAssignment> exams = result.getSchedule().getByStudent(id);
        table.getItems().setAll(exams);

        Summary summary = summarize(exams, result, id, result.getSchedule().getPeriod());
        StringBuilder text = new StringBuilder(I18n.t("student.found", I18n.count("count.exams", summary.exams())));
        text.append("  ·  ").append(summary.backToBack() ? "⚠ " + I18n.t("student.backToBack") : "✓ " + I18n.t("student.noBackToBack"));
        text.append("  ·  ").append(summary.mostInADay() > ScheduleValidator.MAX_EXAMS_PER_DAY
                ? "⚠ " + I18n.t("student.tooMany") : "✓ " + I18n.t("student.atMostTwo"));
        if (!summary.notPlaced().isEmpty()) {
            text.append("  ·  ").append(I18n.t("student.notPlaced", String.join(", ", summary.notPlaced())));
        }
        footer.setText(text.toString());
    }

    /**
     * Checks the two student rules on the exams of one student (they always hold for a schedule
     * made by the program; the line only shows it to the user) and finds the courses of the student
     * that were not placed.
     */
    static Summary summarize(List<ExamAssignment> exams, ScheduleResult result, String studentId, ExamPeriod period) {
        boolean backToBack = false;
        Map<LocalDate, Integer> perDay = new HashMap<>();
        for (int i = 0; i < exams.size(); i++) {
            perDay.merge(exams.get(i).getTimeSlot().getDate(), 1, Integer::sum);
            for (int j = i + 1; j < exams.size(); j++) {
                if (ScheduleValidator.areBackToBack(exams.get(i).getTimeSlot(), exams.get(j).getTimeSlot(), period)) {
                    backToBack = true;
                }
            }
        }
        int most = perDay.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<String> notPlaced = result.getUnplacedCourses().stream()
                .filter(c -> c.getStudentIds().contains(studentId))
                .map(Course::getCode).sorted().toList();
        return new Summary(exams.size(), backToBack, most, notPlaced);
    }
}
