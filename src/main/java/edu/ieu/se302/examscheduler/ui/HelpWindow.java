package edu.ieu.se302.examscheduler.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.List;

/**
 * Help > User Guide (F1), as in docs/ui/SE302_Help_Window_EN.png: the topics on the left and the
 * text of the chosen topic on the right, in the language in use. The window does not block the
 * main window, so the user can read the guide while working.
 */
public class HelpWindow {

    private static Stage open;

    private final Stage stage = new Stage();
    private final List<HelpContent.Topic> topics = HelpContent.load(I18n.getLocale());
    private final ListView<String> topicList = new ListView<>();
    private final VBox page = new VBox(10);
    private final ScrollPane scroll = new ScrollPane(page);

    private HelpWindow(Window owner) {
        stage.initOwner(owner);
        stage.setTitle(I18n.t("help.title"));

        topics.forEach(t -> topicList.getItems().add(t.title()));
        topicList.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> showTopic(b.intValue()));
        topicList.setPrefWidth(250);
        topicList.setMinWidth(220);
        Label topicsTitle = new Label(I18n.t("help.topics"));
        topicsTitle.setStyle("-fx-font-weight: bold;");
        VBox left = new VBox(8, topicsTitle, topicList);
        left.setMinWidth(220);
        VBox.setVgrow(topicList, Priority.ALWAYS);

        page.setPadding(new Insets(4, 18, 18, 4));
        scroll.setFitToWidth(true);
        HBox.setHgrow(scroll, Priority.ALWAYS);
        HBox center = new HBox(14, left, scroll);

        Label hint = new Label(I18n.t("help.hint"));
        hint.setStyle("-fx-font-size: 11px; -fx-text-fill: #666666;");
        Button close = new Button(I18n.t("help.close"));
        close.setDefaultButton(true);
        close.setOnAction(e -> stage.close());
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox bottom = new HBox(10, hint, space, close);
        bottom.setAlignment(Pos.CENTER_LEFT);

        BorderPane root = new BorderPane(center);
        root.setBottom(new VBox(10, new Separator(), bottom));
        root.setPadding(new Insets(14));
        stage.setScene(new Scene(root, 900, 600));
        stage.setOnHidden(e -> open = null);

        topicList.getSelectionModel().select(0);
    }

    /** Opens the guide, or brings it to the front if it is already open. */
    public static void show(Window owner) {
        if (open == null) {
            open = new HelpWindow(owner).stage;
        }
        open.show();
        open.toFront();
    }

    /** Closes the guide (for example when the language changes; it opens again in the new language). */
    public static void closeIfOpen() {
        if (open != null) {
            open.close();
        }
    }

    private void showTopic(int index) {
        page.getChildren().clear();
        if (index < 0 || index >= topics.size()) {
            return;
        }
        HelpContent.Topic topic = topics.get(index);
        Label title = new Label(topic.title());
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        page.getChildren().addAll(title, new Separator());
        for (HelpContent.Block block : topic.blocks()) {
            Label text = new Label(block.text());
            text.setWrapText(!block.code());
            text.setMaxWidth(Double.MAX_VALUE);
            if (block.code()) {
                text.setStyle("-fx-font-family: 'Consolas', 'Courier New', monospace; -fx-background-color: #f4f4f4;"
                        + " -fx-padding: 6 10 6 10;");
            } else {
                text.setStyle("-fx-font-size: 13px;");
            }
            page.getChildren().add(text);
        }
        scroll.setVvalue(0);
    }
}
