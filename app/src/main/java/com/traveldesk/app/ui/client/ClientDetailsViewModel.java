package com.traveldesk.app.ui.client;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.ai.AIAssistantService;
import com.traveldesk.app.data.ai.GeminiAIAssistantImpl;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.ClientRepositoryImpl;
import com.traveldesk.app.data.repository.PaymentRepository;
import com.traveldesk.app.data.repository.PaymentRepositoryImpl;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.data.repository.TripRepositoryImpl;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.AISuggestion;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripWithDetails;
import com.traveldesk.app.ui.dashboard.IataCodeHelper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * ViewModel managing client details, child trips with balance and late evaluation,
 * saved AI suggestions, passport reveal toggle (CLI-09), and atomic cascade deletion (CLI-05, BR-08, T-11).
 */
public class ClientDetailsViewModel extends ViewModel {

    private final ClientRepository clientRepository;
    private final TripRepository tripRepository;
    private final PaymentRepository paymentRepository;
    private final AIAssistantService aiAssistantService;

    private final MutableLiveData<ClientDetailsUiState> uiState;
    private String currentClientId;

    /**
     * Default constructor for Android runtime.
     */
    public ClientDetailsViewModel() {
        this(new ClientRepositoryImpl(),
                new TripRepositoryImpl(),
                new PaymentRepositoryImpl(),
                new GeminiAIAssistantImpl());
    }

    /**
     * Dependency injection constructor without explicit PaymentRepository.
     */
    public ClientDetailsViewModel(@NonNull ClientRepository clientRepository,
                                  @NonNull TripRepository tripRepository,
                                  @NonNull AIAssistantService aiAssistantService) {
        this(clientRepository, tripRepository, new PaymentRepositoryImpl(), aiAssistantService);
    }

    /**
     * Full dependency injection constructor for unit testing.
     */
    public ClientDetailsViewModel(@NonNull ClientRepository clientRepository,
                                  @NonNull TripRepository tripRepository,
                                  @Nullable PaymentRepository paymentRepository,
                                  @NonNull AIAssistantService aiAssistantService) {
        this.clientRepository = Objects.requireNonNull(clientRepository, "clientRepository cannot be null");
        this.tripRepository = Objects.requireNonNull(tripRepository, "tripRepository cannot be null");
        this.paymentRepository = paymentRepository;
        this.aiAssistantService = Objects.requireNonNull(aiAssistantService, "aiAssistantService cannot be null");
        this.uiState = new MutableLiveData<>(ClientDetailsUiState.initial());
    }

    /**
     * LiveData stream exposing immutable UI state.
     */
    @NonNull
    public LiveData<ClientDetailsUiState> getUiState() {
        return uiState;
    }

    @Nullable
    public String getCurrentClientId() {
        return currentClientId;
    }

    /**
     * Reloads current client file details (used in onResume).
     */
    public void reload() {
        if (currentClientId != null && !currentClientId.trim().isEmpty()) {
            loadClientDetails(currentClientId);
        }
    }

