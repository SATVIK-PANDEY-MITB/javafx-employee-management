package com.ems.ui.controller;

import com.ems.model.Department;
import com.ems.model.Employee;
import com.ems.service.AttendanceService;
import com.ems.service.AuthService;
import com.ems.service.DepartmentService;
import com.ems.service.EmployeeService;
import com.ems.service.ExportService;
import com.ems.service.SearchService;
import com.ems.service.ServiceException;
import com.ems.ui.Exporter;
import com.ems.ui.FormDialog;
import com.ems.ui.Ui;
import com.ems.util.AlertUtil;
import com.ems.util.ValidationUtil;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Employee Manager Controller for managing employee operations
 */
public class EmployeeManagerController {
    private static final String ALL_DEPARTMENTS = "All departments";
    private static final String ALL_STATUSES = "All statuses";
    private static final List<String> DESIGNATIONS = List.of(
            "Manager", "Developer", "Analyst", "HR Manager", "Finance Manager", "Intern");

    private final EmployeeService employeeService;
    private final DepartmentService departmentService;
    private final AttendanceService attendanceService;
    private final AuthService authService;
    private final Consumer<String> notifier;
    private final SearchService searchService = new SearchService();
    private final ExportService exportService = new ExportService();
    private final ObservableList<Employee> rows = FXCollections.observableArrayList();
    private final TableView<Employee> table = Ui.table(rows, "No employees match. Clear the filters or add an employee.");
    private final TextField searchField = new TextField();
    private final ComboBox<String> departmentFilter = new ComboBox<>();
    private final ComboBox<String> statusFilter = new ComboBox<>();
    private final Label count = Ui.label("", "page-description");
    private boolean refreshing;

    public EmployeeManagerController(EmployeeService employeeService, DepartmentService departmentService,
                                     AttendanceService attendanceService, AuthService authService, Consumer<String> notifier) {
        this.employeeService = employeeService;
        this.departmentService = departmentService;
        this.attendanceService = attendanceService;
        this.authService = authService;
        this.notifier = notifier;
    }

    /**
     * Create and return employee management view
     */
    public VBox getEmployeeManagementView() {
        boolean admin = authService.isAdmin();
        createTable(admin);

        HBox actions = Ui.row(new Exporter("employees",
                () -> exportService.employeeReport(table.getItems(), authService.isAdmin()), notifier).createMenu());
        if (admin) {
            Button edit = Ui.button("Edit", "secondary", this::handleEdit);
            Button delete = Ui.button("Delete", "danger", this::handleDelete);
            edit.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
            delete.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
            actions.getChildren().addAll(edit, delete, Ui.button("Add employee", "primary", this::handleAdd));
        }

        searchField.setPromptText("Search name, ID, email, phone or designation");
        searchField.setPrefWidth(320);
        searchField.textProperty().addListener((obs, old, text) -> applyFilters());
        departmentFilter.valueProperty().addListener((obs, old, value) -> applyFilters());
        count.setMinWidth(Region.USE_PREF_SIZE);
        statusFilter.setMinWidth(120);
        statusFilter.getItems().add(ALL_STATUSES);
        statusFilter.getItems().addAll(Employee.STATUSES);
        statusFilter.setValue(ALL_STATUSES);
        statusFilter.valueProperty().addListener((obs, old, value) -> applyFilters());
        HBox filters = Ui.row(searchField, departmentFilter, statusFilter,
                Ui.button("Clear filters", "secondary", this::clearFilters),
                Ui.button("Refresh", "secondary", this::refreshView), Ui.spacer(), count);

        VBox view = Ui.page("Employees", admin ? "Add, edit and export employee records" : "View and export employee records",
                actions, filters, table);
        refreshView();
        return view;
    }

    private void createTable(boolean admin) {
        table.getColumns().add(Ui.column("ID", 50, Employee::getEmployeeId));
        table.getColumns().add(Ui.column("Name", 105, Employee::getEmployeeName));
        table.getColumns().add(Ui.column("Designation", 120, Employee::getDesignation));
        table.getColumns().add(Ui.column("Department", 165, Employee::getDepartment));
        if (admin) {
            table.getColumns().add(Ui.moneyColumn("Salary", 95, Employee::getSalary));
        }
        table.getColumns().add(Ui.column("Phone", 90, Employee::getPhoneNumber));
        table.getColumns().add(Ui.column("Email", 185, Employee::getEmail));
        table.getColumns().add(Ui.column("Joined", 85, Employee::getJoiningDate));
        table.getColumns().add(Ui.tagColumn("Status", 90, Employee::getStatus));
        if (admin) {
            table.setRowFactory(ignored -> {
                TableRow<Employee> row = new TableRow<>();
                row.setOnMouseClicked(event -> {
                    if (event.getClickCount() == 2 && !row.isEmpty()) {
                        handleEdit();
                    }
                });
                return row;
            });
        }
    }

