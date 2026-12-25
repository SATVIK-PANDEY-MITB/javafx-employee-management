package com.ems.service;

import com.ems.model.Department;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DepartmentServiceTest {
    private final TestApp app = TestApp.withAdmin();
    private final int finance = app.departments.getAllDepartments().get(0).getDepartmentId();

    @Test
    void addsUpdatesAndDeletesDepartment() {
        int id = app.departments.addDepartment(" Legal ", "Asha Rao", "Contracts");
        assertEquals("Legal", app.departments.getDepartmentById(id).getDepartmentName());
        app.departments.updateDepartment(id, "Legal Affairs", "", "Contracts and policy");
        Department saved = app.departments.getDepartmentById(id);
        assertEquals("Legal Affairs", saved.getDepartmentName());
        assertEquals("", saved.getHead());
        app.departments.deleteDepartment(id);
        assertNull(app.departments.getDepartmentById(id));
        assertEquals(1, app.departments.getTotalDepartments());
    }

    @Test
    void refusesEmptyAndDuplicateNames() {
        assertThrows(ServiceException.class, () -> app.departments.addDepartment("  ", "", ""));
        assertThrows(ServiceException.class, () -> app.departments.addDepartment("FINANCE", "", ""));
        int legal = app.departments.addDepartment("Legal", "", "");
        assertThrows(ServiceException.class, () -> app.departments.updateDepartment(legal, "Finance", "", ""));
        app.departments.updateDepartment(legal, "LEGAL", "", "");
        assertEquals("LEGAL", app.departments.getDepartmentById(legal).getDepartmentName());
    }

    @Test
    void countsEmployeesAndRefusesToDeleteWhileThereAreAny() {
        int employee = app.addEmployee("Asha Rao", "asha@example.com");
        assertEquals(1, app.departments.getDepartmentById(finance).getTotalEmployees());
        assertThrows(ServiceException.class, () -> app.departments.deleteDepartment(finance));
        app.employees.deleteEmployee(employee);
        app.departments.deleteDepartment(finance);
        assertEquals(0, app.departments.getTotalDepartments());
    }

    @Test
    void renamingADepartmentMovesItsEmployees() {
        int employee = app.addEmployee("Asha Rao", "asha@example.com");
        app.departments.updateDepartment(finance, "Accounts", "Asha Rao", "");
        assertEquals("Accounts", app.employees.getEmployeeById(employee).getDepartment());
        assertEquals(1, app.departments.getDepartmentById(finance).getTotalEmployees());
    }

    @Test
    void renamingAnEmployeeUpdatesTheDepartmentHead() {
        int employee = app.addEmployee("Asha Rao", "asha@example.com");
        app.departments.updateDepartment(finance, "Finance", "Asha Rao", "");
        app.employees.updateEmployee(employee, "Asha Menon", "Analyst", 1000, "Finance",
                "2025550100", "asha@example.com", "Active", "2024-01-01");
        assertEquals("Asha Menon", app.departments.getDepartmentById(finance).getHead());
    }
}
