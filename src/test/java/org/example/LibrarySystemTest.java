package org.example;

import org.example.exception.LibraryException;
import org.example.model.Administrator;
import org.example.model.Loan;
import org.example.model.Member;
import org.example.repository.LibraryRepository;
import org.example.service.BookService;
import org.example.service.LoanService;
import org.example.service.MemberService;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;

public final class LibrarySystemTest {
    private static int passed;

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("library-system-test-");
        try {
            testServices(directory.resolve("records"));
            testLoanDates();
            testFailedWrite(directory.resolve("failed-write"));
            testCorruptRecords(directory.resolve("corrupt-records"));
            System.out.println("PASS " + passed + " checks");
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
    }

    private static void testServices(Path directory) throws IOException {
        int bookId;
        int memberId;
        int loanId;

        try (var repository = new LibraryRepository(directory)) {
            var books = new BookService(repository);
            var members = new MemberService(repository);
            var loans = new LoanService(repository, clock("2026-01-01"));
            var administrator = members.authenticate(" ADMIN ", "Admin123!");
            var starterMember = members.authenticate("member", "Member123!");

            check(administrator instanceof Administrator && starterMember instanceof Member, "Role authentication");
            rejects(LibraryException.class, () -> members.authenticate("admin", "wrong"), "Incorrect password");
            rejects(IOException.class, () -> {
                try (var unexpected = new LibraryRepository(directory)) {
                    unexpected.snapshot();
                }
            }, "Exclusive data directory lock");

            var book = books.add("  The Dispossessed  ", "Ursula K. Le Guin");
            bookId = book.getId();
            check(books.search("dispossessed").get(0).book().getId() == bookId, "Search by title");
            check(books.search("LE GUIN").get(0).book().getId() == bookId, "Search by author");
            check(books.search(Integer.toString(bookId)).get(0).book().getId() == bookId, "Search by ID");
            check(books.update(bookId, "The Dispossessed", "Ursula Le Guin").getAuthor().equals("Ursula Le Guin"),
                    "Update book");
            rejects(LibraryException.class, () -> books.add("A\tB", "Author"), "TSV delimiter validation");

            var member = members.register("Alex Reader", "alex.reader", "NewUser123!");
            memberId = member.getId();
            check(members.authenticate("ALEX.READER", "NewUser123!").getId() == memberId
                    && members.listMembers().stream().anyMatch(account -> account.getId() == memberId),
                    "New member registration and listing");
            rejects(LibraryException.class, () -> members.register("Another", "Alex.Reader", "NewUser123!"),
                    "Duplicate username");
            check(members.update(memberId, "Alex Brooks", true).getName().equals("Alex Brooks"), "Update member");
            check(!Files.readString(directory.resolve("library.tsv")).contains("NewUser123!"), "Hashed password on disk");
            rejects(LibraryException.class, () -> loans.issue(memberId, 999), "Unknown book ID");
            rejects(LibraryException.class, () -> loans.issue(999, bookId), "Unknown member ID");

            Loan issued = loans.issue(memberId, bookId);
            loanId = issued.getId();
            check(issued.getDueDate().equals(LocalDate.parse("2026-01-15")), "14-day due date");
            check(!books.search(Integer.toString(bookId)).get(0).available(), "Availability after issue");
            rejects(LibraryException.class, () -> loans.issue(starterMember.getId(), bookId), "Duplicate loan rejection");
            rejects(LibraryException.class, () -> books.delete(bookId), "Block deletion of an on-loan book");
            rejects(LibraryException.class, () -> members.update(memberId, "Alex Brooks", false),
                    "Block deactivation with an open loan");
            check(loans.history(administrator).size() == 1 && loans.history(member).size() == 1
                    && loans.history(starterMember).isEmpty(), "Role-scoped history");
            rejects(LibraryException.class, () -> loans.returnLoan(starterMember, loanId), "Member cannot return another loan");
        }

        try (var repository = new LibraryRepository(directory)) {
            var books = new BookService(repository);
            var members = new MemberService(repository);
            var loans = new LoanService(repository, clock("2026-01-18"));
            var member = members.authenticate("alex.reader", "NewUser123!");
            var administrator = members.authenticate("admin", "Admin123!");
            check(loans.history(member).get(0).loan().isOpen(), "Open loan persists after restart");
            check(loans.history(member).get(0).fine().equals(new BigDecimal("15.00")), "Outstanding fine after three days");
            Loan returned = loans.returnLoan(member, loanId);
            check(returned.calculateFine(LocalDate.parse("2026-01-25")).equals(new BigDecimal("15.00")),
                    "Three-day late return freezes the INR 15.00 fine");
            check(books.search(Integer.toString(bookId)).get(0).available(), "Availability after return");
            rejects(LibraryException.class, () -> loans.returnLoan(administrator, loanId), "Duplicate return rejection");

            books.delete(bookId);
            check(books.search(Integer.toString(bookId)).isEmpty(), "Deleted book removed from search");
            check(loans.history(administrator).get(0).bookTitle().equals("The Dispossessed"),
                    "History retains the deleted book");
            members.update(memberId, "Alex Brooks", false);
            rejects(LibraryException.class, () -> members.authenticate("alex.reader", "NewUser123!"),
                    "Inactive member cannot log in");
            rejects(LibraryException.class, () -> loans.issue(memberId, 1), "Inactive member cannot borrow");
        }

        try (var repository = new LibraryRepository(directory)) {
            var members = new MemberService(repository);
            var administrator = members.authenticate("admin", "Admin123!");
            var history = new LoanService(repository, clock("2026-02-01")).history(administrator);
            check(history.size() == 1 && history.get(0).loan().getId() == loanId
                    && history.get(0).fine().equals(new BigDecimal("15.00")), "Closed loan persists after restart");
            check(members.listMembers().stream().anyMatch(member -> member.getId() == memberId && !member.isActive()),
                    "Member status persists after restart");
            check(new BookService(repository).search(Integer.toString(bookId)).isEmpty(), "Deletion persists after restart");
        }
    }

