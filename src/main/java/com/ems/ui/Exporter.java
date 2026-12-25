package com.ems.ui;

import com.ems.service.ExportService;
import com.ems.util.AlertUtil;
import javafx.scene.Node;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The Export menu of a table: asks where to save and writes the rows the table is showing.
 */
public class Exporter {
    private final ExportService exportService = new ExportService();
    private final String baseName;
    private final Supplier<ExportService.Report> report;
    private final Consumer<String> notifier;

    public Exporter(String baseName, Supplier<ExportService.Report> report, Consumer<String> notifier) {
        this.baseName = baseName;
        this.report = report;
        this.notifier = notifier;
    }

    public MenuButton createMenu() {
        MenuButton menu = new MenuButton("Export");
        menu.getStyleClass().add("secondary");
        MenuItem csv = new MenuItem("CSV file");
        csv.setOnAction(event -> export("csv", menu));
        MenuItem pdf = new MenuItem("PDF file");
        pdf.setOnAction(event -> export("pdf", menu));
        menu.getItems().addAll(csv, pdf);
        return menu;
    }

    private void export(String extension, Node owner) {
        ExportService.Report rows = report.get();
        if (rows.size() == 0) {
            AlertUtil.showWarning("Nothing to export", "The table is empty. Clear the filters or add a record first.");
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export " + baseName);
        chooser.setInitialFileName(baseName + "_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + "." + extension);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                extension.toUpperCase(Locale.ROOT) + " files", "*." + extension));
        File folder = new File("exports").getAbsoluteFile();
        if (folder.isDirectory() || folder.mkdirs()) {
            chooser.setInitialDirectory(folder);
        }
        File target = chooser.showSaveDialog(owner.getScene().getWindow());
        if (target == null) {
            return;
        }
        // Some Linux file dialogs do not add the extension.
        if (!target.getName().toLowerCase(Locale.ROOT).endsWith("." + extension)) {
            target = new File(target.getPath() + "." + extension);
        }
        try {
            if ("pdf".equals(extension)) {
                exportService.writePdf(rows, target.toPath());
            } else {
                exportService.writeCsv(rows, target.toPath());
            }
            notifier.accept("Exported " + rows.size() + " record(s) to " + target.getAbsolutePath());
        } catch (IOException e) {
            AlertUtil.showError("Export failed", "The file could not be written. If it is open in another program, "
                    + "close it and try again.\n\n" + e.getMessage());
        }
    }
}
