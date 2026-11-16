package com.traveldesk.app.ui.ai;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.traveldesk.app.data.ai.AIAssistantService;
import com.traveldesk.app.data.ai.GeminiAIAssistantImpl;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.ClientRepositoryImpl;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.data.repository.TripRepositoryImpl;
import com.traveldesk.app.domain.model.AIQueryRequest;
import com.traveldesk.app.domain.model.AISuggestion;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Trip;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeoutException;

/**
 * ViewModel managing AI Destination recommendations, client travel tastes & past trips context,
 * parameter validation, Gemini query dispatch, 30s timeout handling, and suggestion saving.
 * Fulfills Section 4.5 (AI-01..AI-10), Section 10, and Acceptance Criteria T-07, T-08, T-09, T-10.
 */
public class AIAssistantViewModel extends ViewModel {

    private final ClientRepository clientRepository;
    private final TripRepository tripRepository;
    private final AIAssistantService aiAssistantService;

    private final MutableLiveData<AIAssistantUiState> uiState;

    /**
     * Default constructor for Android runtime.
     */
    public AIAssistantViewModel() {
        this(new ClientRepositoryImpl(),
                new TripRepositoryImpl(),
                new GeminiAIAssistantImpl());
    }

    /**
     * Dependency injection constructor for unit testing.
     */
    public AIAssistantViewModel(@NonNull ClientRepository clientRepository,
                                @NonNull TripRepository tripRepository,
                                @NonNull AIAssistantService aiAssistantService) {
        this.clientRepository = Objects.requireNonNull(clientRepository, "clientRepository cannot be null");
        this.tripRepository = Objects.requireNonNull(tripRepository, "tripRepository cannot be null");
        this.aiAssistantService = Objects.requireNonNull(aiAssistantService, "aiAssistantService cannot be null");
        this.uiState = new MutableLiveData<>(AIAssistantUiState.initial());
    }

    @NonNull
    public LiveData<AIAssistantUiState> getUiState() {
        return uiState;
    }

