package com.traveldesk.app.ui.client;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * Utility class for generating avatar initials from user and client names,
 * and mapping client names to distinctive color palettes per prototype design.
 */
public final class AvatarHelper {

    private static final String[][] PALETTES = {
            {"#E8ECFF", "#2E47D1"}, // Blue
            {"#FDEBDD", "#A8470F"}, // Peach
            {"#DDF5EC", "#0B6B4D"}, // Mint
            {"#F3E8FF", "#6B2FB3"}, // Purple
            {"#FFF3CC", "#8A5A00"}  // Yellow
    };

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

    public static int getBackgroundColor(@Nullable String name) {
        int index = getPaletteIndex(name);
        return android.graphics.Color.parseColor(PALETTES[index][0]);
    }

    public static int getTextColor(@Nullable String name) {
        int index = getPaletteIndex(name);
        return android.graphics.Color.parseColor(PALETTES[index][1]);
    }

    private static int getPaletteIndex(@Nullable String name) {
        if (name == null || name.trim().isEmpty()) return 0;
        int hash = Math.abs(name.trim().hashCode());
        return hash % PALETTES.length;
    }
}
