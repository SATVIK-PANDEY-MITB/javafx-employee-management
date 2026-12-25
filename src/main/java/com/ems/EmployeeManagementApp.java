package com.ems;

import com.ems.service.AttendanceService;
import com.ems.service.AuthService;
import com.ems.service.DepartmentService;
import com.ems.service.EmployeeService;
import com.ems.service.SampleData;
import com.ems.service.ServiceException;
import com.ems.ui.Ui;
import com.ems.ui.controller.AdministrationController;
import com.ems.ui.controller.AttendanceManagerController;
import com.ems.ui.controller.AuthController;
import com.ems.ui.controller.DashboardController;
import com.ems.ui.controller.DepartmentManagerController;
import com.ems.ui.controller.EmployeeManagerController;
import com.ems.util.AlertUtil;
import com.ems.util.DatabaseManager;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.event.EventHandler;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.InputEvent;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;

/**
 * Main Application class - Employee Management System
 */
public class EmployeeManagementApp extends Application {
    private DatabaseManager database;
    private AuthService authService;
    private EmployeeService employeeService;
    private DepartmentService departmentService;
    private AttendanceService attendanceService;
    private AuthController authController;
    private RuntimeException startupFailure;

    private Stage stage;
    private final BorderPane root = new BorderPane();
    private final Label notice = Ui.label("", "notice");
    private final PauseTransition noticeTimer = new PauseTransition(Duration.seconds(6));
    private Timeline sessionMonitor;

    @Override
    public void init() {
        try {
            database = new DatabaseManager();
            authService = new AuthService(database);
            employeeService = new EmployeeService(database, authService);
            departmentService = new DepartmentService(database, authService);
            attendanceService = new AttendanceService(database, authService);
        } catch (RuntimeException e) {
            // init() runs before the toolkit can show a dialog, so start() reports this.
            startupFailure = e;
        }
    }

    @Override
    public void start(Stage primaryStage) {
        stage = primaryStage;
        if (startupFailure != null) {
            AlertUtil.showError("The application could not start", startupFailure.getMessage());
            Platform.exit();
            return;
        }
        Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> reportFailure(error));

