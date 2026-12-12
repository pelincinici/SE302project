package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.service.ScheduleService;

import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The Add Manual Exam window (FR-18), as in docs/ui/SE302_Manual_Exam_Entry_EN.png.
 * <p>
 * For an exam that does not fit a normal slot (for example a 3-hour exam). The user chooses the
 * course, the date, the start and end time and one or more classrooms. Add Exam checks the exam
 * with the other exams entered by hand (ScheduleService.addManualExam); if a rule is broken, the
 * problem is shown and the window stays open.
 */
public class AddManualExamDialog {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H:mm");
    private static final String ERROR_STYLE = "-fx-text-fill: #8a4b00; -fx-background-color: #fff4e0;"
            + " -fx-border-color: #e0a040; -fx-padding: 6 10 6 10;";

    private final ScheduleService service;
    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final ComboBox<Course> course = new ComboBox<>();
    private final DatePicker date = new DatePicker();
    private final Label dayName = small("");
    private final TextField start = new TextField("09:30");
    private final TextField end = new TextField("12:30");
    private final Label duration = small("");
    private final List<CheckBox> roomBoxes = new ArrayList<>();
    private final Label seats = new Label();
    private final Label error = new Label();

    public AddManualExamDialog(Window owner, ScheduleService service) {
        this.service = service;
        dialog.initOwner(owner);
        dialog.setTitle(I18n.t("manual.title"));
        dialog.setHeaderText(null);

        Set<String> alreadyManual = service.getManualExams().stream()
                .map(e -> e.getCourse().getCode()).collect(Collectors.toSet());
        service.getCourses().stream()
                .filter(c -> !alreadyManual.contains(c.getCode()))
                .sorted(Comparator.comparing(Course::getCode))
                .forEach(course.getItems()::add);
        course.setConverter(new StringConverter<>() {
            @Override
            public String toString(Course c) {
                return c == null ? "" : I18n.t("manual.courseItem", c.getCode(), c.getStudentCount());
            }

            @Override
            public Course fromString(String text) {
                return null;
            }
        });
        course.setPrefWidth(300);
        course.valueProperty().addListener((o, a, b) -> updateLabels());

        ExamPeriod period = service.getPeriod();
        date.setConverter(ExamPeriodDialog.dateConverter());
        date.setValue(period.getStartDate());
        date.setPrefWidth(160);
        date.valueProperty().addListener((o, a, b) -> updateLabels());
        start.setPrefWidth(90);
        end.setPrefWidth(90);
        start.textProperty().addListener((o, a, b) -> updateLabels());
        end.textProperty().addListener((o, a, b) -> updateLabels());

        VBox rooms = new VBox(6);
        for (Classroom room : service.getClassrooms()) {
            CheckBox box = new CheckBox(room.getName() + " (" + room.getCapacity() + ")");
            box.setUserData(room);
            box.selectedProperty().addListener((o, a, b) -> updateLabels());
            roomBoxes.add(box);
            rooms.getChildren().add(box);
        }
        ScrollPane roomScroll = new ScrollPane(rooms);
        roomScroll.setPrefSize(200, 150);
        roomScroll.setFitToWidth(true);
        VBox seatInfo = new VBox(6, seats, small(I18n.t("manual.roomsHint")));

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, bold(I18n.t("manual.course")), course);
        grid.addRow(1, bold(I18n.t("manual.date")), new HBox(10, date, dayName));
        HBox times = new HBox(8, start, new Label(I18n.t("manual.to")), end, duration);
        times.setAlignment(Pos.CENTER_LEFT);
        grid.addRow(2, bold(I18n.t("manual.time")), times);
        grid.addRow(3, bold(I18n.t("manual.rooms")), new HBox(16, roomScroll, seatInfo));

        error.setWrapText(true);
        error.setMaxWidth(Double.MAX_VALUE);
        error.setStyle(ERROR_STYLE);
        show(error, false);

