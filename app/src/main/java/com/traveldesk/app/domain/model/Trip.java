package com.traveldesk.app.domain.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.Objects;

/**
 * Domain model representing a booked trip.
 * Pure Java with zero Android/Firebase dependencies.
 */
public class Trip implements Serializable {

    private String id;
    private String agentId;
    private String clientId;
    private String country;
    private String city;
    private Date departureDate;
    private Date returnDate;
    private BigDecimal totalPrice;
    private BigDecimal paidAmount;
    private TripStatus status;
    private String sourceSuggestionId;
    private Date createdAt;

    /**
     * Default constructor required for reflection / serialization.
     */
    public Trip() {
        this.status = TripStatus.PENDING;
        this.paidAmount = BigDecimal.ZERO.setScale(3, java.math.RoundingMode.HALF_UP);
    }

    /**
     * Full constructor.
     */
    public Trip(String id, String agentId, String clientId, String country, String city,
                Date departureDate, Date returnDate, BigDecimal totalPrice, BigDecimal paidAmount,
                TripStatus status, String sourceSuggestionId, Date createdAt) {
        this.id = id;
        this.agentId = agentId;
        this.clientId = clientId;
        this.country = country;
        this.city = city;
        this.departureDate = departureDate != null ? new Date(departureDate.getTime()) : null;
        this.returnDate = returnDate != null ? new Date(returnDate.getTime()) : null;
        this.totalPrice = totalPrice;
        this.paidAmount = paidAmount;
        this.status = status != null ? status : TripStatus.PENDING;
        this.sourceSuggestionId = sourceSuggestionId;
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

    public Date getDepartureDate() {
        return departureDate != null ? new Date(departureDate.getTime()) : null;
    }

    public void setDepartureDate(Date departureDate) {
        this.departureDate = departureDate != null ? new Date(departureDate.getTime()) : null;
    }

    public Date getReturnDate() {
        return returnDate != null ? new Date(returnDate.getTime()) : null;
    }

    public void setReturnDate(Date returnDate) {
        this.returnDate = returnDate != null ? new Date(returnDate.getTime()) : null;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(BigDecimal totalPrice) {
        this.totalPrice = totalPrice;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public void setPaidAmount(BigDecimal paidAmount) {
        this.paidAmount = paidAmount;
    }

    public TripStatus getStatus() {
        return status;
    }

    public void setStatus(TripStatus status) {
        this.status = status;
    }

    public String getSourceSuggestionId() {
        return sourceSuggestionId;
    }

    public void setSourceSuggestionId(String sourceSuggestionId) {
        this.sourceSuggestionId = sourceSuggestionId;
    }

    public Date getCreatedAt() {
        return createdAt != null ? new Date(createdAt.getTime()) : null;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt != null ? new Date(createdAt.getTime()) : null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Trip trip = (Trip) o;
        return Objects.equals(id, trip.id) &&
                Objects.equals(agentId, trip.agentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, agentId);
    }

    @Override
    public String toString() {
        return "Trip{" +
                "id='" + id + '\'' +
                ", agentId='" + agentId + '\'' +
                ", clientId='" + clientId + '\'' +
                ", country='" + country + '\'' +
                ", city='" + city + '\'' +
                ", departureDate=" + departureDate +
                ", returnDate=" + returnDate +
                ", totalPrice=" + totalPrice +
                ", paidAmount=" + paidAmount +
                ", status=" + status +
                ", sourceSuggestionId='" + sourceSuggestionId + '\'' +
                ", createdAt=" + createdAt +
                '}';
    }
}
