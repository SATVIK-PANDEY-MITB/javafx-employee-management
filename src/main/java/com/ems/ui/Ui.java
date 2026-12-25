package com.ems.ui;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.Locale;
import java.util.function.Function;

/**
 * Small building blocks shared by all screens. Colours and sizes live in app.css.
 */
public final class Ui {
    public static final String STYLESHEET = Ui.class.getResource("app.css").toExternalForm();

    private static final double SCROLL_BAR_WIDTH = 24;

    private Ui() {
    }

    public static Button button(String text, String styleClass, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add(styleClass);
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(event -> action.run());
        return button;
    }

    public static Label label(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }

    public static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    public static HBox row(Node... children) {
        HBox row = new HBox(10, children);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** A screen with a title, a short description, buttons at the top right and content below. */
    public static VBox page(String title, String description, HBox actions, Node... content) {
        VBox heading = new VBox(2, label(title, "page-title"), label(description, "page-description"));
        VBox page = new VBox(16, row(heading, spacer(), actions));
        page.getStyleClass().add("page");
        page.getChildren().addAll(content);
        return page;
    }

    public static <T> TableView<T> table(ObservableList<T> rows, String emptyText) {
        TableView<T> table = new TableView<>();
        SortedList<T> sorted = new SortedList<>(rows);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        table.widthProperty().addListener((observable, old, width) -> shareWidth(table, width.doubleValue()));
        table.setPlaceholder(label(emptyText, "empty-text"));
        VBox.setVgrow(table, Priority.ALWAYS);
        return table;
    }

    /** Shares spare width between the columns. In a narrow window they keep the width they were created with and the table scrolls. */
    private static void shareWidth(TableView<?> table, double width) {
        double total = table.getColumns().stream().mapToDouble(column -> (Double) column.getUserData()).sum();
        double available = width - SCROLL_BAR_WIDTH;
        table.getColumns().forEach(column ->
                column.setPrefWidth(Math.floor(available * (Double) column.getUserData() / total)));
    }

    public static <T, V> TableColumn<T, V> column(String title, double width, Function<T, V> value) {
        TableColumn<T, V> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        column.setUserData(width);
        column.setMinWidth(width);
        return column;
    }

    public static <T> TableColumn<T, Double> moneyColumn(String title, double width, Function<T, Double> value) {
        TableColumn<T, Double> column = column(title, width, value);
        column.getStyleClass().add("number-column");
        column.setCellFactory(ignored -> new TableCell<>() {
            @Override
            protected void updateItem(Double amount, boolean empty) {
                super.updateItem(amount, empty);
                setText(empty || amount == null ? null : money(amount));
            }
        });
        return column;
    }

    /** Shows the status as a coloured tag. The word is always there, so colour is never the only signal. */
    public static <T> TableColumn<T, String> tagColumn(String title, double width, Function<T, String> value) {
        TableColumn<T, String> column = column(title, width, value);
        column.setCellFactory(ignored -> new TableCell<>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setGraphic(null);
                } else {
                    Label tag = label(status, "tag");
                    tag.getStyleClass().add("tag-" + status.toLowerCase(Locale.ROOT).replace(' ', '-'));
                    setGraphic(tag);
                }
            }
        });
        return column;
    }

    public static String money(double amount) {
        return String.format(Locale.ROOT, "₹%,.2f", amount);
    }

    /** Gives a dialog the application's look and keeps it in front of the window it belongs to. */
    public static void prepareDialog(Dialog<?> dialog) {
        dialog.getDialogPane().getStylesheets().add(STYLESHEET);
        Window.getWindows().stream()
                .filter(window -> window instanceof Stage && window.isShowing())
                .reduce((first, last) -> last)
                .ifPresent(dialog::initOwner);
    }
}
