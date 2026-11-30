package com.traveldesk.app.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.PaymentMethod;
import com.traveldesk.app.domain.model.TripStatus;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Cloud Firestore implementation of PaymentRepository.
 * Manages atomic Firestore transactions for payment installments (PAY-05)
 * and payment deletions (PAY-07), enforcing BR-01 agent isolation,
 * BR-03 payment limits, and BR-04 lifecycle transitions.
 */
public class PaymentRepositoryImpl implements PaymentRepository {

    public static final String COLLECTION_TRIPS = "trips";
    public static final String COLLECTION_PAYMENTS = "payments";

    private final FirebaseFirestore firestore;
    private final AuthRepository authRepository;

    /**
     * Default constructor using standard singletons.
     */
    public PaymentRepositoryImpl() {
        this(FirebaseFirestore.getInstance(), new AuthRepositoryImpl());
    }

    /**
     * Dependency injection constructor for testing.
     *
     * @param firestore Configured or mocked FirebaseFirestore instance.
     * @param authRepository Configured or mocked AuthRepository instance.
     */
    public PaymentRepositoryImpl(FirebaseFirestore firestore, AuthRepository authRepository) {
        this.firestore = firestore;
        this.authRepository = authRepository;
    }

    @Override
    public Task<String> logPaymentTransaction(String tripId, BigDecimal amount, PaymentMethod method, Date date) {
        return logPaymentTransaction(tripId, null, amount, method, date);
    }

    @Override
    public Task<String> logPaymentTransaction(String tripId, String targetClientId, BigDecimal amount, PaymentMethod method, Date date) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (tripId == null || tripId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Trip ID cannot be null or empty."));
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return Tasks.forException(new IllegalArgumentException("Payment amount must be greater than zero."));
        }
        if (method == null) {
            return Tasks.forException(new IllegalArgumentException("Payment method is required."));
        }

        Date now = new Date();
        Date paymentDate = (date != null) ? date : now;
        if (paymentDate.after(now)) {
            return Tasks.forException(new IllegalArgumentException("Payment date cannot be in the future."));
        }

