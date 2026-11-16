package com.traveldesk.app.ui.ai;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.traveldesk.app.domain.model.AISuggestion;
import com.traveldesk.app.domain.model.Client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable UI state model for AIAssistantActivity.
 * Fulfills Section 4.5 (AI-01 to AI-10) and Section 10.
 */
public class AIAssistantUiState {

    private final boolean isLoading;
    private final boolean isQueryingAi;
    private final boolean isTimedOut;
    private final Client client;
    private final List<String> pastDestinations;
    private final String budget;
    private final String season;
    private final int durationDays;
    private final int travelers;
    private final List<AISuggestion> suggestions;
    private final Set<String> savedSuggestionKeys;
    private final String errorMessage;
    private final String successMessage;

    public AIAssistantUiState(boolean isLoading,
                              boolean isQueryingAi,
                              boolean isTimedOut,
                              @Nullable Client client,
                              @Nullable List<String> pastDestinations,
                              @NonNull String budget,
                              @NonNull String season,
                              int durationDays,
                              int travelers,
                              @Nullable List<AISuggestion> suggestions,
                              @Nullable Set<String> savedSuggestionKeys,
                              @Nullable String errorMessage,
                              @Nullable String successMessage) {
        this.isLoading = isLoading;
        this.isQueryingAi = isQueryingAi;
        this.isTimedOut = isTimedOut;
        this.client = client;
        this.pastDestinations = pastDestinations != null ? Collections.unmodifiableList(new ArrayList<>(pastDestinations)) : Collections.emptyList();
        this.budget = Objects.requireNonNull(budget, "budget cannot be null");
        this.season = Objects.requireNonNull(season, "season cannot be null");
        this.durationDays = durationDays;
        this.travelers = travelers;
        this.suggestions = suggestions != null ? Collections.unmodifiableList(new ArrayList<>(suggestions)) : Collections.emptyList();
        this.savedSuggestionKeys = savedSuggestionKeys != null ? Collections.unmodifiableSet(new HashSet<>(savedSuggestionKeys)) : Collections.emptySet();
        this.errorMessage = errorMessage;
        this.successMessage = successMessage;
    }

    public static AIAssistantUiState initial() {
        return new AIAssistantUiState(
                false,
                false,
                false,
                null,
                Collections.emptyList(),
                "4000",
                "winter",
                7,
                2,
                Collections.emptyList(),
                Collections.emptySet(),
                null,
                null
        );
    }

    public boolean isLoading() {
        return isLoading;
    }

    public boolean isQueryingAi() {
        return isQueryingAi;
    }

    public boolean isTimedOut() {
        return isTimedOut;
    }

    @Nullable
    public Client getClient() {
        return client;
    }

    @NonNull
    public List<String> getPastDestinations() {
        return pastDestinations;
    }

    @NonNull
    public String getBudget() {
        return budget;
    }

    @NonNull
    public String getSeason() {
        return season;
    }

    public int getDurationDays() {
        return durationDays;
    }

    public int getTravelers() {
        return travelers;
    }

    @NonNull
    public List<AISuggestion> getSuggestions() {
        return suggestions;
    }

    @NonNull
    public Set<String> getSavedSuggestionKeys() {
        return savedSuggestionKeys;
    }

    public boolean isSuggestionSaved(@NonNull AISuggestion suggestion) {
        if (suggestion.getId() != null && savedSuggestionKeys.contains(suggestion.getId())) {
            return true;
        }
        String key = suggestion.getCity() + "_" + suggestion.getCountry();
        return savedSuggestionKeys.contains(key);
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    @Nullable
    public String getSuccessMessage() {
        return successMessage;
    }

    /**
     * Helper to format currency numbers without excessive trailing zeros.
     */
    @NonNull
    public static String formatCurrencyNumber(@Nullable java.math.BigDecimal amount) {
        if (amount == null) {
            return "0";
        }
        java.text.DecimalFormatSymbols symbols = new java.text.DecimalFormatSymbols(java.util.Locale.US);
        symbols.setGroupingSeparator(',');
        java.text.DecimalFormat df = new java.text.DecimalFormat("#,##0", symbols);
        return df.format(amount);
    }
}
