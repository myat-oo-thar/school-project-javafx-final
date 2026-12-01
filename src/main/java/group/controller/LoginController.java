package group.controller;

import group.AsyncExecutor;
import group.DBConnection;
import group.MainApp;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class LoginController {

    @FXML
    private TextField usernameField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private Label statusLabel;

    @FXML
    private ProgressIndicator loadingIndicator;

    @FXML
    private Button loginButton;

    @FXML
    private void handleLogin() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showStatus("Please enter both username and password.");
            return;
        }

        hideStatus();
        loginButton.setDisable(true);

        AsyncExecutor.run(
                () -> authenticate(username, password),
                loadingIndicator,
                authenticated -> {
                    loginButton.setDisable(false);
                    if (authenticated) {
                        try {
                            MainApp.showDashboard(username);
                        } catch (Exception ex) {
                            ex.printStackTrace();
                            showStatus("Failed to open dashboard.");
                        }
                    } else {
                        passwordField.clear();
                        showStatus("Invalid username or password.");
                    }
                },
                ex -> {
                    loginButton.setDisable(false);
                    ex.printStackTrace();
                    showStatus("Database error: " + ex.getMessage());
                }
        );
    }

    private boolean authenticate(String username, String password) throws Exception {
        String sql = "SELECT 1 FROM users WHERE userName = ? AND password = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username);
            pstmt.setString(2, password);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void showStatus(String message) {
        statusLabel.setText(message);
        statusLabel.setVisible(true);
        statusLabel.setManaged(true);
    }

    private void hideStatus() {
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);
    }
}
