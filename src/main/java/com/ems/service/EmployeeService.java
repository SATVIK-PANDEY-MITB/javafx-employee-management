package com.ems.service;

import com.ems.model.Employee;
import com.ems.util.DatabaseManager;
import com.ems.util.ValidationUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * EmployeeService class for managing employee operations.
 * Every logged-in user can read employees; only administrators can change them.
 */
public class EmployeeService {
    private static final double MAX_SALARY = 9_999_999_999.99;

    private final DatabaseManager database;
    private final AuthService auth;
    private final AuditService auditService = new AuditService();

    public EmployeeService(DatabaseManager database, AuthService auth) {
        this.database = database;
        this.auth = auth;
    }

    /** Returns the ID of the new employee. */
    public int addEmployee(String name, String designation, double salary, String department,
                           String phone, String email, String status, String joiningDate) {
        String user = auth.requireAdmin();
        validate(name, designation, salary, department, phone, email, status, joiningDate);
        return database.inTransaction(connection -> {
            checkEmailIsFree(connection, email.trim(), -1);
            String storedDepartment = findDepartmentName(connection, department);
            int id = DatabaseManager.nextId(connection, "employee_id_seq");
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO employees(employee_name, designation, salary, department, phone_number, email, status, joining_date, employee_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                bind(statement, name, designation, salary, storedDepartment, phone, email, status, joiningDate, id);
                statement.executeUpdate();
            }
            auditService.log(connection, user, "ADD_EMPLOYEE", id + " " + name.trim());
            return id;
        });
    }

