package com.traveldesk.app.ui.dashboard;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.traveldesk.app.domain.model.TripWithDetails;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable UI state model for DashboardActivity.
 * Represents client count (DSH-01), upcoming departures (DSH-02),
 * late payments (DSH-03), 6-month revenue (EXT-01), and loading/error states.
 */
public final class DashboardUiState {

    private final int clientCount;
    private final int upcomingTripsCount;
    private final BigDecimal totalLateAmount;
    private final int lateTripsCount;
    private final List<TripWithDetails> upcomingDepartures;
    private final Map<String, BigDecimal> monthlyRevenue;
    private final BigDecimal totalRevenue;
    private final String agentName;
    private final String currentDateFormatted;
    private final boolean isLoading;
    private final String errorMessage;

    public DashboardUiState(int clientCount,
                            int upcomingTripsCount,
                            @Nullable BigDecimal totalLateAmount,
                            int lateTripsCount,
                            @Nullable List<TripWithDetails> upcomingDepartures,
                            @Nullable Map<String, BigDecimal> monthlyRevenue,
                            @Nullable BigDecimal totalRevenue,
                            @Nullable String agentName,
                            @Nullable String currentDateFormatted,
                            boolean isLoading,
                            @Nullable String errorMessage) {
        this.clientCount = clientCount;
        this.upcomingTripsCount = upcomingTripsCount;
        this.totalLateAmount = totalLateAmount != null ? totalLateAmount : BigDecimal.ZERO;
        this.lateTripsCount = lateTripsCount;
        this.upcomingDepartures = upcomingDepartures != null
                ? Collections.unmodifiableList(new ArrayList<>(upcomingDepartures))
                : Collections.emptyList();
        this.monthlyRevenue = monthlyRevenue != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(monthlyRevenue))
                : Collections.emptyMap();
        this.totalRevenue = totalRevenue != null ? totalRevenue : BigDecimal.ZERO;
        this.agentName = agentName;
        this.currentDateFormatted = currentDateFormatted;
        this.isLoading = isLoading;
        this.errorMessage = errorMessage;
    }

    public static DashboardUiState initial() {
        return new DashboardUiState(0, 0, BigDecimal.ZERO, 0,
                Collections.emptyList(), Collections.emptyMap(), BigDecimal.ZERO,
                null, null, false, null);
    }

    public static DashboardUiState loading(@Nullable String agentName, @Nullable String currentDateFormatted) {
        return new DashboardUiState(0, 0, BigDecimal.ZERO, 0,
                Collections.emptyList(), Collections.emptyMap(), BigDecimal.ZERO,
                agentName, currentDateFormatted, true, null);
    }

    public static DashboardUiState success(int clientCount,
                                           int upcomingTripsCount,
                                           @Nullable BigDecimal totalLateAmount,
                                           int lateTripsCount,
                                           @Nullable List<TripWithDetails> upcomingDepartures,
                                           @Nullable Map<String, BigDecimal> monthlyRevenue,
                                           @Nullable BigDecimal totalRevenue,
                                           @Nullable String agentName,
                                           @Nullable String currentDateFormatted) {
        return new DashboardUiState(clientCount, upcomingTripsCount, totalLateAmount, lateTripsCount,
                upcomingDepartures, monthlyRevenue, totalRevenue, agentName, currentDateFormatted, false, null);
    }

    public static DashboardUiState error(@NonNull String errorMessage,
                                         @Nullable String agentName,
                                         @Nullable String currentDateFormatted) {
        return new DashboardUiState(0, 0, BigDecimal.ZERO, 0,
                Collections.emptyList(), Collections.emptyMap(), BigDecimal.ZERO,
                agentName, currentDateFormatted, false, errorMessage);
    }

    public int getClientCount() {
        return clientCount;
    }

    public int getUpcomingTripsCount() {
        return upcomingTripsCount;
    }

    @NonNull
    public BigDecimal getTotalLateAmount() {
        return totalLateAmount;
    }

    public int getLateTripsCount() {
        return lateTripsCount;
    }

    @NonNull
    public List<TripWithDetails> getUpcomingDepartures() {
        return upcomingDepartures;
    }

    @NonNull
    public Map<String, BigDecimal> getMonthlyRevenue() {
        return monthlyRevenue;
    }

    @NonNull
    public BigDecimal getTotalRevenue() {
        return totalRevenue;
    }

    @Nullable
    public String getAgentName() {
        return agentName;
    }

    @NonNull
    public String getGreeting() {
        if (agentName != null && !agentName.trim().isEmpty()) {
            return "Hello, " + agentName.trim();
        }
        return "Hello, Agent";
    }

    @Nullable
    public String getCurrentDateFormatted() {
        return currentDateFormatted;
    }

    public boolean isLoading() {
        return isLoading;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    public boolean hasError() {
        return errorMessage != null && !errorMessage.trim().isEmpty();
    }

    public boolean hasLatePayments() {
        return totalLateAmount.compareTo(BigDecimal.ZERO) > 0;
    }

    public boolean hasUpcomingDepartures() {
        return !upcomingDepartures.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DashboardUiState that = (DashboardUiState) o;
        return clientCount == that.clientCount &&
                upcomingTripsCount == that.upcomingTripsCount &&
                lateTripsCount == that.lateTripsCount &&
                isLoading == that.isLoading &&
                Objects.equals(totalLateAmount, that.totalLateAmount) &&
                Objects.equals(upcomingDepartures, that.upcomingDepartures) &&
                Objects.equals(monthlyRevenue, that.monthlyRevenue) &&
                Objects.equals(totalRevenue, that.totalRevenue) &&
                Objects.equals(agentName, that.agentName) &&
                Objects.equals(currentDateFormatted, that.currentDateFormatted) &&
                Objects.equals(errorMessage, that.errorMessage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(clientCount, upcomingTripsCount, totalLateAmount, lateTripsCount,
                upcomingDepartures, monthlyRevenue, totalRevenue, agentName,
                currentDateFormatted, isLoading, errorMessage);
    }

    @Override
    public String toString() {
        return "DashboardUiState{" +
                "clientCount=" + clientCount +
                ", upcomingTripsCount=" + upcomingTripsCount +
                ", totalLateAmount=" + totalLateAmount +
                ", lateTripsCount=" + lateTripsCount +
                ", upcomingDeparturesSize=" + upcomingDepartures.size() +
                ", monthlyRevenueSize=" + monthlyRevenue.size() +
                ", totalRevenue=" + totalRevenue +
                ", agentName='" + agentName + '\'' +
                ", currentDateFormatted='" + currentDateFormatted + '\'' +
                ", isLoading=" + isLoading +
                ", errorMessage='" + errorMessage + '\'' +
                '}';
    }
}
