package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.io.ScheduleCsvExporter;
import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.scheduler.NoSolutionAdvisor;
import edu.ieu.se302.examscheduler.scheduler.ScheduleResult;
import edu.ieu.se302.examscheduler.service.ScheduleService;
import edu.ieu.se302.examscheduler.service.ScheduleService.FileCheck;
import edu.ieu.se302.examscheduler.service.ScheduleService.ImportCheck;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Cursor;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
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
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The main window: menus, toolbar buttons, status line and the four view tabs.
 * Layout follows the screen sketches in docs/ui.
 * <p>
 * Every text comes from {@link I18n}. When the language is changed from the Language menu, the
 * content of the window is built again in the new language; the imported data and the schedule
 * stay, because they are kept in {@link ScheduleService}.
 */
public class MainWindow {

    private final Stage stage;
    private final ScheduleService service = new ScheduleService();

    // built by createRoot(), again after the language changes
    private MenuItem reloadFiles;
    private Label filesStatus;
    private Label periodStatus;
    private Label scheduleStatus;
    private TabPane tabs;
    private List<ScheduleView> views;
    private File lastExportFolder;

    public MainWindow(Stage stage) {
        this.stage = stage;
    }

    public void show() {
        stage.setScene(new Scene(createRoot(), 1100, 700));
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.show();
    }

    private Parent createRoot() {
        // JavaFX's own texts (OK / Cancel buttons, date picker) follow the default language
        Locale.setDefault(I18n.getLocale());
        stage.setTitle(I18n.t("app.title"));
        BorderPane root = new BorderPane();
        root.setTop(new VBox(createMenuBar(), createToolbar(), createStatusLine()));
        root.setCenter(createViews());
        updateAll();
        return root;
    }

    /** Builds the window again in the language chosen now; the selected tab stays selected. */
    private void changeLanguage(Locale language) {
        if (language.equals(I18n.getLocale())) {
            return;
        }
        I18n.choose(language);
        HelpWindow.closeIfOpen();
        int selected = tabs.getSelectionModel().getSelectedIndex();
        stage.getScene().setRoot(createRoot());
        tabs.getSelectionModel().select(selected);
    }

    // ---------------------------------------------------------------- menus

    private MenuBar createMenuBar() {
        Menu file = new Menu(I18n.t("menu.file"));
        MenuItem importFiles = item(I18n.t("menu.file.import"), this::importFiles);
        importFiles.setAccelerator(new KeyCodeCombination(KeyCode.O, KeyCombination.SHORTCUT_DOWN));
        reloadFiles = item(I18n.t("menu.file.reload"), this::reloadFiles);
        reloadFiles.setAccelerator(new KeyCodeCombination(KeyCode.R, KeyCombination.SHORTCUT_DOWN));
        MenuItem exportCsv = item(I18n.t("menu.file.export"), this::exportCsv);
        exportCsv.setAccelerator(new KeyCodeCombination(KeyCode.E, KeyCombination.SHORTCUT_DOWN));
        MenuItem exit = item(I18n.t("menu.file.exit"), stage::close);
        file.getItems().addAll(importFiles, reloadFiles, exportCsv, new SeparatorMenuItem(), exit);

        Menu schedule = new Menu(I18n.t("menu.schedule"));
        schedule.getItems().addAll(
                item(I18n.t("menu.schedule.period"), this::periodSettings),
                item(I18n.t("menu.schedule.manual"), this::manualExams),
                new SeparatorMenuItem(),
                item(I18n.t("menu.schedule.create"), this::createSchedule));

        Menu view = new Menu(I18n.t("menu.view"));
        for (int i = 0; i < VIEW_KEYS.length; i++) {
            int index = i;
            view.getItems().add(item(I18n.t(VIEW_KEYS[i]), () -> tabs.getSelectionModel().select(index)));
        }

        Menu language = new Menu(I18n.t("menu.language"));
        ToggleGroup languages = new ToggleGroup();
        for (Locale locale : I18n.LANGUAGES) {
            RadioMenuItem choice = new RadioMenuItem(I18n.languageName(locale));
            choice.setToggleGroup(languages);
            choice.setSelected(locale.equals(I18n.getLocale()));
            choice.setOnAction(e -> changeLanguage(locale));
            language.getItems().add(choice);
        }

        Menu help = new Menu(I18n.t("menu.help"));
        MenuItem guide = item(I18n.t("menu.help.guide"), () -> HelpWindow.show(stage));
        guide.setAccelerator(new KeyCodeCombination(KeyCode.F1));
        help.getItems().addAll(guide, item(I18n.t("menu.help.about"), this::showAbout));

        return new MenuBar(file, schedule, view, language, help);
    }

