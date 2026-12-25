package com.ems.service;

import org.junit.jupiter.api.Test;

import static com.ems.service.TestApp.PASSWORD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    @Test
    void firstAccountIsTheOnlyOneCreatedAsAdministrator() {
        TestApp app = new TestApp();
        assertTrue(app.auth.needsSetup());
        assertFalse(app.auth.login("admin", "admin123"), "there must be no default account");
        assertThrows(ServiceException.class, () -> app.auth.register("early", PASSWORD));

        app.auth.createFirstAdmin("Boss", PASSWORD);
        assertFalse(app.auth.needsSetup());
        assertThrows(ServiceException.class, () -> app.auth.createFirstAdmin("second", PASSWORD));

        assertTrue(app.auth.login("BOSS", PASSWORD), "usernames ignore case");
        assertTrue(app.auth.isAdmin());
        app.switchToStandardUser();
        assertEquals("clerk", app.auth.getCurrentUser());
        assertFalse(app.auth.isAdmin());
    }

    @Test
    void refusesBadRegistrations() {
        TestApp app = TestApp.withAdmin();
        assertThrows(ServiceException.class, () -> app.auth.register("boss", PASSWORD), "duplicate");
        assertThrows(ServiceException.class, () -> app.auth.register(" BOSS ", PASSWORD), "duplicate in other case");
        assertThrows(ServiceException.class, () -> app.auth.register("ab", PASSWORD), "too short");
        assertThrows(ServiceException.class, () -> app.auth.register("two words", PASSWORD), "space");
        assertThrows(ServiceException.class, () -> app.auth.register("clerk", "short"), "weak password");
        assertThrows(ServiceException.class, () -> app.auth.register("clerk", "admin123"), "published password");
    }

    @Test
    void sqlInTheUsernameIsTreatedAsText() {
        TestApp app = TestApp.withAdmin();
        app.auth.logout();
        assertFalse(app.auth.login("' OR '1'='1", PASSWORD));
        assertFalse(app.auth.login("boss' --", "x"));
        assertNull(app.auth.getCurrentUser());
    }

    @Test
    void changesPassword() {
        TestApp app = TestApp.withAdmin();
        assertThrows(ServiceException.class, () -> app.auth.changePassword("wrong", "new-password"));
        assertThrows(ServiceException.class, () -> app.auth.changePassword(PASSWORD, PASSWORD));
        app.auth.changePassword(PASSWORD, "new-password");
        app.auth.logout();
        assertFalse(app.auth.login("boss", PASSWORD));
        assertTrue(app.auth.login("boss", "new-password"));
        assertEquals(1, app.auditCount("boss", "PASSWORD_CHANGE"));
    }

    @Test
    void onlyAnIdleSessionExpires() {
        TestApp app = TestApp.withAdmin();
        app.now.addAndGet(AuthService.SESSION_TIMEOUT_MILLIS - 1);
        app.auth.recordActivity();
        app.now.addAndGet(AuthService.SESSION_TIMEOUT_MILLIS - 1);
        assertTrue(app.auth.isSessionValid());

        app.now.addAndGet(2);
        assertFalse(app.auth.isSessionValid());
        assertThrows(ServiceException.class, app.employees::getAllEmployees);
        app.auth.recordActivity();
        assertFalse(app.auth.isSessionValid(), "activity must not revive an expired session");
    }

    @Test
    void auditsLoginsWithoutStoringUnknownUsernames() {
        TestApp app = TestApp.withAdmin();
        app.auth.logout();
        app.auth.login("boss", "wrong");
        app.auth.login("typed-my-password-here", "x");
        assertEquals(1, app.auditCount("boss", "LOGIN"));
        assertEquals(1, app.auditCount("boss", "LOGOUT"));
        assertEquals(1, app.auditCount("boss", "LOGIN_FAILED"));
        assertEquals(1, app.auditCount(null, "LOGIN_FAILED"));
    }

    @Test
    void administratorsManageRolesButNotTheirOwn() {
        TestApp app = TestApp.withAdmin();
        app.auth.register("clerk", PASSWORD);
        assertThrows(ServiceException.class, () -> app.auth.changeRole("boss", AuthService.ROLE_USER));
        app.auth.changeRole("clerk", AuthService.ROLE_ADMIN);
        app.auth.logout();
        app.auth.login("clerk", PASSWORD);
        assertTrue(app.auth.isAdmin());
        assertEquals(2, app.auth.getAccounts().size());
    }

    @Test
    void standardUsersCannotUseAdministratorOperations() {
        TestApp app = TestApp.withAdmin();
        int employee = app.addEmployee("Asha Rao", "asha@example.com");
        int record = app.attendance.markAttendance(employee, "2024-02-01", "Present", "");
        int department = app.departments.getAllDepartments().get(0).getDepartmentId();
        app.switchToStandardUser();

        assertThrows(ServiceException.class, () -> app.addEmployee("New Person", "new@example.com"));
        assertThrows(ServiceException.class, () -> app.employees.deleteEmployee(employee));
        assertThrows(ServiceException.class, () -> app.employees.updateEmployee(employee, "Asha Rao", "Analyst", 9999,
                "Finance", "2025550100", "asha@example.com", "Active", "2024-01-01"));
        assertThrows(ServiceException.class, () -> app.departments.addDepartment("Legal", "", ""));
        assertThrows(ServiceException.class, () -> app.departments.updateDepartment(department, "Legal", "", ""));
        assertThrows(ServiceException.class, () -> app.departments.deleteDepartment(department));
        assertThrows(ServiceException.class, () -> app.attendance.updateAttendance(record, "Absent", ""));
        assertThrows(ServiceException.class, () -> app.attendance.deleteAttendance(record));
        assertThrows(ServiceException.class, app.auth::getAccounts);
        assertThrows(ServiceException.class, () -> app.auth.changeRole("clerk", AuthService.ROLE_ADMIN));
        assertThrows(ServiceException.class, () -> new AuditService().getRecentEntries(app.database, app.auth, 10));

        assertEquals(1, app.employees.getTotalEmployees());
        app.attendance.markAttendance(employee, "2024-02-02", "Present", "");
        assertEquals(1, app.auditCount("clerk", "MARK_ATTENDANCE"));
        assertEquals("Present", app.attendance.getAttendanceByDate("2024-02-01").get(0).getStatus());
    }

    @Test
    void nothingCanBeReadWithoutLogin() {
        TestApp app = TestApp.withAdmin();
        app.auth.logout();
        assertThrows(ServiceException.class, app.employees::getAllEmployees);
        assertThrows(ServiceException.class, app.departments::getAllDepartments);
        assertThrows(ServiceException.class, app.attendance::getAllAttendance);
    }
}