    /**
     * Loads client profile, tastes, past trip destinations, and previously saved ideas.
     */
    public void loadClientContext(@Nullable String clientId) {
        if (clientId == null || clientId.trim().isEmpty()) {
            updateUiState(new AIAssistantUiState(
                    false,
                    false,
                    false,
                    null,
                    null,
                    getCurrentState().getBudget(),
                    getCurrentState().getSeason(),
                    getCurrentState().getDurationDays(),
                    getCurrentState().getTravelers(),
                    null,
                    null,
                    "Client profile not found.",
                    null
            ));
            return;
        }

        AIAssistantUiState current = getCurrentState();
        updateUiState(new AIAssistantUiState(
                true,
                false,
                false,
                current.getClient(),
                current.getPastDestinations(),
                current.getBudget(),
                current.getSeason(),
                current.getDurationDays(),
                current.getTravelers(),
                current.getSuggestions(),
                current.getSavedSuggestionKeys(),
                null,
                null
        ));

        clientRepository.getClientById(clientId).addOnSuccessListener(client -> {
            if (client == null) {
                updateUiState(new AIAssistantUiState(
                        false,
                        false,
                        false,
                        null,
                        null,
                        current.getBudget(),
                        current.getSeason(),
                        current.getDurationDays(),
                        current.getTravelers(),
                        null,
                        null,
                        "Client profile not found.",
                        null
                ));
                return;
            }

            // Fetch trips to extract past destinations (AI-09, T-09)
            tripRepository.getTripsByClientId(clientId).addOnSuccessListener(trips -> {
                List<String> pastDestinations = new ArrayList<>();
                if (trips != null) {
                    for (Trip trip : trips) {
                        if (trip.getCity() != null && !trip.getCity().trim().isEmpty()) {
                            if (!pastDestinations.contains(trip.getCity())) {
                                pastDestinations.add(trip.getCity());
                            }
                        }
                    }
                }

                // Also check previously saved suggestions for this client
                aiAssistantService.getSuggestionsByClientId(clientId).addOnSuccessListener(savedList -> {
                    Set<String> savedKeys = new HashSet<>();
                    if (savedList != null) {
                        for (AISuggestion s : savedList) {
                            if (s.getId() != null) {
                                savedKeys.add(s.getId());
                            }
                            if (s.getCity() != null && s.getCountry() != null) {
                                savedKeys.add(s.getCity() + "_" + s.getCountry());
                            }
                        }
                    }

                    updateUiState(new AIAssistantUiState(
                            false,
                            false,
                            false,
                            client,
                            pastDestinations,
                            current.getBudget(),
                            current.getSeason(),
                            current.getDurationDays(),
                            current.getTravelers(),
                            current.getSuggestions(),
                            savedKeys,
                            null,
                            null
                    ));
                }).addOnFailureListener(e -> {
                    // Fallback without saved suggestions
                    updateUiState(new AIAssistantUiState(
                            false,
                            false,
                            false,
                            client,
                            pastDestinations,
                            current.getBudget(),
                            current.getSeason(),
                            current.getDurationDays(),
                            current.getTravelers(),
                            current.getSuggestions(),
                            current.getSavedSuggestionKeys(),
                            null,
                            null
                    ));
                });
            }).addOnFailureListener(e -> {
                updateUiState(new AIAssistantUiState(
                        false,
                        false,
                        false,
                        client,
                        null,
                        current.getBudget(),
                        current.getSeason(),
                        current.getDurationDays(),
                        current.getTravelers(),
                        current.getSuggestions(),
                        current.getSavedSuggestionKeys(),
                        null,
                        null
                ));
            });
        }).addOnFailureListener(e -> {
            updateUiState(new AIAssistantUiState(
                    false,
                    false,
                    false,
                    null,
                    null,
                    current.getBudget(),
                    current.getSeason(),
                    current.getDurationDays(),
                    current.getTravelers(),
                    null,
                    null,
                    e.getMessage() != null ? e.getMessage() : "Failed to load client context.",
                    null
            ));
        });
    }

    public void setBudget(@NonNull String budget) {
        AIAssistantUiState current = getCurrentState();
        updateUiState(new AIAssistantUiState(
                current.isLoading(),
                current.isQueryingAi(),
                current.isTimedOut(),
                current.getClient(),
                current.getPastDestinations(),
                budget,
                current.getSeason(),
                current.getDurationDays(),
                current.getTravelers(),
                current.getSuggestions(),
                current.getSavedSuggestionKeys(),
                null,
                null
        ));
    }

    public void setSeason(@NonNull String season) {
        AIAssistantUiState current = getCurrentState();
        updateUiState(new AIAssistantUiState(
                current.isLoading(),
                current.isQueryingAi(),
                current.isTimedOut(),
                current.getClient(),
                current.getPastDestinations(),
                current.getBudget(),
                season.toLowerCase(Locale.ROOT),
                current.getDurationDays(),
                current.getTravelers(),
                current.getSuggestions(),
                current.getSavedSuggestionKeys(),
                null,
                null
        ));
    }

    public void setDurationDays(int days) {
        int clamped = Math.max(1, Math.min(30, days));
        AIAssistantUiState current = getCurrentState();
        updateUiState(new AIAssistantUiState(
                current.isLoading(),
                current.isQueryingAi(),
                current.isTimedOut(),
                current.getClient(),
                current.getPastDestinations(),
                current.getBudget(),
                current.getSeason(),
                clamped,
                current.getTravelers(),
                current.getSuggestions(),
                current.getSavedSuggestionKeys(),
                null,
                null
        ));
    }

    public void incrementDays() {
        setDurationDays(getCurrentState().getDurationDays() + 1);
    }

    public void decrementDays() {
        setDurationDays(getCurrentState().getDurationDays() - 1);
    }

