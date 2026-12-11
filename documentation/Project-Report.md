# Library Management System
## B202 Advanced Programming Project Report

| Item | Details |
| --- | --- |
| Project topic | Library Management System |
| Difficulty | Easy |
| Programming language | Java |
| Development environment | IntelliJ IDEA, OpenJDK 27 and Maven |
| User interface | Console |
| Data storage | UTF-8 tab-separated text file |

## 1. Introduction

The application manages a small library catalogue and the loans made against it. Administrators can maintain books and member accounts, and members can borrow and return available books. Each successful update is written to disk so the library can close and reopen the application without losing its records.

The console interface and local text storage keep the project focused on object-oriented design, validation, and the borrowing workflow. The application uses the Java standard library for its runtime.

## 2. Functional requirements

| Requirement | Implementation |
| --- | --- |
| Authentication | The login menu checks the username and password and opens the appropriate role menu. Inactive members cannot sign in. |
| Book management | An administrator can view, add, update and delete books. Each book record represents one lendable copy. |
| Search | Both roles can find a book by title, author or ID. Title and author searches accept partial matches and ignore case. |
| Member management | An administrator can register members, list accounts, and update a member's name or account status. Usernames must be unique. |
| Borrowing | An administrator issues a book to a member by ID. A signed-in member can borrow for their own account. |
| Returns and fines | Returns are recorded against a loan ID. The application calculates the fine from the due date and actual return date. |
| Transaction history | An administrator sees all loans. A member sees their own. Entries show the issue and due dates, status, return date where applicable, and fine. |
| Data management | The application loads users, books and loans on startup and saves each successful change. |
| Logout | Option `0` closes the session and returns to the login menu. Option `0` at the login menu exits the application. |

## 3. System design

### Application architecture

```mermaid
flowchart LR
    Main["Main"] --> UI["ConsoleUi"]
    UI --> Services["BookService · MemberService · LoanService"]
    Services --> Model["Users · Books · Loans"]
    Services --> Repo["LibraryRepository"]
    Repo --> Data["data/library.tsv"]
```

`Main` opens the data directory and constructs the services and console interface. `ConsoleUi` reads input, displays menus and reports the results of actions. The services implement catalogue, membership and loan rules. `LibraryRepository` loads and saves records and holds a file lock while the session is open.

### UML class diagram

```mermaid
classDiagram
    class User {
        <<abstract>>
        -int id
        -String name
        -String username
        -String passwordHash
        +displayMenu(PrintStream) void
    }
    class Administrator {
        +displayMenu(PrintStream) void
    }
    class Member {
        -boolean active
        +isActive() boolean
        +displayMenu(PrintStream) void
    }
    class Borrowable {
        <<interface>>
        +isAvailable(Collection~Loan~) boolean
    }
    class Book {
        -int id
        -String title
        -String author
        -boolean archived
        +isAvailable(Collection~Loan~) boolean
    }
    class Loan {
        -int id
        -int bookId
        -int memberId
        -LocalDate issueDate
        -LocalDate dueDate
        -LocalDate returnDate
        +isOpen() boolean
        +calculateFine(LocalDate) BigDecimal
        +closeLoan(LocalDate) Loan
    }
    User <|-- Administrator
    User <|-- Member
    Borrowable <|.. Book
    Member "1" -- "0..*" Loan
    Book "1" -- "0..*" Loan
```

Each loan refers to one member and one book. A member or book can appear in multiple loans over time. A book can have at most one open loan.

### Object-oriented programming concepts

| Concept | Application example |
| --- | --- |
| Classes and objects | `Book`, `Member`, `Administrator` and `Loan` model the library's main records. |
| Encapsulation | Model fields are private and final. Public methods expose record values and behaviour. `Loan.closeLoan` checks the return date and replaces an open loan with a closed record. |
| Abstraction and inheritance | The abstract `User` class holds identity and credential fields. `Member` and `Administrator` inherit those fields and implement their own menus. |
| Polymorphism | The console calls `displayMenu` through a `User` reference. Java uses the override for the signed-in role. |
| Interfaces | `Book` implements `Borrowable`. It determines availability from its archive status and open loans. |
| Exceptions | Services raise `LibraryException` when a rule is violated. The console reports the error and returns to the menu. I/O errors from the repository are reported separately. |
| Collections | `LinkedHashMap` indexes users, books and loans by ID while preserving record order. Lists represent results and read-only record views. |
| File input and output | The repository uses buffered readers and writers to load and save the data file. |

