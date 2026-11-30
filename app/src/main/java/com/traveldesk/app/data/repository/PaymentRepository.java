package com.traveldesk.app.data.repository;

import com.google.android.gms.tasks.Task;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.PaymentMethod;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Repository interface for financial payment installments.
 * Manages atomic transaction logging (PAY-05, BR-03, T-04),
 * atomic transaction deletion (PAY-07, BR-04),
 * history queries (PAY-06), and 6-month revenue aggregation (EXT-01).
 */
public interface PaymentRepository {

    /**
     * Executes an atomic Firestore transaction to log an installment (PAY-05).
     * Validates payment limit against remainingBalance inside transaction (BR-03, T-04),
     * creates the Payment document, updates Trip paidAmount, and transitions Trip status (BR-04, T-03).
     *
     * @param tripId Document ID of the trip being paid for.
     * @param amount Installment amount in TND (must be > 0 and <= remainingBalance).
     * @param method Payment method (CASH, CARD, or TRANSFER).
     * @param date Date of payment (defaults to today; must not be in the future per PAY-04).
     * @return Task containing the generated payment document ID.
     */
    Task<String> logPaymentTransaction(String tripId, BigDecimal amount, PaymentMethod method, Date date);

    /**
     * Client-attributed payment transaction assigning the installment to a specific traveler on the trip.
     */
    default Task<String> logPaymentTransaction(String tripId, String clientId, BigDecimal amount, PaymentMethod method, Date date) {
        return logPaymentTransaction(tripId, amount, method, date);
    }

    /**
     * Executes an atomic Firestore transaction to delete an installment (PAY-07).
     * Reverts Trip paidAmount and re-evaluates Trip status (e.g. reverts from CONFIRMED
     * to PENDING if paid amount drops below 30% per BR-04).
     *
     * @param tripId Document ID of the trip.
     * @param paymentId Document ID of the payment to delete.
     * @return Task indicating completion.
     */
    Task<Void> deletePaymentTransaction(String tripId, String paymentId);

    /**
     * Retrieves all payment installments for a specific trip, ordered by date descending (PAY-06).
     *
     * @param tripId Document ID of the trip.
     * @return Task containing the list of payments.
     */
    Task<List<Payment>> getPaymentsByTripId(String tripId);

    /**
     * Aggregates total payments logged per month for the last 6 months (EXT-01).
     * Returns a chronological map keyed by "yyyy-MM" with monthly totals in TND.
     *
     * @return Task containing the 6-month monthly revenue map.
     */
    Task<Map<String, BigDecimal>> getSixMonthRevenue();
}