    /**
     * Reload employees and the department filter, keeping the current filters.
     */
    public void refreshView() {
        refreshing = true;
        String selected = departmentFilter.getValue();
        List<String> departments = departmentNames();
        departmentFilter.getItems().setAll(ALL_DEPARTMENTS);
        departmentFilter.getItems().addAll(departments);
        departmentFilter.setValue(departments.contains(selected) ? selected : ALL_DEPARTMENTS);
        refreshing = false;
        applyFilters();
    }

    private void clearFilters() {
        searchField.clear();
        departmentFilter.setValue(ALL_DEPARTMENTS);
        statusFilter.setValue(ALL_STATUSES);
    }

    private void applyFilters() {
        if (refreshing) {
            return;
        }
        List<Employee> all = employeeService.getAllEmployees();
        String department = departmentFilter.getValue();
        String status = statusFilter.getValue();
        rows.setAll(searchService.searchEmployees(all, searchField.getText()).stream()
                .filter(e -> ALL_DEPARTMENTS.equals(department) || e.getDepartment().equalsIgnoreCase(department))
                .filter(e -> ALL_STATUSES.equals(status) || e.getStatus().equals(status))
                .collect(Collectors.toList()));
        count.setText(rows.size() + " of " + all.size());
    }

    private void handleAdd() {
        showForm(null);
    }

    private void handleEdit() {
        Employee selected = table.getSelectionModel().getSelectedItem();
        if (selected != null) {
            showForm(selected);
        }
    }

    /** One form for both cases, so adding and editing follow the same rules. */
    private void showForm(Employee existing) {
        List<String> departments = departmentNames();
        if (departments.isEmpty()) {
            AlertUtil.showWarning("No departments yet", "Add a department before adding employees.");
            return;
        }
        TextField name = new TextField();
        ComboBox<String> designation = new ComboBox<>(FXCollections.observableArrayList(DESIGNATIONS));
        designation.setEditable(true);
        TextField salary = new TextField();
        salary.setPromptText("For example: 45000");
        ComboBox<String> department = new ComboBox<>(FXCollections.observableArrayList(departments));
        TextField phone = new TextField();
        phone.setPromptText("10 digits");
        TextField email = new TextField();
        email.setPromptText("name@example.com");
        ComboBox<String> status = new ComboBox<>(FXCollections.observableArrayList(Employee.STATUSES));
        status.setValue("Active");
        DatePicker joined = new DatePicker(LocalDate.now());
        joined.setEditable(false);
        if (existing != null) {
            name.setText(existing.getEmployeeName());
            designation.setValue(existing.getDesignation());
            salary.setText(BigDecimal.valueOf(existing.getSalary()).stripTrailingZeros().toPlainString());
            department.setValue(existing.getDepartment());
            phone.setText(existing.getPhoneNumber());
            email.setText(existing.getEmail());
            status.setValue(existing.getStatus());
            joined.setValue(ValidationUtil.isValidDate(existing.getJoiningDate())
                    ? LocalDate.parse(existing.getJoiningDate()) : null);
        }

        FormDialog form = new FormDialog(existing == null ? "Add employee" : "Edit employee " + existing.getEmployeeId(),
                existing == null ? "Add employee" : "Save changes")
                .field("Name", name).field("Designation", designation).field("Salary (₹)", salary)
                .field("Department", department).field("Phone", phone).field("Email", email)
                .field("Status", status).field("Joining date", joined);
        boolean saved = form.showAndSave(() -> {
            if (!ValidationUtil.isValidSalary(salary.getText())) {
                throw new ServiceException("Enter the salary as a positive number, with up to 2 decimal places");
            }
            double amount = Double.parseDouble(salary.getText().trim());
            String date = joined.getValue() == null ? null : joined.getValue().toString();
            String title = designation.getEditor().getText();
            if (existing == null) {
                employeeService.addEmployee(name.getText(), title, amount, department.getValue(),
                        phone.getText().trim(), email.getText(), status.getValue(), date);
            } else {
                employeeService.updateEmployee(existing.getEmployeeId(), name.getText(), title, amount,
                        department.getValue(), phone.getText().trim(), email.getText(), status.getValue(), date);
            }
        });
        if (saved) {
            refreshView();
            notifier.accept(name.getText().trim() + (existing == null ? " was added" : " was updated"));
        }
    }

    private void handleDelete() {
        Employee selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        int records = attendanceService.getAttendanceByEmployeeId(selected.getEmployeeId()).size();
        String warning = records == 0 ? "This cannot be undone."
                : "This also deletes " + records + " attendance record(s) and cannot be undone. "
                + "To keep the history, set the status to Inactive instead.";
        if (AlertUtil.confirm("Delete " + selected.getEmployeeName() + "?", warning, "Delete")) {
            employeeService.deleteEmployee(selected.getEmployeeId());
            refreshView();
            notifier.accept(selected.getEmployeeName() + " was deleted");
        }
    }

    private List<String> departmentNames() {
        return departmentService.getAllDepartments().stream().map(Department::getDepartmentName).collect(Collectors.toList());
    }
}
