package com.ems.service;

import com.ems.model.Attendance;
import com.ems.model.Department;
import com.ems.model.Employee;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Exports tables to CSV and PDF files.
 */
public class ExportService {
    private static final String FONT = "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf";
    private static final PDRectangle PAGE = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
    private static final float MARGIN = 36;
    private static final float FONT_SIZE = 8.5f;
    private static final float LINE_HEIGHT = 11;
    private static final float CELL_PADDING = 4;

    /** The rows of one report, independent of the file format. */
    public static final class Report {
        private final String title;
        private final List<String> headers;
        private final float[] widths;
        private final List<List<Object>> rows;

        private Report(String title, List<String> headers, float[] widths, List<List<Object>> rows) {
            this.title = title;
            this.headers = headers;
            this.widths = widths;
            this.rows = rows;
        }

        public int size() {
            return rows.size();
        }
    }

    public Report employeeReport(List<Employee> employees, boolean includeSalary) {
        if (includeSalary) {
            return new Report("Employee Report",
                    List.of("Employee ID", "Name", "Designation", "Salary", "Department", "Phone", "Email", "Status", "Joining Date"),
                    new float[]{8, 14, 12, 9, 15, 10, 18, 8, 10},
                    employees.stream().map(e -> Arrays.<Object>asList(e.getEmployeeId(), e.getEmployeeName(), e.getDesignation(),
                            money(e.getSalary()), e.getDepartment(), e.getPhoneNumber(), e.getEmail(), e.getStatus(),
                            e.getJoiningDate())).collect(Collectors.toList()));
        }
        return new Report("Employee Report",
                List.of("Employee ID", "Name", "Designation", "Department", "Phone", "Email", "Status", "Joining Date"),
                new float[]{8, 15, 13, 16, 10, 20, 9, 10},
                employees.stream().map(e -> Arrays.<Object>asList(e.getEmployeeId(), e.getEmployeeName(), e.getDesignation(),
                        e.getDepartment(), e.getPhoneNumber(), e.getEmail(), e.getStatus(),
                        e.getJoiningDate())).collect(Collectors.toList()));
    }

    public Report departmentReport(List<Department> departments) {
        return new Report("Department Report",
                List.of("Department ID", "Name", "Head", "Total Employees", "Description"),
                new float[]{10, 20, 18, 12, 40},
                departments.stream().map(d -> Arrays.<Object>asList(d.getDepartmentId(), d.getDepartmentName(), d.getHead(),
                        d.getTotalEmployees(), d.getDescription())).collect(Collectors.toList()));
    }

    public Report attendanceReport(List<Attendance> attendance) {
        return new Report("Attendance Report",
                List.of("Attendance ID", "Employee ID", "Employee", "Date", "Status", "Remarks"),
                new float[]{11, 11, 20, 11, 11, 36},
                attendance.stream().map(a -> Arrays.<Object>asList(a.getAttendanceId(), a.getEmployeeId(), a.getEmployeeName(),
                        a.getDate(), a.getStatus(), a.getRemarks())).collect(Collectors.toList()));
    }

    /** UTF-8 with a byte order mark, which Excel needs to show names with accents correctly. */
    public Path writeCsv(Report report, Path target) throws IOException {
        StringBuilder text = new StringBuilder("\uFEFF");
        text.append(csvRow(report.headers));
        report.rows.forEach(row -> text.append(csvRow(row)));
        createParentDirectory(target);
        return Files.write(target, text.toString().getBytes(StandardCharsets.UTF_8));
    }

