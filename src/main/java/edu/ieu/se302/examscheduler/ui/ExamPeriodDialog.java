package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.io.ExamPeriodReader;
import edu.ieu.se302.examscheduler.io.FileFormatException;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.ExamPeriod.SlotHours;

import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Exam Period Settings window (FR-3), as in docs/ui/SE302_Exam_Period_Settings_EN.png.
 * <p>
 * The user enters the start date, the number of exam days and the start and end time of each slot,
 * or loads them from an exam period file (section 7.3 of the Design Document). Save Settings
 * checks the values; if one is wrong, a message is shown and the window stays open.
 */
public class ExamPeriodDialog {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H:mm");
    private static final DateTimeFormatter TIME_OUT = DateTimeFormatter.ofPattern("HH:mm");
    private static final String ERROR_STYLE = "-fx-text-fill: #8a4b00; -fx-background-color: #fff4e0;"
            + " -fx-border-color: #e0a040; -fx-padding: 6 10 6 10;";

    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final DatePicker startDate = new DatePicker();
    private final Label dayName = new Label();
    private final Spinner<Integer> days = new Spinner<>(1, 366, 5);
    private final Label endDate = new Label();
    private final VBox slotRows = new VBox(6);
    private final List<TextField[]> slotFields = new ArrayList<>();
    private final Label summary = small("");
    private final Label error = new Label();
    private ExamPeriod saved;

    public ExamPeriodDialog(Window owner, ExamPeriod current) {
        dialog.initOwner(owner);
        dialog.setTitle(I18n.t("period.title"));
        dialog.setHeaderText(null);

        startDate.setConverter(dateConverter());
        days.setEditable(true);
        days.setPrefWidth(100);
        startDate.setPrefWidth(160);
        startDate.valueProperty().addListener((o, a, b) -> updateLabels());
        days.valueProperty().addListener((o, a, b) -> updateLabels());
        days.getEditor().textProperty().addListener((o, a, b) -> updateLabels());

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, bold(I18n.t("period.startDate")), startDate, dayName);
        grid.addRow(1, bold(I18n.t("period.days")), days, endDate);

        Button addSlot = new Button(I18n.t("period.addSlot"));
        addSlot.setOnAction(e -> addSlotAfterLast());
        Button removeSlot = new Button(I18n.t("period.removeSlot"));
        removeSlot.setOnAction(e -> removeLastSlot());
        Button load = new Button(I18n.t("period.loadFile"));
        load.setOnAction(e -> loadFromFile());
        for (Button b : List.of(addSlot, removeSlot, load)) {
            b.setMaxWidth(Double.MAX_VALUE);
        }
        VBox buttons = new VBox(8, addSlot, removeSlot, load);
        buttons.setPrefWidth(170);
        HBox slots = new HBox(24, slotRows, buttons);

        error.setWrapText(true);
        error.setMaxWidth(Double.MAX_VALUE);
        error.setStyle(ERROR_STYLE);
        show(error, false);

        VBox content = new VBox(10, small(I18n.t("period.intro")), grid, bold(I18n.t("period.slots")), slots,
                summary, error, new Separator(), small(I18n.t("period.fileNote")));
        content.setPadding(new Insets(10, 4, 4, 4));
        content.setPrefWidth(640);
        dialog.getDialogPane().setContent(content);

        ButtonType saveType = new ButtonType(I18n.t("period.save"), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, saveType);
        dialog.getDialogPane().lookupButton(saveType).addEventFilter(ActionEvent.ACTION, event -> {
            if (!trySave()) {
                event.consume();
            }
        });

