package com.traveldesk.app.ui.client;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * Utility class for generating avatar initials from user and client names.
 */
public final class AvatarHelper {

    private AvatarHelper() {
        // Prevent instantiation
    }

    @NonNull
    public static String getInitials(@Nullable String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "??";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            String single = parts[0];
            return single.length() >= 2
                    ? single.substring(0, 2).toUpperCase(Locale.ROOT)
                    : single.toUpperCase(Locale.ROOT);
        }
        String first = parts[0];
        String last = parts[parts.length - 1];
        String initial1 = !first.isEmpty() ? first.substring(0, 1) : "";
        String initial2 = !last.isEmpty() ? last.substring(0, 1) : "";
        return (initial1 + initial2).toUpperCase(Locale.ROOT);
    }
}
