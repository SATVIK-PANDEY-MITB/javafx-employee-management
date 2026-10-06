# Enterprise Employee Management System

A JavaFX desktop application for managing employees, departments, attendance, users, and exports through a single graphical interface.

## Overview

The Enterprise Employee Management System provides a complete, browser-free administrative workflow for a small organization. It combines an authentication layer, a dashboard, CRUD operations, search and filtering, attendance tracking, audit logging, and CSV/PDF export in a Java 11 application.

The application uses a layered architecture:

- **Presentation layer:** JavaFX controllers and views
- **Business logic layer:** service classes
- **Data layer:** H2 embedded database
- **Support layer:** validation, alerts, database management, and audit utilities

## Key Metrics

| Metric | Value |
|---|---:|
| Java source files | 18 |
| Java classes | 18 |
| Total methods | 182 |
| JUnit test classes | 4 |
| UI modules | 4 |
| Supported data entities | 3 |
| Export formats | 2 |
| Minimum Java version | 11 |
| JavaFX version | 19.0.2 |
| H2 database version | 2.2.224 |

## Features

### Authentication and session management

- User registration with username uniqueness checks
- Password-protected login
- Default administrator account: `admin` / `admin123`
- Role-aware user session state
- Logout and automatic session cleanup
- Audit records for login, registration, password changes, and managed actions

### Employee management

- Add, view, edit, and delete employees
- Search by employee name, ID, email, or department
- Filter by department
- Track designation, department, salary, phone, email, status, and joining date
- View active employees and total salary expense

### Department management

- Add, view, edit, and delete departments
- Assign department heads
- Track total employees per department
- Search and filter departments by name or head
- Maintain department descriptions

### Attendance management

- Mark employee attendance
- Record attendance date, status, and remarks
- Update or delete attendance records
- Search attendance records
- Generate attendance statistics for an employee
- Track status values such as Present, Absent, Leave, and Half Day

### Dashboard and reporting

- Display employee, department, attendance, and salary-summary metrics
- Generate CSV exports for employees, departments, and attendance
- Generate PDF exports using Apache PDFBox
- Refresh dashboard and table data after completed operations

### Input validation and user feedback

- Validation for names, emails, phone numbers, salaries, IDs, and dates
- Required-field checks
- Confirmation dialogs before destructive actions
- Informational, warning, error, and success alerts

## Technology Stack

| Area | Technology |
|---|---|
| Language | Java 11 |
| Desktop UI | JavaFX 19.0.2 |
| Build tool | Apache Maven 3.6+ |
| Embedded database | H2 Database 2.2.224 |
| PDF generation | Apache PDFBox 2.0.31 |
| Testing framework | JUnit 5.10.2 |
| Packaging | Maven Shade Plugin |

## Architecture

```text
JavaFX UI Controllers
        |
        v
Service Layer
  - EmployeeService
  - DepartmentService
  - AttendanceService
  - AuthService
  - SearchService
  - ExportService
  - AuditService
        |
        v
H2 Embedded Database
        |
        v
Java application models and utilities
```

### Main application modules

| Directory | Responsibility |
|---|---|
| `src/main/java/com/ems/EmployeeManagementApp.java` | Application entry point and navigation |
| `src/main/java/com/ems/model` | Employee, Department, and Attendance models |
| `src/main/java/com/ems/service` | Business logic, persistence, search, export, and authentication |
| `src/main/java/com/ems/ui/controller` | Dashboard, employee, department, and attendance controllers |
| `src/main/java/com/ems/util` | Database, validation, and alert utilities |
| `src/test/java` | Automated unit tests |

## Project Structure

```text
Employee-Management-System-OOSD-LAB-PROJECT-main/
├── pom.xml
├── build.bat
├── build.sh
├── README.md
├── QUICKSTART.md
├── GETTING_STARTED.md
├── TECHNICAL_FEATURES.md
├── FILE_STRUCTURE.md
├── IMPLEMENTATION_COMPLETE.md
├── PROJECT_DELIVERY.md
├── data/
├── exports/
└── src/
    ├── main/java/com/ems/
    │   ├── model/
    │   ├── service/
    │   ├── ui/controller/
    │   └── util/
    └── test/java/com/ems/
```

