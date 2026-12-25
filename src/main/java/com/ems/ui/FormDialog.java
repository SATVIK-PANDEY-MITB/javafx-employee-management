package com.ems.ui;

import com.ems.service.ServiceException;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * A form that stays open, keeps the typed values and shows the reason when saving is refused.
 */
public class FormDialog {
    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final GridPane grid = new GridPane();
    private final Label error = Ui.label("", "form-error");
    private final ButtonType saveType;
    private Node firstField;

    public FormDialog(String title, String saveText) {
        saveType = new ButtonType(saveText, ButtonBar.ButtonData.OK_DONE);
        Ui.prepareDialog(dialog);
        dialog.setTitle(title);
        dialog.setHeaderText(title);
        grid.getStyleClass().add("form-grid");
        error.setWrapText(true);
        error.setMaxWidth(420);
        error.setMinHeight(Region.USE_PREF_SIZE);
        error.setVisible(false);
        error.managedProperty().bind(error.visibleProperty());
        dialog.getDialogPane().setContent(new VBox(12, grid, error));
        dialog.getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);
    }

    public FormDialog field(String text, Region input) {
        Label label = Ui.label(text, "field-label");
        label.setLabelFor(input);
        input.setPrefWidth(280);
        input.setMaxWidth(Double.MAX_VALUE);
        GridPane.setHgrow(input, Priority.ALWAYS);
        grid.addRow(grid.getRowCount(), label, input);
        if (firstField == null) {
            firstField = input;
        }
        return this;
    }

    /** Runs {@code save} on confirm. Returns true once it succeeded and false when the user cancelled. */
    public boolean showAndSave(Runnable save) {
        dialog.getDialogPane().lookupButton(saveType).addEventFilter(ActionEvent.ACTION, event -> {
            try {
                save.run();
            } catch (ServiceException refused) {
                error.setText(refused.getMessage());
                error.setVisible(true);
                dialog.getDialogPane().getScene().getWindow().sizeToScene();
                event.consume();
            }
        });
        Platform.runLater(firstField::requestFocus);
        return dialog.showAndWait().orElse(ButtonType.CANCEL) == saveType;
    }
}
