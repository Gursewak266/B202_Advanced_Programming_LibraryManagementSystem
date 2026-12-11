# Library Management System

A Java console application for the B202 Advanced Programming assessment. Administrators manage the catalogue and members. Both roles can search books, issue or return loans, and view the transaction history available to their role.

## Run in IntelliJ IDEA

1. Open the project folder as a Maven project.
2. Open [Main.java](src/main/java/org/example/Main.java) and choose **Run 'Main.main()'**. The Maven project uses JDK 21.
3. Sign in with one of the first-run demo accounts.

| Role | Username | Password |
| --- | --- | --- |
| Administrator | `admin` | `Admin123!` |
| Member | `member` | `Member123!` |

On first launch, the application creates three books and the two demo accounts. With the project directory as the working directory, data is stored in `data/library.tsv`. Every successful change is saved immediately. Start the application with a data directory argument if you want an independent copy for a demonstration or test.

## Run from PowerShell

From the project root with JDK 21 and Maven on your command path, run:

```powershell
mvn -DskipTests package
java -cp target/classes org.example.Main
```

To use a separate data directory, pass it as the only program argument:

```powershell
java -cp target/classes org.example.Main target/demo-data
```

## Workflows

- An administrator can add, edit, list, and delete books, register and update members, issue and return loans, and view all transactions.
- A member can list and search books, borrow an available book, return it by loan ID, and view their own transaction history.
- Search accepts part of a title or author name, or an exact book ID.
- Loans are due after 14 calendar days. Fines accrue at INR 5.00 per overdue day and are fixed when the loan is returned.
- An open loan blocks another issue of the same copy. A book can be deleted from the active catalogue after return. Completed transactions retain the book record.

## Run the test suite

Run [LibrarySystemTest.java](src/test/java/org/example/LibrarySystemTest.java) through its `main` method in IntelliJ, or run the following in PowerShell after packaging:

```powershell
java -cp "target/classes;target/test-classes" org.example.LibrarySystemTest
```

The test runner uses temporary directories and fixed dates. A successful run ends with `PASS 42 checks`. The suite is invoked directly with Java and uses only the standard library.