## 4. Development and implementation

### Login and catalogue

The first launch creates a demo administrator, a demo member and a small catalogue. The repository stores passwords as individually salted PBKDF2 hashes. Username comparison is case-insensitive. Catalogue searches normalize the input and check title, author and ID. Deleting a book archives its record and removes it from active search and listing. This preserves the link from completed loans to the book.

### Borrowing and return rules

The issue operation checks that the member exists and is active, and that the book is available. It writes the issue date and sets the due date 14 calendar days later. Availability is calculated from open loans, so it changes automatically when a loan is issued or returned. A member cannot return another member's loan. A completed loan cannot be returned again.

The fine is INR 5.00 multiplied by the number of calendar days after the due date. Returning on the due date costs INR 0.00. For example, a loan issued on 1 January 2026 is due on 15 January. A return on 18 January is three days late and costs INR 15.00. `BigDecimal` represents the amount, and `LocalDate` represents dates. For an open loan, history shows the current fine. For a closed loan, history uses the saved return date.

### Saving and restoring records

A version header identifies the data format. Each row starts with its record type and stores the corresponding fields. On load, the repository checks the format, IDs, dates, cross-references and open-loan consistency. When a service updates a record, the repository writes the proposed state to a temporary file, atomically replaces the saved file, and then updates its in-memory state. A second session cannot open the same directory while it is locked.

## 5. Testing and results

The Maven package build succeeded on OpenJDK 27. The standalone Java test runner passed **42 checks**. It used temporary storage and injected fixed clocks into the loan service to make date tests repeatable. Run instructions are in the [README](../README.md#run-the-test-suite).

| Test area | Expected result | Observed result |
| --- | --- | --- |
| Authentication and member management | Both seeded roles and new active members can log in. Incorrect credentials, duplicate usernames and inactive accounts are rejected. | Passed |
| Catalogue and search | Creation and edits appear in search by title, author and ID. Deletion removes a book from search after return. | Passed |
| Issue and availability | The due date is 14 days after issue. An open loan blocks another issue and catalogue deletion. Returning the loan makes the book available again. | Passed |
| Return permissions | A member can return their own loan. Another member's loan and a duplicate return are rejected. | Passed |
| Fine boundaries | A return on its due date costs INR 0.00. One day overdue costs INR 5.00. A three-day late return fixes the fine at INR 15.00. | Passed |
| History and persistence | The correct users can see the loan. Open and closed loans, archive status and member status survive reopening the repository. | Passed |
| File error handling | A second open is rejected. A failed write leaves the previous catalogue in memory, and a retry succeeds. A malformed record remains on disk for recovery. | Passed |

A separate console run passed 19 output checks across login, borrowing, returning, invalid input, restart and end of input. The screen recording shows both role menus, catalogue edits, a duplicate-issue error and transaction history after restart.

![Administrator viewing the book catalogue in the console](../screenshots/console-demo.png)

## 6. Evaluation

The console and single-file repository suit a local, single-session library demonstration. The repository rewrites the data file for each update, so its write cost grows with the number of records. History calculates fines from the loan dates and displays the resulting amount due.

The project demonstrates how the role hierarchy and the `Borrowable` interface work with business rules, file persistence and exception handling. The restart and failed-save tests show that records remain consistent across separate sessions and a recoverable I/O failure.

## 7. Video demonstration

The [screen recording](Library-Management-System-Demo.mp4) lasts 3 minutes 39 seconds.

| Time | Demonstrated workflow |
| --- | --- |
| 0:00 | Application launch and administrator login |
| 0:22 | Catalogue listing, adding, updating and searching |
| 1:01 | Member registration and issuing a book |
| 1:53 | Member loan history, borrowing and returning |
| 2:37 | Restart, deletion and preserved transaction history |
| 3:15 | Automated fine and storage checks |
