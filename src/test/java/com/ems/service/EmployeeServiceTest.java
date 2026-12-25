package com.ems.service;

import com.ems.model.Employee;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmployeeServiceTest {
    private final TestApp app = TestApp.withAdmin();

    @Test
    void addsUpdatesAndDeletesEmployee() {
        int id = app.employees.addEmployee(" Zoë O'Neil-Rao ", "Developer", 12345.5, "finance",
                "2025550100", "zoe@example.com", "Active", "2024-02-29");
        Employee saved = app.employees.getEmployeeById(id);
        assertEquals("Zoë O'Neil-Rao", saved.getEmployeeName());
        assertEquals("Finance", saved.getDepartment(), "uses the spelling of the department record");

        app.employees.updateEmployee(id, "Zoë Rao", "Lead Developer", 15000, "Finance",
                "2025550101", "zoe@example.com", "On Leave", "2024-03-01");
        saved = app.employees.getEmployeeById(id);
        assertEquals("Lead Developer", saved.getDesignation());
        assertEquals(15000, saved.getSalary());
        assertEquals("On Leave", saved.getStatus());
        assertEquals("2024-03-01", saved.getJoiningDate());

        app.employees.deleteEmployee(id);
        assertNull(app.employees.getEmployeeById(id));
        assertThrows(ServiceException.class, () -> app.employees.deleteEmployee(id));
        assertEquals(1, app.auditCount("boss", "ADD_EMPLOYEE"));
        assertEquals(1, app.auditCount("boss", "UPDATE_EMPLOYEE"));
        assertEquals(1, app.auditCount("boss", "DELETE_EMPLOYEE"));
    }

    @Test
    void refusesInvalidValues() {
        assertRefused("R2D2", 1000, "Finance", "2025550100", "a@example.com", "Active", "2024-01-01");
        assertRefused("Asha", 0, "Finance", "2025550100", "a@example.com", "Active", "2024-01-01");
        assertRefused("Asha", Double.NaN, "Finance", "2025550100", "a@example.com", "Active", "2024-01-01");
        assertRefused("Asha", 1000, "Missing", "2025550100", "a@example.com", "Active", "2024-01-01");
        assertRefused("Asha", 1000, "Finance", "12345", "a@example.com", "Active", "2024-01-01");
        assertRefused("Asha", 1000, "Finance", "2025550100", "a@b", "Active", "2024-01-01");
        assertRefused("Asha", 1000, "Finance", "2025550100", "a@example.com", "Retired", "2024-01-01");
        assertRefused("Asha", 1000, "Finance", "2025550100", "a@example.com", "Active", "2024-02-30");
        assertEquals(0, app.employees.getTotalEmployees());
    }

    private void assertRefused(String name, double salary, String department, String phone,
                               String email, String status, String joined) {
        assertThrows(ServiceException.class, () ->
                app.employees.addEmployee(name, "Analyst", salary, department, phone, email, status, joined));
    }

    @Test
    void refusesDuplicateEmail() {
        app.addEmployee("Asha Rao", "asha@example.com");
        assertThrows(ServiceException.class, () -> app.addEmployee("Other Person", "ASHA@example.com"));
        int other = app.addEmployee("Other Person", "other@example.com");
        assertThrows(ServiceException.class, () -> app.employees.updateEmployee(other, "Other Person", "Analyst", 1,
                "Finance", "2025550100", "asha@example.com", "Active", "2024-01-01"));
    }

    @Test
    void neverReusesTheIdOfADeletedEmployee() {
        int first = app.addEmployee("Asha Rao", "asha@example.com");
        app.employees.deleteEmployee(first);
        assertTrue(app.addEmployee("Other Person", "other@example.com") > first);
    }

    @Test
    void deletingAnEmployeeRemovesTheirAttendanceAndHeadRole() {
        int id = app.addEmployee("Asha Rao", "asha@example.com");
        int other = app.addEmployee("Other Person", "other@example.com");
        app.departments.addDepartment("Legal", "Asha Rao", "");
        app.attendance.markAttendance(id, "2024-02-01", "Present", "");
        app.attendance.markAttendance(other, "2024-02-01", "Present", "");

        app.employees.deleteEmployee(id);
        assertEquals(1, app.attendance.getAllAttendance().size());
        assertEquals("", app.departments.getAllDepartments().get(1).getHead());
    }

    @Test
    void totalsCountOnlyActiveSalaries() {
        app.employees.addEmployee("Asha Rao", "Analyst", 1000.25, "Finance", "2025550100", "a@example.com", "Active", "2024-01-01");
        app.employees.addEmployee("Ben Low", "Analyst", 2000.50, "Finance", "2025550100", "b@example.com", "Active", "2024-01-01");
        app.employees.addEmployee("Cy Dent", "Analyst", 9000, "Finance", "2025550100", "c@example.com", "Inactive", "2024-01-01");
        assertEquals(3, app.employees.getTotalEmployees());
        assertEquals(2, app.employees.getActiveEmployees().size());
        assertEquals(3000.75, app.employees.getTotalSalaryExpense(), 0.001);
        assertEquals(3, app.employees.getEmployeesByDepartment("FINANCE").size());
    }
}
