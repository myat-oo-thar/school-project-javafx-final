package group.controller;

import group.AsyncExecutor;
import group.DBConnection;
import group.model.ReturnRecord;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ReturnsController {

    @FXML
    private Button editButton;

    @FXML
    private Button deleteButton;

    @FXML
    private ProgressIndicator loadingIndicator;

    @FXML
    private TableView<ReturnRecord> returnsTable;

    @FXML
    private TableColumn<ReturnRecord, Integer> returnIdCol;

    @FXML
    private TableColumn<ReturnRecord, Integer> borrowIdCol;

    @FXML
    private TableColumn<ReturnRecord, String> borrowDateCol;

    @FXML
    private TableColumn<ReturnRecord, String> returnDateCol;

    @FXML
    private TableColumn<ReturnRecord, Double> fineCol;

    private final ObservableList<ReturnRecord> returnList = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        returnIdCol.setCellValueFactory(new PropertyValueFactory<>("returnId"));
        borrowIdCol.setCellValueFactory(new PropertyValueFactory<>("borrowId"));
        borrowDateCol.setCellValueFactory(new PropertyValueFactory<>("borrowDate"));
        returnDateCol.setCellValueFactory(new PropertyValueFactory<>("returnDate"));
        fineCol.setCellValueFactory(new PropertyValueFactory<>("fine"));

        bindProportionalColumnWidths();

        returnsTable.setItems(returnList);
        returnsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            boolean hasSelection = newSel != null;
            editButton.setDisable(!hasSelection);
            deleteButton.setDisable(!hasSelection);
        });

        loadReturnsAsync();
    }

    @SuppressWarnings("deprecation")
    private void bindProportionalColumnWidths() {
        returnsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        returnIdCol.setMaxWidth(1f * Integer.MAX_VALUE * 16);
        borrowIdCol.setMaxWidth(1f * Integer.MAX_VALUE * 16);
        borrowDateCol.setMaxWidth(1f * Integer.MAX_VALUE * 24);
        returnDateCol.setMaxWidth(1f * Integer.MAX_VALUE * 24);
        fineCol.setMaxWidth(1f * Integer.MAX_VALUE * 20);
    }

    private void loadReturnsAsync() {
        AsyncExecutor.run(
                this::fetchReturnsFromDb,
                loadingIndicator,
                returnList::setAll,
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to load return records.");
                }
        );
    }

    private List<ReturnRecord> fetchReturnsFromDb() throws Exception {
        List<ReturnRecord> list = new ArrayList<>();
        String sql = "SELECT returnId, borrowId, borrowDate, returnDate, fine FROM returns";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new ReturnRecord(
                        rs.getInt(1),
                        rs.getInt(2),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getDouble(5)
                ));
            }
        }
        return list;
    }

    @FXML
    private void handleRefresh() {
        loadReturnsAsync();
    }

    @FXML
    private void handleAddReturn() {
        showReturnDialog(null);
    }

    @FXML
    private void handleEditReturn() {
        ReturnRecord selected = returnsTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            showReturnDialog(selected);
        }
    }

    @FXML
    private void handleDeleteReturn() {
        ReturnRecord selected = returnsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        if (!DialogHelper.confirmDelete("return record #" + selected.getReturnId())) {
            return;
        }

        AsyncExecutor.run(
                () -> {
                    String sql = "DELETE FROM returns WHERE returnId = ?";
                    try (Connection conn = DBConnection.getConnection();
                         PreparedStatement pstmt = conn.prepareStatement(sql)) {
                        pstmt.setInt(1, selected.getReturnId());
                        pstmt.executeUpdate();
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadReturnsAsync(),
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to delete return record.");
                }
        );
    }

    private void showReturnDialog(ReturnRecord existing) {
        boolean isEdit = existing != null;
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(isEdit ? "Edit Return Record" : "Add New Return");
        DialogHelper.applyTheme(dialog);

        ButtonType saveBtnType = new ButtonType(isEdit ? "Update" : "Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtnType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));

        TextField borrowIdField = new TextField(isEdit ? String.valueOf(existing.getBorrowId()) : "");
        DatePicker borrowDatePicker = new DatePicker();
        DatePicker returnDatePicker = new DatePicker();
        TextField fineField = new TextField(isEdit ? String.valueOf(existing.getFine()) : "0");

        DialogHelper.configureDatePicker(
                borrowDatePicker,
                isEdit ? DialogHelper.parseDateOrDefault(existing.getBorrowDate(), LocalDate.now()) : LocalDate.now()
        );
        DialogHelper.configureDatePicker(
                returnDatePicker,
                isEdit ? DialogHelper.parseDateOrDefault(existing.getReturnDate(), LocalDate.now()) : LocalDate.now()
        );

        borrowIdField.setPrefWidth(210);
        borrowDatePicker.setPrefWidth(210);
        returnDatePicker.setPrefWidth(210);

        grid.addRow(0, new Label("Borrow ID:"), borrowIdField);
        grid.addRow(1, new Label("Borrow Date:"), borrowDatePicker);
        grid.addRow(2, new Label("Return Date:"), returnDatePicker);
        grid.addRow(3, new Label("Fine:"), fineField);

        dialog.getDialogPane().setContent(DialogHelper.wrapForm(grid));

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isEmpty() || result.get() != saveBtnType) {
            return;
        }

        int borrowId;
        double fine;
        try {
            borrowId = Integer.parseInt(borrowIdField.getText().trim());
            fine = Double.parseDouble(fineField.getText().trim());
        } catch (NumberFormatException ex) {
            DialogHelper.showWarning("Validation", "Borrow ID and Fine must be valid numbers.");
            return;
        }

        if (borrowDatePicker.getValue() == null || returnDatePicker.getValue() == null) {
            DialogHelper.showWarning("Validation", "Please select both dates.");
            return;
        }

        String borrowDateStr = DialogHelper.ISO_DATE.format(borrowDatePicker.getValue());
        String returnDateStr = DialogHelper.ISO_DATE.format(returnDatePicker.getValue());

        AsyncExecutor.run(
                () -> {
                    if (isEdit) {
                        String sql = "UPDATE returns SET borrowId = ?, borrowDate = ?, returnDate = ?, fine = ? WHERE returnId = ?";
                        try (Connection conn = DBConnection.getConnection();
                             PreparedStatement pstmt = conn.prepareStatement(sql)) {
                            pstmt.setInt(1, borrowId);
                            pstmt.setString(2, borrowDateStr);
                            pstmt.setString(3, returnDateStr);
                            pstmt.setDouble(4, fine);
                            pstmt.setInt(5, existing.getReturnId());
                            pstmt.executeUpdate();
                        }
                    } else {
                        String sql = "INSERT INTO returns(borrowId, borrowDate, returnDate, fine) VALUES (?, ?, ?, ?)";
                        try (Connection conn = DBConnection.getConnection();
                             PreparedStatement pstmt = conn.prepareStatement(sql)) {
                            pstmt.setInt(1, borrowId);
                            pstmt.setString(2, borrowDateStr);
                            pstmt.setString(3, returnDateStr);
                            pstmt.setDouble(4, fine);
                            pstmt.executeUpdate();
                        }
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadReturnsAsync(),
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", isEdit ? "Failed to update return record." : "Failed to add return record.");
                }
        );
    }
}
