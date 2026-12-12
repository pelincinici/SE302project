package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.service.ScheduleService;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * The Manual Exams window (FR-18): the list of exams entered by hand, with Add and Remove.
 * Add opens {@link AddManualExamDialog}. These exams stay fixed; Create Schedule places the other
 * exams around them.
 */
public class ManualExamsDialog {

    private final ScheduleService service;
    private final Window owner;
    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final ListView<ExamAssignment> list = new ListView<>();
    private boolean changed;

    public ManualExamsDialog(Window owner, ScheduleService service) {
        this.owner = owner;
        this.service = service;
        dialog.initOwner(owner);
        dialog.setTitle(I18n.t("manual.listTitle"));
        dialog.setHeaderText(null);

        list.setPlaceholder(new Label(I18n.t("manual.none")));
        list.setPrefSize(600, 220);
        list.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(ExamAssignment exam, boolean empty) {
                super.updateItem(exam, empty);
                setText(empty || exam == null ? null : exam.getCourse().getCode() + ", "
                        + ViewSupport.rooms(exam) + ", " + I18n.dateAndHours(exam.getTimeSlot()));
            }
        });

        Button add = new Button(I18n.t("manual.add"));
        add.setOnAction(e -> add());
        Button remove = new Button(I18n.t("manual.remove"));
        remove.setOnAction(e -> remove());
        remove.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());

        Label note = new Label(I18n.t("manual.listNote"));
        note.setWrapText(true);
        note.setStyle("-fx-font-size: 11px; -fx-text-fill: #666666;");
        VBox content = new VBox(10, note, list, new HBox(10, add, remove));
        content.setPadding(new Insets(10, 4, 4, 4));
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        refresh();
    }

    /** Shows the window and waits. Returns true if an exam was added or removed. */
    public boolean showAndWait() {
        dialog.showAndWait();
        return changed;
    }

    private void add() {
        if (new AddManualExamDialog(dialog.getDialogPane().getScene().getWindow(), service).showAndWait()) {
            changed = true;
            refresh();
        }
    }

    private void remove() {
        ExamAssignment exam = list.getSelectionModel().getSelectedItem();
        if (exam != null && service.removeManualExam(exam.getCourse().getCode())) {
            changed = true;
            refresh();
        }
    }

    private void refresh() {
        list.getItems().setAll(service.getManualExams());
    }
}
