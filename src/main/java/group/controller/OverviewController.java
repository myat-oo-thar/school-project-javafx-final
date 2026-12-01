package group.controller;

import group.AsyncExecutor;
import group.DBConnection;
import group.model.Book;
import group.model.Borrow;
import group.model.Librarian;
import group.model.Member;
import group.model.ReturnRecord;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OverviewController {

    private static final String[] WEEKDAYS = {"Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"};
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("MMMM yyyy");

    @FXML
    private ProgressIndicator loadingIndicator;

    @FXML
    private Label calendarMonthLabel;

    @FXML
    private GridPane calendarGrid;

    @FXML
    private Label selectedDateLabel;

    @FXML
    private Label selectedDateInfoLabel;

    @FXML
    private Label overdueCountBadge;

    @FXML
    private ListView<OverdueItem> overdueListView;

    @FXML
    private Label booksCountLabel;

    @FXML
    private Label booksSubLabel;

    @FXML
    private Label membersCountLabel;

    @FXML
    private Label borrowsCountLabel;

    @FXML
    private Label returnsCountLabel;

    @FXML
    private Label finesSubLabel;

    @FXML
    private Label librariansCountLabel;

    @FXML
    private TableView<Book> recentBooksTable;

    @FXML
    private TableColumn<Book, String> bookTitleCol;

    @FXML
    private TableColumn<Book, String> bookAuthorCol;

    @FXML
    private TableColumn<Book, String> bookStatusCol;

    @FXML
    private TableView<Borrow> recentBorrowsTable;

    @FXML
    private TableColumn<Borrow, Integer> borrowIdCol;

    @FXML
    private TableColumn<Borrow, Integer> borrowBookIdCol;

    @FXML
    private TableColumn<Borrow, Integer> borrowMemberIdCol;

    @FXML
    private TableColumn<Borrow, String> borrowDueDateCol;

    @FXML
    private TableView<Member> recentMembersTable;

    @FXML
    private TableColumn<Member, String> memberNameCol;

    @FXML
    private TableColumn<Member, String> memberRegDateCol;

    @FXML
    private TableView<ReturnRecord> recentReturnsTable;

    @FXML
    private TableColumn<ReturnRecord, Integer> returnBorrowIdCol;

    @FXML
    private TableColumn<ReturnRecord, String> returnDateCol;

    @FXML
    private TableColumn<ReturnRecord, Double> returnFineCol;

    @FXML
    private TableView<Librarian> recentLibrariansTable;

    @FXML
    private TableColumn<Librarian, String> libNameCol;

    @FXML
    private TableColumn<Librarian, String> libRoleCol;

    @FXML
    private TableColumn<Librarian, String> libEmailCol;

    private DashboardController dashboardController;
    private YearMonth displayedMonth = YearMonth.now();
    private LocalDate selectedDate = LocalDate.now();
    private Map<LocalDate, List<String>> dueBooksByDate = new HashMap<>();

    private static class OverdueItem {
        final String bookTitle;
        final String borrowerName;
        final String dueDate;
        final long daysOverdue;

        OverdueItem(String bookTitle, String borrowerName, String dueDate, long daysOverdue) {
            this.bookTitle = bookTitle;
            this.borrowerName = borrowerName;
            this.dueDate = dueDate;
            this.daysOverdue = daysOverdue;
        }
    }

    private static class OverviewSnapshot {
        int totalBooks;
        int borrowedBooks;
        int totalMembers;
        int activeBorrows;
        int totalReturns;
        double totalFines;
        int totalLibrarians;
        Map<LocalDate, List<String>> dueBooksByDate = new HashMap<>();
        List<OverdueItem> overdueItems = new ArrayList<>();
        List<Book> recentBooks = new ArrayList<>();
        List<Borrow> recentBorrows = new ArrayList<>();
        List<Member> recentMembers = new ArrayList<>();
        List<ReturnRecord> recentReturns = new ArrayList<>();
        List<Librarian> recentLibrarians = new ArrayList<>();
    }

    @FXML
    public void initialize() {
        bookTitleCol.setCellValueFactory(new PropertyValueFactory<>("bookTitle"));
        bookAuthorCol.setCellValueFactory(new PropertyValueFactory<>("author"));
        bookStatusCol.setCellValueFactory(new PropertyValueFactory<>("status"));
        configureStatusBadge();
        configureOverdueList();

        borrowIdCol.setCellValueFactory(new PropertyValueFactory<>("borrowId"));
        borrowBookIdCol.setCellValueFactory(new PropertyValueFactory<>("bookId"));
        borrowMemberIdCol.setCellValueFactory(new PropertyValueFactory<>("memberId"));
        borrowDueDateCol.setCellValueFactory(new PropertyValueFactory<>("dueDate"));

        memberNameCol.setCellValueFactory(new PropertyValueFactory<>("memberName"));
        memberRegDateCol.setCellValueFactory(new PropertyValueFactory<>("registrationDate"));

        returnBorrowIdCol.setCellValueFactory(new PropertyValueFactory<>("borrowId"));
        returnDateCol.setCellValueFactory(new PropertyValueFactory<>("returnDate"));
        returnFineCol.setCellValueFactory(new PropertyValueFactory<>("fine"));

        libNameCol.setCellValueFactory(new PropertyValueFactory<>("userName"));
        libRoleCol.setCellValueFactory(new PropertyValueFactory<>("role"));
        libEmailCol.setCellValueFactory(new PropertyValueFactory<>("email"));

        configureResponsiveTables();
        renderCalendar();
        loadOverviewAsync();
    }

    public void initContext(DashboardController dashboardController) {
        this.dashboardController = dashboardController;
    }

    private void configureOverdueList() {
        Label emptyPlaceholder = new Label("No overdue books right now.");
        emptyPlaceholder.getStyleClass().add("overdue-empty");
        overdueListView.setPlaceholder(emptyPlaceholder);

        overdueListView.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(OverdueItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    Label bookLabel = new Label(item.bookTitle);
                    bookLabel.getStyleClass().add("overdue-book");
                    bookLabel.setWrapText(true);

                    Label metaLabel = new Label(
                            "Borrower: " + item.borrowerName
                                    + " · " + item.daysOverdue + "d late (" + item.dueDate + ")"
                    );
                    metaLabel.getStyleClass().add("overdue-meta");
                    metaLabel.setWrapText(true);

                    VBox box = new VBox(2, bookLabel, metaLabel);
                    box.getStyleClass().add("overdue-item-box");
                    setText(null);
                    setGraphic(box);
                }
            }
        });
    }

    @FXML
    private void handlePrevMonth() {
        displayedMonth = displayedMonth.minusMonths(1);
        renderCalendar();
    }

    @FXML
    private void handleNextMonth() {
        displayedMonth = displayedMonth.plusMonths(1);
        renderCalendar();
    }

    @FXML
    private void handleTodayMonth() {
        selectedDate = LocalDate.now();
        displayedMonth = YearMonth.from(selectedDate);
        renderCalendar();
    }

    private void renderCalendar() {
        calendarMonthLabel.setText(displayedMonth.format(MONTH_FMT));
        calendarGrid.getChildren().clear();

        for (int col = 0; col < 7; col++) {
            Label weekday = new Label(WEEKDAYS[col]);
            weekday.getStyleClass().add("cal-weekday");
            calendarGrid.add(weekday, col, 0);
        }

        LocalDate today = LocalDate.now();
        LocalDate firstOfMonth = displayedMonth.atDay(1);
        int startCol = firstOfMonth.getDayOfWeek().getValue() - 1;
        int daysInMonth = displayedMonth.lengthOfMonth();

        int row = 1;
        int col = startCol;
        for (int day = 1; day <= daysInMonth; day++) {
            LocalDate cellDate = displayedMonth.atDay(day);
            Button dayBtn = new Button(String.valueOf(day));
            dayBtn.setMaxWidth(Double.MAX_VALUE);
            dayBtn.getStyleClass().add("cal-day");

            List<String> dueItems = dueBooksByDate.get(cellDate);
            if (dueItems != null && !dueItems.isEmpty()) {
                dayBtn.getStyleClass().add("cal-day-due");
                Tooltip tip = new Tooltip(dueItems.size() + " book(s) due on " + DialogHelper.ISO_DATE.format(cellDate));
                tip.setShowDelay(Duration.millis(180));
                dayBtn.setTooltip(tip);
            }
            if (cellDate.equals(today)) {
                dayBtn.getStyleClass().add("cal-day-today");
            }
            if (cellDate.equals(selectedDate)) {
                dayBtn.getStyleClass().add("cal-day-selected");
            }

            dayBtn.setOnAction(e -> {
                selectedDate = cellDate;
                renderCalendar();
            });

            calendarGrid.add(dayBtn, col, row);
            col++;
            if (col == 7) {
                col = 0;
                row++;
            }
        }

        updateSelectedDateSummary();
    }

    private void updateSelectedDateSummary() {
        selectedDateLabel.setText("Due on " + DialogHelper.ISO_DATE.format(selectedDate));
        List<String> dueItems = dueBooksByDate.get(selectedDate);
        if (dueItems == null || dueItems.isEmpty()) {
            selectedDateInfoLabel.setText("No books due on this date.");
        } else {
            StringBuilder sb = new StringBuilder();
            int limit = Math.min(dueItems.size(), 4);
            for (int i = 0; i < limit; i++) {
                if (i > 0) {
                    sb.append("\n");
                }
                sb.append("• ").append(dueItems.get(i));
            }
            if (dueItems.size() > limit) {
                sb.append("\n+ ").append(dueItems.size() - limit).append(" more");
            }
            selectedDateInfoLabel.setText(sb.toString());
        }
    }

    private void configureStatusBadge() {
        bookStatusCol.setCellFactory(col -> new TableCell<>() {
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
    private void configureResponsiveTables() {
        recentBooksTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        bookTitleCol.setMaxWidth(1f * Integer.MAX_VALUE * 38);
        bookAuthorCol.setMaxWidth(1f * Integer.MAX_VALUE * 27);
        bookStatusCol.setMaxWidth(1f * Integer.MAX_VALUE * 35);

        recentBorrowsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        borrowIdCol.setMaxWidth(1f * Integer.MAX_VALUE * 18);
        borrowBookIdCol.setMaxWidth(1f * Integer.MAX_VALUE * 22);
        borrowMemberIdCol.setMaxWidth(1f * Integer.MAX_VALUE * 24);
        borrowDueDateCol.setMaxWidth(1f * Integer.MAX_VALUE * 36);

        recentMembersTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        memberNameCol.setMaxWidth(1f * Integer.MAX_VALUE * 62);
        memberRegDateCol.setMaxWidth(1f * Integer.MAX_VALUE * 38);

        recentReturnsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        returnBorrowIdCol.setMaxWidth(1f * Integer.MAX_VALUE * 30);
        returnDateCol.setMaxWidth(1f * Integer.MAX_VALUE * 42);
        returnFineCol.setMaxWidth(1f * Integer.MAX_VALUE * 28);

        recentLibrariansTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        libNameCol.setMaxWidth(1f * Integer.MAX_VALUE * 30);
        libRoleCol.setMaxWidth(1f * Integer.MAX_VALUE * 25);
        libEmailCol.setMaxWidth(1f * Integer.MAX_VALUE * 45);
    }

    @FXML
    private void handleRefresh() {
        loadOverviewAsync();
    }

    @FXML
    private void openBooks() {
        if (dashboardController != null) {
            dashboardController.showBooks();
        }
    }

    @FXML
    private void openMembers() {
        if (dashboardController != null) {
            dashboardController.showMembers();
        }
    }

    @FXML
    private void openBorrows() {
        if (dashboardController != null) {
            dashboardController.showBorrows();
        }
    }

    @FXML
    private void openReturns() {
        if (dashboardController != null) {
            dashboardController.showReturns();
        }
    }

    @FXML
    private void openLibrarians() {
        if (dashboardController != null) {
            dashboardController.showLibrarians();
        }
    }

    private void loadOverviewAsync() {
        AsyncExecutor.run(
                this::fetchOverviewSnapshot,
                loadingIndicator,
                this::applySnapshot,
                ex -> {
                    ex.printStackTrace();
                    DialogHelper.showError("Database Error", "Failed to load dashboard overview.");
                }
        );
    }

    private OverviewSnapshot fetchOverviewSnapshot() throws Exception {
        OverviewSnapshot snapshot = new OverviewSnapshot();
        LocalDate today = LocalDate.now();
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement()) {

            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM booklist")) {
                if (rs.next()) {
                    snapshot.totalBooks = rs.getInt(1);
                }
            }
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(DISTINCT bookID) FROM borrows")) {
                if (rs.next()) {
                    snapshot.borrowedBooks = rs.getInt(1);
                }
            }
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM members")) {
                if (rs.next()) {
                    snapshot.totalMembers = rs.getInt(1);
                }
            }
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM borrows")) {
                if (rs.next()) {
                    snapshot.activeBorrows = rs.getInt(1);
                }
            }
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*), COALESCE(SUM(fine), 0) FROM returns")) {
                if (rs.next()) {
                    snapshot.totalReturns = rs.getInt(1);
                    snapshot.totalFines = rs.getDouble(2);
                }
            }
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM users")) {
                if (rs.next()) {
                    snapshot.totalLibrarians = rs.getInt(1);
                }
            }

            String dueDatesSql = "SELECT br.dueDate, b.bookTitle, m.memberName, br.borrowId "
                    + "FROM borrows br "
                    + "LEFT JOIN booklist b ON br.bookID = b.bookID "
                    + "LEFT JOIN members m ON br.memberId = m.memberId "
                    + "ORDER BY br.dueDate ASC";
            try (ResultSet rs = stmt.executeQuery(dueDatesSql)) {
                while (rs.next()) {
                    String dueStr = rs.getString(1);
                    String title = rs.getString(2);
                    String borrower = rs.getString(3);
                    int borrowId = rs.getInt(4);

                    String bookName = (title != null && !title.trim().isEmpty())
                            ? title
                            : "Book (Borrow #" + borrowId + ")";
                    String memberName = (borrower != null && !borrower.trim().isEmpty())
                            ? borrower
                            : "Member (Borrow #" + borrowId + ")";

                    LocalDate due = DialogHelper.parseDateOrDefault(dueStr, null);
                    if (due != null) {
                        snapshot.dueBooksByDate
                                .computeIfAbsent(due, k -> new ArrayList<>())
                                .add(bookName + " (" + memberName + ")");
                        if (due.isBefore(today)) {
                            long daysLate = ChronoUnit.DAYS.between(due, today);
                            snapshot.overdueItems.add(new OverdueItem(
                                    bookName,
                                    memberName,
                                    DialogHelper.ISO_DATE.format(due),
                                    daysLate
                            ));
                        }
                    }
                }
            }

            String recentBooksSql = "SELECT b.bookID, b.bookTitle, b.author, b.publisher, b.publishYear, b.Category, "
                    + "MAX(br.dueDate) AS borrowedUntil "
                    + "FROM booklist b "
                    + "LEFT JOIN borrows br ON b.bookID = br.bookID "
                    + "GROUP BY b.bookID, b.bookTitle, b.author, b.publisher, b.publishYear, b.Category "
                    + "ORDER BY b.bookID DESC LIMIT 5";
            try (ResultSet rs = stmt.executeQuery(recentBooksSql)) {
                while (rs.next()) {
                    snapshot.recentBooks.add(new Book(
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

            try (ResultSet rs = stmt.executeQuery("SELECT * FROM borrows ORDER BY borrowId DESC LIMIT 5")) {
                while (rs.next()) {
                    snapshot.recentBorrows.add(new Borrow(
                            rs.getInt(1),
                            rs.getInt(2),
                            rs.getInt(3),
                            rs.getString(4),
                            rs.getString(5)
                    ));
                }
            }

            try (ResultSet rs = stmt.executeQuery("SELECT * FROM members ORDER BY memberId DESC LIMIT 5")) {
                while (rs.next()) {
                    snapshot.recentMembers.add(new Member(
                            rs.getInt(1),
                            rs.getString(2),
                            rs.getString(3),
                            rs.getString(4),
                            rs.getString(5),
                            rs.getString(6)
                    ));
                }
            }

            try (ResultSet rs = stmt.executeQuery("SELECT * FROM returns ORDER BY returnId DESC LIMIT 5")) {
                while (rs.next()) {
                    snapshot.recentReturns.add(new ReturnRecord(
                            rs.getInt(1),
                            rs.getInt(2),
                            rs.getString(3),
                            rs.getString(4),
                            rs.getDouble(5)
                    ));
                }
            }

            try (ResultSet rs = stmt.executeQuery("SELECT * FROM users ORDER BY userId DESC LIMIT 5")) {
                while (rs.next()) {
                    snapshot.recentLibrarians.add(new Librarian(
                            rs.getInt(1),
                            rs.getString(2),
                            rs.getString(3),
                            rs.getString(4),
                            rs.getString(5)
                    ));
                }
            }
        }
        return snapshot;
    }

    private void applySnapshot(OverviewSnapshot s) {
        int availableBooks = Math.max(0, s.totalBooks - s.borrowedBooks);
        booksCountLabel.setText(String.valueOf(s.totalBooks));
        booksSubLabel.setText(availableBooks + " avail · " + s.borrowedBooks + " out");
        membersCountLabel.setText(String.valueOf(s.totalMembers));
        borrowsCountLabel.setText(String.valueOf(s.activeBorrows));
        returnsCountLabel.setText(String.valueOf(s.totalReturns));
        finesSubLabel.setText(String.format("Fines: %.0f", s.totalFines));
        librariansCountLabel.setText(String.valueOf(s.totalLibrarians));

        dueBooksByDate = s.dueBooksByDate;
        renderCalendar();

        int overdueCount = s.overdueItems.size();
        overdueCountBadge.setText(String.valueOf(overdueCount));
        overdueCountBadge.getStyleClass().removeAll("overdue-badge-clear");
        if (overdueCount == 0) {
            overdueCountBadge.getStyleClass().add("overdue-badge-clear");
        }
        overdueListView.setItems(FXCollections.observableArrayList(s.overdueItems));

        recentBooksTable.setItems(FXCollections.observableArrayList(s.recentBooks));
        recentBorrowsTable.setItems(FXCollections.observableArrayList(s.recentBorrows));
        recentMembersTable.setItems(FXCollections.observableArrayList(s.recentMembers));
        recentReturnsTable.setItems(FXCollections.observableArrayList(s.recentReturns));
        recentLibrariansTable.setItems(FXCollections.observableArrayList(s.recentLibrarians));
    }
}