        fill(current);
    }

    /** Shows the window and waits. Returns the new exam period, or empty if the user cancelled. */
    public Optional<ExamPeriod> showAndWait() {
        boolean ok = dialog.showAndWait().filter(b -> b.getButtonData() == ButtonBar.ButtonData.OK_DONE).isPresent();
        return ok ? Optional.ofNullable(saved) : Optional.empty();
    }

    // ---------------------------------------------------------------- values

    private void fill(ExamPeriod period) {
        startDate.setValue(period.getStartDate());
        days.getValueFactory().setValue(period.getNumberOfDays());
        days.getEditor().setText(String.valueOf(period.getNumberOfDays()));
        slotRows.getChildren().clear();
        slotFields.clear();
        slotRows.getChildren().add(slotHeader());
        for (SlotHours hours : period.getSlotHours()) {
            addSlot(hours.start().format(TIME_OUT), hours.end().format(TIME_OUT));
        }
        updateLabels();
    }

    private boolean trySave() {
        try {
            saved = readPeriod();
            return true;
        } catch (IllegalArgumentException e) {
            error.setText(e.getMessage());
            show(error, true);
            dialog.getDialogPane().getScene().getWindow().sizeToScene();
            return false;
        }
    }

    /** Builds the exam period from the fields. The message of the exception is shown to the user. */
    private ExamPeriod readPeriod() {
        LocalDate start = startDate.getValue();
        if (start == null) {
            throw new IllegalArgumentException(I18n.t("period.error.date"));
        }
        int numberOfDays = numberOfDays();
        if (numberOfDays < 1) {
            throw new IllegalArgumentException(I18n.t("period.error.days"));
        }
        if (slotFields.isEmpty()) {
            throw new IllegalArgumentException(I18n.t("period.error.noSlots"));
        }
        List<SlotHours> hours = new ArrayList<>();
        for (int i = 0; i < slotFields.size(); i++) {
            LocalTime from = time(slotFields.get(i)[0].getText(), i + 1);
            LocalTime to = time(slotFields.get(i)[1].getText(), i + 1);
            if (!to.isAfter(from)) {
                throw new IllegalArgumentException(I18n.t("period.error.endBeforeStart", i + 1));
            }
            if (!hours.isEmpty() && from.isBefore(hours.get(hours.size() - 1).end())) {
                throw new IllegalArgumentException(I18n.t("period.error.overlap", i + 1, i));
            }
            hours.add(new SlotHours(from, to));
        }
        return new ExamPeriod(start, numberOfDays, hours);
    }

    private int numberOfDays() {
        try {
            return Integer.parseInt(days.getEditor().getText().strip());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static LocalTime time(String text, int slot) {
        try {
            return LocalTime.parse(text.strip(), TIME);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(I18n.t("period.error.time", slot, text.strip()));
        }
    }

    private void updateLabels() {
        LocalDate start = startDate.getValue();
        int n = numberOfDays();
        dayName.setText(start == null ? "" : start.format(DateTimeFormatter.ofPattern("EEEE", I18n.getLocale())));
        endDate.setText(start == null || n < 1 ? ""
                : I18n.t("period.endsOn", I18n.shortDate(start.plusDays(n - 1L)),
                start.plusDays(n - 1L).format(DateTimeFormatter.ofPattern("EEEE", I18n.getLocale()))));
        summary.setText(n < 1 ? "" : I18n.t("period.summary", n, slotFields.size(), n * slotFields.size()));
    }

    // ---------------------------------------------------------------- slot rows

    private HBox slotHeader() {
        Label slot = bold(I18n.t("period.slot"));
        slot.setPrefWidth(50);
        Label start = bold(I18n.t("period.start"));
        start.setPrefWidth(110);
        return new HBox(10, slot, start, bold(I18n.t("period.end")));
    }

    private void addSlot(String start, String end) {
        TextField from = new TextField(start);
        TextField to = new TextField(end);
        from.setPrefWidth(110);
        to.setPrefWidth(110);
        from.textProperty().addListener((o, a, b) -> show(error, false));
        to.textProperty().addListener((o, a, b) -> show(error, false));
        Label number = new Label(String.valueOf(slotFields.size() + 1));
        number.setPrefWidth(50);
        HBox row = new HBox(10, number, from, to);
        row.setAlignment(Pos.CENTER_LEFT);
        slotFields.add(new TextField[]{from, to});
        slotRows.getChildren().add(row);
        updateLabels();
    }

    /** A new slot 30 minutes after the last one, 2 hours long (the user can change it). */
    private void addSlotAfterLast() {
        LocalTime start = LocalTime.of(9, 0);
        if (!slotFields.isEmpty()) {
            try {
                start = LocalTime.parse(slotFields.get(slotFields.size() - 1)[1].getText().strip(), TIME).plusMinutes(30);
            } catch (DateTimeParseException e) {
                // keep 09:00; the user fixes the times
            }
        }
        addSlot(start.format(TIME_OUT), start.plusHours(2).format(TIME_OUT));
    }

    private void removeLastSlot() {
        if (slotFields.isEmpty()) {
            return;
        }
        slotFields.remove(slotFields.size() - 1);
        slotRows.getChildren().remove(slotRows.getChildren().size() - 1);
        updateLabels();
    }

    private void loadFromFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.t("period.loadFile"));
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter(I18n.t("files.csv"), "*.csv", "*.txt"),
                new FileChooser.ExtensionFilter(I18n.t("files.all"), "*.*"));
        File file = chooser.showOpenDialog(dialog.getDialogPane().getScene().getWindow());
        if (file == null) {
            return;
        }
        try {
            fill(new ExamPeriodReader().read(file.toPath()));
            show(error, false);
        } catch (FileFormatException e) {
            error.setText("⚠ " + FileErrorText.of(e) + "\n" + I18n.t("period.error.file"));
            show(error, true);
        } catch (IOException e) {
            error.setText("⚠ " + FileErrorText.of(e, file.getName()));
            show(error, true);
        }
        dialog.getDialogPane().getScene().getWindow().sizeToScene();
    }

    /** Dates are written as 09.11.2026 in both languages, as in the screen sketches. */
    static StringConverter<LocalDate> dateConverter() {
        DateTimeFormatter format = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        return new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return date == null ? "" : date.format(format);
            }

            @Override
            public LocalDate fromString(String text) {
                if (text == null || text.isBlank()) {
                    return null;
                }
                try {
                    return LocalDate.parse(text.strip(), DateTimeFormatter.ofPattern("d.M.yyyy"));
                } catch (DateTimeParseException e) {
                    return null;
                }
            }
        };
    }

    // ---------------------------------------------------------------- layout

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
