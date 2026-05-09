package gui;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {
  @Override
  public void start(Stage stage) {
    MainController controller = new MainController();
    Scene scene = new Scene(controller.getView(), 1200, 800);
    stage.setTitle("RR vs SJF Scheduling Simulator");
    stage.setScene(scene);

    // Full screen + responsive layout
    stage.setMaximized(true);
    stage.setFullScreen(true);
    stage.show();
  }

  public static void main(String[] args) {
    launch(args);
  }
}

