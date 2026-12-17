package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;
import edu.ieu.se302.examscheduler.service.ScheduleService;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Course View (FR-7): the exam date, time and classroom(s) of every course, or of one chosen
 * course. Courses that could not be placed are listed at the end as "not placed" (FR-15).
 * Layout as in docs/ui/SE302_Course_View_EN.png.
 */
public class CourseView implements ScheduleView {

    /** One line of the table: a course and its exam (null if the course was not placed). */
    record Row(Course course, ExamAssignment exam) {
    }

    private final ComboBox<String> courseBox = new ComboBox<>();
    private final TableView<Row> table = ViewSupport.table();
    private final Label footer = ViewSupport.footer();
    private final Label studentsTitle = ViewSupport.footer();
    private final ListView<String> studentList = new ListView<>();
    private final VBox root;
    private ScheduleResult result;
    private int courseCount;

    public CourseView() {
        courseBox.setPrefWidth(260);
        courseBox.setOnAction(e -> showCourses());

        table.getColumns().add(ViewSupport.column(I18n.t("column.course"), r -> r.course().getCode()));
        table.getColumns().add(ViewSupport.column(I18n.t("column.students"), r -> String.valueOf(r.course().getStudentCount())));
        table.getColumns().add(ViewSupport.column(I18n.t("column.date"),
                r -> r.exam() == null ? I18n.t("course.notPlaced") : I18n.date(r.exam().getTimeSlot().getDate())));
        table.getColumns().add(ViewSupport.column(I18n.t("column.time"),
                r -> r.exam() == null ? "" : I18n.hours(r.exam().getTimeSlot())));
        table.getColumns().add(ViewSupport.column(I18n.t("column.classrooms"),
                r -> r.exam() == null ? "" : ViewSupport.roomsWithMarks(r.exam())));

        table.getSelectionModel().selectedItemProperty().addListener((obs, old, row) -> showStudents(row));
        studentsTitle.setWrapText(true);
        studentList.setPlaceholder(new Label(""));

        HBox chooser = new HBox(10, new Label(I18n.t("course.select")), courseBox);
        chooser.setAlignment(Pos.CENTER_LEFT);
        VBox studentBox = new VBox(6, studentsTitle, studentList);
        studentBox.setPrefWidth(240);
        studentBox.setMinWidth(240);
        VBox.setVgrow(studentList, Priority.ALWAYS);
        HBox.setHgrow(table, Priority.ALWAYS);
        HBox body = new HBox(12, table, studentBox);
        VBox.setVgrow(body, Priority.ALWAYS);
        root = ViewSupport.page(ViewSupport.heading(I18n.t("course.title")), chooser, body, footer);
    }

    /** The students of the selected course, from small to large ID. */
    private void showStudents(Row row) {
        if (row == null) {
            studentsTitle.setText(table.getItems().isEmpty() ? "" : I18n.t("course.selectCourse"));
            studentList.getItems().clear();
            return;
        }
        studentsTitle.setText(I18n.t("course.studentsTitle", row.course().getCode(), row.course().getStudentCount()));
        studentList.getItems().setAll(studentLines(row));
    }

    /**
     * One line per student of the course, from small to large ID. If the exam is split, each line
     * also shows the classroom of the student, for example "Std_ID_046  ·  M303".
     */
    static List<String> studentLines(Row row) {
        ExamAssignment exam = row.exam();
        if (exam == null || !exam.isSplit()) {
            return ViewSupport.sortedIds(row.course().getStudentIds());
        }
        List<String> lines = new ArrayList<>();
        for (Classroom room : exam.getClassrooms()) {
            for (String id : ViewSupport.studentIdsIn(exam, room.getName())) {
                lines.add(id + "  ·  " + room.getName());
            }
        }
        return lines;
    }

    @Override
    public Node getNode() {
        return root;
    }

    @Override
    public void refresh(ScheduleService service) {
        result = service.getLastResult();
        courseCount = service.getCourses().size();
        String selected = courseBox.getValue();
        List<String> items = new ArrayList<>();
        items.add(I18n.t("course.all"));
        service.getCourses().stream().map(Course::getCode).sorted().forEach(items::add);
        courseBox.getItems().setAll(items);
        courseBox.setValue(selected != null && items.contains(selected) ? selected : items.get(0));
        showCourses();
    }

    private void showCourses() {
        if (result == null || courseBox.getValue() == null) {
            table.getItems().clear();
            footer.setText("");
            showStudents(null);
            return;
        }
        String code = courseBox.getSelectionModel().getSelectedIndex() <= 0 ? null : courseBox.getValue();
        List<Row> rows = rows(result, code);
        table.getItems().setAll(rows);
        long notPlaced = rows.stream().filter(r -> r.exam() == null).count();
        String text = I18n.t("course.footer", rows.size(), courseCount);
        if (notPlaced > 0) {
            text += " · " + I18n.t("course.footerNotPlaced", notPlaced);
        }
        footer.setText(text);
        if (rows.size() == 1) {
            table.getSelectionModel().selectFirst();
        }
        showStudents(table.getSelectionModel().getSelectedItem());
    }

    /**
     * The lines of the table: placed courses by date and time, then the courses that were not
     * placed. If courseCode is not null, only that course.
     */
    static List<Row> rows(ScheduleResult result, String courseCode) {
        List<Row> rows = new ArrayList<>();
        for (ExamAssignment exam : result.getSchedule().getAssignments()) {
            rows.add(new Row(exam.getCourse(), exam));
        }
        result.getUnplacedCourses().stream()
                .sorted(Comparator.comparing(Course::getCode))
                .forEach(course -> rows.add(new Row(course, null)));
        if (courseCode != null) {
            rows.removeIf(r -> !r.course().getCode().equals(courseCode));
        }
        return rows;
    }
}
