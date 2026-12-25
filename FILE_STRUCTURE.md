# File Structure

```text
.
├── build.bat, build.sh        Build, test and start
├── mvnw, mvnw.cmd, .mvn/      Maven Wrapper
├── pom.xml                    Dependencies and build
├── docs/screenshots/          Images used in the README
└── src/
    ├── main/java/com/ems/
    │   ├── EmployeeManagementApp.java   Window, navigation, session timeout
    │   ├── Launcher.java                Entry point of the JAR
    │   ├── model/
    │   │   ├── Employee, Department, Attendance
    │   │   └── UserAccount, AuditEntry
    │   ├── service/
    │   │   ├── AuthService              Accounts, session, permission checks
    │   │   ├── EmployeeService, DepartmentService, AttendanceService
    │   │   ├── AuditService, SearchService, ExportService
    │   │   ├── SampleData               Optional fictional records
    │   │   └── ServiceException         Messages meant for the user
    │   ├── ui/
    │   │   ├── Ui, FormDialog, Exporter Shared interface parts
    │   │   └── controller/              One class per screen
    │   └── util/
    │       ├── DatabaseManager          Schema, upgrade, transactions
    │       └── PasswordHasher, ValidationUtil, AlertUtil
    ├── main/resources/com/ems/ui/app.css
    └── test/java/com/ems/               JUnit tests
```

Created while building or running, and ignored by Git: `target/`, `data/` and `exports/`.
