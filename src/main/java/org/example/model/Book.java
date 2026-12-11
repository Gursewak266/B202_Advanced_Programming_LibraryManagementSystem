package org.example.model;

import java.util.Collection;

public final class Book implements Borrowable {
    private final int id;
    private final String title;
    private final String author;
    private final boolean archived;

    public Book(int id, String title, String author, boolean archived) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.archived = archived;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public boolean isArchived() { return archived; }

    @Override
    public boolean isAvailable(Collection<Loan> loans) {
        return !archived && loans.stream().noneMatch(loan -> loan.getBookId() == id && loan.isOpen());
    }
}
