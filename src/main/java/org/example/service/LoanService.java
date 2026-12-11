package org.example.service;

import org.example.exception.LibraryException;
import org.example.model.Book;
import org.example.model.Loan;
import org.example.model.Member;
import org.example.model.User;
import org.example.repository.LibraryRepository;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

public final class LoanService {
    private final LibraryRepository repository;
    private final Clock clock;

    public LoanService(LibraryRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public Loan issue(int memberId, int bookId) throws IOException {
        return repository.update(data -> {
            Member member = MemberService.requireMember(data, memberId);
            if (!member.isActive()) {
                throw new LibraryException("This member account is inactive.");
            }
            Book book = BookService.requireBook(data, bookId);
            if (!book.isAvailable(data.loans())) {
                throw new LibraryException("This book is already on loan.");
            }

            LocalDate issued = LocalDate.now(clock);
            Loan loan = new Loan(data.nextLoanId(), bookId, memberId, issued, issued.plusDays(Loan.LOAN_DAYS), null);
            data.putLoan(loan);
            return loan;
        });
    }

    public Loan returnLoan(User viewer, int loanId) throws IOException {
        return repository.update(data -> {
            Loan loan = data.loan(loanId);
            if (loan == null || !canView(viewer, loan)) {
                throw new LibraryException("Loan #" + loanId + " was not found.");
            }
            Loan returned = loan.closeLoan(LocalDate.now(clock));
            data.putLoan(returned);
            return returned;
        });
    }

    public List<LoanEntry> history(User viewer) {
        var data = repository.snapshot();
        LocalDate today = LocalDate.now(clock);
        return data.loans().stream()
                .filter(loan -> canView(viewer, loan))
                .map(loan -> new LoanEntry(loan, data.book(loan.getBookId()).getTitle(),
                        data.user(loan.getMemberId()).getName(), loan.calculateFine(today)))
                .toList();
    }

    private boolean canView(User viewer, Loan loan) {
        return !(viewer instanceof Member) || viewer.getId() == loan.getMemberId();
    }

    public record LoanEntry(Loan loan, String bookTitle, String memberName, BigDecimal fine) {
    }
}
