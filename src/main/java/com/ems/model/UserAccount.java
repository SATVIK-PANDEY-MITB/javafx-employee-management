package com.ems.model;

/**
 * A login account as shown to administrators. It never carries the password hash.
 */
public class UserAccount {
    private final String username;
    private final String role;
    private final long lastLoginMillis;

    public UserAccount(String username, String role, long lastLoginMillis) {
        this.username = username;
        this.role = role;
        this.lastLoginMillis = lastLoginMillis;
    }

    public String getUsername() {
        return username;
    }

    public String getRole() {
        return role;
    }

    /** Zero when the user has never logged in. */
    public long getLastLoginMillis() {
        return lastLoginMillis;
    }
}
