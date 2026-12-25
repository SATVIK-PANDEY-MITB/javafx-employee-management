package com.ems.ui.controller;

import com.ems.service.AuthService;
import com.ems.service.ServiceException;
import com.ems.ui.FormDialog;
import com.ems.ui.Ui;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * First-run setup, login, registration and password change
 */
public class AuthController {
    private final AuthService authService;
    private final Runnable loadSampleData;
    private final Runnable onLogin;
    private final StackPane view = new StackPane();

    public AuthController(AuthService authService, Runnable loadSampleData, Runnable onLogin) {
        this.authService = authService;
        this.loadSampleData = loadSampleData;
        this.onLogin = onLogin;
        view.getStyleClass().add("auth-background");
    }

    /** Shows setup while there are no accounts and login afterwards. */
    public StackPane getAuthView(String notice) {
        if (authService.needsSetup()) {
            showSetup();
        } else {
            showLogin("", notice);
        }
        return view;
    }

    private void showSetup() {
        TextField username = textField("For example: admin");
        PasswordField password = passwordField("At least " + AuthService.MIN_PASSWORD_LENGTH + " characters");
        PasswordField confirm = passwordField("Type the password again");
        CheckBox sample = new CheckBox("Add fictional sample data to explore the app");
        sample.setSelected(true);
        showCard("Create the administrator account",
                "This is the first start. There is no default password, so choose your own.",
                "Create account", () -> {
                    requireMatch(password, confirm);
                    authService.createFirstAdmin(username.getText(), password.getText());
                    authService.login(username.getText(), password.getText());
                    if (sample.isSelected()) {
                        loadSampleData.run();
                    }
                    onLogin.run();
                }, null, "",
                field("Username", username), field("Password", password), field("Confirm password", confirm), sample);
    }

    private void showLogin(String knownUsername, String notice) {
        TextField username = textField("Your username");
        username.setText(knownUsername);
        PasswordField password = passwordField("Your password");
        Button register = Ui.button("Create a standard account", "link-button", this::showRegister);
        showCard("Log in", "Enter your account details to continue.", "Log in", () -> {
            if (!authService.login(username.getText(), password.getText())) {
                password.clear();
                password.requestFocus();
                throw new ServiceException("Wrong username or password");
            }
            if (authService.isPasswordChangeRequired() && !showChangePassword(
                    "This account still uses the old default password. Choose a new one to continue.")) {
                authService.logout();
                password.clear();
                throw new ServiceException("Choose a new password to continue");
            }
            onLogin.run();
        }, register, notice, field("Username", username), field("Password", password));
    }

    private void showRegister() {
        TextField username = textField("3 to 30 characters");
        PasswordField password = passwordField("At least " + AuthService.MIN_PASSWORD_LENGTH + " characters");
        PasswordField confirm = passwordField("Type the password again");
        Button back = Ui.button("Back to login", "link-button", () -> showLogin("", ""));
        showCard("Create a standard account",
                "Standard users can view records and record attendance. An administrator can change the role later.",
                "Create account", () -> {
                    requireMatch(password, confirm);
                    authService.register(username.getText(), password.getText());
                    showLogin(username.getText().trim(), "Account created. You can log in now.");
                }, back, "",
                field("Username", username), field("Password", password), field("Confirm password", confirm));
    }

    /** Returns true when the password was changed. */
    public boolean showChangePassword(String explanation) {
        PasswordField current = passwordField("");
        PasswordField password = passwordField("At least " + AuthService.MIN_PASSWORD_LENGTH + " characters");
        PasswordField confirm = passwordField("");
        FormDialog form = new FormDialog("Change password", "Change password");
        if (!explanation.isEmpty()) {
            Label note = new Label(explanation);
            note.setWrapText(true);
            note.setMinHeight(Region.USE_PREF_SIZE);
            form.field("", note);
        }
        form.field("Current password", current).field("New password", password).field("Confirm new password", confirm);
        Platform.runLater(current::requestFocus);
        return form.showAndSave(() -> {
            requireMatch(password, confirm);
            authService.changePassword(current.getText(), password.getText());
        });
    }

    private void showCard(String title, String description, String actionText, Runnable action,
                          Button link, String notice, Node... fields) {
        Label message = Ui.label(notice, notice.isEmpty() ? "form-error" : "form-notice");
        message.setWrapText(true);
        message.setMinHeight(Region.USE_PREF_SIZE);
        message.setVisible(!notice.isEmpty());
        message.managedProperty().bind(message.visibleProperty());

        Button submit = Ui.button(actionText, "primary", () -> {
            try {
                action.run();
            } catch (ServiceException refused) {
                message.getStyleClass().setAll("label", "form-error");
                message.setText(refused.getMessage());
                message.setVisible(true);
            }
        });
        submit.setDefaultButton(true);
        submit.setMaxWidth(Double.MAX_VALUE);

        Label descriptionLabel = Ui.label(description, "page-description");
        descriptionLabel.setWrapText(true);
        descriptionLabel.setMinHeight(Region.USE_PREF_SIZE);
        VBox card = new VBox(14, Ui.label("Employee Management System", "auth-product"),
                Ui.label(title, "page-title"), descriptionLabel);
        card.getChildren().addAll(fields);
        card.getChildren().addAll(message, submit);
        if (link != null) {
            VBox linkBox = new VBox(link);
            linkBox.setAlignment(Pos.CENTER);
            card.getChildren().add(linkBox);
        }
        card.getStyleClass().addAll("card", "auth-card");
        card.setMaxSize(420, Region.USE_PREF_SIZE);
        view.getChildren().setAll(card);

        Node first = ((VBox) fields[0]).getChildren().get(1);
        boolean usernameKnown = fields.length > 1 && first instanceof TextField && !((TextField) first).getText().isEmpty();
        Node focus = usernameKnown ? ((VBox) fields[1]).getChildren().get(1) : first;
        Platform.runLater(focus::requestFocus);
    }

    private static void requireMatch(PasswordField password, PasswordField confirm) {
        if (!password.getText().equals(confirm.getText())) {
            throw new ServiceException("The two passwords do not match");
        }
    }

    private static VBox field(String text, TextField input) {
        Label label = Ui.label(text, "field-label");
        label.setLabelFor(input);
        return new VBox(5, label, input);
    }

    private static TextField textField(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        return field;
    }

    private static PasswordField passwordField(String prompt) {
        PasswordField field = new PasswordField();
        field.setPromptText(prompt);
        return field;
    }
}
