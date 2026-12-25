package com.ems.service;

import com.ems.model.Department;
import com.ems.util.DatabaseManager;
import com.ems.util.ValidationUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * DepartmentService class for managing department operations.
 * Every logged-in user can read departments; only administrators can change them.
 */
public class DepartmentService {
    private static final String SELECT = "SELECT d.*, (SELECT COUNT(*) FROM employees e "
            + "WHERE LOWER(e.department) = LOWER(d.department_name)) AS headcount FROM departments d ";

    private final DatabaseManager database;
    private final AuthService auth;
    private final AuditService auditService = new AuditService();

    public DepartmentService(DatabaseManager database, AuthService auth) {
        this.database = database;
        this.auth = auth;
    }

    /** The head may be left empty. Returns the ID of the new department. */
    public int addDepartment(String name, String head, String description) {
        String user = auth.requireAdmin();
        validate(name, head, description);
        return database.inTransaction(connection -> {
            checkNameIsFree(connection, name.trim(), -1);
            int id = DatabaseManager.nextId(connection, "department_id_seq");
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO departments(department_name, head, description, department_id) VALUES (?, ?, ?, ?)")) {
                bind(statement, name, head, description, id);
                statement.executeUpdate();
            }
            auditService.log(connection, user, "ADD_DEPARTMENT", id + " " + name.trim());
            return id;
        });
    }

    /** Renaming a department also updates the employees assigned to it. */
    public void updateDepartment(int id, String name, String head, String description) {
        String user = auth.requireAdmin();
        validate(name, head, description);
        database.inTransaction(connection -> {
            Department existing = findDepartment(connection, id);
            if (!existing.getDepartmentName().equalsIgnoreCase(name.trim())) {
                checkNameIsFree(connection, name.trim(), id);
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE departments SET department_name = ?, head = ?, description = ? WHERE department_id = ?")) {
                bind(statement, name, head, description, id);
                statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE employees SET department = ? WHERE LOWER(department) = LOWER(?)")) {
                statement.setString(1, name.trim());
                statement.setString(2, existing.getDepartmentName());
                statement.executeUpdate();
            }
            auditService.log(connection, user, "UPDATE_DEPARTMENT", id + " " + name.trim());
            return null;
        });
    }

    /** Refuses to delete a department that still has employees. */
    public void deleteDepartment(int id) {
        String user = auth.requireAdmin();
        database.inTransaction(connection -> {
            Department existing = findDepartment(connection, id);
            if (existing.getTotalEmployees() > 0) {
                throw new ServiceException(existing.getDepartmentName() + " still has " + existing.getTotalEmployees()
                        + " employee(s). Move them to another department first.");
            }
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM departments WHERE department_id = ?")) {
                statement.setInt(1, id);
                statement.executeUpdate();
            }
            auditService.log(connection, user, "DELETE_DEPARTMENT", id + " " + existing.getDepartmentName());
            return null;
        });
    }

    public List<Department> getAllDepartments() {
        auth.requireLogin();
        return database.inTransaction(connection -> {
            List<Department> departments = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(SELECT + "ORDER BY d.department_id");
                 ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    departments.add(mapDepartment(resultSet));
                }
            }
            return departments;
        });
    }

    public Department getDepartmentById(int id) {
        return getAllDepartments().stream().filter(department -> department.getDepartmentId() == id).findFirst().orElse(null);
    }

    public int getTotalDepartments() {
        return getAllDepartments().size();
    }

    private void validate(String name, String head, String description) {
        if (ValidationUtil.isEmpty(name) || name.trim().length() > 100) {
            throw new ServiceException("Enter a department name of up to 100 characters");
        }
        if (!ValidationUtil.isEmpty(head) && (!ValidationUtil.isValidName(head) || head.trim().length() > 100)) {
            throw new ServiceException("Enter a valid name for the department head, or leave it empty");
        }
        if (description != null && description.trim().length() > 1000) {
            throw new ServiceException("Description can have up to 1000 characters");
        }
    }

    private void checkNameIsFree(Connection connection, String name, int ownId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM departments WHERE LOWER(department_name) = LOWER(?) AND department_id <> ?")) {
            statement.setString(1, name);
            statement.setInt(2, ownId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    throw new ServiceException("A department named \"" + name + "\" already exists");
                }
            }
        }
    }

    private Department findDepartment(Connection connection, int id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT + "WHERE d.department_id = ?")) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new ServiceException("This department no longer exists");
                }
                return mapDepartment(resultSet);
            }
        }
    }

    private void bind(PreparedStatement statement, String name, String head, String description, int id) throws SQLException {
        statement.setString(1, name.trim());
        statement.setString(2, head == null ? "" : head.trim());
        statement.setString(3, description == null ? "" : description.trim());
        statement.setInt(4, id);
    }

    private Department mapDepartment(ResultSet resultSet) throws SQLException {
        return new Department(
                resultSet.getInt("department_id"),
                resultSet.getString("department_name"),
                resultSet.getString("head"),
                resultSet.getInt("headcount"),
                resultSet.getString("description")
        );
    }
}
