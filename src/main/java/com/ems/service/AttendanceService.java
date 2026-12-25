package com.ems.service;

import com.ems.model.Attendance;
import com.ems.util.DatabaseManager;
import com.ems.util.ValidationUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * AttendanceService class for managing attendance records.
 * Every logged-in user can record attendance; only administrators can change or delete a saved record.
 */
public class AttendanceService {
    private final DatabaseManager database;
    private final AuthService auth;
    private final AuditService auditService = new AuditService();

    public AttendanceService(DatabaseManager database, AuthService auth) {
        this.database = database;
        this.auth = auth;
    }

    /** One record per employee and day. Returns the ID of the new record. */
    public int markAttendance(int employeeId, String date, String status, String remarks) {
        String user = auth.requireLogin();
        validate(status, remarks);
        if (!ValidationUtil.isValidDate(date)) {
            throw new ServiceException("Select a valid date");
        }
        // Leave can be planned ahead; the other statuses describe something that has happened.
        if (LocalDate.parse(date).isAfter(LocalDate.now()) && !"Leave".equals(status)) {
            throw new ServiceException("Only Leave can be recorded for a future date");
        }
        return database.inTransaction(connection -> {
            checkEmployeeAndDate(connection, employeeId, date);
            int id = DatabaseManager.nextId(connection, "attendance_id_seq");
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO attendance(attendance_id, employee_id, attendance_date, status, remarks) VALUES (?, ?, ?, ?, ?)")) {
                statement.setInt(1, id);
                statement.setInt(2, employeeId);
                statement.setString(3, date);
                statement.setString(4, status);
                statement.setString(5, clean(remarks));
                statement.executeUpdate();
            }
            auditService.log(connection, user, "MARK_ATTENDANCE",
                    id + ": employee " + employeeId + ", " + date + ", " + status);
            return id;
        });
    }

    public void updateAttendance(int attendanceId, String status, String remarks) {
        String user = auth.requireAdmin();
        validate(status, remarks);
        database.inTransaction(connection -> {
            String oldStatus = findStatus(connection, attendanceId);
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE attendance SET status = ?, remarks = ? WHERE attendance_id = ?")) {
                statement.setString(1, status);
                statement.setString(2, clean(remarks));
                statement.setInt(3, attendanceId);
                statement.executeUpdate();
            }
            auditService.log(connection, user, "UPDATE_ATTENDANCE", attendanceId + ": "
                    + (oldStatus.equals(status) ? status + ", remarks edited" : oldStatus + " changed to " + status));
            return null;
        });
    }

    public void deleteAttendance(int attendanceId) {
        String user = auth.requireAdmin();
        database.inTransaction(connection -> {
            String oldStatus = findStatus(connection, attendanceId);
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM attendance WHERE attendance_id = ?")) {
                statement.setInt(1, attendanceId);
                statement.executeUpdate();
            }
            auditService.log(connection, user, "DELETE_ATTENDANCE", attendanceId + ": was " + oldStatus);
            return null;
        });
    }

    /** Newest day first. */
    public List<Attendance> getAllAttendance() {
        auth.requireLogin();
        return database.inTransaction(connection -> {
            List<Attendance> records = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT a.*, e.employee_name FROM attendance a LEFT JOIN employees e ON e.employee_id = a.employee_id "
                            + "ORDER BY a.attendance_date DESC, a.attendance_id DESC");
                 ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    records.add(mapAttendance(resultSet));
                }
            }
            return records;
        });
    }

    public List<Attendance> getAttendanceByEmployeeId(int employeeId) {
        return getAllAttendance().stream().filter(attendance -> attendance.getEmployeeId() == employeeId).collect(Collectors.toList());
    }

    public List<Attendance> getAttendanceByDate(String date) {
        return getAllAttendance().stream().filter(attendance -> attendance.getDate().equals(date)).collect(Collectors.toList());
    }

    /** Number of records per status for one employee. */
    public Map<String, Integer> getAttendanceStats(int employeeId) {
        return countByStatus(getAttendanceByEmployeeId(employeeId));
    }

    /** Number of records per status for each month (YYYY-MM), oldest month first. */
    public Map<String, Map<String, Integer>> getMonthlySummary() {
        Map<String, List<Attendance>> byMonth = getAllAttendance().stream()
                .collect(Collectors.groupingBy(attendance -> attendance.getDate().substring(0, 7), TreeMap::new, Collectors.toList()));
        Map<String, Map<String, Integer>> summary = new TreeMap<>();
        byMonth.forEach((month, records) -> summary.put(month, countByStatus(records)));
        return summary;
    }

    private static Map<String, Integer> countByStatus(List<Attendance> records) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Attendance.STATUSES.forEach(status -> counts.put(status, 0));
        records.forEach(record -> counts.merge(record.getStatus(), 1, Integer::sum));
        return counts;
    }

    private void validate(String status, String remarks) {
        if (!Attendance.STATUSES.contains(status)) {
            throw new ServiceException("Select an attendance status");
        }
        if (remarks != null && remarks.trim().length() > 500) {
            throw new ServiceException("Remarks can have up to 500 characters");
        }
    }

    private void checkEmployeeAndDate(Connection connection, int employeeId, String date) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT employee_name, joining_date FROM employees WHERE employee_id = ?")) {
            statement.setInt(1, employeeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new ServiceException("Select an employee");
                }
                // Both are YYYY-MM-DD, so comparing the text compares the dates.
                if (date.compareTo(resultSet.getString("joining_date")) < 0) {
                    throw new ServiceException(resultSet.getString("employee_name") + " joined on "
                            + resultSet.getString("joining_date") + ", after the selected date");
                }
            }
        }
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT status FROM attendance WHERE employee_id = ? AND attendance_date = ?")) {
            statement.setInt(1, employeeId);
            statement.setString(2, date);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    throw new ServiceException("Attendance for this employee on " + date + " is already recorded as "
                            + resultSet.getString(1) + ". An administrator can edit that record.");
                }
            }
        }
    }

    private String findStatus(Connection connection, int attendanceId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT status FROM attendance WHERE attendance_id = ?")) {
            statement.setInt(1, attendanceId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new ServiceException("This attendance record no longer exists");
                }
                return resultSet.getString(1);
            }
        }
    }

    private static String clean(String remarks) {
        return remarks == null ? "" : remarks.trim();
    }

    private Attendance mapAttendance(ResultSet resultSet) throws SQLException {
        return new Attendance(
                resultSet.getInt("attendance_id"),
                resultSet.getInt("employee_id"),
                resultSet.getString("employee_name"),
                resultSet.getString("attendance_date"),
                resultSet.getString("status"),
                resultSet.getString("remarks")
        );
    }
}
