package com.traveldesk.app.data.repository;

import java.util.regex.Pattern;

/**
 * Pure validation utility for authentication input fields.
 * Zero Android framework dependencies to ensure robust JVM unit testability.
 */
public final class AuthValidator {

    public static final String ERROR_FULL_NAME_REQUIRED = "Full name is required.";
    public static final String ERROR_EMAIL_REQUIRED = "Email is required.";
    public static final String ERROR_EMAIL_INVALID = "Invalid email address format.";
    public static final String ERROR_PASSWORD_REQUIRED = "Password is required.";
    public static final String ERROR_PASSWORD_TOO_SHORT = "Password must be at least 8 characters.";
    public static final String ERROR_CONFIRM_PASSWORD_REQUIRED = "Please confirm your password.";
    public static final String ERROR_PASSWORDS_DO_NOT_MATCH = "Passwords do not match.";

    private static final int MIN_PASSWORD_LENGTH = 8;

    /**
     * RFC 5322 compatible email regex pattern suitable for standard client-side validation.
     */
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@(?:[A-Za-z0-9-]+\\.)+[A-Za-z]{2,}$"
    );

    private AuthValidator() {
        // Utility class
    }

    /**
     * Checks if the given email string has a valid email address format.
     *
     * @param email Email string to validate.
     * @return true if valid and non-empty, false otherwise.
     */
    public static boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }
        String trimmed = email.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        return EMAIL_PATTERN.matcher(trimmed).matches();
    }

    /**
     * Enforces password length >= 8 characters.
     *
     * @param password Password string to validate.
     * @return true if non-null and length >= 8, false otherwise.
     */
    public static boolean isPasswordValid(String password) {
        return password != null && password.length() >= MIN_PASSWORD_LENGTH;
    }

    /**
     * Checks if two passwords match.
     *
     * @param password Main password.
     * @param confirmPassword Confirmation password.
     * @return true if both non-null and equal, false otherwise.
     */
    public static boolean doPasswordsMatch(String password, String confirmPassword) {
        if (password == null || confirmPassword == null) {
            return false;
        }
        return password.equals(confirmPassword);
    }

    /**
     * Validates input fields for agent registration.
     *
     * @param fullName Agent full name.
     * @param email Agent email address.
     * @param password Agent password.
     * @param confirmPassword Password confirmation.
     * @return null if valid, or a human-readable error message.
     */
    public static String validateRegistrationInput(String fullName, String email, String password, String confirmPassword) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return ERROR_FULL_NAME_REQUIRED;
        }
        if (email == null || email.trim().isEmpty()) {
            return ERROR_EMAIL_REQUIRED;
        }
        if (!isValidEmail(email)) {
            return ERROR_EMAIL_INVALID;
        }
        if (password == null || password.isEmpty()) {
            return ERROR_PASSWORD_REQUIRED;
        }
        if (!isPasswordValid(password)) {
            return ERROR_PASSWORD_TOO_SHORT;
        }
        if (confirmPassword == null || confirmPassword.isEmpty()) {
            return ERROR_CONFIRM_PASSWORD_REQUIRED;
        }
        if (!doPasswordsMatch(password, confirmPassword)) {
            return ERROR_PASSWORDS_DO_NOT_MATCH;
        }
        return null;
    }

    /**
     * Validates input fields for agent login.
     *
     * @param email Agent email address.
     * @param password Agent password.
     * @return null if valid, or a human-readable error message.
     */
    public static String validateLoginInput(String email, String password) {
        if (email == null || email.trim().isEmpty()) {
            return ERROR_EMAIL_REQUIRED;
        }
        if (!isValidEmail(email)) {
            return ERROR_EMAIL_INVALID;
        }
        if (password == null || password.isEmpty()) {
            return ERROR_PASSWORD_REQUIRED;
        }
        if (!isPasswordValid(password)) {
            return ERROR_PASSWORD_TOO_SHORT;
        }
        return null;
    }
}
