package com.ems.ui.controller;

import com.ems.model.Department;
import com.ems.model.Employee;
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
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Department Manager Controller for managing department operations
 */
public class DepartmentManagerController {
    private final DepartmentService departmentService;
    private final EmployeeService employeeService;
    private final AuthService authService;
    private final Consumer<String> notifier;
    private final SearchService searchService = new SearchService();
    private final ExportService exportService = new ExportService();
    private final ObservableList<Department> rows = FXCollections.observableArrayList();
    private final TableView<Department> table = Ui.table(rows, "No departments match. Clear the search or add a department.");
    private final TextField searchField = new TextField();
    private final Label count = Ui.label("", "page-description");

    public DepartmentManagerController(DepartmentService departmentService, EmployeeService employeeService,
                                       AuthService authService, Consumer<String> notifier) {
        this.departmentService = departmentService;
        this.employeeService = employeeService;
        this.authService = authService;
        this.notifier = notifier;
    }

    /**
     * Create and return department management view
     */
    public VBox getDepartmentManagementView() {
        boolean admin = authService.isAdmin();
        table.getColumns().add(Ui.column("ID", 60, Department::getDepartmentId));
        table.getColumns().add(Ui.column("Name", 190, Department::getDepartmentName));
        table.getColumns().add(Ui.column("Head", 150,
                department -> department.getHead().isEmpty() ? "Not assigned" : department.getHead()));
        table.getColumns().add(Ui.column("Employees", 90, Department::getTotalEmployees));
        table.getColumns().add(Ui.column("Description", 380, Department::getDescription));

        HBox actions = Ui.row(new Exporter("departments",
                () -> exportService.departmentReport(table.getItems()), notifier).createMenu());
        if (admin) {
            Button edit = Ui.button("Edit", "secondary", this::handleEdit);
            Button delete = Ui.button("Delete", "danger", this::handleDelete);
            edit.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
            delete.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
            actions.getChildren().addAll(edit, delete, Ui.button("Add department", "primary", () -> showForm(null)));
            table.setRowFactory(ignored -> {
                TableRow<Department> row = new TableRow<>();
                row.setOnMouseClicked(event -> {
                    if (event.getClickCount() == 2 && !row.isEmpty()) {
                        handleEdit();
                    }
                });
                return row;
            });
        }

        searchField.setPromptText("Search department or head");
        searchField.setPrefWidth(320);
        searchField.textProperty().addListener((obs, old, text) -> refreshView());
        HBox filters = Ui.row(searchField, Ui.button("Clear search", "secondary", searchField::clear),
                Ui.button("Refresh", "secondary", this::refreshView), Ui.spacer(), count);

        VBox view = Ui.page("Departments", "Employee totals are counted from the employee records", actions, filters, table);
        refreshView();
        return view;
    }

    /**
     * Reload departments, keeping the current search.
     */
    public void refreshView() {
        List<Department> all = departmentService.getAllDepartments();
        rows.setAll(searchService.searchDepartments(all, searchField.getText()));
        count.setText(rows.size() + " of " + all.size());
    }

    private void handleEdit() {
        Department selected = table.getSelectionModel().getSelectedItem();
        if (selected != null) {
            showForm(selected);
        }
    }

    private void showForm(Department existing) {
        TextField name = new TextField();
        ComboBox<String> head = new ComboBox<>(FXCollections.observableArrayList(
                employeeService.getAllEmployees().stream().map(Employee::getEmployeeName).distinct().sorted()
                        .collect(Collectors.toList())));
        head.setEditable(true);
        head.setPromptText("Optional");
        TextArea description = new TextArea();
        description.setPrefRowCount(3);
        description.setWrapText(true);
        if (existing != null) {
            name.setText(existing.getDepartmentName());
            head.setValue(existing.getHead());
            description.setText(existing.getDescription());
        }

        FormDialog form = new FormDialog(
                existing == null ? "Add department" : "Edit department " + existing.getDepartmentId(),
                existing == null ? "Add department" : "Save changes")
                .field("Name", name).field("Head", head).field("Description", description);
        boolean saved = form.showAndSave(() -> {
            String headName = head.getEditor().getText();
            if (existing == null) {
                departmentService.addDepartment(name.getText(), headName, description.getText());
            } else {
                departmentService.updateDepartment(existing.getDepartmentId(), name.getText(), headName, description.getText());
            }
        });
        if (saved) {
            refreshView();
            notifier.accept(name.getText().trim() + (existing == null ? " was added" : " was updated"));
        }
    }

    private void handleDelete() {
        Department selected = table.getSelectionModel().getSelectedItem();
        if (selected == null || !AlertUtil.confirm("Delete " + selected.getDepartmentName() + "?",
                "This cannot be undone.", "Delete")) {
            return;
        }
        try {
            departmentService.deleteDepartment(selected.getDepartmentId());
            refreshView();
            notifier.accept(selected.getDepartmentName() + " was deleted");
        } catch (ServiceException refused) {
            AlertUtil.showWarning("Department not deleted", refused.getMessage());
        }
    }
}
