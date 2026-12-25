package com.ems.service;

import com.ems.model.AuditEntry;
import com.ems.util.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes user actions to the audit log table.
 */
public class AuditService {

    /**
     * Uses the caller's connection, so a change and its audit record are saved together or not at all.
     */
    void log(Connection connection, String username, String action, String details) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO audit_log(username, action, details) VALUES (?, ?, ?)")) {
            statement.setString(1, username);
            statement.setString(2, action);
            statement.setString(3, details);
            statement.executeUpdate();
        }
    }

    /** Newest entries first. Administrators only. */
    public List<AuditEntry> getRecentEntries(DatabaseManager database, AuthService auth, int limit) {
        auth.requireAdmin();
        return database.inTransaction(connection -> {
            List<AuditEntry> entries = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT created_at, username, action, details FROM audit_log ORDER BY id DESC LIMIT ?")) {
                statement.setInt(1, limit);
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        entries.add(new AuditEntry(
                                resultSet.getTimestamp("created_at").toLocalDateTime(),
                                resultSet.getString("username"),
                                resultSet.getString("action"),
                                resultSet.getString("details")));
                    }
                }
            }
            return entries;
        });
    }
}