        VBox content = new VBox(12, small(I18n.t("manual.intro")), grid,
                small(I18n.t("manual.periodNote", I18n.period(period))), small(I18n.t("manual.rulesNote")), error);
        content.setPadding(new Insets(10, 4, 4, 4));
        content.setPrefWidth(640);
        dialog.getDialogPane().setContent(content);

        ButtonType addType = new ButtonType(I18n.t("manual.addButton"), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, addType);
        dialog.getDialogPane().lookupButton(addType).addEventFilter(ActionEvent.ACTION, event -> {
            if (!tryAdd()) {
                event.consume();
            }
        });
        updateLabels();
    }

    /** Shows the window and waits. Returns true if an exam was added. */
    public boolean showAndWait() {
        return dialog.showAndWait().filter(b -> b.getButtonData() == ButtonBar.ButtonData.OK_DONE).isPresent();
    }

    private boolean tryAdd() {
        List<String> problems = new ArrayList<>();
        Course chosen = course.getValue();
        LocalDate day = date.getValue();
        LocalTime from = time(start.getText());
        LocalTime to = time(end.getText());
        List<Classroom> rooms = chosenRooms();
        ExamPeriod period = service.getPeriod();

        if (chosen == null) {
            problems.add(I18n.t("manual.error.course"));
        }
        if (day == null || day.isBefore(period.getStartDate()) || day.isAfter(period.getEndDate())) {
            problems.add(I18n.t("manual.error.date", I18n.period(period)));
        }
        if (from == null || to == null) {
            problems.add(I18n.t("manual.error.time"));
        } else if (!to.isAfter(from)) {
            problems.add(I18n.t("manual.error.endBeforeStart"));
        }
        if (rooms.isEmpty()) {
            problems.add(I18n.t("manual.error.rooms"));
        }
        if (problems.isEmpty()) {
            ExamAssignment exam = service.manualExam(chosen, day, from, to, rooms);
            problems.addAll(service.addManualExam(exam));
        }
        if (problems.isEmpty()) {
            return true;
        }
        error.setText("⚠ " + String.join("\n⚠ ", problems));
        show(error, true);
        dialog.getDialogPane().getScene().getWindow().sizeToScene();
        return false;
    }

    private List<Classroom> chosenRooms() {
        List<Classroom> rooms = new ArrayList<>();
        for (CheckBox box : roomBoxes) {
            if (box.isSelected()) {
                rooms.add((Classroom) box.getUserData());
            }
        }
        return rooms;
    }

    private void updateLabels() {
        show(error, false);
        LocalDate day = date.getValue();
        dayName.setText(day == null ? "" : day.format(DateTimeFormatter.ofPattern("EEEE", I18n.getLocale())));

        LocalTime from = time(start.getText());
        LocalTime to = time(end.getText());
        if (from != null && to != null && to.isAfter(from)) {
            Duration length = Duration.between(from, to);
            duration.setText(length.toMinutesPart() == 0
                    ? I18n.t("manual.hours", length.toHours())
                    : I18n.t("manual.hoursMinutes", length.toHours(), length.toMinutesPart()));
        } else {
            duration.setText("");
        }

        int chosenSeats = chosenRooms().stream().mapToInt(Classroom::getCapacity).sum();
        Course chosen = course.getValue();
        if (chosen == null) {
            seats.setText(I18n.t("manual.seats", chosenSeats, "-"));
            seats.setStyle("");
        } else {
            boolean enough = chosenSeats >= chosen.getStudentCount();
            seats.setText(I18n.t("manual.seats", chosenSeats, chosen.getStudentCount()) + (enough ? " ✓" : ""));
            seats.setStyle(enough ? "-fx-text-fill: #2e7d32;" : "-fx-text-fill: #8a4b00;");
        }
    }

    private static LocalTime time(String text) {
        try {
            return LocalTime.parse(text.strip(), TIME);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static Label bold(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-weight: bold;");
        return label;
    }

    private static Label small(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle("-fx-font-size: 11px; -fx-text-fill: #666666;");
        return label;
    }

    private static void show(Label label, boolean visible) {
        label.setVisible(visible);
        label.setManaged(visible);
    }
}
