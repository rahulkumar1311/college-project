package com.rahul.jodaan;

import com.rahul.jodaan.repository.DatabaseManager;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Objects;

/**
 * Entry point for Jodaan - Intelligent Opportunity Network for Bihar College Students.
 */
public class MainApp extends Application {

    private static Stage primaryStage;

    @Override
    public void start(Stage stage) {
        primaryStage = stage;
        DatabaseManager.initializeDatabase();

        primaryStage.setTitle("Jodaan — Right student. Right opportunity. Right match.");
        var screen = Screen.getPrimary().getVisualBounds();
        primaryStage.setMinWidth(Math.min(1024, screen.getWidth()));
        primaryStage.setMinHeight(Math.min(620, screen.getHeight()));
        showLoginScreen();
        primaryStage.show();
    }

    public static void showLoginScreen() {
        setScene("/com/rahul/jodaan/view/Login.fxml");
    }

    public static void showMainLayout() {
        setScene("/com/rahul/jodaan/view/MainLayout.fxml");
    }

    private static void setScene(String fxmlPath) {
        try {
            Parent root = FXMLLoader.load(Objects.requireNonNull(MainApp.class.getResource(fxmlPath)));
            Scene scene = primaryStage.getScene();
            if (scene == null) {
                var bounds = Screen.getPrimary().getVisualBounds();
                scene = new Scene(root, Math.min(1280, bounds.getWidth() - 24),
                        Math.min(800, bounds.getHeight() - 48));
                scene.getStylesheets().add(
                        Objects.requireNonNull(MainApp.class.getResource("/com/rahul/jodaan/css/jodaan.css")).toExternalForm());
                primaryStage.setScene(scene);
            } else {
                scene.setRoot(root);
            }
        } catch (IOException e) {
            throw new RuntimeException("Unable to load FXML: " + fxmlPath, e);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
