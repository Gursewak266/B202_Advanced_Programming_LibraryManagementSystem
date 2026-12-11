package org.example;

import org.example.repository.LibraryRepository;
import org.example.service.BookService;
import org.example.service.LoanService;
import org.example.service.MemberService;
import org.example.ui.ConsoleUi;

import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Clock;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        if (args.length > 1) {
            System.err.println("Usage: java org.example.Main [data-directory]");
            System.exit(2);
        }

        try (LibraryRepository repository = new LibraryRepository(Path.of(args.length == 0 ? "data" : args[0]))) {
            new ConsoleUi(new BookService(repository), new MemberService(repository),
                    new LoanService(repository, Clock.systemDefaultZone())).run();
        } catch (IOException | InvalidPathException e) {
            System.err.println("Library session failed: " + e.getMessage());
            System.exit(1);
        }
    }
}