    public void setTravelers(int travelers) {
        int clamped = Math.max(1, Math.min(10, travelers));
        AIAssistantUiState current = getCurrentState();
        updateUiState(new AIAssistantUiState(
                current.isLoading(),
                current.isQueryingAi(),
                current.isTimedOut(),
                current.getClient(),
                current.getPastDestinations(),
                current.getBudget(),
                current.getSeason(),
                current.getDurationDays(),
                clamped,
                current.getSuggestions(),
                current.getSavedSuggestionKeys(),
                null,
                null
        ));
    }

    public void incrementTravelers() {
        setTravelers(getCurrentState().getTravelers() + 1);
    }

    public void decrementTravelers() {
        setTravelers(getCurrentState().getTravelers() - 1);
    }

    /**
     * Executes the AI query to generate 3 destination recommendations.
     * Enforces client presence, budget > 0, season selection, duration (1..30), travelers (1..10),
     * and handles the 30-second timeout.
     */
    public void generateDestinations() {
        AIAssistantUiState current = getCurrentState();
        if (current.getClient() == null) {
            setError("Client profile not found.");
            return;
        }

        BigDecimal budgetDecimal;
        try {
            String cleanBudget = current.getBudget().replaceAll("[^0-9.-]", "").trim();
            budgetDecimal = new BigDecimal(cleanBudget);
            if (budgetDecimal.compareTo(BigDecimal.ZERO) <= 0) {
                setError("Budget must be greater than 0 TND.");
                return;
            }
        } catch (Exception e) {
            setError("Budget must be greater than 0 TND.");
            return;
        }

        String season = current.getSeason().toLowerCase(Locale.ROOT);
        if (!AIQueryRequest.VALID_SEASONS.contains(season)) {
            setError("Please select a season.");
            return;
        }

        int duration = current.getDurationDays();
        if (duration < AIQueryRequest.MIN_DURATION_DAYS || duration > AIQueryRequest.MAX_DURATION_DAYS) {
            setError("Duration must be between 1 and 30 days.");
            return;
        }

        int travelers = current.getTravelers();
        if (travelers < AIQueryRequest.MIN_TRAVELERS || travelers > AIQueryRequest.MAX_TRAVELERS) {
            setError("Number of travelers must be between 1 and 10.");
            return;
        }

        AIQueryRequest request = new AIQueryRequest(
                current.getClient().getId(),
                budgetDecimal,
                season,
                duration,
                travelers,
                current.getClient().getTastes(),
                current.getPastDestinations()
        );

        // Transition to querying state (displays loading screen)
        updateUiState(new AIAssistantUiState(
                false,
                true,
                false,
                current.getClient(),
                current.getPastDestinations(),
                current.getBudget(),
                current.getSeason(),
                current.getDurationDays(),
                current.getTravelers(),
                current.getSuggestions(),
                current.getSavedSuggestionKeys(),
                null,
                null
        ));

        aiAssistantService.generateDestinations(request).addOnSuccessListener(suggestions -> {
            updateUiState(new AIAssistantUiState(
                    false,
                    false,
                    false,
                    current.getClient(),
                    current.getPastDestinations(),
                    current.getBudget(),
                    current.getSeason(),
                    current.getDurationDays(),
                    current.getTravelers(),
                    suggestions,
                    current.getSavedSuggestionKeys(),
                    null,
                    null
            ));
        }).addOnFailureListener(e -> {
            boolean timedOut = (e instanceof TimeoutException)
                    || (e.getMessage() != null && e.getMessage().toLowerCase(Locale.ROOT).contains("timed out"));

            String message = timedOut
                    ? "Request timed out after 30 seconds. Please check your connection and retry."
                    : (e.getMessage() != null ? e.getMessage() : "Failed to generate destination ideas. Please try again.");

            updateUiState(new AIAssistantUiState(
                    false,
                    false,
                    timedOut,
                    current.getClient(),
                    current.getPastDestinations(),
                    current.getBudget(),
                    current.getSeason(),
                    current.getDurationDays(),
                    current.getTravelers(),
                    current.getSuggestions(),
                    current.getSavedSuggestionKeys(),
                    message,
                    null
            ));
        });
    }

