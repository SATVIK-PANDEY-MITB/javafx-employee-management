package com.ems.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Opens the embedded H2 database, creates or upgrades its schema and runs transactions.
 */
public class DatabaseManager implements AutoCloseable {
    /** Set this system property to use another database, for example a separate test file. */
    public static final String URL_PROPERTY = "ems.db.url";

    private static final String DEFAULT_JDBC_URL = "jdbc:h2:file:./data/emsdb;DB_CLOSE_DELAY=-1";
    private static final String USER = "sa";
    private static final String PASSWORD = "";
    private static final int H2_DATABASE_ALREADY_OPEN = 90020;

    private final String jdbcUrl;

    /** Work that runs inside one transaction. */
    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    public DatabaseManager() {
        this(System.getProperty(URL_PROPERTY, DEFAULT_JDBC_URL));
    }

    public DatabaseManager(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
        try (Connection connection = getConnection()) {
            createSchema(connection);
        } catch (SQLException e) {
            if (e.getErrorCode() == H2_DATABASE_ALREADY_OPEN) {
                throw new IllegalStateException(
                        "The database is already in use. Close the other running copy of the application and try again.", e);
            }
            throw new IllegalStateException("The database could not be opened: " + e.getMessage(), e);
        }
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, USER, PASSWORD);
    }

    /** Commits when the work returns normally and rolls everything back when it throws. */
    public <T> T inTransaction(SqlWork<T> work) {
        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Database operation failed: " + e.getMessage(), e);
        }
    }

    /** Next value of an ID sequence. Unlike MAX(id) + 1 this never hands out a deleted record's ID again. */
    public static int nextId(Connection connection, String sequence) throws SQLException {
        return queryInt(connection, "SELECT NEXT VALUE FOR " + sequence);
    }

    @Override
    public void close() {
        try (Connection connection = getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("SHUTDOWN");
        } catch (SQLException e) {
            throw new IllegalStateException("The database could not be closed cleanly", e);
        }
    }

    private void createSchema(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS employees (" +
                    "employee_id INT PRIMARY KEY, " +
                    "employee_name VARCHAR(255) NOT NULL, " +
                    "designation VARCHAR(255) NOT NULL, " +
                    "salary DOUBLE NOT NULL, " +
                    "department VARCHAR(255) NOT NULL, " +
                    "phone_number VARCHAR(20) NOT NULL, " +
                    "email VARCHAR(255) NOT NULL, " +
                    "status VARCHAR(50) NOT NULL, " +
                    "joining_date VARCHAR(20) NOT NULL)");
            statement.execute("CREATE TABLE IF NOT EXISTS departments (" +
                    "department_id INT PRIMARY KEY, " +
                    "department_name VARCHAR(255) NOT NULL, " +
                    "head VARCHAR(255) NOT NULL, " +
                    "description VARCHAR(1000))");
            statement.execute("CREATE TABLE IF NOT EXISTS attendance (" +
                    "attendance_id INT PRIMARY KEY, " +
                    "employee_id INT NOT NULL, " +
                    "attendance_date VARCHAR(20) NOT NULL, " +
                    "status VARCHAR(50) NOT NULL, " +
                    "remarks VARCHAR(1000))");
            statement.execute("CREATE TABLE IF NOT EXISTS users (" +
                    "username VARCHAR(255) PRIMARY KEY, " +
                    "password_hash VARCHAR(255) NOT NULL, " +
                    "salt VARCHAR(255) NOT NULL, " +
                    "role VARCHAR(50) NOT NULL, " +
                    "last_login BIGINT DEFAULT 0)");
            statement.execute("CREATE TABLE IF NOT EXISTS audit_log (" +
                    "id IDENTITY PRIMARY KEY, " +
                    "username VARCHAR(255), " +
                    "action VARCHAR(255) NOT NULL, " +
                    "details VARCHAR(2000), " +
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            // Attendance is checked too: it may refer to an employee deleted by version 1.0.0.
            createSequence(connection, statement, "employee_id_seq",
                    "SELECT GREATEST((SELECT COALESCE(MAX(employee_id), 1000) FROM employees), "
                            + "(SELECT COALESCE(MAX(employee_id), 1000) FROM attendance))");
            createSequence(connection, statement, "department_id_seq",
                    "SELECT COALESCE(MAX(department_id), 100) FROM departments");
            createSequence(connection, statement, "attendance_id_seq",
                    "SELECT COALESCE(MAX(attendance_id), 2000) FROM attendance");

            upgradeFromVersion1(connection, statement);
        }
    }

    private void createSequence(Connection connection, Statement statement, String name, String highestIdQuery)
            throws SQLException {
        int start = queryInt(connection, highestIdQuery) + 1;
        statement.execute("CREATE SEQUENCE IF NOT EXISTS " + name + " START WITH " + start + " NO CACHE");
    }

    /** Version 1.0.0 stored a typed-in headcount and allowed employees in departments that did not exist. */
    private void upgradeFromVersion1(Connection connection, Statement statement) throws SQLException {
        int oldHeadcountColumn = queryInt(connection, "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_NAME = 'DEPARTMENTS' AND COLUMN_NAME = 'TOTAL_EMPLOYEES'");
        if (oldHeadcountColumn > 0) {
            // The column is no longer read. It stays so that nothing the user typed is thrown away.
            statement.execute("ALTER TABLE departments ALTER COLUMN total_employees SET DEFAULT 0");
        }
        statement.execute("INSERT INTO departments(department_id, department_name, head, description) "
                + "SELECT NEXT VALUE FOR department_id_seq, missing.name, '', 'Added during upgrade' FROM ("
                + "SELECT MIN(e.department) AS name FROM employees e WHERE NOT EXISTS ("
                + "SELECT 1 FROM departments d WHERE LOWER(d.department_name) = LOWER(e.department)) "
                + "GROUP BY LOWER(e.department)) missing");
    }

    private static int queryInt(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }
}
