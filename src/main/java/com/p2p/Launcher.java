package com.p2p;

import javafx.application.Application;
import javafx.stage.Stage;
import com.p2p.ui.MainController;

public class Launcher extends Application {
    @Override
    public void start(Stage primaryStage) {
        MainController controller = new MainController();
        controller.start(primaryStage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}