    public void updateEmployee(int id, String name, String designation, double salary, String department,
                               String phone, String email, String status, String joiningDate) {
        String user = auth.requireAdmin();
        validate(name, designation, salary, department, phone, email, status, joiningDate);
        database.inTransaction(connection -> {
            Employee existing = findEmployee(connection, id);
            if (!existing.getEmail().equalsIgnoreCase(email.trim())) {
                checkEmailIsFree(connection, email.trim(), id);
            }
            String storedDepartment = findDepartmentName(connection, department);
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE employees SET employee_name = ?, designation = ?, salary = ?, department = ?, phone_number = ?, email = ?, status = ?, joining_date = ? WHERE employee_id = ?")) {
                bind(statement, name, designation, salary, storedDepartment, phone, email, status, joiningDate, id);
                statement.executeUpdate();
            }
            replaceDepartmentHead(connection, existing.getEmployeeName(), name.trim());
            auditService.log(connection, user, "UPDATE_EMPLOYEE", id + " " + name.trim());
            return null;
        });
    }

    /** Deletes the employee together with their attendance records. */
    public void deleteEmployee(int id) {
        String user = auth.requireAdmin();
        database.inTransaction(connection -> {
            Employee existing = findEmployee(connection, id);
            int attendance;
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM attendance WHERE employee_id = ?")) {
                statement.setInt(1, id);
                attendance = statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM employees WHERE employee_id = ?")) {
                statement.setInt(1, id);
                statement.executeUpdate();
            }
            replaceDepartmentHead(connection, existing.getEmployeeName(), "");
            auditService.log(connection, user, "DELETE_EMPLOYEE",
                    id + " " + existing.getEmployeeName() + ", with " + attendance + " attendance record(s)");
            return null;
        });
    }

    public List<Employee> getAllEmployees() {
        auth.requireLogin();
        return database.inTransaction(connection -> {
            List<Employee> employees = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM employees ORDER BY employee_id");
                 ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    employees.add(mapEmployee(resultSet));
                }
            }
            return employees;
        });
    }

    public Employee getEmployeeById(int id) {
        return getAllEmployees().stream().filter(emp -> emp.getEmployeeId() == id).findFirst().orElse(null);
    }

    public List<Employee> getEmployeesByDepartment(String department) {
        return getAllEmployees().stream()
                .filter(emp -> emp.getDepartment().equalsIgnoreCase(department))
                .collect(Collectors.toList());
    }

    public List<Employee> getActiveEmployees() {
        return getAllEmployees().stream()
                .filter(emp -> emp.getStatus().equalsIgnoreCase("Active"))
                .collect(Collectors.toList());
    }

    public int getTotalEmployees() {
        return getAllEmployees().size();
    }

    /** Sum of the salaries of employees whose status is Active. */
    public double getTotalSalaryExpense() {
        return getActiveEmployees().stream().mapToDouble(Employee::getSalary).sum();
    }

    private void validate(String name, String designation, double salary, String department,
                          String phone, String email, String status, String joiningDate) {
        check(ValidationUtil.isValidName(name) && name.trim().length() <= 100,
                "Enter a name of up to 100 characters, using letters, spaces, apostrophes, hyphens or full stops");
        check(!ValidationUtil.isEmpty(designation) && designation.trim().length() <= 100,
                "Enter a designation of up to 100 characters");
        check(salary > 0 && salary <= MAX_SALARY, "Salary must be greater than zero");
        check(!ValidationUtil.isEmpty(department), "Select a department");
        check(ValidationUtil.isValidPhone(phone), "Phone number must be exactly 10 digits");
        check(email != null && ValidationUtil.isValidEmail(email.trim()) && email.trim().length() <= 255,
                "Enter a valid email address, such as name@example.com");
        check(Employee.STATUSES.contains(status), "Select a status");
        check(ValidationUtil.isValidDate(joiningDate), "Enter a valid joining date");
    }

    private static void check(boolean valid, String message) {
        if (!valid) {
            throw new ServiceException(message);
        }
    }

    private void checkEmailIsFree(Connection connection, String email, int ownId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT employee_name FROM employees WHERE LOWER(email) = LOWER(?) AND employee_id <> ?")) {
            statement.setString(1, email);
            statement.setInt(2, ownId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    throw new ServiceException("This email is already used by " + resultSet.getString(1));
                }
            }
        }
    }

    private String findDepartmentName(Connection connection, String department) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT department_name FROM departments WHERE LOWER(department_name) = LOWER(?)")) {
            statement.setString(1, department.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new ServiceException("Department \"" + department + "\" does not exist");
                }
                return resultSet.getString(1);
            }
        }
    }

    /** Department heads are stored by name, so nothing is changed while another employee has the same name. */
    private void replaceDepartmentHead(Connection connection, String oldName, String newName) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE departments SET head = ? WHERE head = ? AND NOT EXISTS (SELECT 1 FROM employees WHERE employee_name = ?)")) {
            statement.setString(1, newName);
            statement.setString(2, oldName);
            statement.setString(3, oldName);
            statement.executeUpdate();
        }
    }

    private Employee findEmployee(Connection connection, int id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM employees WHERE employee_id = ?")) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new ServiceException("This employee no longer exists");
                }
                return mapEmployee(resultSet);
            }
        }
    }

    private void bind(PreparedStatement statement, String name, String designation, double salary, String department,
                      String phone, String email, String status, String joiningDate, int id) throws SQLException {
        statement.setString(1, name.trim());
        statement.setString(2, designation.trim());
        statement.setDouble(3, salary);
        statement.setString(4, department);
        statement.setString(5, phone);
        statement.setString(6, email.trim());
        statement.setString(7, status);
        statement.setString(8, joiningDate);
        statement.setInt(9, id);
    }

    private Employee mapEmployee(ResultSet resultSet) throws SQLException {
        return new Employee(
                resultSet.getInt("employee_id"),
                resultSet.getString("employee_name"),
                resultSet.getString("designation"),
                resultSet.getDouble("salary"),
                resultSet.getString("department"),
                resultSet.getString("phone_number"),
                resultSet.getString("email"),
                resultSet.getString("status"),
                resultSet.getString("joining_date")
        );
    }
}
