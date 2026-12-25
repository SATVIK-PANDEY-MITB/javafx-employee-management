package com.ems.service;

import com.ems.model.Attendance;
import com.ems.model.Department;
import com.ems.model.Employee;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportServiceTest {
    private final ExportService exports = new ExportService();
    private final Employee zoe = new Employee(1001, "Zoë \"Zee\" Rao", "Analyst", 45000.5, "Finance",
            "2025550100", "zoe@example.com", "Active", "2024-01-01");

    @TempDir
    Path folder;

    @Test
    void writesEmployeeCsv() throws IOException {
        Path file = exports.writeCsv(exports.employeeReport(List.of(zoe), true), folder.resolve("new/folder/e.csv"));
        assertEquals("\uFEFF\"Employee ID\",\"Name\",\"Designation\",\"Salary\",\"Department\",\"Phone\",\"Email\",\"Status\",\"Joining Date\"\r\n"
                + "\"1001\",\"Zoë \"\"Zee\"\" Rao\",\"Analyst\",\"45000.50\",\"Finance\",\"2025550100\",\"zoe@example.com\",\"Active\",\"2024-01-01\"\r\n",
                Files.readString(file));
    }

    @Test
    void leavesOutSalariesWhenAsked() throws IOException {
        Path csv = exports.writeCsv(exports.employeeReport(List.of(zoe), false), folder.resolve("e.csv"));
        assertFalse(Files.readString(csv).contains("45000"));
        assertFalse(Files.readString(csv).contains("Salary"));
    }

    @Test
    void typedTextCannotBecomeASpreadsheetFormula() throws IOException {
        Attendance record = new Attendance(2001, 1001, "Asha Rao", "2024-02-01", "Present", "=1+1");
        String csv = Files.readString(exports.writeCsv(exports.attendanceReport(List.of(record)), folder.resolve("a.csv")));
        assertTrue(csv.contains("\"'=1+1\""));
    }

    @Test
    void writesEveryRowToPdfAcrossPages() throws IOException {
        List<Attendance> records = IntStream.rangeClosed(1, 120)
                .mapToObj(n -> new Attendance(2000 + n, 1001, "Zoë Rao", "2024-02-01", "Present", "note-" + n))
                .collect(Collectors.toList());
        Path file = exports.writePdf(exports.attendanceReport(records), folder.resolve("a.pdf"));
        try (PDDocument document = PDDocument.load(file.toFile())) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(document.getNumberOfPages() > 1);
            assertTrue(text.contains("Zoë Rao"), "accented letters are kept");
            for (int n = 1; n <= 120; n++) {
                assertTrue(text.contains(String.valueOf(2000 + n)), "record " + n);
            }
        }
    }

    @Test
    void pdfWrapsLongTextAndReplacesUnsupportedCharacters() throws IOException {
        Department department = new Department(101, "वित्त", "", 0, "word ".repeat(150) + "x".repeat(300));
        Path file = exports.writePdf(exports.departmentReport(List.of(department)), folder.resolve("d.pdf"));
        try (PDDocument document = PDDocument.load(file.toFile())) {
            assertTrue(new PDFTextStripper().getText(document).contains("?"));
        }
    }
}
