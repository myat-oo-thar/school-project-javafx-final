package group.model;

public class ReturnRecord {

    private int returnId;
    private int borrowId;
    private String borrowDate;
    private String returnDate;
    private double fine;

    public ReturnRecord(int returnId, int borrowId, String borrowDate, String returnDate, double fine) {
        this.returnId = returnId;
        this.borrowId = borrowId;
        this.borrowDate = borrowDate;
        this.returnDate = returnDate;
        this.fine = fine;
    }

    public int getReturnId() {
        return returnId;
    }

    public int getBorrowId() {
        return borrowId;
    }

    public String getBorrowDate() {
        return borrowDate;
    }

    public String getReturnDate() {
        return returnDate;
    }

    public double getFine() {
        return fine;
    }
}
