package com.traveldesk.app.data.repository;

import com.traveldesk.app.domain.model.Client;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pure Java validation and formatting utility for Client entities.
 * Zero Android framework dependencies to ensure deterministic JVM test execution.
 */
public final class ClientValidator {

    public static final String ERROR_CLIENT_REQUIRED = "Client cannot be null.";
    public static final String ERROR_NAME_REQUIRED = "Full name is required.";
    public static final String ERROR_PHONE_REQUIRED = "Phone number is required.";
    public static final String ERROR_PHONE_INVALID = "Invalid phone number format.";
    public static final String ERROR_EMAIL_INVALID = "Invalid email format.";
    public static final String ERROR_PASSPORT_INVALID = "Invalid passport number format.";
    public static final String ERROR_TASTES_INVALID = "Invalid tastes specified.";

    /**
     * Allowed taste categories per CLI-02.
     */
    public static final Set<String> ALLOWED_TASTES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "beach", "culture", "adventure", "nature", "shopping", "relaxation"
    )));

    /**
     * Phone regex per CLI-03: exactly 8 digits OR leading '+' followed by 8 to 15 digits.
     */
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "^([0-9]{8}|\\+[0-9]{8,15})$"
    );

    /**
     * RFC 5322 compatible email pattern per CLI-03.
     */
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@(?:[A-Za-z0-9-]+\\.)+[A-Za-z]{2,}$"
    );

    /**
     * Passport regex per CLI-03: 6 to 9 letters and digits.
     */
    private static final Pattern PASSPORT_PATTERN = Pattern.compile(
            "^[A-Za-z0-9]{6,9}$"
    );

    private ClientValidator() {
        // Utility class
    }

    /**
     * Validates phone number per CLI-03.
     * Phone is required and must be either exactly 8 digits or international format
     * with leading '+' followed by 8 to 15 digits.
     *
     * @param phone Phone string to validate.
     * @return true if valid, false otherwise.
     */
    public static boolean isValidPhone(String phone) {
        if (phone == null) {
            return false;
        }
        String trimmed = phone.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        return PHONE_PATTERN.matcher(trimmed).matches();
    }

    /**
     * Validates email per CLI-03.
     * Email is optional: null or empty is valid; if non-empty, must match standard format.
     *
     * @param email Email string to validate.
     * @return true if valid (or empty/null), false if non-empty but invalid format.
     */
    public static boolean isValidEmail(String email) {
        if (email == null) {
            return true;
        }
        String trimmed = email.trim();
        if (trimmed.isEmpty()) {
            return true;
        }
        return EMAIL_PATTERN.matcher(trimmed).matches();
    }

    /**
     * Validates passport number per CLI-03.
     * Passport is optional: null or empty is valid; if non-empty, must be 6 to 9 alphanumeric chars.
     *
     * @param passport Passport string to validate.
     * @return true if valid (or empty/null), false if non-empty but invalid format.
     */
    public static boolean isValidPassport(String passport) {
        if (passport == null) {
            return true;
        }
        String trimmed = passport.trim();
        if (trimmed.isEmpty()) {
            return true;
        }
        return PASSPORT_PATTERN.matcher(trimmed).matches();
    }

    /**
     * Validates client tastes per CLI-02.
     * Tastes is optional: null or empty list is valid. If populated, all elements must
     * belong to the allowed taste categories: beach, culture, adventure, nature, shopping, relaxation.
     *
     * @param tastes List of taste tags to validate.
     * @return true if all tags are allowed (or empty/null), false otherwise.
     */
    public static boolean areTastesValid(List<String> tastes) {
        if (tastes == null || tastes.isEmpty()) {
            return true;
        }
        for (String taste : tastes) {
            if (taste == null) {
                return false;
            }
            String normalized = taste.trim().toLowerCase(Locale.ROOT);
            if (!ALLOWED_TASTES.contains(normalized)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Validates complete Client entity against CLI-01, CLI-02, and CLI-03 constraints.
     *
     * @param client Client to validate.
     * @return null if valid, or a specific error message describing the violation.
     */
    public static String validateClient(Client client) {
        if (client == null) {
            return ERROR_CLIENT_REQUIRED;
        }
        if (client.getFullName() == null || client.getFullName().trim().isEmpty()) {
            return ERROR_NAME_REQUIRED;
        }
        if (client.getPhone() == null || client.getPhone().trim().isEmpty()) {
            return ERROR_PHONE_REQUIRED;
        }
        if (!isValidPhone(client.getPhone())) {
            return ERROR_PHONE_INVALID;
        }
        if (!isValidEmail(client.getEmail())) {
            return ERROR_EMAIL_INVALID;
        }
        if (!isValidPassport(client.getPassportNumber())) {
            return ERROR_PASSPORT_INVALID;
        }
        if (!areTastesValid(client.getTastes())) {
            return ERROR_TASTES_INVALID;
        }
        return null;
    }

    /**
     * Masks passport number per CLI-09: masks all characters except the last 3 with bullets (•).
     *
     * @param passportNumber Raw passport number string.
     * @return Masked passport string (e.g., "••••••789"), or original if <= 3 chars, or null if null.
     */
    public static String maskPassport(String passportNumber) {
        if (passportNumber == null) {
            return null;
        }
        String trimmed = passportNumber.trim();
        if (trimmed.length() <= 3) {
            return trimmed;
        }
        int maskLength = trimmed.length() - 3;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < maskLength; i++) {
            sb.append('\u2022');
        }
        sb.append(trimmed.substring(maskLength));
        return sb.toString();
    }
}