        BigDecimal normalizedAmount = amount.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);

        return firestore.runTransaction(transaction -> {
            DocumentReference tripRef = firestore.collection(COLLECTION_TRIPS).document(tripId);
            DocumentSnapshot tripDoc = transaction.get(tripRef);

            if (!tripDoc.exists()) {
                throw new IllegalArgumentException("Trip not found with ID: " + tripId);
            }

            String tripAgentId = tripDoc.getString("agentId");
            if (!agentId.equals(tripAgentId)) {
                throw new SecurityException("Access denied: Trip does not belong to the current agent.");
            }

            BigDecimal totalPrice = parseBigDecimal(tripDoc.get("totalPrice"));
            BigDecimal paidAmount = parseBigDecimal(tripDoc.get("paidAmount"));
            Date returnDate = tripDoc.getDate("returnDate");
            String primaryClientId = tripDoc.getString("clientId");
            String resolvedClientId = (targetClientId != null && !targetClientId.trim().isEmpty())
                    ? targetClientId.trim()
                    : primaryClientId;

            BigDecimal remainingBalance = TripCalculator.calculateRemainingBalance(totalPrice, paidAmount);
            if (normalizedAmount.compareTo(remainingBalance) > 0) {
                throw new IllegalArgumentException("Amount exceeds remaining balance of " + remainingBalance + " TND");
            }

            // Enforce per-traveler share cap when paying explicitly as an enrolled participant
            Map<String, Double> paidByClient = parsePaidByClientMap(tripDoc.get("paidByClient"));
            if (targetClientId != null && !targetClientId.trim().isEmpty()) {
                BigDecimal unitPrice = tripDoc.get("unitPrice") != null
                        ? parseBigDecimal(tripDoc.get("unitPrice"))
                        : totalPrice;
                BigDecimal clientPaidBefore = paidByClient.containsKey(resolvedClientId)
                        ? BigDecimal.valueOf(paidByClient.get(resolvedClientId)).setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE)
                        : ((resolvedClientId.equals(primaryClientId) && paidByClient.isEmpty()) ? paidAmount : BigDecimal.ZERO);
                BigDecimal clientRemaining = TripCalculator.calculateRemainingBalance(unitPrice, clientPaidBefore);
                if (normalizedAmount.compareTo(clientRemaining) > 0) {
                    throw new IllegalArgumentException("Amount exceeds traveler's remaining balance of " + clientRemaining + " TND");
                }
                BigDecimal newClientPaid = clientPaidBefore.add(normalizedAmount).setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
                paidByClient.put(resolvedClientId, newClientPaid.doubleValue());
            }

            BigDecimal newPaid = paidAmount.add(normalizedAmount)
                    .setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
            TripStatus newStatus = Boolean.TRUE.equals(tripDoc.getBoolean("manuallyCompleted"))
                    ? TripStatus.COMPLETED
                    : TripCalculator.evaluateTripStatus(totalPrice, newPaid, returnDate, now);

            DocumentReference paymentRef = firestore.collection(COLLECTION_PAYMENTS).document();
            String paymentId = paymentRef.getId();

            Payment payment = new Payment(paymentId, agentId, resolvedClientId, tripId,
                    normalizedAmount, paymentDate, method, now);
            transaction.set(paymentRef, toFirestoreMap(payment));

            if (targetClientId != null && !targetClientId.trim().isEmpty()) {
                transaction.update(tripRef,
                        "paidAmount", newPaid.doubleValue(),
                        "status", newStatus.name().toLowerCase(Locale.ROOT),
                        "paidByClient", paidByClient);
            } else {
                transaction.update(tripRef,
                        "paidAmount", newPaid.doubleValue(),
                        "status", newStatus.name().toLowerCase(Locale.ROOT));
            }

            return paymentId;
        });
    }

    @Override
    public Task<Void> deletePaymentTransaction(String tripId, String paymentId) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (tripId == null || tripId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Trip ID cannot be null or empty."));
        }
        if (paymentId == null || paymentId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Payment ID cannot be null or empty."));
        }

        return firestore.runTransaction(transaction -> {
            DocumentReference tripRef = firestore.collection(COLLECTION_TRIPS).document(tripId);
            DocumentReference paymentRef = firestore.collection(COLLECTION_PAYMENTS).document(paymentId);

            DocumentSnapshot tripDoc = transaction.get(tripRef);
            DocumentSnapshot paymentDoc = transaction.get(paymentRef);

            if (!tripDoc.exists()) {
                throw new IllegalArgumentException("Trip not found with ID: " + tripId);
            }
            if (!paymentDoc.exists()) {
                throw new IllegalArgumentException("Payment not found with ID: " + paymentId);
            }

            String tripAgentId = tripDoc.getString("agentId");
            if (!agentId.equals(tripAgentId)) {
                throw new SecurityException("Access denied: Trip does not belong to the current agent.");
            }
            String paymentAgentId = paymentDoc.getString("agentId");
            if (!agentId.equals(paymentAgentId)) {
                throw new SecurityException("Access denied: Payment does not belong to the current agent.");
            }

            BigDecimal totalPrice = parseBigDecimal(tripDoc.get("totalPrice"));
            BigDecimal paidAmount = parseBigDecimal(tripDoc.get("paidAmount"));
            Date returnDate = tripDoc.getDate("returnDate");

            BigDecimal paymentAmount = parseBigDecimal(paymentDoc.get("amount"));
            BigDecimal newPaid = paidAmount.subtract(paymentAmount)
                    .setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
            if (newPaid.compareTo(BigDecimal.ZERO) < 0) {
                newPaid = BigDecimal.ZERO.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
            }

            Date now = new Date();
            TripStatus revertedStatus = Boolean.TRUE.equals(tripDoc.getBoolean("manuallyCompleted"))
                    ? TripStatus.COMPLETED
                    : TripCalculator.evaluateTripStatus(totalPrice, newPaid, returnDate, now);

            Object rawPaidMap = tripDoc.get("paidByClient");
            if (rawPaidMap != null) {
                Map<String, Double> paidByClient = parsePaidByClientMap(rawPaidMap);
                String paymentClientId = paymentDoc.getString("clientId");
                if (paymentClientId != null && paidByClient.containsKey(paymentClientId)) {
                    double updatedClientPaid = Math.max(0.0, paidByClient.get(paymentClientId) - paymentAmount.doubleValue());
                    paidByClient.put(paymentClientId, updatedClientPaid);
                }
                transaction.update(tripRef,
                        "paidAmount", newPaid.doubleValue(),
                        "status", revertedStatus.name().toLowerCase(Locale.ROOT),
                        "paidByClient", paidByClient);
            } else {
                transaction.update(tripRef,
                        "paidAmount", newPaid.doubleValue(),
                        "status", revertedStatus.name().toLowerCase(Locale.ROOT));
            }
            transaction.delete(paymentRef);

            return null;
        });
    }

    private static Map<String, Double> parsePaidByClientMap(Object raw) {
        Map<String, Double> map = new HashMap<>();
        if (raw instanceof Map<?, ?>) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) raw).entrySet()) {
                if (entry.getKey() != null && entry.getValue() instanceof Number) {
                    map.put(entry.getKey().toString(), ((Number) entry.getValue()).doubleValue());
                }
            }
        }
        return map;
    }

    /**
     * Converts a Payment domain object into a Firestore-safe Map (Double amount, lowercase method).
     */
    public static Map<String, Object> toFirestoreMap(Payment payment) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", payment.getId());
        map.put("agentId", payment.getAgentId());
        map.put("clientId", payment.getClientId());
        map.put("tripId", payment.getTripId());
        map.put("amount", payment.getAmount() != null ? payment.getAmount().doubleValue() : 0.0);
        map.put("date", payment.getDate());
        map.put("method", payment.getMethod() != null ? payment.getMethod().name().toLowerCase(Locale.ROOT) : "cash");
        map.put("createdAt", payment.getCreatedAt());
        return map;
    }

    @Override
    public Task<List<Payment>> getPaymentsByTripId(String tripId) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (tripId == null || tripId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Trip ID cannot be null or empty."));
        }

        return firestore.collection(COLLECTION_PAYMENTS)
                .whereEqualTo("agentId", agentId)
                .whereEqualTo("tripId", tripId)
                .get()
                .onSuccessTask(snapshot -> {
                    List<Payment> payments = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            Payment payment = toPayment(doc);
                            if (payment != null) {
                                payments.add(payment);
                            }
                        }
                    }
                    payments.sort((p1, p2) -> {
                        if (p1.getDate() == null && p2.getDate() == null) return 0;
                        if (p1.getDate() == null) return 1;
                        if (p2.getDate() == null) return -1;
                        return p2.getDate().compareTo(p1.getDate());
                    });
                    return Tasks.forResult(payments);
                });
    }

    @Override
    public Task<Map<String, BigDecimal>> getSixMonthRevenue() {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }

        return firestore.collection(COLLECTION_PAYMENTS)
                .whereEqualTo("agentId", agentId)
                .get()
                .onSuccessTask(snapshot -> {
                    List<Payment> payments = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            Payment p = toPayment(doc);
                            if (p != null) {
                                payments.add(p);
                            }
                        }
                    }
                    Map<String, BigDecimal> revenueMap = aggregateSixMonthRevenue(payments, new Date());
                    return Tasks.forResult(revenueMap);
                });
    }

    /**
     * Aggregates total payments logged per month for the last 6 months (EXT-01).
     * Returns a chronological map keyed by "yyyy-MM" with monthly totals initialized to 0.000 TND.
     * Pure logic utility for testing and dashboard rendering.
     *
     * @param payments List of payment installments.
     * @param referenceDate Reference date defining the 6-month window ending in the current month.
     * @return Map from "yyyy-MM" to aggregated BigDecimal in TND.
     */
    public static Map<String, BigDecimal> aggregateSixMonthRevenue(List<Payment> payments, Date referenceDate) {
        Date refDate = (referenceDate != null) ? referenceDate : new Date();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM", Locale.US);

        Map<String, BigDecimal> monthlyTotals = new LinkedHashMap<>();
        Calendar cal = Calendar.getInstance();
        cal.setTime(refDate);
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        // Go back 5 months to cover 6 months total (M-5 to M)
        cal.add(Calendar.MONTH, -5);
        Date windowStart = cal.getTime();

        for (int i = 0; i < 6; i++) {
            String monthKey = sdf.format(cal.getTime());
            monthlyTotals.put(monthKey, BigDecimal.ZERO.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE));
            cal.add(Calendar.MONTH, 1);
        }
        Date windowEnd = cal.getTime(); // First day of next month

        if (payments != null) {
            for (Payment payment : payments) {
                if (payment == null || payment.getDate() == null || payment.getAmount() == null) {
                    continue;
                }
                Date paymentDate = payment.getDate();
                if (paymentDate.compareTo(windowStart) >= 0 && paymentDate.before(windowEnd)) {
                    String key = sdf.format(paymentDate);
                    if (monthlyTotals.containsKey(key)) {
                        BigDecimal currentSum = monthlyTotals.get(key);
                        BigDecimal updatedSum = currentSum.add(payment.getAmount())
                                .setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
                        monthlyTotals.put(key, updatedSum);
                    }
                }
            }
        }

        return monthlyTotals;
    }

    /**
     * Converts a DocumentSnapshot into a Payment domain model.
     */
    public static Payment toPayment(DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        Payment payment = null;
        try {
            payment = doc.toObject(Payment.class);
        } catch (Exception ignored) {
        }
        if (payment == null) {
            payment = parsePayment(doc);
        }
        if (payment != null && (payment.getId() == null || payment.getId().isEmpty())) {
            payment.setId(doc.getId());
        }
        return payment;
    }

    /**
     * Parses fields from a DocumentSnapshot into a Payment.
     */
    public static Payment parsePayment(DocumentSnapshot doc) {
        Payment p = new Payment();
        p.setId(doc.getId());
        p.setAgentId(doc.getString("agentId"));
        p.setClientId(doc.getString("clientId"));
        p.setTripId(doc.getString("tripId"));
        p.setAmount(parseBigDecimal(doc.get("amount")));
        p.setDate(doc.getDate("date"));
        String methodStr = doc.getString("method");
        if (methodStr != null) {
            try {
                p.setMethod(PaymentMethod.fromString(methodStr));
            } catch (IllegalArgumentException e) {
                p.setMethod(PaymentMethod.CASH);
            }
        }
        p.setCreatedAt(doc.getDate("createdAt"));
        return p;
    }

    /**
     * Safely converts an object into a BigDecimal with scale 3.
     */
    public static BigDecimal parseBigDecimal(Object val) {
        if (val == null) {
            return BigDecimal.ZERO.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
        }
        if (val instanceof BigDecimal) {
            return ((BigDecimal) val).setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
        }
        if (val instanceof Number) {
            return BigDecimal.valueOf(((Number) val).doubleValue())
                    .setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
        }
        if (val instanceof String) {
            try {
                return new BigDecimal((String) val)
                        .setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
            } catch (NumberFormatException e) {
                return BigDecimal.ZERO.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
            }
        }
        return BigDecimal.ZERO.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
    }
}
