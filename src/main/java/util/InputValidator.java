package util;

import exception.InvalidInputException;

import java.util.regex.Pattern;

/** Static helper methods that validate and normalise user input. Throws the UNCHECKED InvalidInputException. */
public final class InputValidator {

    private static final Pattern REG_PATTERN = Pattern.compile("^[A-Z]{2}[0-9]{1,2}[A-Z]{1,3}[0-9]{4}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[6-9][0-9]{9}$");
    private static final Pattern NAME_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z .'-]{1,49}$");
    private static final Pattern SLOT_PATTERN = Pattern.compile("^[A-Z][0-9]{1,3}$");

    private InputValidator() {
    }

    /** "pb 10-ab 1234" -> "PB10AB1234" (validated). */
    public static String normalizeRegNumber(String input) {
        if (input == null || input.isBlank()) {
            throw new InvalidInputException("Registration number cannot be empty.");
        }
        String reg = input.replaceAll("[\\s-]", "").toUpperCase();
        if (!REG_PATTERN.matcher(reg).matches()) {
            throw new InvalidInputException("Invalid registration number '" + input
                    + "'. Expected format like PB10AB1234.");
        }
        return reg;
    }

    public static String validateName(String input) {
        if (input == null || !NAME_PATTERN.matcher(input.trim()).matches()) {
            throw new InvalidInputException("Invalid name. Use 2-50 letters, spaces, dots or hyphens.");
        }
        return input.trim();
    }

    public static String validatePhone(String input) {
        if (input == null || !PHONE_PATTERN.matcher(input.trim()).matches()) {
            throw new InvalidInputException("Invalid contact number. Enter 10 digits starting with 6-9.");
        }
        return input.trim();
    }

    public static String normalizeSlotNumber(String input) {
        if (input == null || !SLOT_PATTERN.matcher(input.trim().toUpperCase()).matches()) {
            throw new InvalidInputException("Invalid slot number. Examples: B1, C3, U2.");
        }
        return input.trim().toUpperCase();
    }

    /** Parses an integer menu choice in the range [min, max]. */
    public static int parseMenuChoice(String input, int min, int max) {
        try {
            int value = Integer.parseInt(input.trim());
            if (value < min || value > max) {
                throw new InvalidInputException("Choice must be between " + min + " and " + max + ".");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new InvalidInputException("Please enter a number.");
        }
    }

    public static boolean isYes(String input) {
        return input != null && (input.trim().equalsIgnoreCase("y") || input.trim().equalsIgnoreCase("yes"));
    }
}