    public Path writePdf(Report report, Path target) throws IOException {
        createParentDirectory(target);
        try (PDDocument document = new PDDocument();
             InputStream fontFile = ExportService.class.getResourceAsStream(FONT)) {
            PDFont font = PDType0Font.load(document, fontFile);
            float[] widths = scaleToPage(report.widths);
            List<List<List<String>>> wrappedRows = new ArrayList<>();
            for (List<Object> row : report.rows) {
                wrappedRows.add(wrapRow(font, row, widths));
            }

            int next = 0;
            do {
                PDPage page = new PDPage(PAGE);
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    float y = PAGE.getHeight() - MARGIN;
                    if (next == 0) {
                        text(content, font, 16, MARGIN, y - 12, report.title);
                        text(content, font, FONT_SIZE, MARGIN, y - 28, "Generated "
                                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                                + "  |  " + report.size() + " record(s)");
                        y -= 40;
                    }
                    y = drawRow(content, font, wrapRow(font, new ArrayList<>(report.headers), widths), widths, y, true);
                    while (next < wrappedRows.size() && y - rowHeight(wrappedRows.get(next)) >= MARGIN + 14) {
                        y = drawRow(content, font, wrappedRows.get(next), widths, y, false);
                        next++;
                    }
                    text(content, font, FONT_SIZE, MARGIN, MARGIN - 8, "Page " + document.getNumberOfPages());
                }
            } while (next < wrappedRows.size());
            document.save(target.toFile());
        }
        return target;
    }

    private static float[] scaleToPage(float[] weights) {
        float total = 0;
        for (float weight : weights) {
            total += weight;
        }
        float[] widths = new float[weights.length];
        for (int index = 0; index < weights.length; index++) {
            widths[index] = weights[index] / total * (PAGE.getWidth() - 2 * MARGIN);
        }
        return widths;
    }

    private static float rowHeight(List<List<String>> cells) {
        return cells.stream().mapToInt(List::size).max().orElse(1) * LINE_HEIGHT + 2 * CELL_PADDING;
    }

    private static float drawRow(PDPageContentStream content, PDFont font, List<List<String>> cells,
                                 float[] widths, float top, boolean header) throws IOException {
        float height = rowHeight(cells);
        float bottom = top - height;
        if (header) {
            content.setNonStrokingColor(0.90f, 0.93f, 0.97f);
            content.addRect(MARGIN, bottom, PAGE.getWidth() - 2 * MARGIN, height);
            content.fill();
            content.setNonStrokingColor(0f, 0f, 0f);
        }
        float x = MARGIN;
        for (int column = 0; column < cells.size(); column++) {
            float y = top - CELL_PADDING - FONT_SIZE;
            for (String line : cells.get(column)) {
                text(content, font, FONT_SIZE, x + CELL_PADDING, y, line);
                y -= LINE_HEIGHT;
            }
            x += widths[column];
        }
        content.setStrokingColor(0.80f, 0.83f, 0.88f);
        content.moveTo(MARGIN, bottom);
        content.lineTo(PAGE.getWidth() - MARGIN, bottom);
        content.stroke();
        return bottom;
    }

    private static void text(PDPageContentStream content, PDFont font, float size, float x, float y, String value)
            throws IOException {
        content.beginText();
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(value);
        content.endText();
    }

    private static List<List<String>> wrapRow(PDFont font, List<Object> values, float[] widths) throws IOException {
        List<List<String>> cells = new ArrayList<>();
        for (int column = 0; column < values.size(); column++) {
            Object value = values.get(column);
            cells.add(wrap(font, value == null ? "" : String.valueOf(value), widths[column] - 2 * CELL_PADDING));
        }
        return cells;
    }

    /** Breaks at spaces, or inside a word that is wider than the column. */
    private static List<String> wrap(PDFont font, String value, float maxWidth) throws IOException {
        List<String> lines = new ArrayList<>();
        String rest = printable(font, value);
        while (rest.length() > 1 && width(font, rest) > maxWidth) {
            int end = rest.length() - 1;
            while (end > 1 && width(font, rest.substring(0, end)) > maxWidth) {
                end--;
            }
            int space = rest.lastIndexOf(' ', end);
            int cut = space > 0 ? space : end;
            lines.add(rest.substring(0, cut));
            rest = rest.substring(cut).trim();
        }
        lines.add(rest);
        return lines;
    }

    private static float width(PDFont font, String value) throws IOException {
        return font.getStringWidth(value) / 1000 * FONT_SIZE;
    }

    /** The PDF font covers Latin, Greek and Cyrillic. Characters it lacks are printed as "?". */
    private static String printable(PDFont font, String value) {
        StringBuilder result = new StringBuilder();
        value.replaceAll("\\s", " ").codePoints().forEach(codePoint -> {
            String character = new String(Character.toChars(codePoint));
            try {
                font.encode(character);
                result.append(character);
            } catch (IOException | IllegalArgumentException e) {
                result.append('?');
            }
        });
        return result.toString();
    }

    private static BigDecimal money(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
    }

    private static void createParentDirectory(Path target) throws IOException {
        if (target.toAbsolutePath().getParent() != null) {
            Files.createDirectories(target.toAbsolutePath().getParent());
        }
    }

    private static String csvRow(List<?> values) {
        return values.stream().map(ExportService::csvCell).collect(Collectors.joining(",", "", "\r\n"));
    }

    private static String csvCell(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        // A leading apostrophe stops spreadsheets from running typed-in text as a formula.
        if (!(value instanceof Number) && text.matches("(?s)[=+\\-@\\t\\r].*")) {
            text = "'" + text;
        }
        return '"' + text.replace("\"", "\"\"") + '"';
    }
}
