package org.example.model;

import org.example.exception.LibraryException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class Loan {
    public static final int LOAN_DAYS = 14;
    public static final BigDecimal DAILY_FINE = new BigDecimal("5.00");

    private final int id;
    private final int bookId;
    private final int memberId;
    private final LocalDate issueDate;
    private final LocalDate dueDate;
    private final LocalDate returnDate;

    public Loan(int id, int bookId, int memberId, LocalDate issueDate, LocalDate dueDate, LocalDate returnDate) {
        this.id = id;
        this.bookId = bookId;
        this.memberId = memberId;
        this.issueDate = issueDate;
        this.dueDate = dueDate;
        this.returnDate = returnDate;
    }

    public int getId() { return id; }
    public int getBookId() { return bookId; }
    public int getMemberId() { return memberId; }
    public LocalDate getIssueDate() { return issueDate; }
    public LocalDate getDueDate() { return dueDate; }
    public LocalDate getReturnDate() { return returnDate; }

    public boolean isOpen() {
        return returnDate == null;
    }

    public BigDecimal calculateFine(LocalDate asOf) {
        LocalDate end = isOpen() ? asOf : returnDate;
        long overdueDays = Math.max(0, ChronoUnit.DAYS.between(dueDate, end));
        return DAILY_FINE.multiply(BigDecimal.valueOf(overdueDays));
    }

    public Loan closeLoan(LocalDate date) {
        if (!isOpen()) {
            throw new LibraryException("This loan has already been returned.");
        }
        if (date.isBefore(issueDate)) {
            throw new LibraryException("The return date cannot be before the issue date.");
        }
        return new Loan(id, bookId, memberId, issueDate, dueDate, date);
    }
}
