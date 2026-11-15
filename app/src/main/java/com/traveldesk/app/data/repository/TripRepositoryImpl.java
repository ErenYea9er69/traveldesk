package com.traveldesk.app.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;
import com.traveldesk.app.domain.model.TripWithDetails;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * Cloud Firestore implementation of TripRepository.
 * Enforces BR-01 agent isolation, TRP-01 to TRP-05 validations,
 * TripCalculator business logic, and cascade deletion (TRP-03, BR-08).
 */
public class TripRepositoryImpl implements TripRepository {

    public static final String COLLECTION_TRIPS = "trips";
    public static final String COLLECTION_PAYMENTS = "payments";

    private final FirebaseFirestore firestore;
    private final AuthRepository authRepository;

    /**
     * Default constructor using standard singletons.
     */
    public TripRepositoryImpl() {
        this(FirebaseFirestore.getInstance(), new AuthRepositoryImpl());
    }

    /**
     * Dependency injection constructor for testing.
     *
     * @param firestore Configured or mocked FirebaseFirestore instance.
     * @param authRepository Configured or mocked AuthRepository instance.
     */
    public TripRepositoryImpl(FirebaseFirestore firestore, AuthRepository authRepository) {
        this.firestore = firestore;
        this.authRepository = authRepository;
    }

    @Override
    public Task<String> saveTrip(Trip trip) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        Date now = new Date();
        String validationError = TripValidator.validateNewTrip(trip, now);
        if (validationError != null) {
            return Tasks.forException(new IllegalArgumentException(validationError));
        }

