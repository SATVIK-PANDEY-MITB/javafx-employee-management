package com.ems.ui.controller;

import com.ems.model.Attendance;
import com.ems.model.Department;
import com.ems.service.AttendanceService;
import com.ems.service.AuthService;
import com.ems.service.DepartmentService;
import com.ems.service.EmployeeService;
import com.ems.ui.Ui;
import javafx.geometry.HPos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Dashboard Controller for displaying key metrics
 */
public class DashboardController {
    private static final double MAX_BAR_WIDTH = 150;
    private static final int MONTHS_SHOWN = 6;

    private final EmployeeService employeeService;
    private final DepartmentService departmentService;
    private final AttendanceService attendanceService;
    private final AuthService authService;
    private final Label totalEmployees = Ui.label("", "stat-value");
    private final Label activeEmployees = Ui.label("", "stat-value");
    private final Label totalDepartments = Ui.label("", "stat-value");
    private final Label recordedToday = Ui.label("", "stat-value");
    private final Label totalSalary = Ui.label("", "stat-value");
    private final GridPane headcount = new GridPane();
    private final GridPane months = new GridPane();

    public DashboardController(EmployeeService employeeService, DepartmentService departmentService,
                               AttendanceService attendanceService, AuthService authService) {
        this.employeeService = employeeService;
        this.departmentService = departmentService;
        this.attendanceService = attendanceService;
        this.authService = authService;
    }

    /**
     * Create and return dashboard view
     */
    public ScrollPane getDashboardView() {
        HBox stats = new HBox(16,
                statCard("Employees", totalEmployees),
                statCard("Active employees", activeEmployees),
                statCard("Departments", totalDepartments),
                statCard("Attendance today", recordedToday));
        if (authService.isAdmin()) {
            stats.getChildren().add(statCard("Salary total (active)", totalSalary));
        }

        headcount.getStyleClass().add("data-grid");
        months.getStyleClass().add("data-grid");
        ColumnConstraints monthColumn = new ColumnConstraints();
        monthColumn.setMinWidth(115);
        monthColumn.setHgrow(Priority.ALWAYS);
        months.getColumnConstraints().add(monthColumn);
        for (int index = 0; index < Attendance.STATUSES.size(); index++) {
            ColumnConstraints countColumn = new ColumnConstraints(64);
            countColumn.setHalignment(HPos.RIGHT);
            months.getColumnConstraints().add(countColumn);
        }

        HBox details = new HBox(16,
                card("Employees by department", headcount),
                card("Attendance records by month", months));
        VBox page = Ui.page("Dashboard", "Current figures from the employee, department and attendance records",
                Ui.row(Ui.button("Refresh", "secondary", this::refreshView)), stats, details);
        refreshView();

        ScrollPane scrollPane = new ScrollPane(page);
        scrollPane.setFitToWidth(true);
        return scrollPane;
    }

    /**
     * Reload every figure from the database.
     */
    public void refreshView() {
        totalEmployees.setText(String.valueOf(employeeService.getTotalEmployees()));
        activeEmployees.setText(String.valueOf(employeeService.getActiveEmployees().size()));
        totalDepartments.setText(String.valueOf(departmentService.getTotalDepartments()));
        recordedToday.setText(String.valueOf(attendanceService.getAttendanceByDate(LocalDate.now().toString()).size()));
        if (authService.isAdmin()) {
            totalSalary.setText(Ui.money(employeeService.getTotalSalaryExpense()));
        }
        fillHeadcount(departmentService.getAllDepartments());
        fillMonths(attendanceService.getMonthlySummary());
    }

    private void fillHeadcount(List<Department> departments) {
        headcount.getChildren().clear();
        if (departments.isEmpty()) {
            headcount.addRow(0, Ui.label("No departments yet", "empty-text"));
            return;
        }
        int largest = departments.stream().mapToInt(Department::getTotalEmployees).max().orElse(0);
        for (Department department : departments) {
            Region bar = new Region();
            bar.getStyleClass().add("bar");
            double width = largest == 0 ? 0 : MAX_BAR_WIDTH * department.getTotalEmployees() / largest;
            bar.setMinSize(width, 14);
            bar.setMaxSize(width, 14);
            Label name = new Label(department.getDepartmentName());
            name.setMinWidth(130);
            name.setMaxWidth(200);
            headcount.addRow(headcount.getRowCount(), name,
                    Ui.row(bar, new Label(String.valueOf(department.getTotalEmployees()))));
        }
    }

    private void fillMonths(Map<String, Map<String, Integer>> summary) {
        months.getChildren().clear();
        if (summary.isEmpty()) {
            months.addRow(0, Ui.label("No attendance records yet", "empty-text"));
            return;
        }
        List<Node> header = new ArrayList<>();
        header.add(Ui.label("Month", "field-label"));
        Attendance.STATUSES.forEach(status -> header.add(Ui.label(status, "field-label")));
        months.addRow(0, header.toArray(new Node[0]));

        List<String> newestFirst = new ArrayList<>(summary.keySet());
        Collections.reverse(newestFirst);
        newestFirst.stream().limit(MONTHS_SHOWN).forEach(month -> {
            List<Node> row = new ArrayList<>();
            row.add(new Label(YearMonth.parse(month).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))));
            Attendance.STATUSES.forEach(status -> row.add(new Label(String.valueOf(summary.get(month).get(status)))));
            months.addRow(months.getRowCount(), row.toArray(new Node[0]));
        });
    }

    private static VBox statCard(String title, Label value) {
        VBox card = new VBox(6, Ui.label(title, "stat-title"), value);
        value.setMinWidth(Region.USE_PREF_SIZE);
        card.getStyleClass().add("card");
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    private static VBox card(String title, Node content) {
        VBox card = new VBox(12, Ui.label(title, "card-title"), content);
        card.getStyleClass().add("card");
        card.setPrefWidth(400);
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }
}
