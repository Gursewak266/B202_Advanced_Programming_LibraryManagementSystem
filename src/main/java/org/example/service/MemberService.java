package org.example.service;

import org.example.exception.LibraryException;
import org.example.model.Member;
import org.example.model.User;
import org.example.repository.LibraryData;
import org.example.repository.LibraryRepository;
import org.example.repository.PasswordHash;

import java.io.IOException;
import java.util.List;

public final class MemberService {
    private final LibraryRepository repository;

    public MemberService(LibraryRepository repository) {
        this.repository = repository;
    }

    public User authenticate(String username, String password) {
        String login = Validation.normalizeUsername(username);
        for (User user : repository.snapshot().users()) {
            if (user.getUsername().equals(login) && !(user instanceof Member member && !member.isActive())
                    && password.length() <= 120 && PasswordHash.matches(password, user.getPasswordHash())) {
                return user;
            }
        }
        throw new LibraryException("Invalid username or password.");
    }

    public Member register(String name, String username, String password) throws IOException {
        String displayName = Validation.text(name, "Name");
        String login = Validation.username(username);
        if (password.length() < 8 || password.length() > 120 || password.isBlank()) {
            throw new LibraryException("Password must contain 8 to 120 characters.");
        }

        return repository.update(data -> {
            if (data.users().stream().anyMatch(user -> user.getUsername().equals(login))) {
                throw new LibraryException("That username is already in use.");
            }
            Member member = new Member(data.nextUserId(), displayName, login, PasswordHash.create(password), true);
            data.putUser(member);
            return member;
        });
    }

    public Member update(int id, String name, boolean active) throws IOException {
        String displayName = Validation.text(name, "Name");
        return repository.update(data -> {
            Member existing = requireMember(data, id);
            if (!active && data.loans().stream().anyMatch(loan -> loan.getMemberId() == id && loan.isOpen())) {
                throw new LibraryException("Return all borrowed books before deactivating this member.");
            }
            Member member = new Member(id, displayName, existing.getUsername(), existing.getPasswordHash(), active);
            data.putUser(member);
            return member;
        });
    }

    public List<Member> listMembers() {
        return repository.snapshot().users().stream()
                .filter(Member.class::isInstance)
                .map(Member.class::cast)
                .toList();
    }

    static Member requireMember(LibraryData data, int id) {
        if (data.user(id) instanceof Member member) {
            return member;
        }
        throw new LibraryException("Member #" + id + " was not found.");
    }
}
