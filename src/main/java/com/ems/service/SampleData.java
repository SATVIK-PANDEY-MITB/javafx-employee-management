package com.ems.service;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Optional fictional records for trying out the application.
 * They are added once, on request, when the administrator account is created.
 */
public class SampleData {
    private final EmployeeService employees;
    private final DepartmentService departments;
    private final AttendanceService attendance;

    public SampleData(EmployeeService employees, DepartmentService departments, AttendanceService attendance) {
        this.employees = employees;
        this.departments = departments;
        this.attendance = attendance;
    }

    /** Needs a logged-in administrator. */
    public void load() {
        departments.addDepartment("Information Technology", "Rajesh Kumar", "Software, infrastructure and support");
        departments.addDepartment("Human Resources", "Amit Patel", "Hiring, onboarding and staff policies");
        departments.addDepartment("Finance", "Anjali Sharma", "Accounts, payroll and budgeting");
        departments.addDepartment("Marketing", "Vikram Singh", "Campaigns and brand management");

        int[] ids = {
                employee("Rajesh Kumar", "Manager", 90000, "Information Technology", 1, "Active", "2022-01-17"),
                employee("Priya Singh", "Developer", 65000, "Information Technology", 2, "Active", "2022-03-21"),
                employee("Karan Mehta", "Developer", 62000, "Information Technology", 3, "Active", "2023-06-05"),
                employee("Amit Patel", "HR Manager", 78000, "Human Resources", 4, "Active", "2021-07-12"),
                employee("Neha Verma", "Analyst", 52000, "Human Resources", 5, "On Leave", "2023-02-13"),
                employee("Anjali Sharma", "Finance Manager", 85000, "Finance", 6, "Active", "2020-11-02"),
                employee("Rohan Das", "Analyst", 54000, "Finance", 7, "Inactive", "2022-09-19"),
                employee("Vikram Singh", "Manager", 80000, "Marketing", 8, "Active", "2021-04-05")
        };

        // The five most recent working days before today, for everyone except the inactive employee.
        LocalDate day = LocalDate.now();
        for (int recorded = 0; recorded < 5; ) {
            day = day.minusDays(1);
            if (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }
            for (int index = 0; index < ids.length; index++) {
                if (index == 4) {
                    attendance.markAttendance(ids[index], day.toString(), "Leave", "Planned leave");
                } else if (index != 6) {
                    int pattern = (index * 3 + recorded * 5) % 13;
                    String status = pattern == 2 ? "Absent" : pattern == 7 ? "Half Day" : "Present";
                    attendance.markAttendance(ids[index], day.toString(), status, "Half Day".equals(status) ? "Left at noon" : "");
                }
            }
            recorded++;
        }
    }

    private int employee(String name, String designation, double salary, String department,
                         int number, String status, String joined) {
        String email = name.toLowerCase(java.util.Locale.ROOT).replace(' ', '.') + "@example.com";
        return employees.addEmployee(name, designation, salary, department, "202555010" + number, email, status, joined);
    }
}
