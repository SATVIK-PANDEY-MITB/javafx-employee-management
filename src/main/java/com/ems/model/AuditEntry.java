package com.ems.model;

import java.time.LocalDateTime;

/**
 * One line of the audit log
 */
public class AuditEntry {
    private final LocalDateTime time;
    private final String username;
    private final String action;
    private final String details;

    public AuditEntry(LocalDateTime time, String username, String action, String details) {
        this.time = time;
        this.username = username;
        this.action = action;
        this.details = details;
    }

    public LocalDateTime getTime() {
        return time;
    }

    public String getUsername() {
        return username;
    }

    public String getAction() {
        return action;
    }

    public String getDetails() {
        return details;
    }
}
