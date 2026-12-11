package org.example.repository;

import org.example.model.Book;
import org.example.model.Loan;
import org.example.model.User;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class LibraryData {
    private final Map<Integer, User> users;
    private final Map<Integer, Book> books;
    private final Map<Integer, Loan> loans;

    LibraryData() {
        this(new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>());
    }

    private LibraryData(Map<Integer, User> users, Map<Integer, Book> books, Map<Integer, Loan> loans) {
        this.users = users;
        this.books = books;
        this.loans = loans;
    }

    LibraryData copy() {
        return new LibraryData(new LinkedHashMap<>(users), new LinkedHashMap<>(books), new LinkedHashMap<>(loans));
    }

    public List<User> users() { return List.copyOf(users.values()); }
    public List<Book> books() { return List.copyOf(books.values()); }
    public List<Loan> loans() { return List.copyOf(loans.values()); }

    public User user(int id) { return users.get(id); }
    public Book book(int id) { return books.get(id); }
    public Loan loan(int id) { return loans.get(id); }

    public int nextUserId() { return nextId(users); }
    public int nextBookId() { return nextId(books); }
    public int nextLoanId() { return nextId(loans); }

    public void putUser(User user) { users.put(user.getId(), user); }
    public void putBook(Book book) { books.put(book.getId(), book); }
    public void putLoan(Loan loan) { loans.put(loan.getId(), loan); }

    private int nextId(Map<Integer, ?> records) {
        return Math.incrementExact(records.keySet().stream().mapToInt(Integer::intValue).max().orElse(0));
    }
}
