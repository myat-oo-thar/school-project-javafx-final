package group.controller;

import group.AsyncExecutor;
import group.DBConnection;
import group.model.Book;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableCell;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class BooksController {

    @FXML
    private TextField searchField;

    @FXML
    private ComboBox<String> categoryComboBox;

    @FXML
    private ComboBox<String> statusComboBox;

    @FXML
    private Button editButton;

    @FXML
    private Button deleteButton;

    @FXML
    private ProgressIndicator loadingIndicator;

    @FXML
    private TableView<Book> booksTable;

    @FXML
    private TableColumn<Book, Integer> idCol;

    @FXML
    private TableColumn<Book, String> titleCol;

    @FXML
    private TableColumn<Book, String> authorCol;

    @FXML
    private TableColumn<Book, String> publisherCol;

    @FXML
    private TableColumn<Book, Integer> yearCol;

    @FXML
    private TableColumn<Book, String> categoryCol;

    @FXML
    private TableColumn<Book, String> statusCol;

    private final ObservableList<Book> masterBooks = FXCollections.observableArrayList();
    private FilteredList<Book> filteredBooks;
    private boolean updatingFilters = false;

    @FXML
    public void initialize() {
        idCol.setCellValueFactory(new PropertyValueFactory<>("bookId"));
        titleCol.setCellValueFactory(new PropertyValueFactory<>("bookTitle"));
        authorCol.setCellValueFactory(new PropertyValueFactory<>("author"));
        publisherCol.setCellValueFactory(new PropertyValueFactory<>("publisher"));
        yearCol.setCellValueFactory(new PropertyValueFactory<>("publishYear"));
        categoryCol.setCellValueFactory(new PropertyValueFactory<>("category"));
        statusCol.setCellValueFactory(new PropertyValueFactory<>("status"));

        configureStatusCellFactory();
        bindProportionalColumnWidths();

        updatingFilters = true;
        statusComboBox.setItems(FXCollections.observableArrayList("All Status", "Available", "Borrowed"));
        statusComboBox.setValue("All Status");
        updatingFilters = false;

        filteredBooks = new FilteredList<>(masterBooks, b -> true);
        SortedList<Book> sortedBooks = new SortedList<>(filteredBooks);
        sortedBooks.comparatorProperty().bind(booksTable.comparatorProperty());
        booksTable.setItems(sortedBooks);

        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilter());
        AutoCompleteHelper.attach(searchField, this::collectSearchSuggestions, false);

        booksTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            boolean hasSelection = newSel != null;
            editButton.setDisable(!hasSelection);
            deleteButton.setDisable(!hasSelection);
        });

        loadBooksAsync("All");
    }

    private List<String> collectSearchSuggestions() {
        Set<String> suggestions = new LinkedHashSet<>();
        for (Book b : masterBooks) {
            if (b.getBookTitle() != null && !b.getBookTitle().trim().isEmpty()) {
                suggestions.add(b.getBookTitle().trim());
            }
            if (b.getAuthor() != null && !b.getAuthor().trim().isEmpty()) {
                suggestions.add(b.getAuthor().trim());
            }
        }
        return new ArrayList<>(suggestions);
    }

    private List<String> collectBookTitles() {
        Set<String> titles = new LinkedHashSet<>();
        for (Book b : masterBooks) {
            if (b.getBookTitle() != null && !b.getBookTitle().trim().isEmpty()) {
                titles.add(b.getBookTitle().trim());
            }
        }
        return new ArrayList<>(titles);
    }

    private List<String> collectPublishers() {
        Set<String> publishers = new LinkedHashSet<>();
        for (Book b : masterBooks) {
            if (b.getPublisher() != null && !b.getPublisher().trim().isEmpty()) {
                publishers.add(b.getPublisher().trim());
            }
        }
        return new ArrayList<>(publishers);
    }

    private List<String> collectCategories() {
        Set<String> categories = new LinkedHashSet<>();
        for (Book b : masterBooks) {
            if (b.getCategory() != null && !b.getCategory().trim().isEmpty()) {
                categories.add(b.getCategory().trim());
            }
        }
        return new ArrayList<>(categories);
    }

    private void configureStatusCellFactory() {
        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                getStyleClass().removeAll("status-available", "status-borrowed");
                if (empty || status == null) {
                    setText(null);
                } else {
                    setText(status);
                    if (status.startsWith("Borrowed")) {
                        getStyleClass().add("status-borrowed");
                    } else {
                        getStyleClass().add("status-available");
                    }
                }
            }
        });
    }

    @SuppressWarnings("deprecation")
    private void bindProportionalColumnWidths() {
        booksTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        idCol.setMaxWidth(1f * Integer.MAX_VALUE * 8);
        titleCol.setMaxWidth(1f * Integer.MAX_VALUE * 23);
        authorCol.setMaxWidth(1f * Integer.MAX_VALUE * 17);
        publisherCol.setMaxWidth(1f * Integer.MAX_VALUE * 14);
        yearCol.setMaxWidth(1f * Integer.MAX_VALUE * 7);
        categoryCol.setMaxWidth(1f * Integer.MAX_VALUE * 12);
        statusCol.setMaxWidth(1f * Integer.MAX_VALUE * 19);
    }

    private void applyFilter() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();
        String selectedCategory = categoryComboBox.getValue();
        String selectedStatus = statusComboBox.getValue();
        boolean filterCategory = selectedCategory != null && !selectedCategory.equals("All");

        filteredBooks.setPredicate(book -> {
            boolean matchesCategory = !filterCategory
                    || (book.getCategory() != null && book.getCategory().equalsIgnoreCase(selectedCategory));
            if (!matchesCategory) {
                return false;
            }

            if ("Available".equals(selectedStatus) && book.isBorrowed()) {
                return false;
            }
            if ("Borrowed".equals(selectedStatus) && !book.isBorrowed()) {
                return false;
            }

            if (query.isEmpty()) {
                return true;
            }
            String title = book.getBookTitle() == null ? "" : book.getBookTitle().toLowerCase();
            String author = book.getAuthor() == null ? "" : book.getAuthor().toLowerCase();
            return title.contains(query) || author.contains(query);
        });
    }

    private void loadBooksAsync(String keepCategory) {
        AsyncExecutor.run(
                this::fetchBooksFromDb,
                loadingIndicator,
                books -> {
                    masterBooks.setAll(books);
                    refreshCategoriesFromList(books, keepCategory);
                    applyFilter();
                },
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to load books.");
                }
        );
    }

    private List<Book> fetchBooksFromDb() throws Exception {
        List<Book> list = new ArrayList<>();
        String sql = "SELECT b.bookID, b.bookTitle, b.author, b.publisher, b.publishYear, b.Category, "
                + "MAX(br.dueDate) AS borrowedUntil "
                + "FROM booklist b "
                + "LEFT JOIN borrows br ON b.bookID = br.bookID "
                + "GROUP BY b.bookID, b.bookTitle, b.author, b.publisher, b.publishYear, b.Category "
                + "ORDER BY b.bookID";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Book(
                        rs.getInt(1),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getString(4),
                        rs.getInt(5),
                        rs.getString(6),
                        rs.getString(7)
                ));
            }
        }
        return list;
    }

    private void refreshCategoriesFromList(List<Book> books, String selectCategory) {
        updatingFilters = true;
        Set<String> categories = new LinkedHashSet<>();
        categories.add("All");
        for (Book b : books) {
            if (b.getCategory() != null && !b.getCategory().trim().isEmpty()) {
                categories.add(b.getCategory());
            }
        }
        categoryComboBox.setItems(FXCollections.observableArrayList(categories));
        if (selectCategory != null && categories.contains(selectCategory)) {
            categoryComboBox.setValue(selectCategory);
        } else {
            categoryComboBox.setValue("All");
        }
        updatingFilters = false;
    }

    @FXML
    private void handleFilterChange() {
        if (!updatingFilters) {
            applyFilter();
        }
    }

    @FXML
    private void handleReset() {
        searchField.clear();
        updatingFilters = true;
        categoryComboBox.setValue("All");
        statusComboBox.setValue("All Status");
        updatingFilters = false;
        loadBooksAsync("All");
    }

    @FXML
    private void handleAddBook() {
        showBookDialog(null);
    }

    @FXML
    private void handleEditBook() {
        Book selected = booksTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            showBookDialog(selected);
        }
    }

    @FXML
    private void handleDeleteBook() {
        Book selected = booksTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        if (selected.isBorrowed()) {
            DialogHelper.showWarning(
                    "Book Currently Borrowed",
                    "\"" + selected.getBookTitle() + "\" is currently borrowed until "
                            + selected.getBorrowedUntil()
                            + ". Return or remove its borrow record before deleting."
            );
            return;
        }
        if (!DialogHelper.confirmDelete("book \"" + selected.getBookTitle() + "\"")) {
            return;
        }

        String currentCategory = categoryComboBox.getValue();
        AsyncExecutor.run(
                () -> {
                    String sql = "DELETE FROM booklist WHERE bookID = ?";
                    try (Connection conn = DBConnection.getConnection();
                         PreparedStatement pstmt = conn.prepareStatement(sql)) {
                        pstmt.setInt(1, selected.getBookId());
                        pstmt.executeUpdate();
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadBooksAsync(currentCategory),
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to delete book.");
                }
        );
    }

    private void showBookDialog(Book existing) {
        boolean isEdit = existing != null;
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(isEdit ? "Edit Book" : "Add New Book");
        DialogHelper.applyTheme(dialog);

        ButtonType saveBtnType = new ButtonType(isEdit ? "Update" : "Save", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtnType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(12));

        TextField titleField = new TextField(isEdit ? existing.getBookTitle() : "");
        TextField authorField = new TextField(isEdit ? existing.getAuthor() : "");
        TextField publisherField = new TextField(isEdit ? existing.getPublisher() : "");
        TextField yearField = new TextField(isEdit ? String.valueOf(existing.getPublishYear()) : "");
        TextField categoryField = new TextField(isEdit ? existing.getCategory() : "");

        titleField.setPrefWidth(220);
        publisherField.setPrefWidth(220);
        categoryField.setPrefWidth(220);

        AutoCompleteHelper.attach(titleField, this::collectBookTitles, false);
        AutoCompleteHelper.attach(publisherField, this::collectPublishers, true);
        AutoCompleteHelper.attach(categoryField, this::collectCategories, true);

        grid.addRow(0, new Label("Book Title:"), titleField);
        grid.addRow(1, new Label("Author Name:"), authorField);
        grid.addRow(2, new Label("Publisher:"), publisherField);
        grid.addRow(3, new Label("Publish Year:"), yearField);
        grid.addRow(4, new Label("Category:"), categoryField);

        dialog.getDialogPane().setContent(DialogHelper.wrapForm(grid));

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isEmpty() || result.get() != saveBtnType) {
            return;
        }

        String title = titleField.getText().trim();
        String author = authorField.getText().trim();
        String publisher = publisherField.getText().trim();
        String yearText = yearField.getText().trim();
        String category = categoryField.getText().trim();

        if (title.isEmpty() || author.isEmpty() || publisher.isEmpty() || yearText.isEmpty() || category.isEmpty()) {
            DialogHelper.showWarning("Validation", "All fields are required.");
            return;
        }

        int publishYear;
        try {
            publishYear = Integer.parseInt(yearText);
        } catch (NumberFormatException ex) {
            DialogHelper.showWarning("Validation", "Publish Year must be a valid number.");
            return;
        }

        String currentCategory = categoryComboBox.getValue();
        AsyncExecutor.run(
                () -> {
                    if (isEdit) {
                        String sql = "UPDATE booklist SET bookTitle = ?, author = ?, publisher = ?, publishYear = ?, Category = ? WHERE bookID = ?";
                        try (Connection conn = DBConnection.getConnection();
                             PreparedStatement pstmt = conn.prepareStatement(sql)) {
                            pstmt.setString(1, title);
                            pstmt.setString(2, author);
                            pstmt.setString(3, publisher);
                            pstmt.setInt(4, publishYear);
                            pstmt.setString(5, category);
                            pstmt.setInt(6, existing.getBookId());
                            pstmt.executeUpdate();
                        }
                    } else {
                        String sql = "INSERT INTO booklist(bookTitle, author, publisher, publishYear, Category) VALUES (?, ?, ?, ?, ?)";
                        try (Connection conn = DBConnection.getConnection();
                             PreparedStatement pstmt = conn.prepareStatement(sql)) {
                            pstmt.setString(1, title);
                            pstmt.setString(2, author);
                            pstmt.setString(3, publisher);
                            pstmt.setInt(4, publishYear);
                            pstmt.setString(5, category);
                            pstmt.executeUpdate();
                        }
                    }
                    return null;
                },
                loadingIndicator,
                ignored -> loadBooksAsync(currentCategory),
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", isEdit ? "Failed to update book." : "Failed to add book.");
                }
        );
    }
}
