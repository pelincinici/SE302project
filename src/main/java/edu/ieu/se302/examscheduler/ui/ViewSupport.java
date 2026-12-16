package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.ExamAssignment;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import java.util.Comparator;
import java.util.List;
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

    /**
     * Student IDs from small to large. Numbers inside an ID are compared as numbers, so
     * "Std_ID_2" comes before "Std_ID_10".
     */
    static final Comparator<String> BY_ID = ViewSupport::compareIds;

    private static int compareIds(String a, String b) {
        int i = 0;
        int j = 0;
        while (i < a.length() && j < b.length()) {
            char x = a.charAt(i);
            char y = b.charAt(j);
            if (Character.isDigit(x) && Character.isDigit(y)) {
                int endA = i;
                while (endA < a.length() && Character.isDigit(a.charAt(endA))) {
                    endA++;
                }
                int endB = j;
                while (endB < b.length() && Character.isDigit(b.charAt(endB))) {
                    endB++;
                }
                String numA = a.substring(i, endA).replaceFirst("^0+(?=.)", "");
                String numB = b.substring(j, endB).replaceFirst("^0+(?=.)", "");
                int diff = numA.length() != numB.length() ? numA.length() - numB.length() : numA.compareTo(numB);
                if (diff != 0) {
                    return diff;
                }
                i = endA;
                j = endB;
            } else {
                int diff = Character.compare(Character.toLowerCase(x), Character.toLowerCase(y));
                if (diff != 0) {
                    return diff;
                }
                i++;
                j++;
            }
        }
        int diff = (a.length() - i) - (b.length() - j);
        return diff != 0 ? diff : a.compareTo(b);
    }

    /** The students of a course, sorted with {@link #BY_ID}. */
    static List<String> sortedIds(List<String> ids) {
        return ids.stream().sorted(BY_ID).toList();
    }

    /**
     * The students of the exam who sit in one classroom. The students are taken from small to large
     * ID and fill the classrooms in their order, so the number always matches {@link #studentsIn}:
     * for 52 students in M302 (45) + M303 (45), the 45 smallest IDs sit in M302.
     */
    static List<String> studentIdsIn(ExamAssignment exam, String classroomName) {
        List<String> ids = sortedIds(exam.getCourse().getStudentIds());
        int from = 0;
        for (Classroom room : exam.getClassrooms()) {
            int here = Math.min(room.getCapacity(), ids.size() - from);
            if (room.getName().equals(classroomName)) {
                return List.copyOf(ids.subList(from, from + here));
            }
            from += here;
        }
        return List.of();
    }
}
