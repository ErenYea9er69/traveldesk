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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
        if (trip.getUnitPrice() == null && trip.getTotalPrice() != null) {
            trip.setUnitPrice(trip.getTotalPrice());
        }
        if (trip.getParticipantIds().isEmpty() && trip.getClientId() != null && !trip.getClientId().trim().isEmpty()) {
            trip.setParticipantIds(java.util.Collections.singletonList(trip.getClientId().trim()));
        } else if (!trip.getParticipantIds().isEmpty() && (trip.getClientId() == null || trip.getClientId().trim().isEmpty())) {
            trip.setClientId(trip.getParticipantIds().get(0));
        }
        if (trip.getMaxTravelers() < trip.getEffectiveParticipantIds().size()) {
            trip.setMaxTravelers(trip.getEffectiveParticipantIds().size());
        }
        trip.recalculateTotalPriceForParticipants();

        TripStatus status = trip.isManuallyCompleted()
                ? TripStatus.COMPLETED
                : TripCalculator.evaluateTripStatus(
                        trip.getTotalPrice(), trip.getPaidAmount(), trip.getReturnDate(), now);
        trip.setStatus(status);

        DocumentReference docRef;
        if (trip.getId() == null || trip.getId().trim().isEmpty()) {
            docRef = firestore.collection(COLLECTION_TRIPS).document();
            trip.setId(docRef.getId());
        } else {
            docRef = firestore.collection(COLLECTION_TRIPS).document(trip.getId());
        }

        return docRef.set(toFirestoreMap(trip)).onSuccessTask(aVoid -> Tasks.forResult(trip.getId()));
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
        if (trip.getUnitPrice() == null && trip.getTotalPrice() != null) {
            trip.setUnitPrice(trip.getTotalPrice());
        }
        if (trip.getParticipantIds().isEmpty() && trip.getClientId() != null && !trip.getClientId().trim().isEmpty()) {
            trip.setParticipantIds(java.util.Collections.singletonList(trip.getClientId().trim()));
        } else if (!trip.getParticipantIds().isEmpty() && (trip.getClientId() == null || trip.getClientId().trim().isEmpty())) {
            trip.setClientId(trip.getParticipantIds().get(0));
        }
        if (trip.getMaxTravelers() < trip.getEffectiveParticipantIds().size()) {
            trip.setMaxTravelers(trip.getEffectiveParticipantIds().size());
        }
        trip.recalculateTotalPriceForParticipants();

        TripStatus status = trip.isManuallyCompleted()
                ? TripStatus.COMPLETED
                : TripCalculator.evaluateTripStatus(
                        trip.getTotalPrice(), trip.getPaidAmount(), trip.getReturnDate(), now);
        trip.setStatus(status);

        return firestore.collection(COLLECTION_TRIPS).document(trip.getId()).set(toFirestoreMap(trip));
    }

    /**
     * Converts a Trip domain object into a Firestore-safe Map (Double numbers, lowercase status).
     */
    public static Map<String, Object> toFirestoreMap(Trip trip) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", trip.getId());
        map.put("agentId", trip.getAgentId());
        map.put("clientId", trip.getClientId());
        map.put("country", trip.getCountry());
        map.put("city", trip.getCity());
        map.put("cities", new ArrayList<>(trip.getEffectiveCities()));
        map.put("departureDate", trip.getDepartureDate());
        map.put("returnDate", trip.getReturnDate());
        map.put("totalPrice", trip.getTotalPrice() != null ? trip.getTotalPrice().doubleValue() : 0.0);
        map.put("unitPrice", trip.getEffectiveUnitPrice().doubleValue());
        map.put("paidAmount", trip.getPaidAmount() != null ? trip.getPaidAmount().doubleValue() : 0.0);
        map.put("maxTravelers", trip.getMaxTravelers());
        map.put("participantIds", new ArrayList<>(trip.getEffectiveParticipantIds()));
        map.put("paidByClient", new HashMap<>(trip.getPaidByClient()));
        map.put("manuallyCompleted", trip.isManuallyCompleted());
        map.put("status", trip.getStatus() != null ? trip.getStatus().name().toLowerCase(Locale.ROOT) : "pending");
        map.put("sourceSuggestionId", trip.getSourceSuggestionId());
        map.put("createdAt", trip.getCreatedAt());
        return map;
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
    public Task<List<Trip>> getTripsForParticipant(String clientId) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (clientId == null || clientId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Client ID cannot be null or empty."));
        }
        String trimmed = clientId.trim();
        return getAllAgentTrips().onSuccessTask(allTrips -> {
            List<Trip> matched = new ArrayList<>();
            if (allTrips != null) {
                for (Trip t : allTrips) {
                    if (t != null && t.hasParticipant(trimmed)) {
                        matched.add(t);
                    }
                }
            }
            return Tasks.forResult(matched);
        });
    }

    @Override
    public Task<Void> addParticipantToTrip(String tripId, String clientId) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (tripId == null || tripId.trim().isEmpty() || clientId == null || clientId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Trip ID and Client ID are required."));
        }
        String cleanClientId = clientId.trim();

        return getTripById(tripId.trim()).onSuccessTask(trip -> {
            if (trip == null) {
                return Tasks.forException(new IllegalArgumentException("Trip not found."));
            }
            if (trip.hasParticipant(cleanClientId)) {
                return Tasks.forException(new IllegalArgumentException("This client is already added to this trip."));
            }
            if (!trip.canAddParticipant()) {
                return Tasks.forException(new IllegalStateException(
                        "Trip is full (max " + trip.getMaxTravelers() + " travelers)."));
            }
            List<String> updatedParticipants = new ArrayList<>(trip.getEffectiveParticipantIds());
            updatedParticipants.add(cleanClientId);
            trip.setParticipantIds(updatedParticipants);
            if (trip.getClientId() == null || trip.getClientId().trim().isEmpty()) {
                trip.setClientId(cleanClientId);
            }
            trip.recalculateTotalPriceForParticipants();
            return updateTrip(trip);
        });
    }

    @Override
    public Task<Void> removeParticipantFromTrip(String tripId, String clientId) {
        String agentId = authRepository.getCurrentAgentId();
        if (agentId == null) {
            return Tasks.forException(new IllegalStateException("User is not authenticated."));
        }
        if (tripId == null || tripId.trim().isEmpty() || clientId == null || clientId.trim().isEmpty()) {
            return Tasks.forException(new IllegalArgumentException("Trip ID and Client ID are required."));
        }
        String cleanTripId = tripId.trim();
        String cleanClientId = clientId.trim();

        return getTripById(cleanTripId).onSuccessTask(trip -> {
            if (trip == null) {
                return Tasks.forException(new IllegalArgumentException("Trip not found."));
            }
            List<String> participants = new ArrayList<>(trip.getEffectiveParticipantIds());
            if (!participants.contains(cleanClientId)) {
                return Tasks.forResult(null);
            }
            if (participants.size() <= 1) {
                return Tasks.forException(new IllegalStateException(
                        "A trip must keep at least 1 traveler. Use Delete Trip instead."));
            }

            return firestore.collection(COLLECTION_PAYMENTS)
                    .whereEqualTo("agentId", agentId)
                    .whereEqualTo("tripId", cleanTripId)
                    .get()
                    .onSuccessTask(paymentsSnapshot -> {
                        BigDecimal removedPaidSum = BigDecimal.ZERO;
                        WriteBatch batch = firestore.batch();
                        if (paymentsSnapshot != null) {
                            for (DocumentSnapshot pDoc : paymentsSnapshot.getDocuments()) {
                                if (cleanClientId.equals(pDoc.getString("clientId"))) {
                                    removedPaidSum = removedPaidSum.add(parseBigDecimal(pDoc.get("amount")));
                                    batch.delete(pDoc.getReference());
                                }
                            }
                        }
                        participants.remove(cleanClientId);
                        trip.setParticipantIds(participants);
                        if (cleanClientId.equals(trip.getClientId())) {
                            trip.setClientId(participants.get(0));
                        }
                        Map<String, Double> paidMap = new HashMap<>(trip.getPaidByClient());
                        paidMap.remove(cleanClientId);
                        trip.setPaidByClient(paidMap);

                        BigDecimal currentPaid = trip.getPaidAmount() != null ? trip.getPaidAmount() : BigDecimal.ZERO;
                        BigDecimal newPaid = currentPaid.subtract(removedPaidSum)
                                .setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
                        if (newPaid.compareTo(BigDecimal.ZERO) < 0) {
                            newPaid = BigDecimal.ZERO.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
                        }
                        trip.setPaidAmount(newPaid);
                        trip.recalculateTotalPriceForParticipants();
                        TripStatus status = TripCalculator.evaluateTripStatus(
                                trip.getTotalPrice(), trip.getPaidAmount(), trip.getReturnDate(), new Date());
                        trip.setStatus(status);

                        batch.set(firestore.collection(COLLECTION_TRIPS).document(cleanTripId), toFirestoreMap(trip));
                        return batch.commit();
                    });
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
        Object citiesRaw = doc.get("cities");
        if (citiesRaw instanceof List<?>) {
            List<String> parsedCities = new ArrayList<>();
            for (Object item : (List<?>) citiesRaw) {
                if (item != null && !item.toString().trim().isEmpty()) {
                    parsedCities.add(item.toString().trim());
                }
            }
            if (!parsedCities.isEmpty()) {
                trip.setCities(parsedCities);
            } else {
                trip.setCity(doc.getString("city"));
            }
        } else {
            trip.setCity(doc.getString("city"));
        }
        trip.setDepartureDate(doc.getDate("departureDate"));
        trip.setReturnDate(doc.getDate("returnDate"));
        trip.setTotalPrice(parseBigDecimal(doc.get("totalPrice")));
        Object unitPriceRaw = doc.get("unitPrice");
        if (unitPriceRaw != null) {
            trip.setUnitPrice(parseBigDecimal(unitPriceRaw));
        } else {
            trip.setUnitPrice(trip.getTotalPrice());
        }
        trip.setPaidAmount(parseBigDecimal(doc.get("paidAmount")));
        Long maxTravelersLong = doc.getLong("maxTravelers");
        trip.setMaxTravelers(maxTravelersLong != null && maxTravelersLong > 0 ? maxTravelersLong.intValue() : 1);
        Boolean manualDone = doc.getBoolean("manuallyCompleted");
        trip.setManuallyCompleted(Boolean.TRUE.equals(manualDone));

        Object participantsRaw = doc.get("participantIds");
        if (participantsRaw instanceof List<?>) {
            List<String> ids = new ArrayList<>();
            for (Object item : (List<?>) participantsRaw) {
                if (item != null && !item.toString().trim().isEmpty()) {
                    ids.add(item.toString().trim());
                }
            }
            trip.setParticipantIds(ids);
        }

        Object paidMapRaw = doc.get("paidByClient");
        if (paidMapRaw instanceof Map<?, ?>) {
            Map<String, Double> paidMap = new HashMap<>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) paidMapRaw).entrySet()) {
                if (entry.getKey() != null && entry.getValue() instanceof Number) {
                    paidMap.put(entry.getKey().toString(), ((Number) entry.getValue()).doubleValue());
                }
            }
            trip.setPaidByClient(paidMap);
        }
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
