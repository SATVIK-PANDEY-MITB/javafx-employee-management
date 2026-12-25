# User Guide

Follow [QUICKSTART.md](QUICKSTART.md) to build and start the application. This guide explains how to use it.

## Employees

- **Add employee** opens the form. To edit, select a row and choose **Edit**, or double-click it.
- The search box and the two filters work together. **Clear filters** shows everyone again.
- Deleting an employee also deletes their attendance. To keep the history, set the status to Inactive instead.

| Field | Rule |
|---|---|
| Name | Letters, spaces, apostrophes, hyphens and full stops, up to 100 characters |
| Designation | Choose from the list or type your own |
| Salary | Positive number, up to 2 decimal places |
| Department | Must exist under **Departments** |
| Phone | Exactly 10 digits |
| Email | Valid address that no other employee uses |
| Status | Active, Inactive or On Leave |

## Departments

- The head is optional. Choose an employee or type a name.
- Renaming a department moves its employees to the new name.
- A department can be deleted once it has no employees.

## Attendance

- **Mark attendance** records one status per employee and day. Only an administrator can edit or delete a saved record.
- Dates before the employee joined are refused, and only Leave can be entered for a future date.
- Search accepts part of a date, so `2026-04` shows one month.
- **Statistics** counts each status for one employee.

## Export

**Export** saves the rows the table is showing, so apply filters first to export a selection. Text that a spreadsheet could run as a formula gets a leading apostrophe in CSV files.

## Account and administration

- **Change password** and **Log out** are at the bottom left.
- Administrators also see **Administration**, where they can change roles and read the latest 500 audit entries. You cannot change your own role, so there is always at least one administrator.
