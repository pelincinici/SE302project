package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;
import edu.ieu.se302.examscheduler.service.ScheduleService;
import edu.ieu.se302.examscheduler.service.ScheduleService.FileCheck;
import edu.ieu.se302.examscheduler.service.ScheduleService.ImportCheck;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The main window: menus, toolbar buttons, status line and the four view tabs.
 * Import Files, Reload Files and Create Schedule work; the other dialogs and the real views are
 * added in the next weeks (until then the Course View tab lists all exams).
 * Layout follows the screen sketches in docs/ui.
 */
public class MainWindow {

    public static final String TITLE = "Exam Scheduling System - Student Affairs";

    private final Stage stage;
    private final ScheduleService service = new ScheduleService();
    private final MenuItem reloadFiles = new MenuItem("Reload Files");
    private final Label filesStatus = new Label("Files: Not imported");
    private final Label periodStatus = new Label("Exam period: Not configured");
    private final Label scheduleStatus = new Label("Schedule: Not generated");
    private final TabPane views = new TabPane();
    /** Temporary list of all exams in the Course View tab, until the real views are added (week 6). */
    private final ListView<String> examList = new ListView<>();

    public MainWindow(Stage stage) {
        this.stage = stage;
    }

    public void show() {
        BorderPane root = new BorderPane();
        root.setTop(new VBox(createMenuBar(), createToolbar(), createStatusLine()));
        root.setCenter(createViews());

        stage.setTitle(TITLE);
        stage.setScene(new Scene(root, 1100, 700));
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.show();
    }

    // ---------------------------------------------------------------- menus

    private MenuBar createMenuBar() {
        Menu file = new Menu("File");
        MenuItem importFiles = item("Import Files...", this::importFiles);
        importFiles.setAccelerator(new KeyCodeCombination(KeyCode.O, KeyCombination.SHORTCUT_DOWN));
        reloadFiles.setOnAction(e -> reloadFiles());
        reloadFiles.setAccelerator(new KeyCodeCombination(KeyCode.R, KeyCombination.SHORTCUT_DOWN));
        reloadFiles.setDisable(true);
        MenuItem exportCsv = item("Export CSV...", this::notReadyYet);
        MenuItem exit = item("Exit", stage::close);
        file.getItems().addAll(importFiles, reloadFiles, exportCsv, new SeparatorMenuItem(), exit);

        Menu schedule = new Menu("Schedule");
        schedule.getItems().addAll(
                item("Exam Period Settings...", this::notReadyYet),
                item("Manual Exams...", this::notReadyYet),
                new SeparatorMenuItem(),
                item("Create Schedule", this::createSchedule));

        Menu view = new Menu("View");
        for (int i = 0; i < 4; i++) {
            int index = i;
            view.getItems().add(item(VIEW_NAMES[i], () -> views.getSelectionModel().select(index)));
        }

        Menu language = new Menu("Language");
        ToggleGroup languages = new ToggleGroup();
        RadioMenuItem english = new RadioMenuItem("English");
        RadioMenuItem turkish = new RadioMenuItem("Türkçe");
        english.setToggleGroup(languages);
        turkish.setToggleGroup(languages);
        english.setSelected(true);
        turkish.setOnAction(e -> notReadyYet());
        language.getItems().addAll(english, turkish);

        Menu help = new Menu("Help");
        MenuItem guide = item("User Guide", this::notReadyYet);
        guide.setAccelerator(new KeyCodeCombination(KeyCode.F1));
        help.getItems().addAll(guide, item("About", this::showAbout));

        return new MenuBar(file, schedule, view, language, help);
    }

    private static MenuItem item(String text, Runnable action) {
        MenuItem item = new MenuItem(text);
        item.setOnAction(e -> action.run());
        return item;
    }

    // ---------------------------------------------------------------- toolbar and status

    private HBox createToolbar() {
        Button importFiles = button("Import Files", this::importFiles);
        Button period = button("Exam Period Settings", this::notReadyYet);
        Button manual = button("Manual Exams", this::notReadyYet);
        Button create = button("Create Schedule", this::createSchedule);
        create.setDefaultButton(true);
        Button export = button("Export CSV", this::notReadyYet);
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);