        authController = new AuthController(authService,
                () -> new SampleData(employeeService, departmentService, attendanceService).load(), this::showMainView);
        noticeTimer.setOnFinished(event -> notice.setVisible(false));

        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, Math.min(1280, screen.getWidth() - 40), Math.min(760, screen.getHeight() - 60));
        scene.getStylesheets().add(Ui.STYLESHEET);
        root.getStyleClass().add("app");

        // Dialogs are windows of their own, so typing in them has to count as activity too.
        EventHandler<InputEvent> activityFilter = this::onInput;
        Window.getWindows().addListener((ListChangeListener<Window>) change -> {
            while (change.next()) {
                change.getAddedSubList().forEach(window -> window.addEventFilter(InputEvent.ANY, activityFilter));
            }
        });

        showAuthView("");
        stage.setTitle("Employee Management System");
        stage.setMinWidth(1100);
        stage.setMinHeight(620);
        stage.setScene(scene);
        stage.show();
    }

    private void showAuthView(String message) {
        stopSessionMonitor();
        root.setLeft(null);
        root.setBottom(null);
        root.setCenter(authController.getAuthView(message));
    }

    /**
     * Show the main application after successful login.
     */
    private void showMainView() {
        VBox sidebar = new VBox(4, Ui.label("Employee\nManagement", "sidebar-title"));
        sidebar.getStyleClass().add("sidebar");
        ToggleGroup pages = new ToggleGroup();

        DashboardController dashboard = new DashboardController(
                employeeService, departmentService, attendanceService, authService);
        ToggleButton first = addPage(sidebar, pages, "Dashboard", dashboard.getDashboardView(), dashboard::refreshView);

        EmployeeManagerController employees = new EmployeeManagerController(
                employeeService, departmentService, attendanceService, authService, this::showNotice);
        addPage(sidebar, pages, "Employees", employees.getEmployeeManagementView(), employees::refreshView);

        DepartmentManagerController departments = new DepartmentManagerController(
                departmentService, employeeService, authService, this::showNotice);
        addPage(sidebar, pages, "Departments", departments.getDepartmentManagementView(), departments::refreshView);

        AttendanceManagerController attendance = new AttendanceManagerController(
                attendanceService, employeeService, authService, this::showNotice);
        addPage(sidebar, pages, "Attendance", attendance.getAttendanceManagementView(), attendance::refreshView);

        if (authService.isAdmin()) {
            AdministrationController administration = new AdministrationController(authService, database, this::showNotice);
            addPage(sidebar, pages, "Administration", administration.getAdministrationView(), administration::refreshView);
        }

        Region gap = new Region();
        VBox.setVgrow(gap, Priority.ALWAYS);
        sidebar.getChildren().addAll(gap,
                Ui.label(authService.getCurrentUser(), "sidebar-user"),
                Ui.label(authService.isAdmin() ? "Administrator" : "Standard user", "sidebar-role"),
                sidebarButton("Change password", () -> {
                    if (authController.showChangePassword("")) {
                        showNotice("Your password was changed");
                    }
                }),
                sidebarButton("Log out", () -> {
                    authService.logout();
                    showAuthView("You are logged out.");
                }));

        notice.setVisible(false);
        notice.setMaxWidth(Double.MAX_VALUE);
        notice.managedProperty().bind(notice.visibleProperty());
        root.setLeft(sidebar);
        root.setBottom(notice);
        first.fire();
        startSessionMonitor();
    }

    private ToggleButton addPage(VBox sidebar, ToggleGroup group, String title, Node view, Runnable refresh) {
        ToggleButton button = new ToggleButton(title);
        button.getStyleClass().setAll("sidebar-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setToggleGroup(group);
        button.setOnAction(event -> {
            button.setSelected(true);
            refresh.run();
            root.setCenter(view);
        });
        sidebar.getChildren().add(button);
        return button;
    }

    private static Button sidebarButton(String title, Runnable action) {
        Button button = Ui.button(title, "sidebar-button", action);
        button.getStyleClass().setAll("sidebar-button");
        button.setMaxWidth(Double.MAX_VALUE);
        return button;
    }

    /** A short confirmation at the bottom of the window that does not need to be dismissed. */
    private void showNotice(String message) {
        notice.setText(message);
        notice.setVisible(true);
        noticeTimer.playFromStart();
    }

    private void startSessionMonitor() {
        stopSessionMonitor();
        sessionMonitor = new Timeline(new KeyFrame(Duration.seconds(10), event -> endExpiredSession()));
        sessionMonitor.setCycleCount(Timeline.INDEFINITE);
        sessionMonitor.play();
    }

    private void onInput(InputEvent event) {
        if (event.getEventType() == KeyEvent.KEY_PRESSED || event.getEventType() == MouseEvent.MOUSE_PRESSED) {
            authService.recordActivity();
        }
    }

    private void endExpiredSession() {
        if (!authService.isSessionValid()) {
            for (Window window : new ArrayList<>(Window.getWindows())) {
                if (window != stage) {
                    window.hide();
                }
            }
            showAuthView("You were logged out after 30 minutes without activity.");
        }
    }

    private void stopSessionMonitor() {
        if (sessionMonitor != null) {
            sessionMonitor.stop();
            sessionMonitor = null;
        }
    }

    /** Last resort for errors no screen handled, so a failed action is never silent. */
    private void reportFailure(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null && !(cause instanceof ServiceException)) {
            cause = cause.getCause();
        }
        if (!(cause instanceof ServiceException)) {
            error.printStackTrace();
        }
        String message = cause.getMessage() == null ? cause.toString() : cause.getMessage();
        // Dialogs cannot open during animation or layout, so wait for the current pulse to end.
        Platform.runLater(() -> AlertUtil.showError("That did not work", message));
    }

    @Override
    public void stop() {
        stopSessionMonitor();
        if (startupFailure == null) {
            authService.logout();
            database.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