    /**
     * Loads client profile, child trips with computed financials, and saved AI suggestions.
     * Also counts child trips and child payments for deletion confirmation.
     *
     * @param clientId ID of the client to load.
     */
    public void loadClientDetails(@Nullable String clientId) {
        if (clientId == null || clientId.trim().isEmpty()) {
            updateState(ClientDetailsUiState.error("Client ID is required."));
            return;
        }

        this.currentClientId = clientId.trim();

        ClientDetailsUiState current = uiState.getValue();
        if (current != null && current.getClient() != null) {
            updateState(ClientDetailsUiState.loadingWithExisting(
                    current.getClient(),
                    current.isPassportRevealed(),
                    current.getTrips(),
                    current.getSuggestions(),
                    current.getChildTripsCount(),
                    current.getChildPaymentsCount()));
        } else {
            updateState(ClientDetailsUiState.loading());
        }

        final Object lock = new Object();
        final Client[] clientHolder = new Client[1];
        @SuppressWarnings("unchecked")
        final List<TripWithDetails>[] tripsHolder = new List[]{Collections.emptyList()};
        @SuppressWarnings("unchecked")
        final List<AISuggestion>[] suggestionsHolder = new List[]{Collections.emptyList()};

        final int[] tripsCountHolder = new int[]{0};
        final int[] paymentsCountHolder = new int[]{0};
        final boolean[] clientDone = new boolean[]{false};
        final boolean[] tripsDone = new boolean[]{false};
        final boolean[] suggestionsDone = new boolean[]{false};
        final String[] errorHolder = new String[]{null};

        Runnable checkAndPublish = () -> {
            synchronized (lock) {
                if (clientDone[0] && tripsDone[0] && suggestionsDone[0]) {
                    if (clientHolder[0] == null) {
                        String err = errorHolder[0] != null ? errorHolder[0] : "Client not found.";
                        updateState(ClientDetailsUiState.error(err));
                    } else {
                        boolean revealed = uiState.getValue() != null && uiState.getValue().isPassportRevealed();
                        updateState(ClientDetailsUiState.success(
                                clientHolder[0],
                                tripsHolder[0],
                                suggestionsHolder[0],
                                tripsCountHolder[0],
                                paymentsCountHolder[0],
                                revealed));
                    }
                }
            }
        };

        // 1. Fetch Client Document
        Task<Client> clientTask = clientRepository.getClientById(this.currentClientId);
        if (clientTask != null) {
            clientTask.addOnSuccessListener(client -> {
                synchronized (lock) {
                    if (client != null) {
                        clientHolder[0] = client;
                    } else {
                        errorHolder[0] = "Client not found.";
                    }
                    clientDone[0] = true;
                }
                checkAndPublish.run();
            }).addOnFailureListener(e -> {
                synchronized (lock) {
                    errorHolder[0] = (e != null && e.getMessage() != null) ? e.getMessage() : "Failed to load client.";
                    clientDone[0] = true;
                }
                checkAndPublish.run();
            });
        } else {
            synchronized (lock) {
                errorHolder[0] = "Failed to load client: task is null.";
                clientDone[0] = true;
            }
            checkAndPublish.run();
        }

        // 2. Fetch Trips (including multi-traveler group trips; fallback keeps Mockito mocks working)
        Task<List<Trip>> tripsTask = tripRepository.getTripsForParticipant(this.currentClientId);
        if (tripsTask == null) {
            tripsTask = tripRepository.getTripsByClientId(this.currentClientId);
        }
        if (tripsTask != null) {
            tripsTask.addOnSuccessListener(trips -> {
                if (trips == null || trips.isEmpty()) {
                    synchronized (lock) {
                        tripsHolder[0] = Collections.emptyList();
                        tripsCountHolder[0] = 0;
                        paymentsCountHolder[0] = 0;
                        tripsDone[0] = true;
                    }
                    checkAndPublish.run();
                    return;
                }

                int totalTrips = trips.size();
                Date now = new Date();
                List<TripWithDetails> detailsList = new ArrayList<>(totalTrips);

                for (Trip trip : trips) {
                    BigDecimal totalDue = trip.getEffectiveParticipantIds().size() > 1
                            ? trip.getEffectiveUnitPrice()
                            : (trip.getTotalPrice() != null ? trip.getTotalPrice() : BigDecimal.ZERO);
                    BigDecimal paid = trip.getEffectiveParticipantIds().size() > 1
                            ? trip.getClientPaidAmount(this.currentClientId)
                            : (trip.getPaidAmount() != null ? trip.getPaidAmount() : BigDecimal.ZERO);
                    BigDecimal remaining;
                    try {
                        remaining = TripCalculator.calculateRemainingBalance(totalDue, paid);
                    } catch (IllegalArgumentException e) {
                        remaining = BigDecimal.ZERO;
                    }
                    boolean isLate = TripCalculator.isTripLate(trip.getDepartureDate(), remaining, now);
                    String iata = IataCodeHelper.getIataCode(trip.getPrimaryCity());

                    TripWithDetails details = new TripWithDetails(trip, remaining, isLate, 0, "", iata);
                    detailsList.add(details);
                }

                synchronized (lock) {
                    tripsHolder[0] = detailsList;
                    tripsCountHolder[0] = totalTrips;
                }

                if (paymentRepository == null) {
                    synchronized (lock) {
                        tripsDone[0] = true;
                    }
                    checkAndPublish.run();
                    return;
                }

                // Query payments for each trip to tally childPaymentsCount
                final int[] tripsProcessed = new int[]{0};
                for (TripWithDetails detail : detailsList) {
                    String tripId = detail.getTrip() != null ? detail.getTrip().getId() : null;
                    if (tripId == null) {
                        synchronized (lock) {
                            tripsProcessed[0]++;
                            if (tripsProcessed[0] == totalTrips) {
                                tripsDone[0] = true;
                                checkAndPublish.run();
                            }
                        }
                        continue;
                    }

                    Task<List<Payment>> pTask = paymentRepository.getPaymentsByTripId(tripId);
                    if (pTask != null) {
                        pTask.addOnSuccessListener(payments -> {
                            int count = (payments != null) ? payments.size() : 0;
                            detail.setInstallmentCount(count);
                            synchronized (lock) {
                                paymentsCountHolder[0] += count;
                                tripsProcessed[0]++;
                                if (tripsProcessed[0] == totalTrips) {
                                    tripsDone[0] = true;
                                    checkAndPublish.run();
                                }
                            }
                        }).addOnFailureListener(e -> {
                            synchronized (lock) {
                                tripsProcessed[0]++;
                                if (tripsProcessed[0] == totalTrips) {
                                    tripsDone[0] = true;
                                    checkAndPublish.run();
                                }
                            }
                        });
                    } else {
                        synchronized (lock) {
                            tripsProcessed[0]++;
                            if (tripsProcessed[0] == totalTrips) {
                                tripsDone[0] = true;
                                checkAndPublish.run();
                            }
                        }
                    }
                }
            }).addOnFailureListener(e -> {
                synchronized (lock) {
                    tripsHolder[0] = Collections.emptyList();
                    tripsCountHolder[0] = 0;
                    paymentsCountHolder[0] = 0;
                    tripsDone[0] = true;
                }
                checkAndPublish.run();
            });
        } else {
            synchronized (lock) {
                tripsHolder[0] = Collections.emptyList();
                tripsCountHolder[0] = 0;
                paymentsCountHolder[0] = 0;
                tripsDone[0] = true;
            }
            checkAndPublish.run();
        }

        // 3. Fetch Saved AI Suggestions
        Task<List<AISuggestion>> suggestionsTask = aiAssistantService.getSuggestionsByClientId(this.currentClientId);
        if (suggestionsTask != null) {
            suggestionsTask.addOnSuccessListener(suggestions -> {
                synchronized (lock) {
                    suggestionsHolder[0] = (suggestions != null) ? suggestions : Collections.emptyList();
                    suggestionsDone[0] = true;
                }
                checkAndPublish.run();
            }).addOnFailureListener(e -> {
                synchronized (lock) {
                    suggestionsHolder[0] = Collections.emptyList();
                    suggestionsDone[0] = true;
                }
                checkAndPublish.run();
            });
        } else {
            synchronized (lock) {
                suggestionsHolder[0] = Collections.emptyList();
                suggestionsDone[0] = true;
            }
            checkAndPublish.run();
        }
    }

