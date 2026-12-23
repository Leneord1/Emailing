package app.sentinel;

import app.sentinel.composition.CompositionRoot;
import app.sentinel.infrastructure.AppPaths;
import app.sentinel.presentation.MainWindow;
import atlantafx.base.theme.PrimerLight;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

public final class SentinelApp extends Application {
    private CompositionRoot root;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        root = new CompositionRoot(AppPaths.defaultPaths());
        root.start();
        MainWindow window = new MainWindow(root);
        Scene scene = new Scene(window, 1180, 760);
        scene.getStylesheets().add(getClass().getResource("/ui/app.css").toExternalForm());
        stage.setTitle("Sentinel");
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> {
            root.close();
            Platform.exit();
        });
        stage.show();
    }

    @Override
    public void stop() {
        if (root != null) {
            root.close();
        }
    }
}
