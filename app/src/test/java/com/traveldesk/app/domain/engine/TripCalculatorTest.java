package com.traveldesk.app.domain.engine;

import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;

import org.junit.Before;
import org.junit.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Pure Java unit tests for TripCalculator.
 * Covers BR-02, BR-03, BR-04, BR-05, BR-06, BR-09 and acceptance criteria T-03, T-04, T-05.
 * Zero Android/Firebase dependencies.
 */
public class TripCalculatorTest {

    private Date now;
    private static final long ONE_DAY_MS = 24L * 60 * 60 * 1000L;

    @Before
    public void setUp() {
        now = new Date(1731697200000L); // Fixed reference date: 2024-11-15 19:00:00 UTC
    }

    // =========================================================================
    // BR-02 & BR-09: Remaining Balance and TND Precision (3 decimal places)
    // =========================================================================

    @Test
    public void testRemainingBalanceCalculation() {
        // Spec test: 3,000 TND - 1,000 TND = 2,000 TND
        BigDecimal totalPrice = new BigDecimal("3000.000");
        BigDecimal paidAmount = new BigDecimal("1000.000");
        BigDecimal expectedBalance = new BigDecimal("2000.000");

        BigDecimal balance = TripCalculator.calculateRemainingBalance(totalPrice, paidAmount);

        assertEquals(0, expectedBalance.compareTo(balance));
        assertEquals(3, balance.scale());
    }

    @Test
    public void testRemainingBalanceMillimesPrecision() {
        // Check 3 decimal places (millimes) precision: 1 TND = 1,000 millimes
        BigDecimal totalPrice = new BigDecimal("1500.550");
        BigDecimal paidAmount = new BigDecimal("500.225");
        BigDecimal expectedBalance = new BigDecimal("1000.325");

        BigDecimal balance = TripCalculator.calculateRemainingBalance(totalPrice, paidAmount);

        assertEquals(0, expectedBalance.compareTo(balance));
        assertEquals(3, balance.scale());
    }

    @Test
    public void testRemainingBalanceFullyPaid() {
        BigDecimal totalPrice = new BigDecimal("2500.000");
        BigDecimal paidAmount = new BigDecimal("2500.000");
        BigDecimal expectedBalance = new BigDecimal("0.000");

        BigDecimal balance = TripCalculator.calculateRemainingBalance(totalPrice, paidAmount);

        assertEquals(0, expectedBalance.compareTo(balance));
    }

