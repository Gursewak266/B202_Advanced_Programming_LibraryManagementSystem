package org.example.service;

import org.example.exception.LibraryException;
import org.example.model.Book;
import org.example.model.Loan;
import org.example.repository.LibraryData;
import org.example.repository.LibraryRepository;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

public final class BookService {
    private final LibraryRepository repository;

    public BookService(LibraryRepository repository) {
        this.repository = repository;
    }

    public Book add(String title, String author) throws IOException {
        String bookTitle = Validation.text(title, "Title");
        String bookAuthor = Validation.text(author, "Author");
        return repository.update(data -> {
            Book book = new Book(data.nextBookId(), bookTitle, bookAuthor, false);
            data.putBook(book);
            return book;
        });
    }

    public Book update(int id, String title, String author) throws IOException {
        String bookTitle = Validation.text(title, "Title");
        String bookAuthor = Validation.text(author, "Author");
        return repository.update(data -> {
            requireBook(data, id);
            Book book = new Book(id, bookTitle, bookAuthor, false);
            data.putBook(book);
            return book;
        });
    }

    public Book delete(int id) throws IOException {
        return repository.update(data -> {
            Book book = requireBook(data, id);
            if (!book.isAvailable(data.loans())) {
                throw new LibraryException("Return this book before deleting it.");
            }
            Book archived = new Book(id, book.getTitle(), book.getAuthor(), true);
            data.putBook(archived);
            return archived;
        });
    }

    public List<BookEntry> listBooks() {
        return findBooks(book -> true);
    }

    public List<BookEntry> search(String query) {
        String searchTerm = Validation.text(query, "Search term").toLowerCase(Locale.ROOT);
        return findBooks(book -> Integer.toString(book.getId()).equals(searchTerm)
                || book.getTitle().toLowerCase(Locale.ROOT).contains(searchTerm)
                || book.getAuthor().toLowerCase(Locale.ROOT).contains(searchTerm));
    }

    static Book requireBook(LibraryData data, int id) {
        Book book = data.book(id);
        if (book == null || book.isArchived()) {
            throw new LibraryException("Book #" + id + " was not found in the catalogue.");
        }
        return book;
    }

    private List<BookEntry> findBooks(Predicate<Book> matches) {
        LibraryData data = repository.snapshot();
        List<Loan> loans = data.loans();
        return data.books().stream()
                .filter(book -> !book.isArchived())
                .filter(matches)
                .map(book -> new BookEntry(book, book.isAvailable(loans)))
                .toList();
    }

    public record BookEntry(Book book, boolean available) {
    }
}
