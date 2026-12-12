package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.ExamAssignment;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import java.util.function.Function;
import java.util.stream.Collectors;

/** Small helpers shared by the four views, so they look the same. */
final class ViewSupport {

    private ViewSupport() {
    }

    /** The bold title at the top of a view, for example "Classroom Schedule". */
    static Label heading(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        return label;
    }

    /** The small grey line under the table, for example "4 exams found for M302". */
    static Label footer() {
        Label label = new Label();
        label.setStyle("-fx-font-size: 11px; -fx-text-fill: #666666;");
        return label;
    }

    /** The layout of a view: heading, controls, table (fills the space) and footer. */
    static VBox page(javafx.scene.Node... children) {
        VBox box = new VBox(10, children);
        box.setPadding(new Insets(14, 16, 12, 16));
        for (javafx.scene.Node child : children) {
            if (child instanceof TableView<?> table) {
                VBox.setVgrow(table, javafx.scene.layout.Priority.ALWAYS);
            }
        }
        return box;
    }

    /** A table that fills its width and shows a message when it is empty. */
    static <R> TableView<R> table() {
        TableView<R> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label(I18n.t("view.noSchedule")));
        return table;
    }

    /** A text column; the text of each row is made by the given function. */
    static <R> TableColumn<R, String> column(String title, Function<R, String> text) {
        TableColumn<R, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        column.setSortable(false);
        return column;
    }

    /** For example "M302 + M303". */
    static String rooms(ExamAssignment exam) {
        return exam.getClassrooms().stream().map(Classroom::getName).collect(Collectors.joining(" + "));
    }

    /** Rooms with a mark: "M302 + M303 (split)" or "C104 (manual)". */
    static String roomsWithMarks(ExamAssignment exam) {
        StringBuilder text = new StringBuilder(rooms(exam));
        if (exam.isSplit()) {
            text.append("  (").append(I18n.t("mark.split")).append(")");
        }
        if (exam.isEnteredByUser()) {
            text.append("  (").append(I18n.t("mark.manual")).append(")");
        }
        return text.toString();
    }

    /**
     * How many students of the exam sit in one classroom. The classrooms of a split exam are filled
     * in their order, for example 52 students in M302 (45) + M303 (45) gives 45 and 7.
     */
    static int studentsIn(ExamAssignment exam, String classroomName) {
        int left = exam.getCourse().getStudentCount();
        for (Classroom room : exam.getClassrooms()) {
            int here = Math.min(room.getCapacity(), left);
            if (room.getName().equals(classroomName)) {
                return here;
            }
            left -= here;
        }
        return 0;
    }
}
