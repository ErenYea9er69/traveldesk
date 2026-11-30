package com.traveldesk.app.data.repository;

import com.google.android.gms.tasks.Task;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripWithDetails;

import java.util.List;

/**
 * Repository interface for Trip entity operations.
 * Enforces BR-01 agent data isolation, TRP-01 to TRP-05 validations and status calculations,
 * and BR-08 / TRP-03 cascade deletion.
 */
public interface TripRepository {

    /**
     * Saves a new Trip in Cloud Firestore.
     * Generates a document ID if not present, populates agentId and createdAt,
     * validates departure date >= today, and initializes status.
     *
     * @param trip Trip domain model to save.
     * @return Task containing the document ID of the saved trip.
     */
    Task<String> saveTrip(Trip trip);

    /**
     * Updates an existing Trip in Cloud Firestore.
     * Validates trip data and recalculates lifecycle status.
     *
     * @param trip Trip domain model with ID to update.
     * @return Task indicating completion.
     */
    Task<Void> updateTrip(Trip trip);

    /**
     * Retrieves a Trip by its document ID.
     * Strictly verifies BR-01 agent isolation.
     *
     * @param tripId Document ID of the trip.
     * @return Task containing the Trip, or null if not found or unauthorized.
     */
    Task<Trip> getTripById(String tripId);

    /**
     * Retrieves all trips associated with a specific client ID.
     * Strictly verifies BR-01 agent isolation.
     *
     * @param clientId ID of the client whose trips to fetch.
     * @return Task containing the list of trips.
     */
    Task<List<Trip>> getTripsByClientId(String clientId);

    /**
     * Retrieves all trips where the given client is enrolled (primary or group traveler).
     */
    default Task<List<Trip>> getTripsForParticipant(String clientId) {
        return getTripsByClientId(clientId);
    }

    /**
     * Enrolls an additional unique client in a trip up to maxTravelers capacity.
     */
    default Task<Void> addParticipantToTrip(String tripId, String clientId) {
        return com.google.android.gms.tasks.Tasks.forResult(null);
    }

    /**
     * Removes a client from a trip along with their installments on that trip.
     */
    default Task<Void> removeParticipantFromTrip(String tripId, String clientId) {
        return com.google.android.gms.tasks.Tasks.forResult(null);
    }

    /**
     * Retrieves upcoming trips (departureDate >= today) ordered by departureDate ascending.
     * Used for the dashboard upcoming departures list (DSH-02).
     *
     * @param limit Maximum number of trips to return (0 or negative for unlimited).
     * @return Task containing the list of upcoming trips.
     */
    Task<List<Trip>> getUpcomingTrips(int limit);

    /**
     * Retrieves all trips belonging to the current agent.
     * Used to compute late amount across all trips (BR-06, DSH-03).
     *
     * @return Task containing all trips for the authenticated agent.
     */
    Task<List<Trip>> getAllAgentTrips();

    /**
     * Deletes a trip and cascades deletion to all associated payments (TRP-03, BR-08).
     * Uses atomic WriteBatch.
     *
     * @param tripId Document ID of the trip to delete.
     * @return Task indicating completion.
     */
    Task<Void> deleteTripCascade(String tripId);

    /**
     * Retrieves a trip wrapped with computed details (remainingBalance, isLate, installmentCount).
     *
     * @param tripId Document ID of the trip.
     * @return Task containing the TripWithDetails wrapper, or null if trip not found.
     */
    Task<TripWithDetails> getTripWithDetails(String tripId);
}
