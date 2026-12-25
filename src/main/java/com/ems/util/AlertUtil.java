package com.ems.util;

import com.ems.ui.Ui;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.Region;

/**
 * Utility class for showing alerts and confirmations
 */
public class AlertUtil {

    private AlertUtil() {
    }

    /**
     * Show error alert
     */
    public static void showError(String title, String message) {
        show(new Alert(Alert.AlertType.ERROR), title, message);
    }

    /**
     * Show warning alert
     */
    public static void showWarning(String title, String message) {
        show(new Alert(Alert.AlertType.WARNING), title, message);
    }

    /**
     * Ask before an action. The confirm button carries the name of the action.
     */
    public static boolean confirm(String title, String message, String actionText) {
        ButtonType action = new ButtonType(actionText, ButtonBar.ButtonData.OK_DONE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, action, ButtonType.CANCEL);
        return show(alert, title, message) == action;
    }

    private static ButtonType show(Alert alert, String title, String message) {
        Ui.prepareDialog(alert);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        return alert.showAndWait().orElse(ButtonType.CANCEL);
    }
}