    private static void testLoanDates() {
        var issue = LocalDate.parse("2026-01-01");
        var due = issue.plusDays(14);
        var loan = new Loan(1, 1, 2, issue, due, null);
        check(loan.calculateFine(due.minusDays(1)).equals(new BigDecimal("0.00")), "Fine before due date is zero");
        check(loan.closeLoan(due).calculateFine(due.plusDays(3)).equals(new BigDecimal("0.00")),
                "Fine is zero for return on the due date");
        check(loan.calculateFine(due.plusDays(1)).equals(new BigDecimal("5.00")), "One day overdue costs INR 5.00");
        rejects(LibraryException.class, () -> loan.closeLoan(issue.minusDays(1)), "Return before issue date rejected");
    }

    private static void testFailedWrite(Path directory) throws IOException {
        try (var repository = new LibraryRepository(directory)) {
            var books = new BookService(repository);
            Path records = directory.resolve("library.tsv");
            Path backup = directory.resolve("backup.tsv");
            Files.move(records, backup);
            Files.createDirectory(records);
            rejects(IOException.class, () -> books.add("Unsaved", "Test Author"), "Write failure is surfaced");
            check(books.search("Unsaved").isEmpty(), "Failed write leaves in-memory catalogue intact");
            Files.delete(records);
            Files.move(backup, records);
            check(books.add("Retry", "Test Author").getId() == 4, "Retry after failed write");
        }
    }

    private static void testCorruptRecords(Path directory) throws IOException {
        Files.createDirectories(directory);
        Path records = directory.resolve("library.tsv");
        String invalid = "LIBRARY\t1\nLOAN\t1\t1\t2\tnot-a-date\t2026-01-15\t\n";
        Files.writeString(records, invalid);
        rejects(IOException.class, () -> {
            try (var unexpected = new LibraryRepository(directory)) {
                unexpected.snapshot();
            }
        }, "Malformed data rejected");
        check(Files.readString(records).equals(invalid), "Malformed data preserved");
    }

    private static Clock clock(String date) {
        return Clock.fixed(Instant.parse(date + "T12:00:00Z"), ZoneOffset.UTC);
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("FAIL " + description);
        }
        passed++;
        System.out.println("PASS " + description);
    }

    private static void rejects(Class<? extends Exception> type, Action action, String description) {
        try {
            action.run();
        } catch (Exception e) {
            check(type.isInstance(e), description + " (" + type.getSimpleName() + ")");
            return;
        }
        throw new AssertionError("FAIL expected " + type.getSimpleName() + " for " + description);
    }

    @FunctionalInterface
    private interface Action {
        void run() throws IOException;
    }
}
