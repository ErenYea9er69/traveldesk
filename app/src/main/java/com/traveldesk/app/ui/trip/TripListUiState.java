package com.traveldesk.app.ui.trip;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.traveldesk.app.domain.model.TripWithDetails;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable UI State for TripListActivity (All Trips directory with status filters).
 */
public class TripListUiState {

    public enum FilterType {
        ALL,
        LATE,
        PENDING,
        CONFIRMED
    }

    private final boolean isLoading;
    private final List<TripWithDetails> filteredTrips;
    private final FilterType selectedFilter;
    private final String searchQuery;
    private final int totalCount;
    private final int lateCount;
    private final int pendingCount;
    private final int confirmedCount;
    private final String errorMessage;

    public TripListUiState(boolean isLoading,
                           @Nullable List<TripWithDetails> filteredTrips,
                           @NonNull FilterType selectedFilter,
                           @Nullable String searchQuery,
                           int totalCount,
                           int lateCount,
                           int pendingCount,
                           int confirmedCount,
                           @Nullable String errorMessage) {
        this.isLoading = isLoading;
        this.filteredTrips = filteredTrips != null
                ? Collections.unmodifiableList(new ArrayList<>(filteredTrips))
                : Collections.emptyList();
        this.selectedFilter = selectedFilter;
        this.searchQuery = searchQuery != null ? searchQuery : "";
        this.totalCount = totalCount;
        this.lateCount = lateCount;
        this.pendingCount = pendingCount;
        this.confirmedCount = confirmedCount;
        this.errorMessage = errorMessage;
    }

    public static TripListUiState loading() {
        return new TripListUiState(true, null, FilterType.ALL, "", 0, 0, 0, 0, null);
    }

    public static TripListUiState success(@NonNull List<TripWithDetails> filteredTrips,
                                          @NonNull FilterType selectedFilter,
                                          @NonNull String searchQuery,
                                          int totalCount,
                                          int lateCount,
                                          int pendingCount,
                                          int confirmedCount) {
        return new TripListUiState(false, filteredTrips, selectedFilter, searchQuery,
                totalCount, lateCount, pendingCount, confirmedCount, null);
    }

    public static TripListUiState error(@NonNull String message) {
        return new TripListUiState(false, null, FilterType.ALL, "", 0, 0, 0, 0, message);
    }

    public boolean isLoading() {
        return isLoading;
    }

    @NonNull
    public List<TripWithDetails> getFilteredTrips() {
        return filteredTrips;
    }

    @NonNull
    public FilterType getSelectedFilter() {
        return selectedFilter;
    }

    @NonNull
    public String getSearchQuery() {
        return searchQuery;
    }

    public int getTotalCount() {
        return totalCount;
    }

    public int getLateCount() {
        return lateCount;
    }

    public int getPendingCount() {
        return pendingCount;
    }

    public int getConfirmedCount() {
        return confirmedCount;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }
}