    private static MenuItem item(String text, Runnable action) {
        MenuItem item = new MenuItem(text);
        item.setOnAction(e -> action.run());
        return item;
    }

    // ---------------------------------------------------------------- toolbar and status

    private HBox createToolbar() {
        Button importFiles = button(I18n.t("button.import"), this::importFiles);
        Button period = button(I18n.t("button.period"), this::periodSettings);
        Button manual = button(I18n.t("button.manual"), this::manualExams);
        Button create = button(I18n.t("button.create"), this::createSchedule);
        create.setDefaultButton(true);
        Button export = button(I18n.t("button.export"), this::exportCsv);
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
        filesStatus = new Label();
        periodStatus = new Label();
        scheduleStatus = new Label();
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox line = new HBox(40, filesStatus, periodStatus, space, scheduleStatus);
        line.setPadding(new Insets(4, 18, 10, 18));
        return line;
    }

    /** Shows the state of the service in the status line and in the four views. */
    private void updateAll() {
        reloadFiles.setDisable(!service.hasFiles());
        filesStatus.setText(service.hasFiles()
                ? I18n.t("status.files.imported", service.getClassrooms().size(), service.getCourses().size(),
                service.getStudents().size())
                : I18n.t("status.files.none"));
        periodStatus.setText(I18n.t("status.period", I18n.period(service.getPeriod()))
                + (service.isDefaultPeriod() ? " " + I18n.t("status.period.default") : ""));

        ScheduleResult result = service.getLastResult();
        if (result == null) {
            scheduleStatus.setText(I18n.t("status.schedule.none"));
        } else if (result.isComplete()) {
            scheduleStatus.setText(I18n.t("status.schedule.done", result.getSchedule().size()));
        } else {
            scheduleStatus.setText(I18n.t("status.schedule.partial", result.getSchedule().size(),
                    service.getCourses().size()));
        }
        for (ScheduleView view : views) {
            view.refresh(service);
        }
    }

    // ---------------------------------------------------------------- views

    private static final String[] VIEW_KEYS = {"view.classroom", "view.student", "view.course", "view.day"};

    private TabPane createViews() {
        views = List.of(new ClassroomView(), new StudentView(), new CourseView(), new DayView());
        tabs = new TabPane();
        for (int i = 0; i < views.size(); i++) {
            Tab tab = new Tab(I18n.t(VIEW_KEYS[i]), views.get(i).getNode());
            tab.setClosable(false);
            tabs.getTabs().add(tab);
        }
        BorderPane.setMargin(tabs, new Insets(6, 16, 16, 16));
        return tabs;
    }

    // ---------------------------------------------------------------- files (FR-1, FR-2, FR-9, FR-16)

    private void importFiles() {
        if (new ImportFilesDialog(stage, service).showAndWait()) {
            updateAll();
        }
    }

    /**
     * Reads the same files again, for example after they were changed in a text editor (FR-9).
     * If there was a schedule, it is created again with the new data.
     */
    private void reloadFiles() {
        if (!service.hasFiles()) {
            return;
        }
        boolean hadSchedule = service.getLastResult() != null;
        ImportCheck check = service.reloadFiles();
        if (check.isOk()) {
            updateAll();
            if (hadSchedule) {
                createSchedule();
            }
            return;
        }
        StringBuilder errors = new StringBuilder();
        for (FileCheck<?> file : new FileCheck<?>[]{check.classrooms(), check.courses()}) {
            if (!file.isOk()) {
                errors.append(FileErrorText.of(file)).append("\n");
            }
        }
        alert(Alert.AlertType.WARNING, I18n.t("reload.errorTitle"), errors + "\n" + I18n.t("reload.errorText"));
    }

