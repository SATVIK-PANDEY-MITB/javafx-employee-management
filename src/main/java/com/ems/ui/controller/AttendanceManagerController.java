package com.ems.ui.controller;

import com.ems.model.Attendance;
import com.ems.model.Employee;
import com.ems.service.AttendanceService;
import com.ems.service.AuthService;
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
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Attendance Manager Controller for managing attendance records
 */
public class AttendanceManagerController {
    private static final String ALL_STATUSES = "All statuses";

    private final AttendanceService attendanceService;
    private final EmployeeService employeeService;
    private final AuthService authService;
    private final Consumer<String> notifier;
    private final SearchService searchService = new SearchService();
    private final ExportService exportService = new ExportService();
    private final ObservableList<Attendance> rows = FXCollections.observableArrayList();
    private final TableView<Attendance> table = Ui.table(rows, "No attendance records match. Clear the filters or mark attendance.");
    private final TextField searchField = new TextField();
    private final ComboBox<String> statusFilter = new ComboBox<>();
    private final Label count = Ui.label("", "page-description");

    public AttendanceManagerController(AttendanceService attendanceService, EmployeeService employeeService,
                                       AuthService authService, Consumer<String> notifier) {
        this.attendanceService = attendanceService;
        this.employeeService = employeeService;
        this.authService = authService;
        this.notifier = notifier;
    }

    /**
     * Create and return attendance management view
     */
    public VBox getAttendanceManagementView() {
        table.getColumns().add(Ui.column("ID", 60, Attendance::getAttendanceId));
        table.getColumns().add(Ui.column("Employee ID", 95, Attendance::getEmployeeId));
        table.getColumns().add(Ui.column("Employee", 180, AttendanceManagerController::employeeName));
        table.getColumns().add(Ui.column("Date", 110, Attendance::getDate));
        table.getColumns().add(Ui.tagColumn("Status", 100, Attendance::getStatus));
        table.getColumns().add(Ui.column("Remarks", 320, Attendance::getRemarks));
        HBox actions = Ui.row(new Exporter("attendance",
                        () -> exportService.attendanceReport(table.getItems()), notifier).createMenu(),
                Ui.button("Statistics", "secondary", this::showStatistics));
        if (authService.isAdmin()) {
            Button edit = Ui.button("Edit", "secondary", this::handleEdit);
            edit.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
            Button delete = Ui.button("Delete", "danger", this::handleDelete);
            delete.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
            actions.getChildren().addAll(edit, delete);
            table.setRowFactory(ignored -> {
                TableRow<Attendance> row = new TableRow<>();
                row.setOnMouseClicked(event -> {
                    if (event.getClickCount() == 2 && !row.isEmpty()) {
                        handleEdit();
                    }
                });
                return row;
            });
        }
        actions.getChildren().add(Ui.button("Mark attendance", "primary", this::handleMark));

        searchField.setPromptText("Search employee, ID, date (2026-04) or remarks");
        searchField.setPrefWidth(320);
        searchField.textProperty().addListener((obs, old, text) -> refreshView());
        statusFilter.getItems().add(ALL_STATUSES);
        statusFilter.getItems().addAll(Attendance.STATUSES);
        statusFilter.setValue(ALL_STATUSES);
        statusFilter.valueProperty().addListener((obs, old, value) -> refreshView());
        HBox filters = Ui.row(searchField, statusFilter, Ui.button("Clear filters", "secondary", () -> {
            searchField.clear();
            statusFilter.setValue(ALL_STATUSES);
        }), Ui.button("Refresh", "secondary", this::refreshView), Ui.spacer(), count);

        VBox view = Ui.page("Attendance", "One record per employee and day", actions, filters, table);
        refreshView();
        return view;
    }

    /**
     * Reload attendance records, keeping the current filters.
     */
    public void refreshView() {
        List<Attendance> all = attendanceService.getAllAttendance();
        String status = statusFilter.getValue();
        rows.setAll(searchService.searchAttendance(all, searchField.getText()).stream()
                .filter(record -> ALL_STATUSES.equals(status) || record.getStatus().equals(status))
                .collect(Collectors.toList()));
        count.setText(rows.size() + " of " + all.size());
    }

