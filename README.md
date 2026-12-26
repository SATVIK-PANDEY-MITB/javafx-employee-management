# Employee Management System

<p align="right"><b>Contributor:</b> <a href="https://github.com/SATVIK-PANDEY-MITB">@SATVIK-PANDEY-MITB</a></p>

A JavaFX desktop application for keeping employee, department and attendance records on one computer. It has logins with two roles, search and filters, CSV and PDF export, and an audit log. Data is stored in an embedded H2 database, so there is no server to install.

![Dashboard with employee, department and attendance figures](docs/screenshots/02-dashboard.png)

*The dashboard with the optional sample data. All names and figures in the screenshots are fictional.*

## Contents

[Features](#features) · [Screenshots](#screenshots) · [Getting started](#getting-started) · [Accounts and roles](#accounts-and-roles) · [Data and exports](#data-and-exports) · [Architecture](#architecture) · [Tests](#tests) · [Troubleshooting](#troubleshooting) · [Limitations](#known-limitations)

## Features

| Area | What you can do |
|---|---|
| Dashboard | See employee, department and attendance counts, the salary total of active employees, headcount by department and attendance by month |
| Employees | Add, edit, delete, search, and filter by department and status |
| Departments | Add, edit, delete and search. The number of employees is counted from the employee records |
| Attendance | Record Present, Absent, Leave or Half Day with remarks, edit and delete records, and see totals per employee |
| Export | Save the rows shown in any of these tables as CSV or PDF |
| Accounts | Create accounts, change your password, and give accounts the administrator or standard role |
| Audit log | See who logged in and who changed what, with failed login attempts. Attendance changes include the old and the new status |

The application also protects the records from common mistakes:

- An employee needs an existing department and an email that no other employee uses.
- A department with employees cannot be deleted. Renaming it updates its employees.
- An employee can have one attendance record per day. Only Leave can be entered for a future date.
- Forms stay open and explain the problem when a value is refused.

## Screenshots

| First start | Employees |
|---|---|
| ![Form for creating the administrator account](docs/screenshots/01-first-start.png) | ![Employee table with search and filters](docs/screenshots/03-employees.png) |
| There is no default password. You create the administrator account yourself. | The employee table with search, filters and export. |

| Attendance | Departments |
|---|---|
| ![Attendance table with coloured status tags](docs/screenshots/05-attendance.png) | ![Department table with counted employees](docs/screenshots/06-departments.png) |
| Attendance records, newest day first. | Departments with heads and counted employees. |

| Administration | Editing an employee |
|---|---|
| ![Accounts and audit log](docs/screenshots/07-administration.png) | ![Edit employee form](docs/screenshots/04-edit-employee.png) |
| Accounts and the audit log, visible to administrators. | The same form is used for adding and editing. |

## Getting started

You need a JDK, version 11 or newer. Maven is not required, because the included Maven Wrapper downloads it. The first build needs an internet connection.

```bash
git clone https://github.com/SATVIK-PANDEY-MITB/javafx-employee-management.git
cd javafx-employee-management
```

Build, test and start the application with one command:

| System | Command |
|---|---|
| Windows | `.\build.bat` |
| macOS or Linux | `sh build.sh` |

Or run the steps yourself. On Windows, use `.\mvnw.cmd` in place of `./mvnw`.

```bash
./mvnw clean package
java -jar target/EmployeeManagementSystem-1.0.0.jar
```

To start it from the source code during development, use `./mvnw javafx:run`.

The JAR contains the JavaFX files of the system it was built on. Build it again on each operating system where you want to use it.

## Accounts and roles

On the first start, the application asks you to create the administrator account. You can also add fictional sample data at that point: 8 employees, 4 departments and five working days of attendance.

Anyone who can open the application can then create a standard account from the login screen. An administrator can change its role under **Administration**.

| Action | Administrator | Standard user |
|---|:---:|:---:|
| View and export records | Yes | Yes, without salaries |
| Record new attendance | Yes | Yes |
| Edit and delete saved attendance | Yes | No |
| Add, edit and delete employees and departments | Yes | No |
| Change roles and read the audit log | Yes | No |

The service classes check these permissions, not only the interface. The exception is salary: the interface and exports hide it from standard users, but the service still returns it.

- Passwords need at least 8 characters and are stored as salted PBKDF2-HMAC-SHA256 hashes with 600,000 iterations.
- A session ends after 30 minutes without keyboard or mouse input.

## Data and exports

| Item | Location |
|---|---|
| Database | `data/emsdb.mv.db` in the folder you start the application from |
| Exports | You choose the file. The dialog opens in `exports/` |

Both folders are ignored by Git. To back up, close the application and copy the `data` folder. To use another database, set `ems.db.url`:

```bash
java -Dems.db.url="jdbc:h2:file:./other/ems;DB_CLOSE_DELAY=-1" -jar target/EmployeeManagementSystem-1.0.0.jar
```

### Upgrading an older database

Earlier versions created the account `admin` with the password `admin123`. An existing database still opens. If an account uses that password, the application asks for a new one before it shows any data. Employees whose department had no record get one automatically, and headcounts are now counted instead of typed in. Make a copy of the `data` folder first.

## Architecture

```text
JavaFX screens (ui, ui/controller)
        |
        v
Services: validation, permissions, transactions, audit records
        |
        v
DatabaseManager (JDBC)  ->  embedded H2 database file
```

| Path | Contents |
|---|---|
| `src/main/java/com/ems/EmployeeManagementApp.java` | Window, navigation and session timeout |
| `src/main/java/com/ems/Launcher.java` | Entry point of the JAR |
| `src/main/java/com/ems/model` | Employee, department, attendance, account and audit entry |
| `src/main/java/com/ems/service` | Business rules, login, search and export |
| `src/main/java/com/ems/ui` | Screens and shared interface parts |
| `src/main/java/com/ems/util` | Database, password hashing, validation and dialogs |
| `src/main/resources/com/ems/ui/app.css` | Colours and styles |
| `src/test/java` | Automated tests |

[TECHNICAL_FEATURES.md](TECHNICAL_FEATURES.md) describes the database and design decisions.

| Technology | Version |
|---|---|
| Java | 11 or newer, tested on 11 and 25 |
| JavaFX | 19.0.2 |
| H2 Database | 2.2.224 |
| Apache PDFBox | 2.0.31 |
| JUnit | 5.10.2 |
| Maven | 3.9.9 through the wrapper |

## Tests

```bash
./mvnw test
```

41 JUnit tests cover login and roles, employee, department and attendance rules, exports, search, validation, restart persistence and the upgrade of an old database. They use temporary databases and never touch the `data` folder. The screens have no automated tests in this repository.

## Troubleshooting

| Problem | What to do |
|---|---|
| "The database is already in use" | Close the other running copy of the application |
| The application asks for a new administrator account again | You started it from another folder. Start it from the folder that contains `data` |
| Errors about the Java version | Run `java -version` and check that `JAVA_HOME` points to JDK 11 or newer |
| JavaFX warnings in the terminal at startup | They come from running JavaFX from a single JAR and do not affect the application |
| You forgot the only administrator password | It cannot be recovered. Restore a backup, or move the `data` folder away and start again |

## Known limitations

- Accounts are not linked to employees. A standard user can record attendance for anyone who has no record for that day.
- It is made for one computer and one running copy at a time. There is no server or network access.
- The database file is not encrypted. Anyone who can read the file can read its contents, whatever their role in the application.
- There is no password recovery and no limit on repeated login attempts, although failed attempts are recorded.
- Salary is one amount per employee. There is no payroll calculation, and the application does not record whether it is monthly or yearly.
- Department heads are stored by name and may be people who are not in the employee table.
- The PDF font covers Latin, Greek and Cyrillic letters. Other characters appear as "?". CSV files keep all characters.
- It has been run on Windows 11 only. macOS and Linux should work but have not been tested.

## Planned improvements

These are ideas and are not implemented:

- Password reset by an administrator
- CSV import
- Leave requests with approval
- Automated interface tests and a build on every push

## License

This project is available under the [MIT License](LICENSE).

## Author

**Satvik Pandey**, [github.com/SATVIK-PANDEY-MITB](https://github.com/SATVIK-PANDEY-MITB)
