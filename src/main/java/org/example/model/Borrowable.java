package org.example.model;

import java.util.Collection;

public interface Borrowable {
    boolean isAvailable(Collection<Loan> loans);
}
