package com.traveldesk.app.domain.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Domain wrapper model combining Trip with calculated financial and schedule details:
 * - remainingBalance (BR-02)
 * - isLate (BR-05)
 * - installmentCount (PAY-06)
 * Pure Java with zero Android/Firebase dependencies.
 */
public class TripWithDetails implements Serializable {

    private Trip trip;
    private BigDecimal remainingBalance;
    private boolean isLate;
    private int installmentCount;

    /**
     * Default constructor required for reflection / serialization.
     */
    public TripWithDetails() {
    }

    /**
     * Full constructor.
     *
     * @param trip The trip domain model.
     * @param remainingBalance Calculated remaining balance in TND.
     * @param isLate Runtime late flag.
     * @param installmentCount Total number of payment installments logged.
     */
    public TripWithDetails(Trip trip, BigDecimal remainingBalance, boolean isLate, int installmentCount) {
        this.trip = trip;
        this.remainingBalance = remainingBalance;
        this.isLate = isLate;
        this.installmentCount = installmentCount;
    }

    public Trip getTrip() {
        return trip;
    }

    public void setTrip(Trip trip) {
        this.trip = trip;
    }

    public BigDecimal getRemainingBalance() {
        return remainingBalance;
    }

    public void setRemainingBalance(BigDecimal remainingBalance) {
        this.remainingBalance = remainingBalance;
    }

    public boolean isLate() {
        return isLate;
    }

    public void setLate(boolean late) {
        isLate = late;
    }

    public int getInstallmentCount() {
        return installmentCount;
    }

    public void setInstallmentCount(int installmentCount) {
        this.installmentCount = installmentCount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TripWithDetails that = (TripWithDetails) o;
        return isLate == that.isLate &&
                installmentCount == that.installmentCount &&
                Objects.equals(trip, that.trip) &&
                Objects.equals(remainingBalance, that.remainingBalance);
    }

    @Override
    public int hashCode() {
        return Objects.hash(trip, remainingBalance, isLate, installmentCount);
    }

    @Override
    public String toString() {
        return "TripWithDetails{" +
                "trip=" + trip +
                ", remainingBalance=" + remainingBalance +
                ", isLate=" + isLate +
                ", installmentCount=" + installmentCount +
                '}';
    }
}
