package com.ems.ui.controller;

import com.ems.model.AuditEntry;
import com.ems.model.UserAccount;
import com.ems.service.AuditService;
import com.ems.service.AuthService;
import com.ems.ui.Ui;
import com.ems.util.AlertUtil;
import com.ems.util.DatabaseManager;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.Button;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/**
 * Accounts and the audit log, for administrators
 */
public class AdministrationController {
    private static final int AUDIT_ROWS = 500;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AuthService authService;
    private final DatabaseManager database;
    private final Consumer<String> notifier;
    private final AuditService auditService = new AuditService();
    private final ObservableList<UserAccount> accounts = FXCollections.observableArrayList();
    private final ObservableList<AuditEntry> entries = FXCollections.observableArrayList();
    private final TableView<UserAccount> accountTable = Ui.table(accounts, "No accounts");
    private final TableView<AuditEntry> auditTable = Ui.table(entries, "No activity recorded yet");

    public AdministrationController(AuthService authService, DatabaseManager database, Consumer<String> notifier) {
        this.authService = authService;
        this.database = database;
        this.notifier = notifier;
    }

    public VBox getAdministrationView() {
        accountTable.getColumns().add(Ui.column("Username", 200, UserAccount::getUsername));
        accountTable.getColumns().add(Ui.column("Role", 120, account -> roleName(account.getRole())));
        accountTable.getColumns().add(Ui.column("Last login", 200, account -> account.getLastLoginMillis() == 0 ? "Never"
                : TIME.format(Instant.ofEpochMilli(account.getLastLoginMillis()).atZone(ZoneId.systemDefault()))));
        accountTable.setPrefHeight(190);
        accountTable.setMinHeight(130);

        auditTable.getColumns().add(Ui.column("Time", 160, entry -> TIME.format(entry.getTime())));
        auditTable.getColumns().add(Ui.column("User", 120, entry -> entry.getUsername() == null ? "" : entry.getUsername()));
        auditTable.getColumns().add(Ui.column("Action", 170, AuditEntry::getAction));
        auditTable.getColumns().add(Ui.column("Details", 420, AuditEntry::getDetails));

        Button changeRole = Ui.button("Make administrator", "secondary", this::handleChangeRole);
        changeRole.textProperty().bind(Bindings.createStringBinding(() -> {
            UserAccount selected = accountTable.getSelectionModel().getSelectedItem();
            return selected != null && AuthService.ROLE_ADMIN.equals(selected.getRole())
                    ? "Make standard user" : "Make administrator";
        }, accountTable.getSelectionModel().selectedItemProperty()));
        changeRole.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            UserAccount selected = accountTable.getSelectionModel().getSelectedItem();
            return selected == null || selected.getUsername().equals(authService.getCurrentUser());
        }, accountTable.getSelectionModel().selectedItemProperty()));

        VBox view = Ui.page("Administration", "Accounts and recorded activity",
                Ui.row(Ui.button("Refresh", "secondary", this::refreshView)),
                Ui.row(Ui.label("Accounts", "card-title"), Ui.spacer(), changeRole), accountTable,
                Ui.label("Audit log, latest " + AUDIT_ROWS + " entries", "card-title"), auditTable);
        refreshView();
        return view;
    }

    public void refreshView() {
        accounts.setAll(authService.getAccounts());
        entries.setAll(auditService.getRecentEntries(database, authService, AUDIT_ROWS));
    }

    private void handleChangeRole() {
        UserAccount selected = accountTable.getSelectionModel().getSelectedItem();
        String role = AuthService.ROLE_ADMIN.equals(selected.getRole()) ? AuthService.ROLE_USER : AuthService.ROLE_ADMIN;
        String effect = AuthService.ROLE_ADMIN.equals(role)
                ? "They will be able to change and delete all records, see salaries and manage accounts."
                : "They will only be able to view records and record new attendance.";
        if (AlertUtil.confirm("Make " + selected.getUsername() + " " + article(role) + "?", effect, "Change role")) {
            authService.changeRole(selected.getUsername(), role);
            refreshView();
            notifier.accept(selected.getUsername() + " is now " + article(role));
        }
    }

    private static String roleName(String role) {
        return AuthService.ROLE_ADMIN.equals(role) ? "Administrator" : "Standard user";
    }

    private static String article(String role) {
        return AuthService.ROLE_ADMIN.equals(role) ? "an administrator" : "a standard user";
    }
}
