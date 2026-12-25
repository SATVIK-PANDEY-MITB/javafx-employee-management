package com.ems.service;

import com.ems.util.DatabaseManager;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * All services on a private in-memory database, with a clock that tests can move.
 */
class TestApp {
    static final String PASSWORD = "correct-horse";

    final AtomicLong now = new AtomicLong(1_000_000);
    final DatabaseManager database = new DatabaseManager("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
    final AuthService auth = new AuthService(database, now::get);
    final EmployeeService employees = new EmployeeService(database, auth);
    final DepartmentService departments = new DepartmentService(database, auth);
    final AttendanceService attendance = new AttendanceService(database, auth);

    /** Logged in as "boss", an administrator, with one empty department. */
    static TestApp withAdmin() {
        TestApp app = new TestApp();
        app.auth.createFirstAdmin("boss", PASSWORD);
        app.auth.login("boss", PASSWORD);
        app.departments.addDepartment("Finance", "", "");
        return app;
    }

    void switchToStandardUser() {
        auth.logout();
        auth.register("clerk", PASSWORD);
        auth.login("clerk", PASSWORD);
    }

    int addEmployee(String name, String email) {
        return employees.addEmployee(name, "Analyst", 1000, "Finance", "2025550100", email, "Active", "2024-01-01");
    }

    long auditCount(String user, String action) {
        return database.inTransaction(connection -> {
            try (var statement = connection.prepareStatement(
                    "SELECT COUNT(*) FROM audit_log WHERE action = ? AND username IS NOT DISTINCT FROM ?")) {
                statement.setString(1, action);
                statement.setString(2, user);
                try (var result = statement.executeQuery()) {
                    result.next();
                    return result.getLong(1);
                }
            }
        });
    }
}
