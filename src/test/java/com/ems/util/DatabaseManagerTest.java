package com.ems.util;

import com.ems.model.Department;
import com.ems.service.AttendanceService;
import com.ems.service.AuthService;
import com.ems.service.DepartmentService;
import com.ems.service.EmployeeService;
import com.ems.service.ServiceException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseManagerTest {
    @TempDir
    Path folder;

    private String fileUrl() {
        return "jdbc:h2:file:" + folder.resolve("test").toAbsolutePath() + ";DB_CLOSE_DELAY=-1";
    }

    @Test
    void dataSurvivesARestart() {
        DatabaseManager first = new DatabaseManager(fileUrl());
        AuthService auth = new AuthService(first);
        auth.createFirstAdmin("boss", "correct-horse");
        auth.login("boss", "correct-horse");
        new DepartmentService(first, auth).addDepartment("Finance", "", "");
        int id = new EmployeeService(first, auth).addEmployee("Asha Rao", "Analyst", 1000, "Finance",
                "2025550100", "asha@example.com", "Active", "2024-01-01");
        new AttendanceService(first, auth).markAttendance(id, "2024-02-01", "Present", "");
        first.close();

        DatabaseManager second = new DatabaseManager(fileUrl());
        AuthService authAgain = new AuthService(second);
        assertFalse(authAgain.needsSetup());
        assertTrue(authAgain.login("boss", "correct-horse"));
        EmployeeService employees = new EmployeeService(second, authAgain);
        assertEquals("Asha Rao", employees.getEmployeeById(id).getEmployeeName());
        assertEquals(1, new AttendanceService(second, authAgain).getAllAttendance().size());

        employees.deleteEmployee(id);
        second.close();
        DatabaseManager third = new DatabaseManager(fileUrl());
        AuthService authThird = new AuthService(third);
        authThird.login("boss", "correct-horse");
        assertEquals(0, new EmployeeService(third, authThird).getTotalEmployees(), "deleted records must not come back");
        third.close();
    }

    @Test
    void upgradesAVersion1Database() throws Exception {
        String salt = Base64.getEncoder().encodeToString(new byte[16]);
        String oldHash = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256")
                .digest((salt + "admin123").getBytes(StandardCharsets.UTF_8)));
        try (Connection connection = DriverManager.getConnection(fileUrl(), "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE employees (employee_id INT PRIMARY KEY, employee_name VARCHAR(255) NOT NULL, designation VARCHAR(255) NOT NULL, salary DOUBLE NOT NULL, department VARCHAR(255) NOT NULL, phone_number VARCHAR(20) NOT NULL, email VARCHAR(255) NOT NULL, status VARCHAR(50) NOT NULL, joining_date VARCHAR(20) NOT NULL)");
            statement.execute("CREATE TABLE departments (department_id INT PRIMARY KEY, department_name VARCHAR(255) NOT NULL, head VARCHAR(255) NOT NULL, total_employees INT NOT NULL, description VARCHAR(1000))");
            statement.execute("CREATE TABLE attendance (attendance_id INT PRIMARY KEY, employee_id INT NOT NULL, attendance_date VARCHAR(20) NOT NULL, status VARCHAR(50) NOT NULL, remarks VARCHAR(1000))");
            statement.execute("CREATE TABLE users (username VARCHAR(255) PRIMARY KEY, password_hash VARCHAR(255) NOT NULL, salt VARCHAR(255) NOT NULL, role VARCHAR(50) NOT NULL, last_login BIGINT DEFAULT 0)");
            statement.execute("INSERT INTO users VALUES ('admin', '" + oldHash + "', '" + salt + "', 'ADMIN', 0)");
            statement.execute("INSERT INTO employees VALUES (1001, 'Asha Rao', 'Analyst', 1000, 'IT', '2025550100', 'asha@example.com', 'Active', '2024-01-01')");
            statement.execute("INSERT INTO departments VALUES (101, 'Finance', 'Someone', 25, 'typed-in total')");
            statement.execute("INSERT INTO attendance VALUES (2001, 1007, '2024-02-01', 'Present', '')");
            statement.execute("SHUTDOWN");
        }

        DatabaseManager database = new DatabaseManager(fileUrl());
        AuthService auth = new AuthService(database);
        EmployeeService employees = new EmployeeService(database, auth);
        DepartmentService departments = new DepartmentService(database, auth);

        assertTrue(auth.login("admin", "admin123"));
        assertTrue(auth.isPasswordChangeRequired());
        assertThrows(ServiceException.class, employees::getAllEmployees, "locked until the password is changed");
        auth.changePassword("admin123", "correct-horse");

        List<Department> all = departments.getAllDepartments();
        assertEquals(List.of("Finance", "IT"), all.stream().map(Department::getDepartmentName).collect(Collectors.toList()));
        assertEquals(0, all.get(0).getTotalEmployees());
        assertEquals(1, all.get(1).getTotalEmployees());
        departments.addDepartment("Legal", "", "");
        int added = employees.addEmployee("Ben Low", "Analyst", 1, "IT", "2025550100", "ben@example.com", "Active", "2024-01-01");
        assertEquals(1008, added, "must not take over attendance left by deleted employee 1007");
        database.close();
    }

    @Test
    void aFailedTransactionLeavesNothingBehind() throws Exception {
        DatabaseManager database = new DatabaseManager("jdbc:h2:mem:rollback;DB_CLOSE_DELAY=-1");
        assertThrows(IllegalStateException.class, () -> database.inTransaction(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("INSERT INTO audit_log(username, action) VALUES ('x', 'TEST')");
            }
            throw new IllegalStateException("stop");
        }));
        try (Connection connection = database.getConnection(); Statement statement = connection.createStatement();
             var result = statement.executeQuery("SELECT COUNT(*) FROM audit_log")) {
            result.next();
            assertEquals(0, result.getInt(1));
        }
        database.close();
    }

    @Test
    void hashesPasswordsWithPbkdf2() {
        String salt = PasswordHasher.newSalt();
        String hash = PasswordHasher.hash("correct-horse", salt);
        assertTrue(hash.startsWith("pbkdf2:600000:"));
        assertTrue(PasswordHasher.verify("correct-horse", salt, hash));
        assertFalse(PasswordHasher.verify("wrong-horse", salt, hash));
    }
}