    // ---------------------------------------------------------------- exam period and manual exams (FR-3, FR-18)

    private void periodSettings() {
        new ExamPeriodDialog(stage, service.getPeriod()).showAndWait().ifPresent(period -> {
            List<ExamAssignment> removed = service.setPeriod(period);
            updateAll();
            if (!removed.isEmpty()) {
                String codes = removed.stream().map(e -> e.getCourse().getCode()).collect(Collectors.joining(", "));
                alert(Alert.AlertType.INFORMATION, I18n.t("period.removedTitle"), I18n.t("period.removedText", codes));
            }
        });
    }

    private void manualExams() {
        if (!service.hasFiles()) {
            alert(Alert.AlertType.INFORMATION, I18n.t("create.noFilesTitle"), I18n.t("manual.noFilesText"));
            return;
        }
        if (new ManualExamsDialog(stage, service).showAndWait()) {
            updateAll();
        }
    }

    // ---------------------------------------------------------------- create schedule

    /**
     * Runs the algorithm with the imported files and shows the result (FR-4; FR-15 if not every
     * course fits). The algorithm may take up to about 2 seconds, so it runs in the background and
     * the window waits with a busy cursor.
     */
    private void createSchedule() {
        if (!service.hasFiles()) {
            alert(Alert.AlertType.INFORMATION, I18n.t("create.noFilesTitle"), I18n.t("create.noFilesText"));
            return;
        }
        Parent root = stage.getScene().getRoot();
        root.setDisable(true);
        stage.getScene().setCursor(Cursor.WAIT);
        scheduleStatus.setText(I18n.t("status.schedule.running"));

        Task<ScheduleResult> task = new Task<>() {
            @Override
            protected ScheduleResult call() {
                return service.createSchedule();
            }
        };
        task.setOnSucceeded(e -> {
            finishWaiting(root);
            scheduleCreated(task.getValue());
        });
        task.setOnFailed(e -> {
            finishWaiting(root);
            updateAll();
            alert(Alert.AlertType.ERROR, I18n.t("create.errorTitle"), String.valueOf(task.getException().getMessage()));
        });
        Thread thread = new Thread(task, "create-schedule");
        thread.setDaemon(true);
        thread.start();
    }

    private void finishWaiting(Parent root) {
        root.setDisable(false);
        stage.getScene().setCursor(Cursor.DEFAULT);
    }

    private void scheduleCreated(ScheduleResult result) {
        updateAll();
        if (result.isComplete()) {
            return;
        }
        service.getLastAdvice().ifPresent(advice -> {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setHeaderText(I18n.t("advice.title"));
            Label text = new Label(adviceText(advice));
            text.setWrapText(true);
            text.setMaxWidth(520);
            alert.getDialogPane().setContent(text);
            alert.initOwner(stage);
            // FR-15: the system can make the exam period longer and try again
            ButtonType useDays = new ButtonType(I18n.t("advice.useDays", advice.suggestedDays()),
                    ButtonBar.ButtonData.YES);
            ButtonType useSlots = new ButtonType(I18n.t("advice.useSlots", advice.suggestedSlots()),
                    ButtonBar.ButtonData.OTHER);
            List<ButtonType> buttons = new ArrayList<>();
            if (advice.hasSuggestedDays()) {
                buttons.add(useDays);
            }
            if (advice.hasSuggestedSlots()) {
                buttons.add(useSlots);
            }
            if (!buttons.isEmpty()) {
                buttons.add(ButtonType.CLOSE);
                alert.getButtonTypes().setAll(buttons);
            }
            Optional<ButtonType> chosen = alert.showAndWait();
            ExamPeriod now = service.getPeriod();
            if (chosen.filter(useDays::equals).isPresent()) {
                service.setPeriod(new ExamPeriod(now.getStartDate(), advice.suggestedDays(), now.getSlotHours()));
                createSchedule();
            } else if (chosen.filter(useSlots::equals).isPresent()) {
                service.setPeriod(new ExamPeriod(now.getStartDate(), now.getNumberOfDays(), advice.suggestedSlotHours()));
                createSchedule();
            }
        });
    }

