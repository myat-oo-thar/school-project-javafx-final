package group.controller;

import group.AsyncExecutor;
import group.DBConnection;
import group.model.Librarian;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class LibrariansController {

    @FXML
    private TextField searchField;

    @FXML
    private Button editButton;

    @FXML
    private Button deleteButton;

    @FXML
    private ProgressIndicator loadingIndicator;

    @FXML
    private TableView<Librarian> librariansTable;

    @FXML
    private TableColumn<Librarian, Integer> idCol;

    @FXML
    private TableColumn<Librarian, String> nameCol;

    @FXML
    private TableColumn<Librarian, String> emailCol;

    @FXML
    private TableColumn<Librarian, String> phoneCol;

    @FXML
    private TableColumn<Librarian, String> roleCol;

    private final ObservableList<Librarian> masterLibrarians = FXCollections.observableArrayList();
    private FilteredList<Librarian> filteredLibrarians;

    @FXML
    public void initialize() {
        idCol.setCellValueFactory(new PropertyValueFactory<>("userId"));
        nameCol.setCellValueFactory(new PropertyValueFactory<>("userName"));
        emailCol.setCellValueFactory(new PropertyValueFactory<>("email"));
        phoneCol.setCellValueFactory(new PropertyValueFactory<>("phone"));
        roleCol.setCellValueFactory(new PropertyValueFactory<>("role"));

        bindProportionalColumnWidths();

        filteredLibrarians = new FilteredList<>(masterLibrarians, l -> true);
        SortedList<Librarian> sortedLibrarians = new SortedList<>(filteredLibrarians);
        sortedLibrarians.comparatorProperty().bind(librariansTable.comparatorProperty());
        librariansTable.setItems(sortedLibrarians);

        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilter());

        librariansTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            boolean hasSelection = newSel != null;
            editButton.setDisable(!hasSelection);
            deleteButton.setDisable(!hasSelection);
        });

        loadLibrariansAsync();
    }

    @SuppressWarnings("deprecation")
    private void bindProportionalColumnWidths() {
        librariansTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        idCol.setMaxWidth(1f * Integer.MAX_VALUE * 14);
        nameCol.setMaxWidth(1f * Integer.MAX_VALUE * 24);
        emailCol.setMaxWidth(1f * Integer.MAX_VALUE * 26);
        phoneCol.setMaxWidth(1f * Integer.MAX_VALUE * 18);
        roleCol.setMaxWidth(1f * Integer.MAX_VALUE * 18);
    }

    private void applyFilter() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();
        filteredLibrarians.setPredicate(librarian -> {
            if (query.isEmpty()) {
                return true;
            }
            String name = librarian.getUserName() == null ? "" : librarian.getUserName().toLowerCase();
            return name.contains(query);
        });
    }

    private void loadLibrariansAsync() {
        AsyncExecutor.run(
                this::fetchLibrariansFromDb,
                loadingIndicator,
                librarians -> {
                    masterLibrarians.setAll(librarians);
                    applyFilter();
                },
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to load librarians.");
                }
        );
    }

    private List<Librarian> fetchLibrariansFromDb() throws Exception {
        List<Librarian> list = new ArrayList<>();
        String sql = "SELECT * FROM users";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Librarian(
                        rs.getInt(1),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getString(5)
                ));
            }
        }
        return list;
    }

    @FXML
    private void handleReset() {
        searchField.clear();
        loadLibrariansAsync();
    }

    @FXML
    private void handleAddLibrarian() {
        showLibrarianDialog(null);
    }

    @FXML
    private void handleEditLibrarian() {
        Librarian selected = librariansTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            showLibrarianDialog(selected);
        }
    }

    @FXML
    private void handleDeleteLibrarian() {
        Librarian selected = librariansTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        if (!DialogHelper.confirmDelete("librarian \"" + selected.getUserName() + "\"")) {
            return;
        }

        AsyncExecutor.run(
                () -> {
                    String sql = "DELETE FROM users WHERE userId = ?";
                    try (Connection conn = DBConnection.getConnection();
                         PreparedStatement pstmt = conn.prepareStatement(sql)) {
                        pstmt.setInt(1, selected.getUserId());
                        pstmt.executeUpdate();
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadLibrariansAsync(),
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to delete librarian.");
                }
        );
    }

    private void showLibrarianDialog(Librarian existing) {
        boolean isEdit = existing != null;
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(isEdit ? "Edit Librarian" : "Add New Librarian");
        DialogHelper.applyTheme(dialog);

        ButtonType saveBtnType = new ButtonType(isEdit ? "Update" : "Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtnType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));

        TextField nameField = new TextField(isEdit ? existing.getUserName() : "");
        TextField emailField = new TextField(isEdit ? existing.getEmail() : "");
        TextField phoneField = new TextField(isEdit ? existing.getPhone() : "");
        TextField roleField = new TextField(isEdit ? existing.getRole() : "");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText(isEdit ? "Leave blank to keep current" : "Enter password");

        nameField.setPrefWidth(220);

        grid.addRow(0, new Label("Librarian Name:"), nameField);
        grid.addRow(1, new Label("Email:"), emailField);
        grid.addRow(2, new Label("Phone:"), phoneField);
        grid.addRow(3, new Label("Role:"), roleField);
        grid.addRow(4, new Label("Password:"), passwordField);

        dialog.getDialogPane().setContent(DialogHelper.wrapForm(grid));

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isEmpty() || result.get() != saveBtnType) {
            return;
        }

        String name = nameField.getText().trim();
        String email = emailField.getText().trim();
        String phone = phoneField.getText().trim();
        String role = roleField.getText().trim();
        String password = passwordField.getText();

        if (name.isEmpty() || email.isEmpty() || phone.isEmpty() || role.isEmpty() || (!isEdit && password.isEmpty())) {
            DialogHelper.showWarning("Validation", "Please fill in all required fields.");
            return;
        }

        AsyncExecutor.run(
                () -> {
                    if (isEdit) {
                        boolean updatePassword = !password.isEmpty();
                        String sql = updatePassword
                                ? "UPDATE users SET userName = ?, email = ?, phone = ?, role = ?, password = ? WHERE userId = ?"
                                : "UPDATE users SET userName = ?, email = ?, phone = ?, role = ? WHERE userId = ?";
                        try (Connection conn = DBConnection.getConnection();
                             PreparedStatement pstmt = conn.prepareStatement(sql)) {
                            pstmt.setString(1, name);
                            pstmt.setString(2, email);
                            pstmt.setString(3, phone);
                            pstmt.setString(4, role);
                            if (updatePassword) {
                                pstmt.setString(5, password);
                                pstmt.setInt(6, existing.getUserId());
                            } else {
                                pstmt.setInt(5, existing.getUserId());
                            }
                            pstmt.executeUpdate();
                        }
                    } else {
                        String sql = "INSERT INTO users(userName, email, phone, role, password) VALUES (?, ?, ?, ?, ?)";
                        try (Connection conn = DBConnection.getConnection();
                             PreparedStatement pstmt = conn.prepareStatement(sql)) {
                            pstmt.setString(1, name);
                            pstmt.setString(2, email);
                            pstmt.setString(3, phone);
                            pstmt.setString(4, role);
                            pstmt.setString(5, password);
                            pstmt.executeUpdate();
                        }
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadLibrariansAsync(),
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", isEdit ? "Failed to update librarian." : "Failed to add librarian.");
                }
        );
    }
}