    /**
     * Toggles passport masking state between bullet-masked (••••••789) and unmasked (CLI-09).
     */
    public void togglePassportVisibility() {
        ClientDetailsUiState current = uiState.getValue();
        if (current != null) {
            boolean nextRevealed = !current.isPassportRevealed();
            updateState(current.withPassportRevealed(nextRevealed));
        }
    }

    /**
     * Explicitly sets passport visibility state (e.g., from default settings preference).
     */
    public void setPassportRevealed(boolean revealed) {
        ClientDetailsUiState current = uiState.getValue();
        if (current != null && current.isPassportRevealed() != revealed) {
            updateState(current.withPassportRevealed(revealed));
        }
    }

    /**
     * Returns the formatted passport display string according to current toggle state.
     */
    @NonNull
    public String getFormattedPassport() {
        ClientDetailsUiState current = uiState.getValue();
        if (current == null || current.getClient() == null) {
            return "—";
        }
        return ClientDetailsUiState.formatPassport(
                current.getClient().getPassportNumber(),
                current.isPassportRevealed());
    }

    /**
     * Executes atomic cascade deletion for the current client (CLI-05, BR-08, T-11).
     * Deletes the client document, trips, payments, and saved AI suggestions.
     */
    public void deleteClientCascade() {
        if (currentClientId == null || currentClientId.trim().isEmpty()) {
            updateState(ClientDetailsUiState.error("No client selected for deletion."));
            return;
        }

        ClientDetailsUiState current = uiState.getValue();
        if (current != null) {
            updateState(ClientDetailsUiState.loadingWithExisting(
                    current.getClient(),
                    current.isPassportRevealed(),
                    current.getTrips(),
                    current.getSuggestions(),
                    current.getChildTripsCount(),
                    current.getChildPaymentsCount()));
        } else {
            updateState(ClientDetailsUiState.loading());
        }

        Task<Void> task = clientRepository.deleteClientCascade(currentClientId);
        if (task == null) {
            updateState(ClientDetailsUiState.error("Failed to delete client: repository task is null."));
            return;
        }

        task.addOnSuccessListener(aVoid -> {
            updateState(ClientDetailsUiState.deleted());
        }).addOnFailureListener(e -> {
            String msg = (e != null && e.getMessage() != null) ? e.getMessage() : "Failed to delete client.";
            updateState(ClientDetailsUiState.error(msg,
                    current != null ? current.getClient() : null,
                    current != null && current.isPassportRevealed(),
                    current != null ? current.getTrips() : null,
                    current != null ? current.getSuggestions() : null,
                    current != null ? current.getChildTripsCount() : 0,
                    current != null ? current.getChildPaymentsCount() : 0));
        });
    }

    private void updateState(ClientDetailsUiState state) {
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                uiState.setValue(state);
            } else {
                uiState.postValue(state);
            }
        } catch (RuntimeException e) {
            // Fallback for JVM unit tests where Looper is not mocked
            uiState.setValue(state);
        }
    }
}
