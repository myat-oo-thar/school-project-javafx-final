package group.controller;

import group.AsyncExecutor;
import group.DBConnection;
import group.model.Borrow;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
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
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class BorrowsController {

    @FXML
    private Button returnButton;

    @FXML
    private Button editButton;

    @FXML
    private Button deleteButton;

    @FXML
    private ProgressIndicator loadingIndicator;

    @FXML
    private TableView<Borrow> borrowsTable;

    @FXML
    private TableColumn<Borrow, Integer> borrowIdCol;

    @FXML
    private TableColumn<Borrow, Integer> bookIdCol;

    @FXML
    private TableColumn<Borrow, String> bookNameCol;

    @FXML
    private TableColumn<Borrow, Integer> memberIdCol;

    @FXML
    private TableColumn<Borrow, String> borrowDateCol;

    @FXML
    private TableColumn<Borrow, String> dueDateCol;

    private final ObservableList<Borrow> borrowList = FXCollections.observableArrayList();

    private static class IdOption {
        final int id;
        final String name;
        final String label;

        IdOption(int id, String name) {
            this.id = id;
            this.name = name == null ? "" : name.trim();
            this.label = id + " (" + this.name + ")";
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static class DropdownData {
        final List<IdOption> availableBooks;
        final List<IdOption> members;

        DropdownData(List<IdOption> availableBooks, List<IdOption> members) {
            this.availableBooks = availableBooks;
            this.members = members;
        }
    }

    @FXML
    public void initialize() {
        borrowIdCol.setCellValueFactory(new PropertyValueFactory<>("borrowId"));
        bookIdCol.setCellValueFactory(new PropertyValueFactory<>("bookId"));
        bookNameCol.setCellValueFactory(new PropertyValueFactory<>("bookName"));
        memberIdCol.setCellValueFactory(new PropertyValueFactory<>("memberId"));
        borrowDateCol.setCellValueFactory(new PropertyValueFactory<>("borrowDate"));
        dueDateCol.setCellValueFactory(new PropertyValueFactory<>("dueDate"));

        bindProportionalColumnWidths();

        borrowsTable.setItems(borrowList);
        borrowsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            boolean hasSelection = newSel != null;
            returnButton.setDisable(!hasSelection);
            editButton.setDisable(!hasSelection);
            deleteButton.setDisable(!hasSelection);
        });

        loadBorrowsAsync();
    }

    @SuppressWarnings("deprecation")
    private void bindProportionalColumnWidths() {
        borrowsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        borrowIdCol.setMaxWidth(1f * Integer.MAX_VALUE * 11);
        bookIdCol.setMaxWidth(1f * Integer.MAX_VALUE * 11);
        bookNameCol.setMaxWidth(1f * Integer.MAX_VALUE * 27);
        memberIdCol.setMaxWidth(1f * Integer.MAX_VALUE * 13);
        borrowDateCol.setMaxWidth(1f * Integer.MAX_VALUE * 19);
        dueDateCol.setMaxWidth(1f * Integer.MAX_VALUE * 19);
    }

    private void loadBorrowsAsync() {
        AsyncExecutor.run(
                this::fetchBorrowsFromDb,
                loadingIndicator,
                borrowList::setAll,
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to load borrows.");
                }
        );
    }

    private List<Borrow> fetchBorrowsFromDb() throws Exception {
        List<Borrow> list = new ArrayList<>();
        String sql = "SELECT br.borrowId, COALESCE(b.bookTitle, '') AS bookName, "
                + "br.bookID, br.memberId, br.borrowDate, br.dueDate "
                + "FROM borrows br "
                + "LEFT JOIN booklist b ON br.bookID = b.bookID "
                + "ORDER BY br.borrowId";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Borrow(
                        rs.getInt(1),
                        rs.getString(2),
                        rs.getInt(3),
                        rs.getInt(4),
                        rs.getString(5),
                        rs.getString(6)
                ));
            }
        }
        return list;
    }

    @FXML
    private void handleRefresh() {
        loadBorrowsAsync();
    }

    @FXML
    private void handleAddBorrow() {
        AsyncExecutor.run(
                this::fetchDropdownData,
                loadingIndicator,
                this::showAddBorrowDialog,
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to load available books and members.");
                }
        );
    }

    private DropdownData fetchDropdownData() throws Exception {
        List<IdOption> availableBooks = new ArrayList<>();
        List<IdOption> members = new ArrayList<>();
        String availableBooksSql = "SELECT b.bookID, b.bookTitle "
                + "FROM booklist b "
                + "LEFT JOIN borrows br ON b.bookID = br.bookID "
                + "WHERE br.bookID IS NULL "
                + "ORDER BY b.bookID";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement()) {
            try (ResultSet rs = stmt.executeQuery(availableBooksSql)) {
                while (rs.next()) {
                    availableBooks.add(new IdOption(rs.getInt(1), rs.getString(2)));
                }
            }
            try (ResultSet rs = stmt.executeQuery("SELECT memberId, memberName FROM members ORDER BY memberId")) {
                while (rs.next()) {
                    members.add(new IdOption(rs.getInt(1), rs.getString(2)));
                }
            }
        }
        return new DropdownData(availableBooks, members);
    }

    private List<IdOption> filterIdOptions(List<IdOption> allOptions, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return new ArrayList<>(allOptions);
        }

        List<IdOption> matches = new ArrayList<>();
        for (IdOption option : allOptions) {
            String idStr = String.valueOf(option.id);
            String nameLower = option.name.toLowerCase(Locale.ROOT);
            String labelLower = option.label.toLowerCase(Locale.ROOT);
            if (idStr.contains(q) || nameLower.contains(q) || labelLower.contains(q)) {
                matches.add(option);
            }
        }

        matches.sort(AutoCompleteHelper.rankedComparator(
                option -> {
                    String idStr = String.valueOf(option.id);
                    String nameLower = option.name.toLowerCase(Locale.ROOT);
                    if (idStr.equals(q)) {
                        return 0;
                    }
                    if (idStr.startsWith(q)) {
                        return 1;
                    }
                    if (nameLower.startsWith(q)) {
                        return 2;
                    }
                    return 3;
                },
                IdOption::toString
        ));
        return matches;
    }

    private IdOption resolveIdOption(String rawInput, List<IdOption> allOptions, IdOption lastSelected) {
        if (rawInput == null) {
            return null;
        }
        String trimmed = rawInput.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (lastSelected != null && lastSelected.label.equalsIgnoreCase(trimmed)) {
            return lastSelected;
        }
        for (IdOption option : allOptions) {
            if (String.valueOf(option.id).equals(trimmed) || option.label.equalsIgnoreCase(trimmed)) {
                return option;
            }
        }
        IdOption exactNameMatch = null;
        for (IdOption option : allOptions) {
            if (option.name.equalsIgnoreCase(trimmed)) {
                if (exactNameMatch != null) {
                    return null; // ambiguous duplicate name
                }
                exactNameMatch = option;
            }
        }
        return exactNameMatch;
    }

    private void showAddBorrowDialog(DropdownData data) {
        if (data.availableBooks.isEmpty()) {
            DialogHelper.showWarning("No Available Books", "All books are currently borrowed and unavailable until returned.");
            return;
        }
        if (data.members.isEmpty()) {
            DialogHelper.showWarning("No Members", "Please add a member before creating a borrow record.");
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Add New Borrow");
        DialogHelper.applyTheme(dialog);

        ButtonType saveBtnType = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtnType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));

        ComboBox<IdOption> bookCombo = new ComboBox<>();
        bookCombo.setPrefWidth(260);
        AutoCompleteHelper.makeSearchableComboBox(
                bookCombo,
                data.availableBooks,
                query -> filterIdOptions(data.availableBooks, query),
                IdOption::toString,
                text -> resolveIdOption(text, data.availableBooks, null),
                "Search by book ID or title..."
        );

        ComboBox<IdOption> memberCombo = new ComboBox<>();
        memberCombo.setPrefWidth(260);
        AutoCompleteHelper.makeSearchableComboBox(
                memberCombo,
                data.members,
                query -> filterIdOptions(data.members, query),
                IdOption::toString,
                text -> resolveIdOption(text, data.members, null),
                "Search by member ID or name..."
        );

        DatePicker borrowDatePicker = new DatePicker();
        DatePicker dueDatePicker = new DatePicker();
        DialogHelper.configureDatePicker(borrowDatePicker, LocalDate.now());
        DialogHelper.configureDatePicker(dueDatePicker, LocalDate.now().plusDays(10));
        borrowDatePicker.setPrefWidth(260);
        dueDatePicker.setPrefWidth(260);

        grid.addRow(0, new Label("Available Book:"), bookCombo);
        grid.addRow(1, new Label("Member:"), memberCombo);
        grid.addRow(2, new Label("Borrow Date:"), borrowDatePicker);
        grid.addRow(3, new Label("Due Date:"), dueDatePicker);

        dialog.getDialogPane().setContent(DialogHelper.wrapForm(grid));

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isEmpty() || result.get() != saveBtnType) {
            return;
        }

        IdOption selectedBook = resolveIdOption(bookCombo.getEditor().getText(), data.availableBooks, bookCombo.getValue());
        IdOption selectedMember = resolveIdOption(memberCombo.getEditor().getText(), data.members, memberCombo.getValue());
        LocalDate borrowDate = borrowDatePicker.getValue();
        LocalDate dueDate = dueDatePicker.getValue();

        if (selectedBook == null) {
            DialogHelper.showWarning("Validation", "Please select a valid available book by ID or title.");
            return;
        }
        if (selectedMember == null) {
            DialogHelper.showWarning("Validation", "Please select a valid member by ID or name.");
            return;
        }
        if (borrowDate == null || dueDate == null) {
            DialogHelper.showWarning("Validation", "All fields are required.");
            return;
        }

        AsyncExecutor.run(
                () -> {
                    try (Connection conn = DBConnection.getConnection()) {
                        if (isBookCurrentlyBorrowed(conn, selectedBook.id, -1)) {
                            throw new IllegalStateException("Book #" + selectedBook.id + " is already borrowed.");
                        }
                        String sql = "INSERT INTO borrows(bookID, memberId, borrowDate, dueDate) VALUES (?, ?, ?, ?)";
                        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                            pstmt.setInt(1, selectedBook.id);
                            pstmt.setInt(2, selectedMember.id);
                            pstmt.setString(3, DialogHelper.ISO_DATE.format(borrowDate));
                            pstmt.setString(4, DialogHelper.ISO_DATE.format(dueDate));
                            pstmt.executeUpdate();
                        }
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadBorrowsAsync(),
                ex -> {
                    if (ex instanceof IllegalStateException) {
                        DialogHelper.showWarning("Book Unavailable", ex.getMessage());
                        loadBorrowsAsync();
                    } else {
                        ex.printStackTrace();
                        DialogHelper.showError("Database Error", "Failed to add borrow record.");
                    }
                }
        );
    }

    @FXML
    private void handleReturnBook() {
        Borrow selected = borrowsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Return Book");
        DialogHelper.applyTheme(dialog);

        ButtonType confirmBtnType = new ButtonType("Confirm Return", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(confirmBtnType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));

        LocalDate borrowDate = DialogHelper.parseDateOrDefault(selected.getBorrowDate(), LocalDate.now());
        DatePicker returnDatePicker = new DatePicker();
        DialogHelper.configureDatePicker(returnDatePicker, LocalDate.now());
        returnDatePicker.setPrefWidth(200);

        Label finePreviewLabel = new Label();
        finePreviewLabel.getStyleClass().add("fine-preview");
        Runnable updateFine = () -> {
            LocalDate retDate = returnDatePicker.getValue();
            if (retDate != null) {
                double fine = calculateFine(borrowDate, retDate);
                finePreviewLabel.setText(String.format("%.0f", fine));
            }
        };
        updateFine.run();
        returnDatePicker.valueProperty().addListener((obs, oldVal, newVal) -> updateFine.run());

        grid.addRow(0, new Label("Borrow ID:"), new Label(String.valueOf(selected.getBorrowId())));
        grid.addRow(1, new Label("Book Name:"), new Label(selected.getBookName()));
        grid.addRow(2, new Label("Borrow Date:"), new Label(selected.getBorrowDate()));
        grid.addRow(3, new Label("Return Date:"), returnDatePicker);
        grid.addRow(4, new Label("Calculated Fine:"), finePreviewLabel);

        dialog.getDialogPane().setContent(DialogHelper.wrapForm(grid));

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isEmpty() || result.get() != confirmBtnType) {
            return;
        }

        LocalDate returnDate = returnDatePicker.getValue();
        if (returnDate == null) {
            DialogHelper.showWarning("Validation", "Please select a return date.");
            return;
        }

        double fine = calculateFine(borrowDate, returnDate);
        String returnDateStr = DialogHelper.ISO_DATE.format(returnDate);

        AsyncExecutor.run(
                () -> {
                    String sqlInsert = "INSERT INTO returns(borrowId, borrowDate, returnDate, fine) VALUES (?, ?, ?, ?)";
                    String sqlDelete = "DELETE FROM borrows WHERE borrowId = ?";
                    try (Connection conn = DBConnection.getConnection()) {
                        try (PreparedStatement insertStmt = conn.prepareStatement(sqlInsert)) {
                            insertStmt.setInt(1, selected.getBorrowId());
                            insertStmt.setString(2, selected.getBorrowDate());
                            insertStmt.setString(3, returnDateStr);
                            insertStmt.setDouble(4, fine);
                            insertStmt.executeUpdate();
                        }
                        try (PreparedStatement deleteStmt = conn.prepareStatement(sqlDelete)) {
                            deleteStmt.setInt(1, selected.getBorrowId());
                            deleteStmt.executeUpdate();
                        }
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadBorrowsAsync(),
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to process book return.");
                }
        );
    }

    @FXML
    private void handleEditBorrow() {
        Borrow selected = borrowsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Edit Borrow");
        DialogHelper.applyTheme(dialog);

        ButtonType updateBtnType = new ButtonType("Update", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(updateBtnType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));

        TextField bookIdField = new TextField(String.valueOf(selected.getBookId()));
        TextField memberIdField = new TextField(String.valueOf(selected.getMemberId()));
        DatePicker borrowDatePicker = new DatePicker();
        DatePicker dueDatePicker = new DatePicker();
        DialogHelper.configureDatePicker(borrowDatePicker, DialogHelper.parseDateOrDefault(selected.getBorrowDate(), LocalDate.now()));
        DialogHelper.configureDatePicker(dueDatePicker, DialogHelper.parseDateOrDefault(selected.getDueDate(), LocalDate.now()));

        bookIdField.setPrefWidth(200);
        borrowDatePicker.setPrefWidth(200);
        dueDatePicker.setPrefWidth(200);

        grid.addRow(0, new Label("Book ID:"), bookIdField);
        grid.addRow(1, new Label("Member ID:"), memberIdField);
        grid.addRow(2, new Label("Borrow Date:"), borrowDatePicker);
        grid.addRow(3, new Label("Due Date:"), dueDatePicker);

        dialog.getDialogPane().setContent(DialogHelper.wrapForm(grid));

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isEmpty() || result.get() != updateBtnType) {
            return;
        }

        int bookId;
        int memberId;
        try {
            bookId = Integer.parseInt(bookIdField.getText().trim());
            memberId = Integer.parseInt(memberIdField.getText().trim());
        } catch (NumberFormatException ex) {
            DialogHelper.showWarning("Validation", "Book ID and Member ID must be numbers.");
            return;
        }

        if (borrowDatePicker.getValue() == null || dueDatePicker.getValue() == null) {
            DialogHelper.showWarning("Validation", "Please select both dates.");
            return;
        }

        String borrowDateStr = DialogHelper.ISO_DATE.format(borrowDatePicker.getValue());
        String dueDateStr = DialogHelper.ISO_DATE.format(dueDatePicker.getValue());

        AsyncExecutor.run(
                () -> {
                    try (Connection conn = DBConnection.getConnection()) {
                        if (isBookCurrentlyBorrowed(conn, bookId, selected.getBorrowId())) {
                            throw new IllegalStateException("Book #" + bookId + " is already borrowed in another record.");
                        }
                        String sql = "UPDATE borrows SET bookID = ?, memberId = ?, borrowDate = ?, dueDate = ? WHERE borrowId = ?";
                        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                            pstmt.setInt(1, bookId);
                            pstmt.setInt(2, memberId);
                            pstmt.setString(3, borrowDateStr);
                            pstmt.setString(4, dueDateStr);
                            pstmt.setInt(5, selected.getBorrowId());
                            pstmt.executeUpdate();
                        }
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadBorrowsAsync(),
                ex -> {
                    if (ex instanceof IllegalStateException) {
                        DialogHelper.showWarning("Book Unavailable", ex.getMessage());
                    } else {
                        ex.printStackTrace();
                        DialogHelper.showError("Database Error", "Failed to update borrow record.");
                    }
                }
        );
    }

    @FXML
    private void handleDeleteBorrow() {
        Borrow selected = borrowsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        if (!DialogHelper.confirmDelete("borrow record #" + selected.getBorrowId())) {
            return;
        }

        AsyncExecutor.run(
                () -> {
                    String sql = "DELETE FROM borrows WHERE borrowId = ?";
                    try (Connection conn = DBConnection.getConnection();
                         PreparedStatement pstmt = conn.prepareStatement(sql)) {
                        pstmt.setInt(1, selected.getBorrowId());
                        pstmt.executeUpdate();
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadBorrowsAsync(),
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to delete borrow record.");
                }
        );
    }

    private boolean isBookCurrentlyBorrowed(Connection conn, int bookId, int excludeBorrowId) throws Exception {
        String sql = excludeBorrowId > 0
                ? "SELECT COUNT(*) FROM borrows WHERE bookID = ? AND borrowId <> ?"
                : "SELECT COUNT(*) FROM borrows WHERE bookID = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, bookId);
            if (excludeBorrowId > 0) {
                pstmt.setInt(2, excludeBorrowId);
            }
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private double calculateFine(LocalDate borrowDate, LocalDate returnDate) {
        long days = ChronoUnit.DAYS.between(borrowDate, returnDate);
        if (days <= 10) {
            return 0;
        } else if (days <= 30) {
            return 3000;
        } else {
            return 5000;
        }
    }
}
