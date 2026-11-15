package com.traveldesk.app.ui.client;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.traveldesk.app.domain.model.AISuggestion;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.TripWithDetails;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable UI State representing the comprehensive client file screen (CLI-08, CLI-09).
 */
public class ClientDetailsUiState implements Serializable {

    public static final String BULLET_MASK = "••••••";

    private final Client client;
    private final boolean isPassportRevealed;
    private final List<TripWithDetails> trips;
    private final List<AISuggestion> suggestions;
    private final int childTripsCount;
    private final int childPaymentsCount;
    private final boolean isDeleted;
    private final boolean isLoading;
    private final String errorMessage;

    public ClientDetailsUiState(@Nullable Client client,
                                boolean isPassportRevealed,
                                @Nullable List<TripWithDetails> trips,
                                @Nullable List<AISuggestion> suggestions,
                                int childTripsCount,
                                int childPaymentsCount,
                                boolean isDeleted,
                                boolean isLoading,
                                @Nullable String errorMessage) {
        this.client = client;
        this.isPassportRevealed = isPassportRevealed;
        this.trips = (trips != null) ? Collections.unmodifiableList(new ArrayList<>(trips)) : Collections.emptyList();
        this.suggestions = (suggestions != null) ? Collections.unmodifiableList(new ArrayList<>(suggestions)) : Collections.emptyList();
        this.childTripsCount = childTripsCount;
        this.childPaymentsCount = childPaymentsCount;
        this.isDeleted = isDeleted;
        this.isLoading = isLoading;
        this.errorMessage = errorMessage;
    }

    public static ClientDetailsUiState initial() {
        return new ClientDetailsUiState(null, false, null, null, 0, 0, false, false, null);
    }

    public static ClientDetailsUiState loading() {
        return new ClientDetailsUiState(null, false, null, null, 0, 0, false, true, null);
    }

    public static ClientDetailsUiState loadingWithExisting(@Nullable Client client,
                                                          boolean isPassportRevealed,
                                                          @Nullable List<TripWithDetails> trips,
                                                          @Nullable List<AISuggestion> suggestions,
                                                          int childTripsCount,
                                                          int childPaymentsCount) {
        return new ClientDetailsUiState(client, isPassportRevealed, trips, suggestions,
                childTripsCount, childPaymentsCount, false, true, null);
    }

    public static ClientDetailsUiState success(@Nullable Client client,
                                              @Nullable List<TripWithDetails> trips,
                                              @Nullable List<AISuggestion> suggestions,
                                              int childTripsCount,
                                              int childPaymentsCount,
                                              boolean isPassportRevealed) {
        return new ClientDetailsUiState(client, isPassportRevealed, trips, suggestions,
                childTripsCount, childPaymentsCount, false, false, null);
    }

    public static ClientDetailsUiState error(String errorMessage) {
        return new ClientDetailsUiState(null, false, null, null, 0, 0, false, false, errorMessage);
    }

    public static ClientDetailsUiState error(String errorMessage,
                                            @Nullable Client client,
                                            boolean isPassportRevealed,
                                            @Nullable List<TripWithDetails> trips,
                                            @Nullable List<AISuggestion> suggestions,
                                            int childTripsCount,
                                            int childPaymentsCount) {
        return new ClientDetailsUiState(client, isPassportRevealed, trips, suggestions,
                childTripsCount, childPaymentsCount, false, false, errorMessage);
    }

    public static ClientDetailsUiState deleted() {
        return new ClientDetailsUiState(null, false, null, null, 0, 0, true, false, null);
    }

    public ClientDetailsUiState withPassportRevealed(boolean revealed) {
        return new ClientDetailsUiState(client, revealed, trips, suggestions,
                childTripsCount, childPaymentsCount, isDeleted, isLoading, errorMessage);
    }

    /**
     * Formats passport number according to CLI-09 privacy masking rule.
     * Masked bullets (••••••789) showing only the last 3 digits, or fully revealed.
     *
     * @param rawPassport Unmasked raw passport number.
     * @param revealed Whether currently revealed.
     * @return Formatted string for UI display.
     */
    @NonNull
    public static String formatPassport(@Nullable String rawPassport, boolean revealed) {
        if (rawPassport == null || rawPassport.trim().isEmpty()) {
            return "—";
        }
        String trimmed = rawPassport.trim();
        if (revealed) {
            return trimmed;
        }
        if (trimmed.length() <= 3) {
            return BULLET_MASK + trimmed;
        }
        String lastThree = trimmed.substring(trimmed.length() - 3);
        return BULLET_MASK + lastThree;
    }

    @Nullable
    public Client getClient() {
        return client;
    }

    public boolean isPassportRevealed() {
        return isPassportRevealed;
    }

    @NonNull
    public List<TripWithDetails> getTrips() {
        return trips;
    }

    @NonNull
    public List<AISuggestion> getSuggestions() {
        return suggestions;
    }

    public int getChildTripsCount() {
        return childTripsCount;
    }

    public int getChildPaymentsCount() {
        return childPaymentsCount;
    }

    public boolean isDeleted() {
        return isDeleted;
    }

    public boolean isLoading() {
        return isLoading;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ClientDetailsUiState that = (ClientDetailsUiState) o;
        return isPassportRevealed == that.isPassportRevealed &&
                childTripsCount == that.childTripsCount &&
                childPaymentsCount == that.childPaymentsCount &&
                isDeleted == that.isDeleted &&
                isLoading == that.isLoading &&
                Objects.equals(client, that.client) &&
                Objects.equals(trips, that.trips) &&
                Objects.equals(suggestions, that.suggestions) &&
                Objects.equals(errorMessage, that.errorMessage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(client, isPassportRevealed, trips, suggestions,
                childTripsCount, childPaymentsCount, isDeleted, isLoading, errorMessage);
    }
}