    /**
     * Cancels an ongoing AI query.
     */
    public void cancelAiQuery() {
        AIAssistantUiState current = getCurrentState();
        if (current.isQueryingAi()) {
            updateUiState(new AIAssistantUiState(
                    false,
                    false,
                    false,
                    current.getClient(),
                    current.getPastDestinations(),
                    current.getBudget(),
                    current.getSeason(),
                    current.getDurationDays(),
                    current.getTravelers(),
                    current.getSuggestions(),
                    current.getSavedSuggestionKeys(),
                    null,
                    null
            ));
        }
    }

    /**
     * Saves a destination suggestion to Firestore (AI-06).
     */
    public void saveSuggestion(@NonNull AISuggestion suggestion) {
        Objects.requireNonNull(suggestion, "suggestion cannot be null");
        AIAssistantUiState current = getCurrentState();

        aiAssistantService.saveSuggestion(suggestion).addOnSuccessListener(savedDocId -> {
            Set<String> newSavedKeys = new HashSet<>(current.getSavedSuggestionKeys());
            if (savedDocId != null) {
                newSavedKeys.add(savedDocId);
            }
            if (suggestion.getId() != null) {
                newSavedKeys.add(suggestion.getId());
            }
            if (suggestion.getCity() != null && suggestion.getCountry() != null) {
                newSavedKeys.add(suggestion.getCity() + "_" + suggestion.getCountry());
            }

            updateUiState(new AIAssistantUiState(
                    current.isLoading(),
                    current.isQueryingAi(),
                    current.isTimedOut(),
                    current.getClient(),
                    current.getPastDestinations(),
                    current.getBudget(),
                    current.getSeason(),
                    current.getDurationDays(),
                    current.getTravelers(),
                    current.getSuggestions(),
                    newSavedKeys,
                    null,
                    "Destination idea saved."
            ));
        }).addOnFailureListener(e -> {
            setError(e.getMessage() != null ? e.getMessage() : "Failed to save destination idea.");
        });
    }

    public void clearError() {
        AIAssistantUiState current = getCurrentState();
        if (current.getErrorMessage() != null) {
            updateUiState(new AIAssistantUiState(
                    current.isLoading(),
                    current.isQueryingAi(),
                    current.isTimedOut(),
                    current.getClient(),
                    current.getPastDestinations(),
                    current.getBudget(),
                    current.getSeason(),
                    current.getDurationDays(),
                    current.getTravelers(),
                    current.getSuggestions(),
                    current.getSavedSuggestionKeys(),
                    null,
                    current.getSuccessMessage()
            ));
        }
    }

    private void setError(String message) {
        AIAssistantUiState current = getCurrentState();
        updateUiState(new AIAssistantUiState(
                current.isLoading(),
                false,
                current.isTimedOut(),
                current.getClient(),
                current.getPastDestinations(),
                current.getBudget(),
                current.getSeason(),
                current.getDurationDays(),
                current.getTravelers(),
                current.getSuggestions(),
                current.getSavedSuggestionKeys(),
                message,
                null
        ));
    }

    @NonNull
    private AIAssistantUiState getCurrentState() {
        AIAssistantUiState state = uiState.getValue();
        return state != null ? state : AIAssistantUiState.initial();
    }

    private void updateUiState(@NonNull AIAssistantUiState newState) {
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                uiState.setValue(newState);
            } else {
                uiState.postValue(newState);
            }
        } catch (RuntimeException e) {
            // JVM unit test fallback when Android Looper is unmocked
            uiState.setValue(newState);
        }
    }
}
