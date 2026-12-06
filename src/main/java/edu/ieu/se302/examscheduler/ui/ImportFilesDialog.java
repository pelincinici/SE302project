package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.service.ScheduleService;
import edu.ieu.se302.examscheduler.service.ScheduleService.FileCheck;
import edu.ieu.se302.examscheduler.service.ScheduleService.ImportCheck;

import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Path;

/**
 * The Import Files window (FR-1, FR-2, FR-16), as in the screen sketch docs/ui/SE302_Import_Files_EN.png.
 * <p>
 * The user chooses the classroom file and the course attendance file. When Import Files is
 * selected, both files are read. Each file gets its own result line, for example
 * "✓ 10 classrooms read (400 seats)". If a line in a file is wrong, the window shows the file
 * name, the line number and the problem, and stays open so the user can fix the file and try
 * again. ScheduleService keeps the data only if both files are correct.
 */
public class ImportFilesDialog {

    private static final String OK_STYLE = "-fx-text-fill: #2e7d32;";
    private static final String ERROR_STYLE = "-fx-text-fill: #8a4b00; -fx-background-color: #fff4e0;"
            + " -fx-border-color: #e0a040; -fx-padding: 6 10 6 10;";

    /** Folder of the last chosen file, so the next Browse starts there. */
    private static File lastFolder;

    private final ScheduleService service;
    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final TextField classroomField = new TextField();
    private final TextField courseField = new TextField();
    private final Label classroomResult = new Label();
    private final Label courseResult = new Label();
    private final Label errorBox = new Label();

    public ImportFilesDialog(Window owner, ScheduleService service) {
        this.service = service;
        dialog.initOwner(owner);
        dialog.setTitle("Import Files");
        dialog.setHeaderText(null);

        if (service.hasFiles()) {
            classroomField.setText(service.getClassroomFile().toString());
            courseField.setText(service.getCourseFile().toString());
        }
        classroomField.setPromptText("Select the classroom file...");
        courseField.setPromptText("Select the course attendance file...");
        errorBox.setWrapText(true);
        errorBox.setMaxWidth(Double.MAX_VALUE);
        hide(errorBox);

        VBox content = new VBox(8,
                new Label("Select the required CSV files to prepare an exam schedule."),
                fileSection("Classroom capacities file", classroomField,
                        "Contains classroom names and seating capacities.", classroomResult),
                new Separator(),
                fileSection("Course attendance lists file", courseField,
                        "Contains course codes and the students registered for each course.", courseResult),
                errorBox,
                small("Both files use the sample CSV formats provided for the project (see Help > User Guide)."));
        content.setPadding(new Insets(10, 4, 4, 4));
        content.setPrefWidth(620);
        dialog.getDialogPane().setContent(content);

        ButtonType importType = new ButtonType("Import Files", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, importType);
        // keep the window open when a file has an error
        dialog.getDialogPane().lookupButton(importType).addEventFilter(ActionEvent.ACTION, event -> {
            if (!tryImport()) {
                event.consume();
            }
        });
    }

    /** Shows the window and waits. Returns true if new files were imported. */
    public boolean showAndWait() {
        return dialog.showAndWait().filter(b -> b.getButtonData() == ButtonBar.ButtonData.OK_DONE).isPresent();
    }

    // ---------------------------------------------------------------- import

    private boolean tryImport() {
        ImportCheck check = service.importFiles(pathOf(classroomField), pathOf(courseField));
        showResult(classroomResult, check.classrooms(),
                check.classrooms().items().size() + " classrooms read (" + check.totalSeats() + " seats)");
        showResult(courseResult, check.courses(),
                check.courses().items().size() + " courses read (" + check.studentCount() + " students)");

        StringBuilder errors = new StringBuilder();
        for (FileCheck<?> file : new FileCheck<?>[]{check.classrooms(), check.courses()}) {
            if (!file.isOk()) {
                errors.append("⚠ ").append(file.error()).append("\n");
            }
        }
        if (check.isOk()) {
            return true;
        }
        errorBox.setText(errors + "Fix the file in a text editor and select Import Files again.");
        errorBox.setStyle(ERROR_STYLE);
        show(errorBox);
        dialog.getDialogPane().getScene().getWindow().sizeToScene();
        return false;
    }

    private static void showResult(Label label, FileCheck<?> file, String okText) {
        if (file.isOk()) {
            label.setText("✓ " + okText);
            label.setStyle(OK_STYLE);
        } else {
            label.setText("");
        }
    }

    private static Path pathOf(TextField field) {
        String text = field.getText() == null ? "" : field.getText().trim();
        return text.isEmpty() ? null : Path.of(text);
    }

    // ---------------------------------------------------------------- layout

    private VBox fileSection(String title, TextField field, String hint, Label result) {
        Label heading = new Label(title);
        heading.setStyle("-fx-font-weight: bold;");
        Button browse = new Button("Browse...");
        browse.setOnAction(e -> browse(title, field));
        HBox.setHgrow(field, Priority.ALWAYS);
        HBox row = new HBox(10, field, browse);
        HBox info = new HBox(12, small(hint), result);
        return new VBox(6, heading, row, info);
    }

    private void browse(String title, TextField field) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("CSV and text files", "*.csv", "*.txt"),
                new FileChooser.ExtensionFilter("All files", "*.*"));
        if (lastFolder != null && lastFolder.isDirectory()) {
            chooser.setInitialDirectory(lastFolder);
        }
        File file = chooser.showOpenDialog(dialog.getDialogPane().getScene().getWindow());
        if (file != null) {
            field.setText(file.getAbsolutePath());
            lastFolder = file.getParentFile();
        }
    }

    private static Label small(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-size: 11px; -fx-text-fill: #666666;");
        return label;
    }

    private static void show(Node node) {
        node.setVisible(true);
        node.setManaged(true);
    }

    private static void hide(Node node) {
        node.setVisible(false);
        node.setManaged(false);
    }
}