    /** The advice of NoSolutionAdvisor in the language in use (FR-15). */
    private String adviceText(NoSolutionAdvisor.Advice advice) {
        int allSeats = service.getClassrooms().stream().mapToInt(Classroom::getCapacity).sum();
        String codes = advice.unplaced().stream().map(Course::getCode).collect(Collectors.joining(", "));
        StringBuilder text = new StringBuilder();
        text.append(I18n.t("advice.unplaced", advice.unplaced().size(), service.getCourses().size(), codes))
                .append("\n").append(I18n.t("advice.addDays")).append("\n");
        for (Course course : advice.tooBig()) {
            text.append("\n").append(I18n.t("advice.tooBig", course.getCode(), course.getStudentCount(), allSeats));
        }
        if (advice.unplaced().size() > advice.tooBig().size()) {
            text.append("\n");
            if (advice.hasSuggestedDays()) {
                int extra = advice.suggestedDays() - service.getPeriod().getNumberOfDays();
                text.append(I18n.t(advice.tooBig().isEmpty() ? "advice.suggest" : "advice.suggestOthers",
                        advice.suggestedDays(), extra));
            } else {
                text.append(I18n.t("advice.noSuggest", NoSolutionAdvisor.MAX_EXTRA_DAYS));
            }
            text.append("\n");
            if (advice.hasSuggestedSlots()) {
                ExamPeriod now = service.getPeriod();
                int extra = advice.suggestedSlots() - now.getSlotsPerDay();
                text.append(I18n.t(advice.tooBig().isEmpty() ? "advice.suggestSlots" : "advice.suggestSlotsOthers",
                        I18n.count("count.days", now.getNumberOfDays()), I18n.count("count.slots", extra),
                        NoSolutionAdvisor.newSlotsText(now.getSlotHours(), advice.suggestedSlotHours()),
                        advice.suggestedSlots()));
            } else {
                text.append(I18n.t("advice.noSlots"));
            }
        }
        text.append("\n\n").append(I18n.t("advice.rules"));
        return text.toString();
    }

    // ---------------------------------------------------------------- export (FR-10)

    /** Saves the last schedule as a CSV file with real dates and times (section 7.4 of the Design Document). */
    private void exportCsv() {
        ScheduleResult result = service.getLastResult();
        if (result == null) {
            alert(Alert.AlertType.INFORMATION, I18n.t("export.noScheduleTitle"), I18n.t("export.noScheduleText"));
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.t("export.title"));
        chooser.setInitialFileName("exam_schedule_" + result.getSchedule().getPeriod().getStartDate() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(I18n.t("export.csvFiles"), "*.csv"));
        if (lastExportFolder != null && lastExportFolder.isDirectory()) {
            chooser.setInitialDirectory(lastExportFolder);
        }
        File file = chooser.showSaveDialog(stage);
        if (file == null) {
            return;
        }
        lastExportFolder = file.getParentFile();
        try {
            new ScheduleCsvExporter().write(result.getSchedule(), file.toPath());
        } catch (IOException e) {
            // for example the file is open in Excel: say what to do, not the technical text of Windows
            alert(Alert.AlertType.ERROR, I18n.t("export.errorTitle"), ExportErrorText.of(e, file.getName()));
            return;
        }
        String text = I18n.t("export.doneText", result.getSchedule().size(), file.getAbsolutePath());
        if (!result.isComplete()) {
            text += "\n\n" + I18n.t("export.notPlaced", result.getUnplacedCourses().size());
        }
        alert(Alert.AlertType.INFORMATION, I18n.t("export.doneTitle"), text);
    }

    // ---------------------------------------------------------------- small dialogs

    private void alert(Alert.AlertType type, String header, String text) {
        Alert alert = new Alert(type, text);
        alert.setHeaderText(header);
        alert.initOwner(stage);
        alert.showAndWait();
    }

    private void showAbout() {
        alert(Alert.AlertType.INFORMATION, I18n.t("about.title"), I18n.t("about.text"));
    }
}
