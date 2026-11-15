package com.traveldesk.app.domain.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.Objects;

/**
 * Domain model representing a financial payment installment for a trip.
 * Pure Java with zero Android/Firebase dependencies.
 */
public class Payment implements Serializable {

    private String id;
    private String agentId;
    private String clientId;
    private String tripId;
    private BigDecimal amount;
    private Date date;
    private PaymentMethod method;
    private Date createdAt;

    /**
     * Default constructor required for reflection / serialization.
     */
    public Payment() {
        this.method = PaymentMethod.CASH;
        this.amount = BigDecimal.ZERO.setScale(3, java.math.RoundingMode.HALF_UP);
    }

    /**
     * Full constructor.
     */
    public Payment(String id, String agentId, String clientId, String tripId,
                   BigDecimal amount, Date date, PaymentMethod method, Date createdAt) {
        this.id = id;
        this.agentId = agentId;
        this.clientId = clientId;
        this.tripId = tripId;
        this.amount = amount;
        this.date = date != null ? new Date(date.getTime()) : null;
        this.method = method != null ? method : PaymentMethod.CASH;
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

    public String getTripId() {
        return tripId;
    }

    public void setTripId(String tripId) {
        this.tripId = tripId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public Date getDate() {
        return date != null ? new Date(date.getTime()) : null;
    }

    public void setDate(Date date) {
        this.date = date != null ? new Date(date.getTime()) : null;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public void setMethod(PaymentMethod method) {
        this.method = method;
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
        Payment payment = (Payment) o;
        return Objects.equals(id, payment.id) &&
                Objects.equals(agentId, payment.agentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, agentId);
    }

    @Override
    public String toString() {
        return "Payment{" +
                "id='" + id + '\'' +
                ", agentId='" + agentId + '\'' +
                ", clientId='" + clientId + '\'' +
                ", tripId='" + tripId + '\'' +
                ", amount=" + amount +
                ", date=" + date +
                ", method=" + method +
                ", createdAt=" + createdAt +
                '}';
    }
}
