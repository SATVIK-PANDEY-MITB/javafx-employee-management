package com.ems.service;

import com.ems.model.UserAccount;
import com.ems.util.DatabaseManager;
import com.ems.util.PasswordHasher;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.LongSupplier;

/**
 * Accounts, login session and permission checks.
 *
 * <p>The other services call {@link #requireLogin()} or {@link #requireAdmin()} before they
 * change anything, so permissions do not depend on which buttons the interface shows.
 */
public class AuthService {
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_USER = "USER";
    public static final int MIN_PASSWORD_LENGTH = 8;

    static final long SESSION_TIMEOUT_MILLIS = 30L * 60L * 1000L;
    /** Published default password of version 1.0.0. An account that still uses it must change it. */
    private static final String OLD_DEFAULT_PASSWORD = "admin123";

    private final DatabaseManager database;
    private final AuditService auditService = new AuditService();
    private final LongSupplier clock;
    private String currentUser;
    private String currentRole;
    private long sessionExpiresAt;
    private boolean passwordChangeRequired;

    public AuthService(DatabaseManager database) {
        this(database, System::currentTimeMillis);
    }

    AuthService(DatabaseManager database, LongSupplier clock) {
        this.database = database;
        this.clock = clock;
    }

    /** True until the first account exists. */
    public boolean needsSetup() {
        return database.inTransaction(this::hasNoUsers);
    }

    /** Creates the first account. Fails once any account exists. */
    public void createFirstAdmin(String username, String password) {
        createAccount(username, password, ROLE_ADMIN);
    }

    /** Creates a standard account. Only an administrator can raise its role later. */
    public void register(String username, String password) {
        createAccount(username, password, ROLE_USER);
    }

    private void createAccount(String username, String password, String role) {
        String name = normalize(username);
        if (!name.matches("[a-z0-9][a-z0-9._-]{2,29}")) {
            throw new ServiceException(
                    "Username must be 3 to 30 characters: letters, digits, dot, underscore or hyphen");
        }
        checkNewPassword(password);
        String salt = PasswordHasher.newSalt();
        String hash = PasswordHasher.hash(password, salt);
        database.inTransaction(connection -> {
            if (hasNoUsers(connection) != ROLE_ADMIN.equals(role)) {
                throw new ServiceException(ROLE_ADMIN.equals(role)
                        ? "An administrator account already exists"
                        : "Create the administrator account first");
            }
            if (findUser(connection, name) != null) {
                throw new ServiceException("That username is already taken");
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO users(username, password_hash, salt, role, last_login) VALUES (?, ?, ?, ?, 0)")) {
                statement.setString(1, name);
                statement.setString(2, hash);
                statement.setString(3, salt);
                statement.setString(4, role);
                statement.executeUpdate();
            }
            auditService.log(connection, name, "REGISTER", "Account created with role " + role);
            return null;
        });
    }

    public boolean login(String username, String password) {
        if (username == null || password == null || password.isEmpty()) {
            return false;
        }
        String name = normalize(username);
        return database.inTransaction(connection -> {
            StoredUser user = findUser(connection, name);
            if (user == null) {
                // The typed text is not recorded: people sometimes type a password into this field.
                auditService.log(connection, null, "LOGIN_FAILED", "Unknown username");
                return false;
            }
            if (!PasswordHasher.verify(password, user.salt, user.passwordHash)) {
                auditService.log(connection, name, "LOGIN_FAILED", "Wrong password");
                return false;
            }
            if (PasswordHasher.isLegacy(user.passwordHash)) {
                savePassword(connection, name, password);
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE users SET last_login = ? WHERE username = ?")) {
                statement.setLong(1, clock.getAsLong());
                statement.setString(2, name);
                statement.executeUpdate();
            }
            auditService.log(connection, name, "LOGIN", "Successful login");
            currentUser = name;
            currentRole = user.role;
            passwordChangeRequired = OLD_DEFAULT_PASSWORD.equals(password);
            sessionExpiresAt = clock.getAsLong() + SESSION_TIMEOUT_MILLIS;
            return true;
        });
    }

    /** Changes the password of the logged-in user. */
    public void changePassword(String currentPassword, String newPassword) {
        String name = getCurrentUser();
        if (name == null) {
            throw new ServiceException("Your session has ended. Log in again.");
        }
        checkNewPassword(newPassword);
        database.inTransaction(connection -> {
            StoredUser user = findUser(connection, name);
            if (user == null || currentPassword == null
                    || !PasswordHasher.verify(currentPassword, user.salt, user.passwordHash)) {
                throw new ServiceException("The current password is not correct");
            }
            if (newPassword.equals(currentPassword)) {
                throw new ServiceException("The new password must be different from the current one");
            }
            savePassword(connection, name, newPassword);
            auditService.log(connection, name, "PASSWORD_CHANGE", "Password changed");
            return null;
        });
        passwordChangeRequired = false;
    }