        HBox bar = new HBox(10, importFiles, period, manual, create, space, export);
        bar.setPadding(new Insets(12, 16, 6, 16));
        return bar;
    }

    private static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setOnAction(e -> action.run());
        return button;
    }

    private HBox createStatusLine() {
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox line = new HBox(40, filesStatus, periodStatus, space, scheduleStatus);
        line.setPadding(new Insets(4, 18, 10, 18));
        return line;
    }

    // ---------------------------------------------------------------- views

    private static final String[] VIEW_NAMES = {"Classroom View", "Student View", "Course View", "Day View"};

    private TabPane createViews() {
        for (String name : VIEW_NAMES) {
            Tab tab = new Tab(name);
            tab.setClosable(false);
            views.getTabs().add(tab);
        }
        showEmptyViews();
        BorderPane.setMargin(views, new Insets(6, 16, 16, 16));
        return views;
    }

    private void showEmptyViews() {
        for (Tab tab : views.getTabs()) {
            tab.setContent(message("No schedule generated yet.\n"
                    + "Import the CSV files, set the exam period, then select Create Schedule."));
        }
    }

    private static VBox message(String text) {
        Label label = new Label(text);
        label.setAlignment(Pos.CENTER);
        VBox box = new VBox(label);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ---------------------------------------------------------------- files (FR-1, FR-2, FR-9, FR-16)

    private void importFiles() {
        if (new ImportFilesDialog(stage, service).showAndWait()) {
            filesChanged();
        }
    }

    /** Reads the same files again, for example after they were changed in a text editor. */
    private void reloadFiles() {
        ImportCheck check = service.reloadFiles();
        if (check.isOk()) {
            filesChanged();
            return;
        }
        StringBuilder errors = new StringBuilder();
        for (FileCheck<?> file : new FileCheck<?>[]{check.classrooms(), check.courses()}) {
            if (!file.isOk()) {
                errors.append(file.error()).append("\n");
            }
        }
        Alert alert = new Alert(Alert.AlertType.WARNING,
                errors + "\nThe files were not loaded again; the data imported before is still used.\n"
                        + "Fix the file in a text editor and select Reload Files again.");
        alert.setHeaderText("A file has an error");
        alert.initOwner(stage);
        alert.showAndWait();
    }

    private void filesChanged() {
        filesStatus.setText("Files: " + service.describeFiles());
        reloadFiles.setDisable(false);
        // the data changed, so an old schedule is not valid any more
        scheduleStatus.setText("Schedule: Not generated");
        showEmptyViews();
    }

    // ---------------------------------------------------------------- create schedule

    /** Runs the algorithm with the imported files and shows the result (FR-4; FR-15 if not every course fits). */
    private void createSchedule() {
        if (!service.hasFiles()) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION,
                    "Import the classroom file and the course file first (File > Import Files).");
            alert.setHeaderText("No files imported");
            alert.initOwner(stage);
            alert.showAndWait();
            return;
        }
        ScheduleResult result = service.createSchedule();
        int placed = result.getSchedule().size();
        int total = service.getCourses().size();
        periodStatus.setText("Exam period: " + service.describePeriod());
        showExams(result);

        if (result.isComplete()) {
            scheduleStatus.setText("Schedule: Generated (" + placed + " exams)");
            return;
        }
        scheduleStatus.setText("Schedule: No solution (" + placed + " of " + total + " courses placed)");
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setHeaderText("No solution");
        Label text = new Label(service.getLastAdvice().map(a -> a.message()).orElse(""));
        text.setWrapText(true);
        text.setMaxWidth(520);
        alert.getDialogPane().setContent(text);
        alert.initOwner(stage);
        alert.showAndWait();
    }

    /** Fills the temporary exam list: placed exams by course code, then the courses that were not placed. */
    private void showExams(ScheduleResult result) {
        List<String> lines = new ArrayList<>();
        List<ExamAssignment> exams = new ArrayList<>(result.getSchedule().getAssignments());
        exams.sort(Comparator.comparing(e -> e.getCourse().getCode()));
        for (ExamAssignment exam : exams) {
            lines.add(exam + (exam.isEnteredByUser() ? "   (entered by hand)" : ""));
        }
        for (Course course : result.getUnplacedCourses()) {
            lines.add(course.getCode() + " - not placed");
        }
        examList.getItems().setAll(lines);

        for (Tab tab : views.getTabs()) {
            if (tab.getText().equals("Course View")) {
                tab.setContent(examList);
            } else {
                tab.setContent(message("Schedule created. This view is added in week 6;\n"
                        + "for now all exams are listed in the Course View tab."));
            }
        }
        views.getSelectionModel().select(2);
    }

    // ---------------------------------------------------------------- small dialogs

    private void notReadyYet() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, "This part is not ready yet.");
        alert.setHeaderText(null);
        alert.initOwner(stage);
        alert.showAndWait();
    }

    private void showAbout() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION,
                "Exam Scheduling System\nSE302 Section 2, Team 1\n2026");
        alert.setHeaderText("About");
        alert.initOwner(stage);
        alert.showAndWait();
    }
}
