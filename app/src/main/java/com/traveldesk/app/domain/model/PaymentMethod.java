package com.traveldesk.app.domain.model;

/**
 * Payment method: CASH, CARD, or TRANSFER.
 * Pure Java enum with zero Android/Firebase dependencies.
 */
public enum PaymentMethod {
    CASH("cash"),
    CARD("card"),
    TRANSFER("transfer");

    private final String value;

    PaymentMethod(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    /**
     * Parses a string representation (e.g. "cash", "card", "transfer") into PaymentMethod.
     * Case-insensitive.
     *
     * @param text string to parse
     * @return matching PaymentMethod, or null if text is null
     * @throws IllegalArgumentException if text does not match any PaymentMethod
     */
    public static PaymentMethod fromString(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        String normalized = text.trim();
        for (PaymentMethod method : PaymentMethod.values()) {
            if (method.value.equalsIgnoreCase(normalized) || method.name().equalsIgnoreCase(normalized)) {
                return method;
            }
        }
        throw new IllegalArgumentException("Unknown PaymentMethod: " + text);
    }

    @Override
    public String toString() {
        return value;
    }
}