    /** True when the user logged in with the old published default password. */
    public boolean isPasswordChangeRequired() {
        return passwordChangeRequired;
    }

    public void logout() {
        String name = currentUser;
        currentUser = null;
        currentRole = null;
        passwordChangeRequired = false;
        sessionExpiresAt = 0L;
        if (name != null) {
            database.inTransaction(connection -> {
                auditService.log(connection, name, "LOGOUT", "User logged out");
                return null;
            });
        }
    }

    public boolean isLoggedIn() {
        return isSessionValid();
    }

    public boolean isSessionValid() {
        if (currentUser == null) {
            return false;
        }
        if (clock.getAsLong() > sessionExpiresAt) {
            logout();
            return false;
        }
        return true;
    }

    /** Called on keyboard and mouse input, so only an idle session runs out. */
    public void recordActivity() {
        if (isSessionValid()) {
            sessionExpiresAt = clock.getAsLong() + SESSION_TIMEOUT_MILLIS;
        }
    }

    public String getCurrentUser() {
        return isSessionValid() ? currentUser : null;
    }

    public String getCurrentRole() {
        return isSessionValid() ? currentRole : null;
    }

    public boolean isAdmin() {
        return ROLE_ADMIN.equals(getCurrentRole());
    }

    /** Returns the logged-in username or refuses the operation. */
    String requireLogin() {
        String name = getCurrentUser();
        if (name == null) {
            throw new ServiceException("Your session has ended. Log in again.");
        }
        if (passwordChangeRequired) {
            throw new ServiceException("Change the default password first");
        }
        return name;
    }

    /** Returns the logged-in administrator's username or refuses the operation. */
    String requireAdmin() {
        String name = requireLogin();
        if (!isAdmin()) {
            throw new ServiceException("Only an administrator can do this");
        }
        return name;
    }

    public List<UserAccount> getAccounts() {
        requireAdmin();
        return database.inTransaction(connection -> {
            List<UserAccount> accounts = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT username, role, last_login FROM users ORDER BY username");
                 ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    accounts.add(new UserAccount(resultSet.getString("username"),
                            resultSet.getString("role"), resultSet.getLong("last_login")));
                }
            }
            return accounts;
        });
    }

    /** Administrators cannot change their own role, so at least one administrator always remains. */
    public void changeRole(String username, String role) {
        String admin = requireAdmin();
        String name = normalize(username);
        if (!ROLE_ADMIN.equals(role) && !ROLE_USER.equals(role)) {
            throw new ServiceException("Unknown role: " + role);
        }
        if (name.equals(admin)) {
            throw new ServiceException("You cannot change your own role");
        }
        database.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE users SET role = ? WHERE username = ?")) {
                statement.setString(1, role);
                statement.setString(2, name);
                if (statement.executeUpdate() == 0) {
                    throw new ServiceException("That account no longer exists");
                }
            }
            auditService.log(connection, admin, "CHANGE_ROLE", name + " is now " + role);
            return null;
        });
    }

    private void checkNewPassword(String password) {
        if (password == null || password.trim().isEmpty() || password.length() < MIN_PASSWORD_LENGTH) {
            throw new ServiceException("Password must have at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (OLD_DEFAULT_PASSWORD.equals(password)) {
            throw new ServiceException("That password is publicly known. Choose another one.");
        }
    }

    private boolean hasNoUsers(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM users LIMIT 1");
             ResultSet resultSet = statement.executeQuery()) {
            return !resultSet.next();
        }
    }

    private StoredUser findUser(Connection connection, String username) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT password_hash, salt, role FROM users WHERE username = ?")) {
            statement.setString(1, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? new StoredUser(resultSet.getString(1), resultSet.getString(2), resultSet.getString(3))
                        : null;
            }
        }
    }

    private void savePassword(Connection connection, String username, String password) throws SQLException {
        String salt = PasswordHasher.newSalt();
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE users SET password_hash = ?, salt = ? WHERE username = ?")) {
            statement.setString(1, PasswordHasher.hash(password, salt));
            statement.setString(2, salt);
            statement.setString(3, username);
            statement.executeUpdate();
        }
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static final class StoredUser {
        private final String passwordHash;
        private final String salt;
        private final String role;

        private StoredUser(String passwordHash, String salt, String role) {
            this.passwordHash = passwordHash;
            this.salt = salt;
            this.role = role;
        }
    }
}
