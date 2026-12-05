package edu.ieu.se302.examscheduler;

import edu.ieu.se302.examscheduler.ui.MainWindow;

import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Entry point of the Exam Scheduler desktop application.
 * It opens the main window; the screens are in the ui package.
 */
public class App extends Application {

    public static final String APP_TITLE = "Exam Scheduler";

    @Override
    public void start(Stage stage) {
        new MainWindow(stage).show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}