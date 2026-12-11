package org.example.model;

import java.io.PrintStream;

public final class Administrator extends User {
    public Administrator(int id, String name, String username, String passwordHash) {
        super(id, name, username, passwordHash);
    }

    @Override
    public void displayMenu(PrintStream output) {
        output.print("""

                Administrator menu
                  1  List books         7  List members
                  2  Search books       8  Update member
                  3  Add book           9  Issue book
                  4  Update book       10  Return book
                  5  Delete book       11  Transaction history
                  6  Register member    0  Log out
                """);
    }
}
