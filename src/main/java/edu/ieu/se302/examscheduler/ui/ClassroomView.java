package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;
import edu.ieu.se302.examscheduler.service.ScheduleService;

import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;

/**
 * Classroom View (FR-5): choose a classroom and see the exams held in it, with the real date and
 * time (FR-17). For a split exam the course shows the other classrooms and "Students here" shows
 * how many of its students sit in this classroom ("45 of 52").
 * Layout as in docs/ui/SE302_Classroom_View_EN.png.
 */
public class ClassroomView implements ScheduleView {

    /** One line of the table: an exam and the number of its students in the chosen classroom. */
    record Row(ExamAssignment exam, int studentsHere) {
    }

    private final ComboBox<Classroom> roomBox = new ComboBox<>();
    private final TableView<Row> table = ViewSupport.table();
    private final Label footer = ViewSupport.footer();
    private final Label studentsTitle = ViewSupport.footer();
    private final ListView<String> studentList = new ListView<>();
    private final VBox root;
    private ScheduleResult result;

    public ClassroomView() {
        roomBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Classroom room) {
                return room == null ? "" : I18n.t("classroom.item", room.getName(), room.getCapacity());
            }

            @Override
            public Classroom fromString(String text) {
                return null;
            }
        });
        roomBox.setPrefWidth(260);
        roomBox.setOnAction(e -> showRoom());

        table.getColumns().add(ViewSupport.column(I18n.t("column.date"), r -> I18n.date(r.exam().getTimeSlot().getDate())));
        table.getColumns().add(ViewSupport.column(I18n.t("column.time"), r -> I18n.hours(r.exam().getTimeSlot())));
        table.getColumns().add(ViewSupport.column(I18n.t("column.course"), ClassroomView::courseText));
        table.getColumns().add(ViewSupport.column(I18n.t("column.studentsHere"), ClassroomView::studentsText));

        table.getSelectionModel().selectedItemProperty().addListener((obs, old, row) -> showStudents(row));
        studentsTitle.setWrapText(true);
        studentList.setPlaceholder(new Label(""));

        HBox chooser = new HBox(10, new Label(I18n.t("classroom.select")), roomBox);
        chooser.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        VBox studentBox = new VBox(6, studentsTitle, studentList);
        studentBox.setPrefWidth(220);
        studentBox.setMinWidth(220);
        VBox.setVgrow(studentList, Priority.ALWAYS);
        HBox.setHgrow(table, Priority.ALWAYS);
        HBox body = new HBox(12, table, studentBox);
        VBox.setVgrow(body, Priority.ALWAYS);
        root = ViewSupport.page(ViewSupport.heading(I18n.t("classroom.title")), chooser, body, footer);
    }

    /** The students of the selected exam who sit in the chosen classroom. */
    private void showStudents(Row row) {
        Classroom room = roomBox.getValue();
        if (row == null || room == null) {
            studentsTitle.setText(table.getItems().isEmpty() ? "" : I18n.t("classroom.selectExam"));
            studentList.getItems().clear();
            return;
        }
        List<String> ids = ViewSupport.studentIdsIn(row.exam(), room.getName());
        studentsTitle.setText(I18n.t("classroom.studentsTitle", row.exam().getCourse().getCode(), room.getName(), ids.size()));
        studentList.getItems().setAll(ids);
    }

    @Override
    public Node getNode() {
        return root;
    }

    @Override
    public void refresh(ScheduleService service) {
        result = service.getLastResult();
        Classroom selected = roomBox.getValue();
        roomBox.getItems().setAll(service.getClassrooms());
        if (selected != null) {
            service.getClassrooms().stream().filter(r -> r.getName().equals(selected.getName()))
                    .findFirst().ifPresent(roomBox::setValue);
        }
        if (roomBox.getValue() == null && !roomBox.getItems().isEmpty()) {
            roomBox.setValue(roomBox.getItems().get(0));
        }
        showRoom();
    }

    private void showRoom() {
        Classroom room = roomBox.getValue();
        if (result == null || room == null) {
            table.getItems().clear();
            footer.setText("");
            showStudents(null);
            return;
        }
        List<Row> rows = rows(result.getSchedule(), room.getName());
        table.getItems().setAll(rows);
        footer.setText(I18n.t("classroom.footer", I18n.count("count.exams", rows.size()), room.getName()));
        showStudents(table.getSelectionModel().getSelectedItem());
    }

    /** The exams of one classroom, sorted by date and time. */
    static List<Row> rows(Schedule schedule, String classroomName) {
        List<Row> rows = new ArrayList<>();
        for (ExamAssignment exam : schedule.getByClassroom(classroomName)) {
            rows.add(new Row(exam, ViewSupport.studentsIn(exam, classroomName)));
        }
        return rows;
    }

    private static String courseText(Row row) {
        ExamAssignment exam = row.exam();
        String text = exam.getCourse().getCode();
        if (exam.isSplit()) {
            text += "   (" + I18n.t("mark.split") + ": " + ViewSupport.rooms(exam) + ")";
        }
        if (exam.isEnteredByUser()) {
            text += "   (" + I18n.t("mark.manual") + ")";
        }
        return text;
    }

    private static String studentsText(Row row) {
        int total = row.exam().getCourse().getStudentCount();
        return row.studentsHere() == total ? String.valueOf(total)
                : I18n.t("classroom.studentsOf", row.studentsHere(), total);
    }
}
