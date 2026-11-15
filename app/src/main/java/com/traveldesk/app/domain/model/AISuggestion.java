package com.traveldesk.app.domain.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.Objects;

/**
 * Domain model representing an AI-generated destination recommendation.
 * Pure Java with zero Android/Firebase dependencies.
 */
public class AISuggestion implements Serializable {

    private String id;
    private String agentId;
    private String clientId;
    private BigDecimal budget;
    private String season;
    private int durationDays;
    private int travelers;
    private String country;
    private String city;
    private String reason;
    private BigDecimal estimatedPrice;
    private String convertedTripId;
    private Date createdAt;

    /**
     * Default constructor required for reflection / serialization.
     */
    public AISuggestion() {
    }

    /**
     * Full constructor.
     */
    public AISuggestion(String id, String agentId, String clientId, BigDecimal budget,
                        String season, int durationDays, int travelers, String country,
                        String city, String reason, BigDecimal estimatedPrice,
                        String convertedTripId, Date createdAt) {
        this.id = id;
        this.agentId = agentId;
        this.clientId = clientId;
        this.budget = budget;
        this.season = season;
        this.durationDays = durationDays;
        this.travelers = travelers;
        this.country = country;
        this.city = city;
        this.reason = reason;
        this.estimatedPrice = estimatedPrice;
        this.convertedTripId = convertedTripId;
        this.createdAt = createdAt != null ? new Date(createdAt.getTime()) : null;
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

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

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public BigDecimal getEstimatedPrice() {
        return estimatedPrice;
    }

    public void setEstimatedPrice(BigDecimal estimatedPrice) {
        this.estimatedPrice = estimatedPrice;
    }

    public String getConvertedTripId() {
        return convertedTripId;
    }

    public void setConvertedTripId(String convertedTripId) {
        this.convertedTripId = convertedTripId;
    }

    public Date getCreatedAt() {
        return createdAt != null ? new Date(createdAt.getTime()) : null;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt != null ? new Date(createdAt.getTime()) : null;
    }

    public boolean isConverted() {
        return convertedTripId != null && !convertedTripId.trim().isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AISuggestion that = (AISuggestion) o;
        return Objects.equals(id, that.id) &&
                Objects.equals(agentId, that.agentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, agentId);
    }

    @Override
    public String toString() {
        return "AISuggestion{" +
                "id='" + id + '\'' +
                ", agentId='" + agentId + '\'' +
                ", clientId='" + clientId + '\'' +
                ", budget=" + budget +
                ", season='" + season + '\'' +
                ", durationDays=" + durationDays +
                ", travelers=" + travelers +
                ", country='" + country + '\'' +
                ", city='" + city + '\'' +
                ", reason='" + reason + '\'' +
                ", estimatedPrice=" + estimatedPrice +
                ", convertedTripId='" + convertedTripId + '\'' +
                ", createdAt=" + createdAt +
                '}';
    }
}
