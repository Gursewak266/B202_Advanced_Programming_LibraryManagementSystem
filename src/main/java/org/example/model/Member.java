package org.example.model;

import java.io.PrintStream;

public final class Member extends User {
    private final boolean active;

    public Member(int id, String name, String username, String passwordHash, boolean active) {
        super(id, name, username, passwordHash);
        this.active = active;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public void displayMenu(PrintStream output) {
        output.print("""

                Member menu
                  1  List books         4  Return a book
                  2  Search books       5  My transaction history
                  3  Borrow a book      0  Log out
                """);
    }
}
