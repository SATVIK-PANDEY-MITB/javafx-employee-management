package com.ems.service;

import com.ems.model.Attendance;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AttendanceServiceTest {
    private final TestApp app = TestApp.withAdmin();
    private final int employee = app.addEmployee("Asha Rao", "asha@example.com");

    @Test
    void marksUpdatesAndDeletesAttendance() {
        int id = app.attendance.markAttendance(employee, "2024-02-01", "Present", " on site ");
        Attendance saved = app.attendance.getAllAttendance().get(0);
        assertEquals("Asha Rao", saved.getEmployeeName());
        assertEquals("on site", saved.getRemarks());

        app.attendance.updateAttendance(id, "Half Day", "left early");
        assertEquals("Half Day", app.attendance.getAttendanceByDate("2024-02-01").get(0).getStatus());
        assertEquals(id + ": Present changed to Half Day",
                new AuditService().getRecentEntries(app.database, app.auth, 1).get(0).getDetails());
        app.attendance.deleteAttendance(id);
        assertTrue(app.attendance.getAllAttendance().isEmpty());
        assertThrows(ServiceException.class, () -> app.attendance.updateAttendance(id, "Present", ""));
    }

    @Test
    void refusesASecondRecordForTheSameDay() {
        app.attendance.markAttendance(employee, "2024-02-01", "Present", "");
        assertThrows(ServiceException.class, () -> app.attendance.markAttendance(employee, "2024-02-01", "Absent", ""));
        assertEquals(1, app.attendance.getAllAttendance().size());
    }

    @Test
    void refusesInvalidInput() {
        assertThrows(ServiceException.class, () -> app.attendance.markAttendance(9999, "2024-02-01", "Present", ""));
        assertThrows(ServiceException.class, () -> app.attendance.markAttendance(employee, "2024-02-30", "Present", ""));
        assertThrows(ServiceException.class, () -> app.attendance.markAttendance(employee, "2024-02-01", "Sleeping", ""));
        assertThrows(ServiceException.class, () -> app.attendance.markAttendance(employee, "2023-12-31", "Present", ""),
                "before the joining date");
        assertThrows(ServiceException.class,
                () -> app.attendance.markAttendance(employee, "2024-02-01", "Present", "x".repeat(501)));
    }

    @Test
    void onlyLeaveCanBePlannedAhead() {
        String nextMonth = LocalDate.now().plusMonths(1).toString();
        assertThrows(ServiceException.class, () -> app.attendance.markAttendance(employee, nextMonth, "Present", ""));
        app.attendance.markAttendance(employee, nextMonth, "Leave", "");
        assertEquals(1, app.attendance.getAllAttendance().size());
    }

    @Test
    void summarisesByEmployeeAndMonth() {
        int other = app.addEmployee("Ben Low", "ben@example.com");
        app.attendance.markAttendance(employee, "2024-02-01", "Present", "");
        app.attendance.markAttendance(employee, "2024-02-02", "Present", "");
        app.attendance.markAttendance(employee, "2024-03-01", "Leave", "");
        app.attendance.markAttendance(other, "2024-03-01", "Absent", "");

        assertEquals(Map.of("Present", 2, "Absent", 0, "Leave", 1, "Half Day", 0),
                app.attendance.getAttendanceStats(employee));
        Map<String, Map<String, Integer>> months = app.attendance.getMonthlySummary();
        assertEquals(List.of("2024-02", "2024-03"), List.copyOf(months.keySet()));
        assertEquals(1, months.get("2024-03").get("Absent"));
        assertEquals(2, months.get("2024-02").get("Present"));
    }

    @Test
    void sampleDataLoadsAndIsConsistent() {
        TestApp fresh = new TestApp();
        fresh.auth.createFirstAdmin("boss", TestApp.PASSWORD);
        fresh.auth.login("boss", TestApp.PASSWORD);
        new SampleData(fresh.employees, fresh.departments, fresh.attendance).load();
        assertEquals(8, fresh.employees.getTotalEmployees());
        assertEquals(4, fresh.departments.getTotalDepartments());
        assertEquals(35, fresh.attendance.getAllAttendance().size());
        assertEquals(8, fresh.departments.getAllDepartments().stream().mapToInt(d -> d.getTotalEmployees()).sum());
    }
}