        trip.setAgentId(agentId);
        if (trip.getCreatedAt() == null) {
            trip.setCreatedAt(now);
        }
        if (trip.getPaidAmount() == null) {
            trip.setPaidAmount(BigDecimal.ZERO.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE));
        }
        if (trip.getTotalPrice() != null) {
            trip.setTotalPrice(trip.getTotalPrice().setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE));
        }

        TripStatus status = TripCalculator.evaluateTripStatus(
                trip.getTotalPrice(), trip.getPaidAmount(), trip.getReturnDate(), now);
        trip.setStatus(status);

        DocumentReference docRef;
        if (trip.getId() == null || trip.getId().trim().isEmpty()) {
            docRef = firestore.collection(COLLECTION_TRIPS).document();
            trip.setId(docRef.getId());
        } else {
            docRef = firestore.collection(COLLECTION_TRIPS).document(trip.getId());
        }

        return docRef.set(trip).onSuccessTask(aVoid -> Tasks.forResult(trip.getId()));
    }

    @Override
    public Task<Void> updateTrip(Trip trip) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (trip == null || trip.getId() == null || trip.getId().trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Trip ID is required for update."));
        }
        String validationError = TripValidator.validateExistingTrip(trip);
        if (validationError != null) {
            return Tasks.forException(new IllegalArgumentException(validationError));
        }

        Date now = new Date();
        trip.setAgentId(agentId);
        if (trip.getPaidAmount() == null) {
            trip.setPaidAmount(BigDecimal.ZERO.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE));
        }
        if (trip.getTotalPrice() != null) {
            trip.setTotalPrice(trip.getTotalPrice().setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE));
        }

        TripStatus status = TripCalculator.evaluateTripStatus(
                trip.getTotalPrice(), trip.getPaidAmount(), trip.getReturnDate(), now);
        trip.setStatus(status);

        return firestore.collection(COLLECTION_TRIPS).document(trip.getId()).set(trip);
    }

    @Override
    public Task<Trip> getTripById(String tripId) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (tripId == null || tripId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Trip ID cannot be null or empty."));
        }

        return firestore.collection(COLLECTION_TRIPS).document(tripId).get()
                .onSuccessTask(snapshot -> {
                    if (snapshot == null || !snapshot.exists()) {
                        return Tasks.forResult(null);
                    }
                    Trip trip = toTrip(snapshot);
                    if (trip != null) {
                        if (trip.getId() == null) {
                            trip.setId(snapshot.getId());
                        }
                        if (!agentId.equals(trip.getAgentId())) {
                            return Tasks.forResult(null);
                        }
                    }
                    return Tasks.forResult(trip);
                });
    }

    @Override
    public Task<List<Trip>> getTripsByClientId(String clientId) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (clientId == null || clientId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Client ID cannot be null or empty."));
        }

        return firestore.collection(COLLECTION_TRIPS)
                .whereEqualTo("agentId", agentId)
                .whereEqualTo("clientId", clientId)
                .get()
                .onSuccessTask(snapshot -> {
                    List<Trip> trips = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            Trip trip = toTrip(doc);
                            if (trip != null) {
                                trips.add(trip);
                            }
                        }
                    }
                    return Tasks.forResult(trips);
                });
    }

    @Override
    public Task<List<Trip>> getUpcomingTrips(int limit) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date startOfToday = cal.getTime();

        Query query = firestore.collection(COLLECTION_TRIPS)
                .whereEqualTo("agentId", agentId)
                .whereGreaterThanOrEqualTo("departureDate", startOfToday)
                .orderBy("departureDate", Query.Direction.ASCENDING);

        if (limit > 0) {
            query = query.limit(limit);
        }

        return query.get().onSuccessTask(snapshot -> {
            List<Trip> trips = new ArrayList<>();
            if (snapshot != null) {
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    Trip trip = toTrip(doc);
                    if (trip != null) {
                        trips.add(trip);
                    }
                }
            }
            return Tasks.forResult(trips);
        });
    }

    @Override
    public Task<List<Trip>> getAllAgentTrips() {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }

        return firestore.collection(COLLECTION_TRIPS)
                .whereEqualTo("agentId", agentId)
                .get()
                .onSuccessTask(snapshot -> {
                    List<Trip> trips = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            Trip trip = toTrip(doc);
                            if (trip != null) {
                                trips.add(trip);
                            }
                        }
                    }
                    return Tasks.forResult(trips);
                });
    }

    @Override
    public Task<Void> deleteTripCascade(String tripId) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (tripId == null || tripId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Trip ID cannot be null or empty."));
        }

        Task<QuerySnapshot> paymentsQuery = firestore.collection(COLLECTION_PAYMENTS)
                .whereEqualTo("agentId", agentId)
                .whereEqualTo("tripId", tripId)
                .get();

        return paymentsQuery.onSuccessTask(paymentsSnapshot -> {
            WriteBatch batch = firestore.batch();
            populateCascadeBatch(batch, tripId, paymentsSnapshot);
            return batch.commit();
        });
    }

    @Override
    public Task<TripWithDetails> getTripWithDetails(String tripId) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (tripId == null || tripId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Trip ID cannot be null or empty."));
        }

        return getTripById(tripId).onSuccessTask(trip -> {
            if (trip == null) {
                return Tasks.forResult(null);
            }

            return firestore.collection(COLLECTION_PAYMENTS)
                    .whereEqualTo("agentId", agentId)
                    .whereEqualTo("tripId", tripId)
                    .get()
                    .onSuccessTask(paymentsSnapshot -> {
                        int count = (paymentsSnapshot != null) ? paymentsSnapshot.size() : 0;
                        Date now = new Date();
                        BigDecimal paid = (trip.getPaidAmount() != null) ? trip.getPaidAmount() : BigDecimal.ZERO;
                        BigDecimal remaining = TripCalculator.calculateRemainingBalance(trip.getTotalPrice(), paid);
                        boolean isLate = TripCalculator.isTripLate(trip.getDepartureDate(), remaining, now);

                        TripWithDetails details = new TripWithDetails(trip, remaining, isLate, count);
                        return Tasks.forResult(details);
                    });
        });
    }

    /**
     * Helper to populate a WriteBatch with the trip and all child payments to delete.
     * Package-private for isolated unit testing.
     */
    void populateCascadeBatch(WriteBatch batch, String tripId, QuerySnapshot payments) {
        DocumentReference tripRef = firestore.collection(COLLECTION_TRIPS).document(tripId);
        batch.delete(tripRef);

        if (payments != null) {
            for (DocumentSnapshot doc : payments.getDocuments()) {
                batch.delete(doc.getReference());
            }
        }
    }

    /**
     * Converts a DocumentSnapshot into a Trip domain model.
     */
    public static Trip toTrip(DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) {
            return null;
        }
        Trip trip = null;
        try {
            trip = doc.toObject(Trip.class);
        } catch (Exception ignored) {
        }
        if (trip == null) {
            trip = parseTrip(doc);
        }
        if (trip != null && (trip.getId() == null || trip.getId().isEmpty())) {
            trip.setId(doc.getId());
        }
        return trip;
    }

    /**
     * Parses fields from a DocumentSnapshot into a Trip.
     */
    public static Trip parseTrip(DocumentSnapshot doc) {
        Trip trip = new Trip();
        trip.setId(doc.getId());
        trip.setAgentId(doc.getString("agentId"));
        trip.setClientId(doc.getString("clientId"));
        trip.setCountry(doc.getString("country"));
        trip.setCity(doc.getString("city"));
        trip.setDepartureDate(doc.getDate("departureDate"));
        trip.setReturnDate(doc.getDate("returnDate"));
        trip.setTotalPrice(parseBigDecimal(doc.get("totalPrice")));
        trip.setPaidAmount(parseBigDecimal(doc.get("paidAmount")));
        String statusStr = doc.getString("status");
        if (statusStr != null) {
            try {
                trip.setStatus(TripStatus.fromString(statusStr));
            } catch (IllegalArgumentException e) {
                trip.setStatus(TripStatus.PENDING);
            }
        }
        trip.setSourceSuggestionId(doc.getString("sourceSuggestionId"));
        trip.setCreatedAt(doc.getDate("createdAt"));
        return trip;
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
