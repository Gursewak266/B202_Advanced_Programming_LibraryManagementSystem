package org.example.model;

import java.io.PrintStream;

public abstract class User {
    private final int id;
    private final String name;
    private final String username;
    private final String passwordHash;

    protected User(int id, String name, String username, String passwordHash) {
        this.id = id;
        this.name = name;
        this.username = username;
        this.passwordHash = passwordHash;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }

    public abstract void displayMenu(PrintStream output);
}
