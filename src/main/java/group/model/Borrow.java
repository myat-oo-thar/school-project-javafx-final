package group.model;

public class Borrow {

    private int borrowId;
    private String bookName;
    private int bookId;
    private int memberId;
    private String borrowDate;
    private String dueDate;

    public Borrow(int borrowId, int bookId, int memberId, String borrowDate, String dueDate) {
        this(borrowId, "", bookId, memberId, borrowDate, dueDate);
    }

    public Borrow(int borrowId, String bookName, int bookId, int memberId, String borrowDate, String dueDate) {
        this.borrowId = borrowId;
        this.bookName = bookName == null ? "" : bookName;
        this.bookId = bookId;
        this.memberId = memberId;
        this.borrowDate = borrowDate;
        this.dueDate = dueDate;
    }

    public int getBorrowId() {
        return borrowId;
    }

    public String getBookName() {
        return bookName;
    }

    public int getBookId() {
        return bookId;
    }

    public int getMemberId() {
        return memberId;
    }

    public String getBorrowDate() {
        return borrowDate;
    }

    public String getDueDate() {
        return dueDate;
    }
}
