package org.example.repository;

import org.example.model.Administrator;
import org.example.model.Book;
import org.example.model.Loan;
import org.example.model.Member;
import org.example.model.User;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.WRITE;

public final class LibraryRepository implements AutoCloseable {
    private static final String HEADER = "LIBRARY\t1";

    private final Path directory;
    private final Path records;
    private final FileChannel lockChannel;
    private LibraryData data;

    public LibraryRepository(Path directory) throws IOException {
        this.directory = Files.createDirectories(directory);
        this.records = this.directory.resolve("library.tsv");
        lockChannel = FileChannel.open(this.directory.resolve("library.lock"), CREATE, WRITE);
        try {
            FileLock lock = lockChannel.tryLock();
            if (lock == null) {
                throw new IOException("This data directory is already open in another session.");
            }
            try {
                data = readRecords();
            } catch (NoSuchFileException e) {
                data = starterData();
                writeRecords(data);
            }
        } catch (OverlappingFileLockException e) {
            lockChannel.close();
            throw new IOException("This data directory is already open in another session.", e);
        } catch (IOException | RuntimeException e) {
            try {
                lockChannel.close();
            } catch (IOException closeError) {
                e.addSuppressed(closeError);
            }
            throw e;
        }
    }

    public synchronized LibraryData snapshot() {
        return data.copy();
    }

    public synchronized <T> T update(Function<LibraryData, T> change) throws IOException {
        if (!lockChannel.isOpen()) {
            throw new IOException("The data directory is closed.");
        }
        LibraryData candidate = data.copy();
        T result = change.apply(candidate);
        validateReferences(candidate);
        writeRecords(candidate);
        data = candidate.copy();
        return result;
    }

    @Override
    public synchronized void close() throws IOException {
        lockChannel.close();
    }

    private LibraryData starterData() {
        LibraryData initial = new LibraryData();
        initial.putUser(new Administrator(1, "Library Administrator", "admin", PasswordHash.create("Admin123!")));
        initial.putUser(new Member(2, "Demo Member", "member", PasswordHash.create("Member123!"), true));
        initial.putBook(new Book(1, "The Hobbit", "J. R. R. Tolkien", false));
        initial.putBook(new Book(2, "Pride and Prejudice", "Jane Austen", false));
        initial.putBook(new Book(3, "A Brief History of Time", "Stephen Hawking", false));
        return initial;
    }

    private LibraryData readRecords() throws IOException {
        LibraryData loaded = new LibraryData();
        try (BufferedReader reader = Files.newBufferedReader(records)) {
            if (!HEADER.equals(reader.readLine())) {
                throw new IOException("Unrecognized library.tsv format.");
            }

            String line;
            int lineNumber = 1;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                try {
                    readRecord(loaded, line.split("\t", -1));
                } catch (IllegalArgumentException e) {
                    throw new IOException("Invalid library.tsv record on line " + lineNumber + ".", e);
                }
            }
        }
        validateReferences(loaded);
        return loaded;
    }

    private void readRecord(LibraryData loaded, String[] fields) {
        switch (fields[0]) {
            case "ADMIN", "MEMBER" -> {
                boolean administrator = fields[0].equals("ADMIN");
                require(fields.length == (administrator ? 5 : 6));
                int id = parseId(fields[1]);
                require(loaded.user(id) == null && !fields[2].isBlank()
                        && fields[3].matches("[a-z0-9._-]{3,32}") && PasswordHash.isValid(fields[4]));
                User user = administrator
                        ? new Administrator(id, fields[2], fields[3], fields[4])
                        : new Member(id, fields[2], fields[3], fields[4], parseBoolean(fields[5]));
                loaded.putUser(user);
            }
            case "BOOK" -> {
                require(fields.length == 5);
                int id = parseId(fields[1]);
                require(loaded.book(id) == null && !fields[2].isBlank() && !fields[3].isBlank());
                loaded.putBook(new Book(id, fields[2], fields[3], parseBoolean(fields[4])));
            }
            case "LOAN" -> {
                require(fields.length == 7);
                int id = parseId(fields[1]);
                require(loaded.loan(id) == null);
                loaded.putLoan(new Loan(id, parseId(fields[2]), parseId(fields[3]),
                        parseDate(fields[4]), parseDate(fields[5]),
                        fields[6].isEmpty() ? null : parseDate(fields[6])));
            }
            default -> throw new IllegalArgumentException("Unknown record type.");
        }
    }

    private void validateReferences(LibraryData loaded) throws IOException {
        Set<String> usernames = new HashSet<>();
        Set<Integer> borrowedBooks = new HashSet<>();
        boolean hasAdministrator = false;
        for (User user : loaded.users()) {
            hasAdministrator |= user instanceof Administrator;
            if (!usernames.add(user.getUsername())) {
                throw new IOException("Duplicate username in library.tsv.");
            }
        }
        if (!hasAdministrator) {
            throw new IOException("library.tsv is missing its administrator account.");
        }
        for (Loan loan : loaded.loans()) {
            Book book = loaded.book(loan.getBookId());
            if (book == null || !(loaded.user(loan.getMemberId()) instanceof Member member)
                    || loan.getDueDate().isBefore(loan.getIssueDate())) {
                throw new IOException("Invalid book, member or dates for loan #" + loan.getId() + ".");
            }
            if (loan.isOpen()) {
                if (book.isArchived() || !member.isActive() || !borrowedBooks.add(book.getId())) {
                    throw new IOException("Inconsistent open loan #" + loan.getId() + ".");
                }
            } else if (loan.getReturnDate().isBefore(loan.getIssueDate())) {
                throw new IOException("Invalid return date for loan #" + loan.getId() + ".");
            }
        }
    }

    private int parseId(String value) {
        int id = Integer.parseInt(value);
        require(id > 0);
        return id;
    }

    private boolean parseBoolean(String value) {
        require(value.equals("true") || value.equals("false"));
        return Boolean.parseBoolean(value);
    }

    private LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid date.", e);
        }
    }

    private void require(boolean valid) {
        if (!valid) {
            throw new IllegalArgumentException("Invalid record fields.");
        }
    }

    private void writeRecords(LibraryData snapshot) throws IOException {
        Path temporary = Files.createTempFile(directory, "library-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporary)) {
                writer.write(HEADER);
                writer.newLine();
                for (User user : snapshot.users()) {
                    if (user instanceof Member member) {
                        writeLine(writer, "MEMBER", user.getId(), user.getName(), user.getUsername(),
                                user.getPasswordHash(), member.isActive());
                    } else {
                        writeLine(writer, "ADMIN", user.getId(), user.getName(), user.getUsername(),
                                user.getPasswordHash());
                    }
                }
                for (Book book : snapshot.books()) {
                    writeLine(writer, "BOOK", book.getId(), book.getTitle(), book.getAuthor(), book.isArchived());
                }
                for (Loan loan : snapshot.loans()) {
                    writeLine(writer, "LOAN", loan.getId(), loan.getBookId(), loan.getMemberId(),
                            loan.getIssueDate(), loan.getDueDate(),
                            loan.isOpen() ? "" : loan.getReturnDate());
                }
            }
            Files.move(temporary, records, ATOMIC_MOVE, REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            throw e;
        }
    }

    private void writeLine(BufferedWriter writer, Object... fields) throws IOException {
        for (int index = 0; index < fields.length; index++) {
            if (index > 0) {
                writer.write('\t');
            }
            writer.write(fields[index].toString());
        }
        writer.newLine();
    }
}
