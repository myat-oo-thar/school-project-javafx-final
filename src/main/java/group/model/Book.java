package group.model;

public class Book {

    private int bookId;
    private String bookTitle;
    private String author;
    private String publisher;
    private int publishYear;
    private String category;
    private String borrowedUntil;

    public Book(int bookId, String bookTitle, String author, String publisher, int publishYear, String category) {
        this(bookId, bookTitle, author, publisher, publishYear, category, null);
    }

    public Book(int bookId, String bookTitle, String author, String publisher, int publishYear, String category, String borrowedUntil) {
        this.bookId = bookId;
        this.bookTitle = bookTitle;
        this.author = author;
        this.publisher = publisher;
        this.publishYear = publishYear;
        this.category = category;
        this.borrowedUntil = (borrowedUntil != null && !borrowedUntil.trim().isEmpty()) ? borrowedUntil.trim() : null;
    }

    public int getBookId() {
        return bookId;
    }

    public String getBookTitle() {
        return bookTitle;
    }

    public String getAuthor() {
        return author;
    }

    public String getPublisher() {
        return publisher;
    }

    public int getPublishYear() {
        return publishYear;
    }

    public String getCategory() {
        return category;
    }

    public String getBorrowedUntil() {
        return borrowedUntil;
    }

    public boolean isBorrowed() {
        return borrowedUntil != null;
    }

    public String getStatus() {
        return isBorrowed() ? "Borrowed (until " + borrowedUntil + ")" : "Available";
    }
}
