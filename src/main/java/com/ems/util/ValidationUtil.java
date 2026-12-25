package com.ems.util;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Utility class for input validation
 */
public class ValidationUtil {

    private ValidationUtil() {
    }

    /**
     * Letters from any language, with spaces, apostrophes, hyphens and full stops between them
     */
    public static boolean isValidName(String name) {
        return name != null && name.trim().matches("\\p{L}[\\p{L}\\p{M}\\s.'’-]*");
    }

    /**
     * Validate if email is valid
     */
    public static boolean isValidEmail(String email) {
        return email != null && email.matches("[A-Za-z0-9+_%-]+(\\.[A-Za-z0-9+_%-]+)*@([A-Za-z0-9-]+\\.)+[A-Za-z]{2,}");
    }

    /**
     * Validate if phone number is valid
     */
    public static boolean isValidPhone(String phone) {
        return phone != null && phone.matches("[0-9]{10}");
    }

    /**
     * A positive amount with up to 10 digits and 2 decimal places
     */
    public static boolean isValidSalary(String salary) {
        return salary != null && salary.trim().matches("[0-9]{1,10}(\\.[0-9]{1,2})?")
                && Double.parseDouble(salary.trim()) > 0;
    }

    /**
     * Validate if employee ID is valid
     */
    public static boolean isValidId(String id) {
        try {
            int empId = Integer.parseInt(id);
            return empId > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Validate that the text is a real calendar date in YYYY-MM-DD format
     */
    public static boolean isValidDate(String date) {
        if (date == null || !date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            return false;
        }
        try {
            LocalDate.parse(date);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    /**
     * Check if string is empty or null
     */
    public static boolean isEmpty(String str) {
        return str == null || str.trim().isEmpty();
    }
}
