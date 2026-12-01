package group.controller;

import group.MainApp;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.ScrollPane;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

public final class DialogHelper {

    public static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private DialogHelper() {
    }

    public static void applyTheme(Dialog<?> dialog) {
        String css = MainApp.getStylesheetUrl();
        if (css != null) {
            dialog.getDialogPane().getStylesheets().add(css);
        }
        if (MainApp.isDarkMode()) {
            String darkCss = MainApp.getDarkStylesheetUrl();
            if (darkCss != null) {
                dialog.getDialogPane().getStylesheets().add(darkCss);
            }
        }
        dialog.getDialogPane().setStyle(MainApp.getRootFontSizeStyle());
    }

    public static ScrollPane wrapForm(Node content) {
        ScrollPane scrollPane = new ScrollPane(content);
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.setMaxHeight(450 * MainApp.getZoomScale());
        scrollPane.getStyleClass().add("dialog-scroll");
        return scrollPane;
    }

    public static void showWarning(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        applyTheme(alert);
        alert.showAndWait();
    }

    public static void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        applyTheme(alert);
        alert.showAndWait();
    }

    public static boolean confirmDelete(String itemDescription) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirm Delete");
        alert.setHeaderText(null);
        alert.setContentText("Delete " + itemDescription + "?");
        applyTheme(alert);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    public static void configureDatePicker(DatePicker picker, LocalDate initialDate) {
        picker.setConverter(new StringConverter<LocalDate>() {
            @Override
            public String toString(LocalDate date) {
                return date != null ? ISO_DATE.format(date) : "";
            }

            @Override
            public LocalDate fromString(String string) {
                if (string == null || string.trim().isEmpty()) {
                    return null;
                }
                return LocalDate.parse(string.trim(), ISO_DATE);
            }
        });
        picker.setPromptText("yyyy-MM-dd");
        if (initialDate != null) {
            picker.setValue(initialDate);
        }
    }

    public static LocalDate parseDateOrDefault(String text, LocalDate fallback) {
        if (text == null || text.trim().isEmpty()) {
            return fallback;
        }
        try {
            return LocalDate.parse(text.trim(), ISO_DATE);
        } catch (DateTimeParseException ex) {
            return fallback;
        }
    }
}
