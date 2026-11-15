package com.traveldesk.app.data.ai;

import com.google.android.gms.tasks.Task;
import com.traveldesk.app.domain.model.AIQueryRequest;
import com.traveldesk.app.domain.model.AISuggestion;

import java.util.List;

/**
 * Service interface defining Gemini AI recommendations and Firestore persistence operations.
 * Fulfills Section 4.5 (AI-01..AI-10), Section 10, and Acceptance Criteria T-07, T-08, T-09, T-10.
 */
public interface AIAssistantService {

    /**
     * Generates 3 destination recommendations using Gemini AI with Section 10.3 validation
     * and automatic single retry (T-08).
     *
     * @param request Validated AIQueryRequest.
     * @return Task resolving to a list of exactly 3 validated AISuggestion objects.
     */
    Task<List<AISuggestion>> generateDestinations(AIQueryRequest request);

    /**
     * Persists a chosen AI destination suggestion to the aiSuggestions Firestore collection (AI-06).
     *
     * @param suggestion Suggestion to save.
     * @return Task resolving to the saved document ID.
     */
    Task<String> saveSuggestion(AISuggestion suggestion);

    /**
     * Marks a suggestion as converted to a trip by recording convertedTripId (AI-10).
     *
     * @param suggestionId Document ID of the suggestion.
     * @param tripId ID of the created trip.
     * @return Task completing when updated.
     */
    Task<Void> markSuggestionConverted(String suggestionId, String tripId);

    /**
     * Retrieves all saved suggestions for a given client belonging to the authenticated agent.
     *
     * @param clientId ID of the client.
     * @return Task resolving to the list of suggestions.
     */
    Task<List<AISuggestion>> getSuggestionsByClientId(String clientId);
}