    @Test
    public void testRemainingBalanceZeroPaid() {
        BigDecimal totalPrice = new BigDecimal("1200.000");
        BigDecimal paidAmount = BigDecimal.ZERO;
        BigDecimal expectedBalance = new BigDecimal("1200.000");

        BigDecimal balance = TripCalculator.calculateRemainingBalance(totalPrice, paidAmount);

        assertEquals(0, expectedBalance.compareTo(balance));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testRemainingBalanceThrowsWhenPaidExceedsTotal() {
        // Invariant: remaining balance must not be negative
        BigDecimal totalPrice = new BigDecimal("1000.000");
        BigDecimal paidAmount = new BigDecimal("1000.001");

        TripCalculator.calculateRemainingBalance(totalPrice, paidAmount);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testRemainingBalanceThrowsOnNullTotalPrice() {
        TripCalculator.calculateRemainingBalance(null, new BigDecimal("100.000"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testRemainingBalanceThrowsOnNullPaidAmount() {
        TripCalculator.calculateRemainingBalance(new BigDecimal("100.000"), null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testRemainingBalanceThrowsOnNegativeTotalPrice() {
        TripCalculator.calculateRemainingBalance(new BigDecimal("-100.000"), new BigDecimal("0.000"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testRemainingBalanceThrowsOnNegativePaidAmount() {
        TripCalculator.calculateRemainingBalance(new BigDecimal("100.000"), new BigDecimal("-10.000"));
    }

    // =========================================================================
    // BR-03 & PAY-03 (T-04): Payment Limit Validation
    // =========================================================================

    @Test
    public void testPaymentRefusedWhenExceedingBalance_T04() {
        // Acceptance Test T-04: Total 1,000, paid 400. Payment 700 rejected, remaining is 600.
        BigDecimal totalPrice = new BigDecimal("1000.000");
        BigDecimal paidAmount = new BigDecimal("400.000");
        BigDecimal remainingBalance = TripCalculator.calculateRemainingBalance(totalPrice, paidAmount);

        assertEquals(0, new BigDecimal("600.000").compareTo(remainingBalance));

        // Payment 700.000 > 600.000 -> must be refused
        boolean allowed = TripCalculator.isPaymentAllowed(new BigDecimal("700.000"), remainingBalance);
        assertFalse("Payment exceeding balance must be refused", allowed);

        // Boundary: 600.001 TND > 600.000 TND -> refused
        assertFalse("Payment 1 millime over balance must be refused",
                TripCalculator.isPaymentAllowed(new BigDecimal("600.001"), remainingBalance));

        // Exact match: 600.000 TND -> allowed
        assertTrue("Payment exactly equal to balance must be allowed",
                TripCalculator.isPaymentAllowed(new BigDecimal("600.000"), remainingBalance));

        // Under match: 599.999 TND -> allowed
        assertTrue("Payment under balance must be allowed",
                TripCalculator.isPaymentAllowed(new BigDecimal("599.999"), remainingBalance));
    }

    @Test
    public void testPaymentRefusedWhenZeroOrNegative() {
        BigDecimal remainingBalance = new BigDecimal("500.000");

        assertFalse("Zero payment must be refused",
                TripCalculator.isPaymentAllowed(BigDecimal.ZERO, remainingBalance));
        assertFalse("Zero payment with scale 3 must be refused",
                TripCalculator.isPaymentAllowed(new BigDecimal("0.000"), remainingBalance));
        assertFalse("Negative payment must be refused",
                TripCalculator.isPaymentAllowed(new BigDecimal("-50.000"), remainingBalance));
    }

    @Test
    public void testPaymentRefusedOnNullInputs() {
        assertFalse("Null payment must be refused",
                TripCalculator.isPaymentAllowed(null, new BigDecimal("100.000")));
        assertFalse("Null balance must be refused",
                TripCalculator.isPaymentAllowed(new BigDecimal("100.000"), null));
        assertFalse("Both null must be refused",
                TripCalculator.isPaymentAllowed(null, null));
    }

    @Test
    public void testPaymentRefusedWhenRemainingBalanceIsZero() {
        assertFalse("Payment must be refused when balance is zero",
                TripCalculator.isPaymentAllowed(new BigDecimal("10.000"), BigDecimal.ZERO));
    }

    // =========================================================================
    // BR-04 & TRP-04 (T-03): Trip Status Lifecycle & 30% Confirmation Rule
    // =========================================================================

    @Test
    public void testStatusConfirmedAtThirtyPercent_T03() {
        // Acceptance Test T-03:
        // A trip of 3,000 TND stays PENDING at 800 TND, and transitions to CONFIRMED at 900 TND (30%).
        BigDecimal totalPrice = new BigDecimal("3000.000");
        Date futureReturn = new Date(now.getTime() + 30 * ONE_DAY_MS);

        // 800 TND paid (26.67%) -> PENDING
        TripStatus status800 = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("800.000"), futureReturn, now);
        assertEquals(TripStatus.PENDING, status800);

        // 899.999 TND paid (just below 30%) -> PENDING
        TripStatus status899 = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("899.999"), futureReturn, now);
        assertEquals(TripStatus.PENDING, status899);

        // Exactly 900.000 TND paid (30.00%) -> CONFIRMED
        TripStatus status900 = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("900.000"), futureReturn, now);
        assertEquals(TripStatus.CONFIRMED, status900);

        // 900.001 TND paid (just above 30%) -> CONFIRMED
        TripStatus status900Plus = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("900.001"), futureReturn, now);
        assertEquals(TripStatus.CONFIRMED, status900Plus);

        // Fully paid -> CONFIRMED (when returnDate is still in future)
        TripStatus statusFull = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("3000.000"), futureReturn, now);
        assertEquals(TripStatus.CONFIRMED, statusFull);
    }

    @Test
    public void testStatusFloatingPointPrecisionEdgeCase() {
        // Review Focus 1:
        // A trip of 1,000.000 TND with paid amount of 299.999 TND must remain PENDING;
        // exactly 300.000 TND becomes CONFIRMED.
        BigDecimal totalPrice = new BigDecimal("1000.000");
        Date futureReturn = new Date(now.getTime() + 10 * ONE_DAY_MS);

        TripStatus statusPending = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("299.999"), futureReturn, now);
        assertEquals(TripStatus.PENDING, statusPending);

        TripStatus statusConfirmed = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("300.000"), futureReturn, now);
        assertEquals(TripStatus.CONFIRMED, statusConfirmed);
    }

    @Test
    public void testStatusRevertsToPendingWhenPaymentDeleted() {
        // BR-04: Reverts to PENDING if a payment deletion brings paidAmount < 0.30 * totalPrice
        BigDecimal totalPrice = new BigDecimal("3000.000");
        Date futureReturn = new Date(now.getTime() + 20 * ONE_DAY_MS);

        // Initial state: 1,000.000 TND paid -> CONFIRMED
        TripStatus initialStatus = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("1000.000"), futureReturn, now);
        assertEquals(TripStatus.CONFIRMED, initialStatus);

        // Payment of 300.000 deleted -> new paidAmount = 700.000 (< 900.000) -> reverts to PENDING
        BigDecimal updatedPaid = new BigDecimal("700.000");
        TripStatus revertedStatus = TripCalculator.evaluateTripStatus(
                totalPrice, updatedPaid, futureReturn, now);
        assertEquals(TripStatus.PENDING, revertedStatus);
    }

    @Test
    public void testStatusCompletedWhenReturnDatePassed() {
        // BR-04: Becomes COMPLETED once the returnDate passes (returnDate.compareTo(currentDate) <= 0)
        BigDecimal totalPrice = new BigDecimal("2000.000");
        BigDecimal paidAmount = new BigDecimal("1500.000");

        // Return date 1 day in the past
        Date pastReturn = new Date(now.getTime() - ONE_DAY_MS);
        TripStatus completedStatus = TripCalculator.evaluateTripStatus(
                totalPrice, paidAmount, pastReturn, now);
        assertEquals(TripStatus.COMPLETED, completedStatus);

        // Return date is right now (exact boundary returnDate <= currentDate)
        TripStatus exactReturnStatus = TripCalculator.evaluateTripStatus(
                totalPrice, paidAmount, now, now);
        assertEquals(TripStatus.COMPLETED, exactReturnStatus);

        // Even with partial payment below 30%, if returnDate has passed, trip is COMPLETED
        TripStatus underpaidPast = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("200.000"), pastReturn, now);
        assertEquals(TripStatus.COMPLETED, underpaidPast);
    }

    // =========================================================================
    // BR-05 (T-05): Late Trip Evaluation (15-day window)
    // =========================================================================

    @Test
    public void testLateTripEvaluation_T05() {
        // Acceptance Test T-05:
        // A trip is late if remainingBalance > 0 AND departure is within 15 days or already past.

        BigDecimal positiveBalance = new BigDecimal("500.000");
        BigDecimal zeroBalance = new BigDecimal("0.000");

        // Case 1: Departure in 10 days with balance 500 -> LATE (T-05)
        Date departureIn10Days = new Date(now.getTime() + 10 * ONE_DAY_MS);
        assertTrue("Departure in 10 days with balance must be late",
                TripCalculator.isTripLate(departureIn10Days, positiveBalance, now));

        // Case 2: Departure in 20 days with balance 500 -> NOT LATE (T-05)
        Date departureIn20Days = new Date(now.getTime() + 20 * ONE_DAY_MS);
        assertFalse("Departure in 20 days with balance must NOT be late",
                TripCalculator.isTripLate(departureIn20Days, positiveBalance, now));

        // Case 3: Departure in exactly 15 days (exact boundary) -> LATE
        Date departureIn15Days = new Date(now.getTime() + 15 * ONE_DAY_MS);
        assertTrue("Departure at exactly 15 days boundary must be late",
                TripCalculator.isTripLate(departureIn15Days, positiveBalance, now));

        // Case 4: Departure in 15 days + 1 millisecond -> NOT LATE
        Date departureOver15Days = new Date(now.getTime() + 15 * ONE_DAY_MS + 1L);
        assertFalse("Departure just over 15 days must NOT be late",
                TripCalculator.isTripLate(departureOver15Days, positiveBalance, now));

        // Case 5: Departure in the past (-2 days) with balance 500 -> LATE
        Date departureInPast = new Date(now.getTime() - 2 * ONE_DAY_MS);
        assertTrue("Departure in the past with remaining balance must be late",
                TripCalculator.isTripLate(departureInPast, positiveBalance, now));

        // Case 6: Departure in 5 days but remainingBalance == 0 -> NOT LATE (fully paid)
        Date departureIn5Days = new Date(now.getTime() + 5 * ONE_DAY_MS);
        assertFalse("Fully paid trip must NOT be late even if departing soon",
                TripCalculator.isTripLate(departureIn5Days, zeroBalance, now));

        // Case 7: Departure in the past but remainingBalance == 0 -> NOT LATE
        assertFalse("Fully paid trip must NOT be late even if in past",
                TripCalculator.isTripLate(departureInPast, zeroBalance, now));
    }

    @Test
    public void testLateTripNullHandling() {
        Date future = new Date(now.getTime() + 5 * ONE_DAY_MS);
        BigDecimal balance = new BigDecimal("300.000");

        assertFalse(TripCalculator.isTripLate(null, balance, now));
        assertFalse(TripCalculator.isTripLate(future, null, now));
        assertFalse(TripCalculator.isTripLate(future, balance, null));
    }

    // =========================================================================
    // BR-06 & DSH-03: Late Amount Aggregation
    // =========================================================================

    @Test
    public void testTotalLateAmountAggregation() {
        // BR-06: Sum of remaining balances of all late trips belonging to an agent.

        Trip tripLate1 = new Trip();
        tripLate1.setId("t1");
        tripLate1.setTotalPrice(new BigDecimal("2000.000"));
        tripLate1.setPaidAmount(new BigDecimal("500.000")); // remaining = 1500
        tripLate1.setDepartureDate(new Date(now.getTime() + 5 * ONE_DAY_MS)); // late (in 5 days)

        Trip tripNotLateFarFuture = new Trip();
        tripNotLateFarFuture.setId("t2");
        tripNotLateFarFuture.setTotalPrice(new BigDecimal("3000.000"));
        tripNotLateFarFuture.setPaidAmount(new BigDecimal("1000.000")); // remaining = 2000
        tripNotLateFarFuture.setDepartureDate(new Date(now.getTime() + 30 * ONE_DAY_MS)); // not late (in 30 days)

        Trip tripLatePast = new Trip();
        tripLatePast.setId("t3");
        tripLatePast.setTotalPrice(new BigDecimal("1000.000"));
        tripLatePast.setPaidAmount(new BigDecimal("200.000")); // remaining = 800
        tripLatePast.setDepartureDate(new Date(now.getTime() - 2 * ONE_DAY_MS)); // late (past departure)

        Trip tripPaidOffSoon = new Trip();
        tripPaidOffSoon.setId("t4");
        tripPaidOffSoon.setTotalPrice(new BigDecimal("1500.000"));
        tripPaidOffSoon.setPaidAmount(new BigDecimal("1500.000")); // remaining = 0
        tripPaidOffSoon.setDepartureDate(new Date(now.getTime() + 3 * ONE_DAY_MS)); // departing in 3 days but paid

        List<Trip> trips = Arrays.asList(tripLate1, tripNotLateFarFuture, tripLatePast, tripPaidOffSoon);

        // Expected late sum = 1500.000 + 800.000 = 2300.000 TND
        BigDecimal totalLate = TripCalculator.calculateTotalLateAmount(trips, now);

        assertEquals(0, new BigDecimal("2300.000").compareTo(totalLate));
        assertEquals(3, totalLate.scale());
    }

    @Test
    public void testTotalLateAmountWithEmptyOrNullList() {
        BigDecimal zero = new BigDecimal("0.000");

        assertEquals(0, zero.compareTo(TripCalculator.calculateTotalLateAmount(null, now)));
        assertEquals(0, zero.compareTo(TripCalculator.calculateTotalLateAmount(Collections.emptyList(), now)));
        assertEquals(0, zero.compareTo(TripCalculator.calculateTotalLateAmount(new ArrayList<>(), null)));
    }
}