    private void handleMark() {
        ComboBox<Employee> employee = employeeChoice();
        if (employee.getItems().isEmpty()) {
            AlertUtil.showWarning("No employees yet", "Add an employee before marking attendance.");
            return;
        }
        DatePicker date = new DatePicker(LocalDate.now());
        date.setEditable(false);
        ComboBox<String> status = new ComboBox<>(FXCollections.observableArrayList(Attendance.STATUSES));
        status.setValue("Present");
        TextArea remarks = remarksArea("");
        boolean saved = new FormDialog("Mark attendance", "Mark attendance")
                .field("Employee", employee).field("Date", date).field("Status", status).field("Remarks", remarks)
                .showAndSave(() -> {
                    if (employee.getValue() == null) {
                        throw new ServiceException("Select an employee");
                    }
                    attendanceService.markAttendance(employee.getValue().getEmployeeId(),
                            String.valueOf(date.getValue()), status.getValue(), remarks.getText());
                });
        if (saved) {
            refreshView();
            notifier.accept(employee.getValue().getEmployeeName() + " was marked " + status.getValue() + " for " + date.getValue());
        }
    }

    private void handleEdit() {
        Attendance selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        ComboBox<String> status = new ComboBox<>(FXCollections.observableArrayList(Attendance.STATUSES));
        status.setValue(selected.getStatus());
        TextArea remarks = remarksArea(selected.getRemarks());
        boolean saved = new FormDialog("Edit attendance " + selected.getAttendanceId(), "Save changes")
                .field("Employee", new Label(employeeName(selected))).field("Date", new Label(selected.getDate()))
                .field("Status", status).field("Remarks", remarks)
                .showAndSave(() -> attendanceService.updateAttendance(
                        selected.getAttendanceId(), status.getValue(), remarks.getText()));
        if (saved) {
            refreshView();
            notifier.accept("Attendance record " + selected.getAttendanceId() + " was updated");
        }
    }

    private void handleDelete() {
        Attendance selected = table.getSelectionModel().getSelectedItem();
        if (selected != null && AlertUtil.confirm("Delete this attendance record?",
                employeeName(selected) + ", " + selected.getDate() + ", " + selected.getStatus()
                        + ". This cannot be undone.", "Delete")) {
            attendanceService.deleteAttendance(selected.getAttendanceId());
            refreshView();
            notifier.accept("Attendance record " + selected.getAttendanceId() + " was deleted");
        }
    }

    private void showStatistics() {
        ComboBox<Employee> employee = employeeChoice();
        employee.setPromptText("Select an employee");
        employee.setPrefWidth(300);
        GridPane counts = new GridPane();
        counts.getStyleClass().add("data-grid");
        employee.valueProperty().addListener((obs, old, selected) -> {
            counts.getChildren().clear();
            attendanceService.getAttendanceStats(selected.getEmployeeId()).forEach((status, number) ->
                    counts.addRow(counts.getRowCount(), new Label(status), Ui.label(String.valueOf(number), "field-label")));
        });

        Dialog<ButtonType> dialog = new Dialog<>();
        Ui.prepareDialog(dialog);
        dialog.setTitle("Attendance statistics");
        dialog.setHeaderText("Attendance statistics");
        VBox content = new VBox(14, employee, counts);
        content.setMinHeight(190);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    private ComboBox<Employee> employeeChoice() {
        ComboBox<Employee> choice = new ComboBox<>(FXCollections.observableArrayList(employeeService.getAllEmployees()));
        choice.setConverter(new StringConverter<>() {
            @Override
            public String toString(Employee employee) {
                return employee == null ? "" : employee.getEmployeeId() + " - " + employee.getEmployeeName();
            }

            @Override
            public Employee fromString(String text) {
                return null;
            }
        });
        return choice;
    }

    private static TextArea remarksArea(String text) {
        TextArea remarks = new TextArea(text);
        remarks.setPromptText("Optional");
        remarks.setPrefRowCount(3);
        remarks.setWrapText(true);
        return remarks;
    }

    private static String employeeName(Attendance record) {
        return record.getEmployeeName() == null ? "Deleted employee" : record.getEmployeeName();
    }
}
