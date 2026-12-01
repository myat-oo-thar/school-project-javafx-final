package group;

import group.controller.DashboardController;
import javafx.application.Application;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class MainApp extends Application {

    public static final double BASE_FONT_SIZE = 16.25;
    public static final double MIN_ZOOM = 0.75;
    public static final double MAX_ZOOM = 1.50;
    private static final double ZOOM_STEP = 0.10;

    private static Stage primaryStage;
    private static String currentLibrarian = "";
    private static final DoubleProperty zoomScale = new SimpleDoubleProperty(0.9);
    private static final BooleanProperty darkMode = new SimpleBooleanProperty(false);

    @Override
    public void start(Stage stage) throws IOException {
        primaryStage = stage;
        primaryStage.setTitle("Library Management System");
        showLogin();
    }

    @Override
    public void stop() {
        AsyncExecutor.shutdown();
        DBConnection.shutdown();
    }

    public static void showLogin() throws IOException {
        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("/group/fxml/login.fxml"));
        Parent root = loader.load();
        Scene scene = new Scene(root, 550, 380);
        applyStylesheet(scene);
        installZoomShortcuts(scene);

        primaryStage.setTitle("Library Management System - Login");
        primaryStage.setResizable(true);
        primaryStage.setMinWidth(420);
        primaryStage.setMinHeight(340);
        primaryStage.setScene(scene);
        primaryStage.centerOnScreen();
        primaryStage.show();
    }

    public static void showDashboard(String librarian) throws IOException {
        currentLibrarian = librarian;
        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("/group/fxml/dashboard.fxml"));
        Parent root = loader.load();

        DashboardController controller = loader.getController();
        controller.setLibrarian(librarian);

        Scene scene = new Scene(root, 1180, 740);
        applyStylesheet(scene);
        installZoomShortcuts(scene);
        controller.bindResponsiveLayout(scene);

        primaryStage.setTitle("Library Management System");
        primaryStage.setResizable(true);
        primaryStage.setMinWidth(860);
        primaryStage.setMinHeight(600);
        primaryStage.setScene(scene);
        primaryStage.centerOnScreen();
        primaryStage.show();
    }

    public static void applyStylesheet(Scene scene) {
        String baseCss = getStylesheetUrl();
        if (baseCss != null && !scene.getStylesheets().contains(baseCss)) {
            scene.getStylesheets().add(baseCss);
        }
        syncDarkTheme(scene, darkMode.get());
        darkMode.addListener((obs, oldVal, isDark) -> syncDarkTheme(scene, isDark));
    }

    private static void syncDarkTheme(Scene scene, boolean isDark) {
        String darkCss = getDarkStylesheetUrl();
        if (darkCss == null || scene == null) {
            return;
        }
        if (isDark) {
            if (!scene.getStylesheets().contains(darkCss)) {
                scene.getStylesheets().add(darkCss);
            }
        } else {
            scene.getStylesheets().remove(darkCss);
        }
    }

    public static void toggleDarkMode() {
        darkMode.set(!darkMode.get());
    }

    public static boolean isDarkMode() {
        return darkMode.get();
    }

    public static ReadOnlyBooleanProperty darkModeProperty() {
        return darkMode;
    }

    public static void installZoomShortcuts(Scene scene) {
        applyZoomToScene(scene);
        zoomScale.addListener((obs, oldVal, newVal) -> applyZoomToScene(scene));

        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (!event.isShortcutDown()) {
                return;
            }
            KeyCode code = event.getCode();
            String text = event.getText();
            if (code == KeyCode.PLUS || code == KeyCode.EQUALS || code == KeyCode.ADD
                    || "+".equals(text) || "=".equals(text)) {
                zoomIn();
                event.consume();
            } else if (code == KeyCode.MINUS || code == KeyCode.SUBTRACT || "-".equals(text)) {
                zoomOut();
                event.consume();
            } else if (code == KeyCode.DIGIT0 || code == KeyCode.NUMPAD0) {
                resetZoom();
                event.consume();
            }
        });
    }

    public static void zoomIn() {
        adjustZoom(ZOOM_STEP);
    }

    public static void zoomOut() {
        adjustZoom(-ZOOM_STEP);
    }

    public static void adjustZoom(double delta) {
        double next = Math.round((zoomScale.get() + delta) * 100.0) / 100.0;
        next = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, next));
        zoomScale.set(next);
    }

    public static void resetZoom() {
        zoomScale.set(1.0);
    }

    private static void applyZoomToScene(Scene scene) {
        if (scene != null && scene.getRoot() != null) {
            scene.getRoot().setStyle(getRootFontSizeStyle());
        }
    }

    public static String getRootFontSizeStyle() {
        double scaledFont = BASE_FONT_SIZE * zoomScale.get();
        return String.format("-fx-font-size: %.2fpx;", scaledFont);
    }

    public static double getZoomScale() {
        return zoomScale.get();
    }

    public static ReadOnlyDoubleProperty zoomScaleProperty() {
        return zoomScale;
    }

    public static String getStylesheetUrl() {
        URL cssUrl = MainApp.class.getResource("/group/css/warm-library.css");
        return cssUrl != null ? cssUrl.toExternalForm() : null;
    }

    public static String getDarkStylesheetUrl() {
        URL cssUrl = MainApp.class.getResource("/group/css/dark-library.css");
        return cssUrl != null ? cssUrl.toExternalForm() : null;
    }

    public static String getCurrentLibrarian() {
        return currentLibrarian;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
