package com.traveldesk.app.domain.model;

/**
 * Trip lifecycle status: PENDING, CONFIRMED, or COMPLETED.
 * Pure Java enum with zero Android/Firebase dependencies.
 */
public enum TripStatus {
    PENDING("pending"),
    CONFIRMED("confirmed"),
    COMPLETED("completed");

    private final String value;

    TripStatus(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    /**
     * Parses a string representation (e.g. "pending", "confirmed", "completed") into TripStatus.
     * Case-insensitive.
     *
     * @param text string to parse
     * @return matching TripStatus, or null if text is null
     * @throws IllegalArgumentException if text does not match any TripStatus
     */
    public static TripStatus fromString(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        String normalized = text.trim();
        for (TripStatus status : TripStatus.values()) {
            if (status.value.equalsIgnoreCase(normalized) || status.name().equalsIgnoreCase(normalized)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown TripStatus: " + text);
    }

    @Override
    public String toString() {
        return value;
    }
}
