package edu.ieu.se302.examscheduler.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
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

/**
 * The main window (skeleton): menus, toolbar buttons, status line and the four view tabs.
 * The tabs are empty for now; the dialogs and views will be added in the next weeks.
 * Layout follows the screen sketches in docs/ui.
 */
public class MainWindow {

    public static final String TITLE = "Exam Scheduling System - Student Affairs";

    private final Stage stage;
    private final Label filesStatus = new Label("Files: Not imported");
    private final Label periodStatus = new Label("Exam period: Not configured");
    private final Label scheduleStatus = new Label("Schedule: Not generated");
    private final TabPane views = new TabPane();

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
        MenuItem importFiles = item("Import Files...", this::notReadyYet);
        importFiles.setAccelerator(new KeyCodeCombination(KeyCode.O, KeyCombination.SHORTCUT_DOWN));
        MenuItem exportCsv = item("Export CSV...", this::notReadyYet);
        MenuItem exit = item("Exit", stage::close);
        file.getItems().addAll(importFiles, exportCsv, new SeparatorMenuItem(), exit);

        Menu schedule = new Menu("Schedule");
        schedule.getItems().addAll(
                item("Exam Period Settings...", this::notReadyYet),
                item("Manual Exams...", this::notReadyYet),
                new SeparatorMenuItem(),
                item("Create Schedule", this::notReadyYet));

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
        Button importFiles = button("Import Files");
        Button period = button("Exam Period Settings");
        Button manual = button("Manual Exams");
        Button create = button("Create Schedule");
        create.setDefaultButton(true);
        Button export = button("Export CSV");
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);

        HBox bar = new HBox(10, importFiles, period, manual, create, space, export);
        bar.setPadding(new Insets(12, 16, 6, 16));
        return bar;
    }

    private Button button(String text) {
        Button button = new Button(text);
        button.setOnAction(e -> notReadyYet());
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
            Label empty = new Label("No schedule generated yet.\n"
                    + "Import the CSV files, set the exam period, then select Create Schedule.");
            empty.setAlignment(Pos.CENTER);
            Tab tab = new Tab(name, new VBox(empty));
            ((VBox) tab.getContent()).setAlignment(Pos.CENTER);
            tab.setClosable(false);
            views.getTabs().add(tab);
        }
        BorderPane.setMargin(views, new Insets(6, 16, 16, 16));
        return views;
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