## Requirements

- JDK 11 or newer
- Maven 3.6 or newer
- Windows, macOS, or Linux
- Internet connection for first-time Maven dependency downloads

Verify the installations with:

```bash
java -version
mvn -version
```

## Getting Started

### 1. Clone or open the project

```bash
cd Employee-Management-System-OOSD-LAB-PROJECT-main
```

### 2. Build the application

```bash
mvn clean install
```

### 3. Run the application

```bash
mvn javafx:run
```

### Windows script

```bat
build.bat
```

### macOS/Linux script

```bash
chmod +x build.sh
./build.sh
```

## Build an Executable JAR

```bash
mvn clean package
java -jar target/EmployeeManagementSystem-1.0.0.jar
```

The Maven Shade plugin creates the executable JAR during the `package` phase.

## Default Login

The first application launch creates the default administrator account:

- **Username:** `admin`
- **Password:** `admin123`

> Change the default password after installation. The current implementation stores passwords using a password hash rather than plain text, but it is not intended for production use without additional security hardening.

## Data Storage

The application uses an embedded H2 database:

- Database location: `data/emsdb.mv.db`
- Database tables: employees, departments, attendance, users, and audit_log
- Database creation: automatic on first application startup
- Export directory: `exports/`
- Build output: `target/`

The database and exported files are created automatically when the application runs.

## Testing

Run the complete test suite with:

```bash
mvn test
```

Run a specific test class:

```bash
mvn -Dtest=EmployeeServiceTest test
```

Current test coverage includes:

- Authentication service behavior
- Employee service operations
- Search and sorting behavior
- Input validation rules

## Usage Guide

### Dashboard

Open the **Dashboard** tab to view totals for employees, departments, active employees, and annual salary expense.

### Employee management

1. Open **Employee Management**.
2. Enter the employee details.
3. Click **Add Employee**.
4. Select a row to edit or delete it.
5. Use search and department filters to narrow the table.

### Department management

1. Open **Department Management**.
2. Enter the department name, head, employee count, and description.
3. Save the department or select a row to update or remove it.

### Attendance management

1. Open **Attendance Management**.
2. Select an employee and date.
3. Choose an attendance status.
4. Add remarks when required.
5. Export the attendance records as CSV or PDF.

## Troubleshooting

### Maven is not recognized

Add Maven to your `PATH`, or run the provided platform script:

```bat
build.bat
```

### JavaFX dependency errors

Run:

```bash
mvn clean install
```

Then retry:

```bash
mvn javafx:run
```

### Java version errors

Ensure that Java 11 or newer is installed and selected:

```bash
java -version
```

### Database errors

Ensure that the application has write permission for the `data/` directory. Delete the existing H2 database only when data reset is intentionally desired.

### Export fails

Ensure that the `exports/` directory exists or can be created. The application writes export files to that directory automatically.

## Known Limitations

- This project uses an embedded database and is intended for local or educational use.
- There is no distributed deployment or multi-user server layer.
- Exported records are generated as local files and are not synchronized remotely.
- The application does not currently provide role-based access restrictions beyond session state.
- Password reset is available, but production-grade password policies, account recovery, and audit retention should be added before deployment.
- The UI is implemented directly in JavaFX; there is no FXML-based view layer.

## Roadmap

Recommended future improvements:

1. Add MySQL or PostgreSQL support.
2. Add user roles and fine-grained permissions.
3. Add pagination and sorting for large data sets.
4. Add import-from-CSV functionality.
5. Add configurable password and session policies.
6. Add reports, charts, and PDF templates.
7. Add internationalization and responsive layouts.
8. Add continuous integration and automated code-quality checks.

## Documentation

- [QUICKSTART.md](QUICKSTART.md) — fastest path to running the application
- [GETTING_STARTED.md](GETTING_STARTED.md) — complete setup and usage instructions
- [TECHNICAL_FEATURES.md](TECHNICAL_FEATURES.md) — architecture and implementation details
- [FILE_STRUCTURE.md](FILE_STRUCTURE.md) — source and documentation inventory
- [PROJECT_DELIVERY.md](PROJECT_DELIVERY.md) — project delivery summary

## License

This project is provided for educational use. Review the repository license before redistributing or using it in a commercial application.
