package org.example.ui;

import org.example.exception.LibraryException;
import org.example.model.Administrator;
import org.example.model.Loan;
import org.example.model.Member;
import org.example.model.User;
import org.example.service.BookService;
import org.example.service.LoanService;
import org.example.service.MemberService;

import java.io.BufferedReader;
import java.io.Console;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.List;

public final class ConsoleUi {
    private final BookService books;
    private final MemberService members;
    private final LoanService loans;
    private final Console console = System.console();
    private final BufferedReader input = new BufferedReader(new InputStreamReader(System.in));
    private final PrintStream output = System.out;

    public ConsoleUi(BookService books, MemberService members, LoanService loans) {
        this.books = books;
        this.members = members;
        this.loans = loans;
    }

    public void run() throws IOException {
        output.println("Library Management System");
        try {
            loginLoop();
        } catch (EOFException e) {
            output.println();
        }
        output.println("Goodbye.");
    }

    private void loginLoop() throws IOException {
        while (true) {
            output.println("\n1  Log in    0  Exit");
            switch (read("Select: ").strip()) {
                case "1" -> {
                    try {
                        User user = members.authenticate(read("Username: "), password("Password: "));
                        session(user);
                    } catch (LibraryException e) {
                        output.println("Error: " + e.getMessage());
                    }
                }
                case "0" -> {
                    return;
                }
                default -> output.println("Choose 1 or 0.");
            }
        }
    }

    private void session(User user) throws IOException {
        output.println("Signed in as " + user.getName() + ".");
        while (true) {
            user.displayMenu(output);
            String choice = read("Select: ").strip();
            if (choice.equals("0")) {
                output.println("Logged out.");
                return;
            }

            try {
                if (user instanceof Administrator) {
                    administratorAction(user, choice);
                } else {
                    memberAction((Member) user, choice);
                }
            } catch (EOFException e) {
                throw e;
            } catch (LibraryException e) {
                output.println("Error: " + e.getMessage());
            } catch (IOException e) {
                output.println("Unable to complete the action. " + e.getMessage());
            }
        }
    }

    private void administratorAction(User user, String choice) throws IOException {
        switch (choice) {
            case "1" -> showBooks(books.listBooks());
            case "2" -> search();
            case "3" -> output.println("Added book #" + books.add(read("Title: "), read("Author: ")).getId() + ".");
            case "4" -> {
                int id = positiveId("Book ID: ");
                books.update(id, read("New title: "), read("New author: "));
                output.println("Updated book #" + id + ".");
            }
            case "5" -> {
                int id = positiveId("Book ID: ");
                books.delete(id);
                output.println("Deleted book #" + id + " from the catalogue.");
            }
            case "6" -> {
                Member member = members.register(read("Name: "), read("Username: "), password("Password: "));
                output.println("Registered member #" + member.getId() + ".");
            }
            case "7" -> showMembers();
            case "8" -> updateMember();
            case "9" -> issue(positiveId("Member ID: "));
            case "10" -> returnBook(user);
            case "11" -> showHistory(user);
            default -> output.println("Choose an option from the administrator menu.");
        }
    }

    private void memberAction(Member member, String choice) throws IOException {
        switch (choice) {
            case "1" -> showBooks(books.listBooks());
            case "2" -> search();
            case "3" -> issue(member.getId());
            case "4" -> returnBook(member);
            case "5" -> showHistory(member);
            default -> output.println("Choose an option from the member menu.");
        }
    }

    private void search() throws IOException {
        showBooks(books.search(read("Title, author or ID: ")));
    }

    private void showBooks(List<BookService.BookEntry> results) {
        if (results.isEmpty()) {
            output.println("No books found.");
            return;
        }
        for (BookService.BookEntry entry : results) {
            var book = entry.book();
            output.printf("#%d | %s | %s | %s%n", book.getId(), book.getTitle(), book.getAuthor(),
                    entry.available() ? "Available" : "On loan");
        }
    }

    private void showMembers() {
        List<Member> results = members.listMembers();
        if (results.isEmpty()) {
            output.println("No members found.");
        }
        for (Member member : results) {
            output.printf("#%d | %s | %s | %s%n", member.getId(), member.getName(), member.getUsername(),
                    member.isActive() ? "Active" : "Inactive");
        }
    }

    private void updateMember() throws IOException {
        int id = positiveId("Member ID: ");
        String name = read("Name: ");
        boolean active = switch (read("Status (1 = active, 2 = inactive): ").strip()) {
            case "1" -> true;
            case "2" -> false;
            default -> throw new LibraryException("Member status must be 1 or 2.");
        };
        members.update(id, name, active);
        output.println("Updated member #" + id + ".");
    }

    private void issue(int memberId) throws IOException {
        Loan loan = loans.issue(memberId, positiveId("Book ID: "));
        output.printf("Issued book #%d to member #%d. Loan #%d is due %s.%n",
                loan.getBookId(), memberId, loan.getId(), loan.getDueDate());
    }

    private void returnBook(User user) throws IOException {
        Loan loan = loans.returnLoan(user, positiveId("Loan ID: "));
        output.printf("Returned book #%d. Loan #%d fine: INR %s.%n",
                loan.getBookId(), loan.getId(), loan.calculateFine(loan.getReturnDate()).toPlainString());
    }

    private void showHistory(User user) {
        List<LoanService.LoanEntry> results = loans.history(user);
        if (results.isEmpty()) {
            output.println("No transactions found.");
        }
        for (LoanService.LoanEntry entry : results) {
            Loan loan = entry.loan();
            String status = loan.isOpen() ? "Open" : "Returned " + loan.getReturnDate();
            output.printf("Loan #%d | %s (book #%d) | %s (member #%d)%n",
                    loan.getId(), entry.bookTitle(), loan.getBookId(), entry.memberName(), loan.getMemberId());
            output.printf("  Issued %s | Due %s | %s | Fine INR %s%n",
                    loan.getIssueDate(), loan.getDueDate(), status, entry.fine().toPlainString());
        }
    }

    private int positiveId(String prompt) throws IOException {
        String value = read(prompt).strip();
        try {
            int id = Integer.parseInt(value);
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException e) {
            // Report the same message for invalid IDs and non-numeric input.
        }
        throw new LibraryException("Enter a positive whole-number ID.");
    }

    private String password(String prompt) throws IOException {
        if (console == null) {
            return read(prompt);
        }

        char[] characters = console.readPassword("%s", prompt);
        if (characters == null) {
            throw new EOFException();
        }
        try {
            return new String(characters);
        } finally {
            Arrays.fill(characters, '\0');
        }
    }

    private String read(String prompt) throws IOException {
        String line;
        if (console == null) {
            output.print(prompt);
            output.flush();
            line = input.readLine();
        } else {
            line = console.readLine("%s", prompt);
        }
        if (line == null) {
            throw new EOFException();
        }
        return line;
    }
}
