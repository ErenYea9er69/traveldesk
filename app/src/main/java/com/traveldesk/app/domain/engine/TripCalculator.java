package com.traveldesk.app.domain.engine;

import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.List;

/**
 * Pure Java business calculation engine for TravelDesk.
 * Encapsulates core financial and lifecycle business rules:
 * - BR-02: Remaining balance calculation
 * - BR-03 / PAY-03: Payment amount validation against remaining balance
 * - BR-04 / TRP-04: Trip lifecycle status evaluation (30% deposit rule & completion)
 * - BR-05: Late trip determination (departure <= now + 15 days & balance > 0)
 * - BR-06 / DSH-03: Late amount aggregation
 * - BR-09: TND currency precision using BigDecimal scale 3 (millimes)
 *
 * Zero Android or Firebase dependencies.
 */
public final class TripCalculator {

    public static final int SCALE = 3;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;
    public static final BigDecimal CONFIRMATION_THRESHOLD_RATIO = new BigDecimal("0.30");
    public static final long LATE_WINDOW_MS = 15L * 24 * 60 * 60 * 1000L; // 15 days in milliseconds

    private TripCalculator() {
        // Prevent instantiation
    }

    /**
     * BR-02 & BR-09: Calculates the remaining balance for a trip in TND.
     * remainingBalance = totalPrice - paidAmount.
     * Result is normalized to scale 3 (millimes).
     *
     * @param totalPrice total price of the trip (must not be null or negative)
     * @param paidAmount amount paid so far (must not be null or negative, and <= totalPrice)
     * @return remaining balance with scale 3
     * @throws IllegalArgumentException if inputs are null, negative, or paidAmount > totalPrice
     */
    public static BigDecimal calculateRemainingBalance(BigDecimal totalPrice, BigDecimal paidAmount) {
        if (totalPrice == null || paidAmount == null) {
            throw new IllegalArgumentException("Total price and paid amount cannot be null");
        }
        if (totalPrice.compareTo(BigDecimal.ZERO) < 0 || paidAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Total price and paid amount cannot be negative");
        }
        BigDecimal remaining = totalPrice.subtract(paidAmount).setScale(SCALE, ROUNDING_MODE);
        if (remaining.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Paid amount cannot exceed total price: remaining balance cannot be negative");
        }
        return remaining;
    }

    /**
     * BR-03 & PAY-03: Validates whether a payment amount is permissible.
     * Payment must be > 0 and <= remainingBalance.
     *
     * @param paymentAmount proposed installment amount
     * @param remainingBalance current remaining balance of the trip
     * @return true if payment is strictly > 0 and <= remainingBalance, false otherwise
     */
    public static boolean isPaymentAllowed(BigDecimal paymentAmount, BigDecimal remainingBalance) {
        if (paymentAmount == null || remainingBalance == null) {
            return false;
        }
        if (paymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        if (remainingBalance.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        return paymentAmount.compareTo(remainingBalance) <= 0;
    }

    /**
     * Checks whether the paid amount satisfies the 30% confirmation deposit rule (BR-04).
     */
    public static boolean isConfirmedThresholdMet(BigDecimal totalPrice, BigDecimal paidAmount) {
        if (totalPrice == null || paidAmount == null || totalPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        BigDecimal threshold = totalPrice.multiply(CONFIRMATION_THRESHOLD_RATIO).setScale(SCALE, ROUNDING_MODE);
        return paidAmount.compareTo(threshold) >= 0;
    }

    /**
     * BR-04 & TRP-04: Evaluates the lifecycle status of a trip.
     * - Returns COMPLETED once returnDate passes (returnDate.compareTo(currentDate) <= 0).
     * - Returns CONFIRMED when paidAmount >= 0.30 * totalPrice.
     * - Returns PENDING otherwise (initial state or when payments deleted below 30%).
     *
     * @param totalPrice total price of the trip
     * @param paidAmount total amount paid so far
     * @param returnDate scheduled return date of the trip
     * @param currentDate reference current date
     * @return evaluated TripStatus
     * @throws IllegalArgumentException if totalPrice or paidAmount is null or negative
     */
    public static TripStatus evaluateTripStatus(BigDecimal totalPrice, BigDecimal paidAmount,
                                                Date returnDate, Date currentDate) {
        if (totalPrice == null || paidAmount == null) {
            throw new IllegalArgumentException("Total price and paid amount cannot be null");
        }
        if (totalPrice.compareTo(BigDecimal.ZERO) < 0 || paidAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Total price and paid amount cannot be negative");
        }

        // BR-04: Becomes COMPLETED once returnDate passes
        if (returnDate != null && currentDate != null && returnDate.compareTo(currentDate) <= 0) {
            return TripStatus.COMPLETED;
        }

        // Zero price trips default to PENDING
        if (totalPrice.compareTo(BigDecimal.ZERO) == 0) {
            return TripStatus.PENDING;
        }

        // BR-04: Becomes CONFIRMED when paidAmount >= 0.30 * totalPrice
        BigDecimal requiredDeposit = totalPrice.multiply(CONFIRMATION_THRESHOLD_RATIO)
                .setScale(SCALE, ROUNDING_MODE);
        if (paidAmount.compareTo(requiredDeposit) >= 0) {
            return TripStatus.CONFIRMED;
        }

        return TripStatus.PENDING;
    }

    /**
     * BR-05: Determines if a trip is considered "late".
     * A trip is late if remainingBalance > 0 AND departure is within 15 days or already past.
     * Runtime computed only, never persisted.
     *
     * @param departureDate scheduled departure date
     * @param remainingBalance current remaining balance
     * @param currentDate reference current date
     * @return true if late, false otherwise
     */
    public static boolean isTripLate(Date departureDate, BigDecimal remainingBalance, Date currentDate) {
        if (departureDate == null || remainingBalance == null || currentDate == null) {
            return false;
        }
        if (remainingBalance.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        long thresholdTime = currentDate.getTime() + LATE_WINDOW_MS;
        return departureDate.getTime() <= thresholdTime;
    }

    /**
     * BR-06 & DSH-03: Computes the total late amount across all trips belonging to an agent.
     * Sums the remaining balances of all trips that satisfy isTripLate.
     *
     * @param trips list of trips
     * @param currentDate reference current date
     * @return sum of remaining balances of late trips, scale 3 (millimes)
     */
    public static BigDecimal calculateTotalLateAmount(List<Trip> trips, Date currentDate) {
        if (trips == null || trips.isEmpty() || currentDate == null) {
            return BigDecimal.ZERO.setScale(SCALE, ROUNDING_MODE);
        }

        BigDecimal totalLate = BigDecimal.ZERO.setScale(SCALE, ROUNDING_MODE);
        for (Trip trip : trips) {
            if (trip == null || trip.getTotalPrice() == null) {
                continue;
            }
            BigDecimal paid = trip.getPaidAmount() != null ? trip.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal remaining;
            try {
                remaining = calculateRemainingBalance(trip.getTotalPrice(), paid);
            } catch (IllegalArgumentException e) {
                continue;
            }

            if (isTripLate(trip.getDepartureDate(), remaining, currentDate)) {
                totalLate = totalLate.add(remaining);
            }
        }
        return totalLate.setScale(SCALE, ROUNDING_MODE);
    }
}
