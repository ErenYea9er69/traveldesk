package com.traveldesk.app.domain.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Domain request model encapsulating AI destination query parameters.
 * Pure Java with zero Android/Firebase dependencies.
 * Enforces parameter constraints per Section 4.5 (AI-01) and Section 10.
 */
public class AIQueryRequest implements Serializable {

    public static final Set<String> VALID_SEASONS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("spring", "summer", "autumn", "winter"))
    );

    public static final int MIN_DURATION_DAYS = 1;
    public static final int MAX_DURATION_DAYS = 30;
    public static final int MIN_TRAVELERS = 1;
    public static final int MAX_TRAVELERS = 10;

    private String clientId;
    private BigDecimal budget;
    private String season;
    private int durationDays;
    private int travelers;
    private List<String> tastes;
    private List<String> pastDestinations;

    /**
     * Default constructor for serialization.
     */
    public AIQueryRequest() {
        this.tastes = new ArrayList<>();
        this.pastDestinations = new ArrayList<>();
    }

    /**
     * Full constructor with automatic validation.
     */
    public AIQueryRequest(String clientId, BigDecimal budget, String season,
                          int durationDays, int travelers,
                          List<String> tastes, List<String> pastDestinations) {
        this.clientId = clientId;
        this.budget = budget;
        this.season = season;
        this.durationDays = durationDays;
        this.travelers = travelers;
        this.tastes = tastes != null ? new ArrayList<>(tastes) : new ArrayList<>();
        this.pastDestinations = pastDestinations != null ? new ArrayList<>(pastDestinations) : new ArrayList<>();
        validate();
    }

    /**
     * Validates all required constraints (AI-01).
     * Throws IllegalArgumentException on invalid parameter.
     */
    public void validate() {
        if (clientId == null || clientId.trim().isEmpty()) {
            throw new IllegalArgumentException("Client ID is required and cannot be empty.");
        }
        if (budget == null || budget.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Budget must be greater than 0 TND.");
        }
        if (season == null || !VALID_SEASONS.contains(season.trim().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Season must be one of: spring, summer, autumn, winter. Received: " + season);
        }
        if (durationDays < MIN_DURATION_DAYS || durationDays > MAX_DURATION_DAYS) {
            throw new IllegalArgumentException("Duration must be between " + MIN_DURATION_DAYS + " and " + MAX_DURATION_DAYS + " days.");
        }
        if (travelers < MIN_TRAVELERS || travelers > MAX_TRAVELERS) {
            throw new IllegalArgumentException("Travelers must be between " + MIN_TRAVELERS + " and " + MAX_TRAVELERS + " persons.");
        }
    }

    // Getters and Setters

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public BigDecimal getBudget() {
        return budget;
    }

    public void setBudget(BigDecimal budget) {
        this.budget = budget;
    }

    public String getSeason() {
        return season;
    }

    public void setSeason(String season) {
        this.season = season;
    }

    public int getDurationDays() {
        return durationDays;
    }

    public void setDurationDays(int durationDays) {
        this.durationDays = durationDays;
    }

    public int getTravelers() {
        return travelers;
    }

    public void setTravelers(int travelers) {
        this.travelers = travelers;
    }

    public List<String> getTastes() {
        return tastes != null ? Collections.unmodifiableList(tastes) : Collections.emptyList();
    }

    public void setTastes(List<String> tastes) {
        this.tastes = tastes != null ? new ArrayList<>(tastes) : new ArrayList<>();
    }

    public List<String> getPastDestinations() {
        return pastDestinations != null ? Collections.unmodifiableList(pastDestinations) : Collections.emptyList();
    }

    public void setPastDestinations(List<String> pastDestinations) {
        this.pastDestinations = pastDestinations != null ? new ArrayList<>(pastDestinations) : new ArrayList<>();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AIQueryRequest that = (AIQueryRequest) o;
        return durationDays == that.durationDays &&
                travelers == that.travelers &&
                Objects.equals(clientId, that.clientId) &&
                Objects.equals(budget, that.budget) &&
                Objects.equals(season, that.season) &&
                Objects.equals(tastes, that.tastes) &&
                Objects.equals(pastDestinations, that.pastDestinations);
    }

    @Override
    public int hashCode() {
        return Objects.hash(clientId, budget, season, durationDays, travelers, tastes, pastDestinations);
    }

    @Override
    public String toString() {
        return "AIQueryRequest{" +
                "clientId='" + clientId + '\'' +
                ", budget=" + budget +
                ", season='" + season + '\'' +
                ", durationDays=" + durationDays +
                ", travelers=" + travelers +
                ", tastes=" + tastes +
                ", pastDestinations=" + pastDestinations +
                '}';
    }

    /**
     * Fluent Builder for AIQueryRequest.
     */
    public static class Builder {
        private String clientId;
        private BigDecimal budget;
        private String season;
        private int durationDays = 7;
        private int travelers = 1;
        private List<String> tastes = new ArrayList<>();
        private List<String> pastDestinations = new ArrayList<>();

        public Builder clientId(String clientId) {
            this.clientId = clientId;
            return this;
        }

        public Builder budget(BigDecimal budget) {
            this.budget = budget;
            return this;
        }

        public Builder budget(double budget) {
            this.budget = BigDecimal.valueOf(budget);
            return this;
        }

        public Builder season(String season) {
            this.season = season;
            return this;
        }

        public Builder durationDays(int durationDays) {
            this.durationDays = durationDays;
            return this;
        }

        public Builder travelers(int travelers) {
            this.travelers = travelers;
            return this;
        }

        public Builder tastes(List<String> tastes) {
            this.tastes = tastes != null ? new ArrayList<>(tastes) : new ArrayList<>();
            return this;
        }

        public Builder pastDestinations(List<String> pastDestinations) {
            this.pastDestinations = pastDestinations != null ? new ArrayList<>(pastDestinations) : new ArrayList<>();
            return this;
        }

        public AIQueryRequest build() {
            return new AIQueryRequest(clientId, budget, season, durationDays, travelers, tastes, pastDestinations);
        }
    }
}
