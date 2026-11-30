package com.traveldesk.app.ui.trip;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.traveldesk.app.data.ai.AIAssistantService;
import com.traveldesk.app.data.ai.GeminiAIAssistantImpl;
import com.traveldesk.app.data.repository.AuthRepository;
import com.traveldesk.app.data.repository.AuthRepositoryImpl;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.ClientRepositoryImpl;
import com.traveldesk.app.data.repository.PaymentRepository;
import com.traveldesk.app.data.repository.PaymentRepositoryImpl;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.data.repository.TripRepositoryImpl;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.PaymentMethod;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;
import com.traveldesk.app.domain.model.TripWithDetails;
import com.traveldesk.app.ui.dashboard.IataCodeHelper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * ViewModel managing Trip & Payment management details, payment logging with balance ceiling validation (PAY-03),
 * payment history in reverse-chronological order (PAY-06), payment deletion with recalculation (PAY-07),
 * and Trip Creation flow with AI suggestion conversion (AI-10, T-10).
 */
public class TripPaymentViewModel extends ViewModel {

    private final TripRepository tripRepository;
    private final PaymentRepository paymentRepository;
    private final AIAssistantService aiAssistantService;
    private final AuthRepository authRepository;
    @Nullable
    private final ClientRepository clientRepository;

    private final MutableLiveData<TripPaymentUiState> uiState;
    private final MutableLiveData<List<Client>> availableClients = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Client> tripClient = new MutableLiveData<>();
    private final MutableLiveData<List<TripTravelersAdapter.TravelerSummary>> travelerSummaries = new MutableLiveData<>(Collections.emptyList());
    private String currentTripId;
    private List<Client> cachedClients = Collections.emptyList();

    /**
     * Default constructor for Android runtime.
     */
    public TripPaymentViewModel() {
        this(new TripRepositoryImpl(),
                new PaymentRepositoryImpl(),
                new GeminiAIAssistantImpl(),
                new AuthRepositoryImpl(),
                new ClientRepositoryImpl());
    }

    /**
     * 4-arg dependency injection constructor preserved for unit tests.
     */
    public TripPaymentViewModel(@NonNull TripRepository tripRepository,
                                @NonNull PaymentRepository paymentRepository,
                                @Nullable AIAssistantService aiAssistantService,
                                @Nullable AuthRepository authRepository) {
        this(tripRepository, paymentRepository, aiAssistantService, authRepository, null);
    }

    /**
     * Full dependency injection constructor for unit testing.
     */
    public TripPaymentViewModel(@NonNull TripRepository tripRepository,
                                @NonNull PaymentRepository paymentRepository,
                                @Nullable AIAssistantService aiAssistantService,
                                @Nullable AuthRepository authRepository,
                                @Nullable ClientRepository clientRepository) {
        this.tripRepository = Objects.requireNonNull(tripRepository, "tripRepository cannot be null");
        this.paymentRepository = Objects.requireNonNull(paymentRepository, "paymentRepository cannot be null");
        this.aiAssistantService = aiAssistantService;
        this.authRepository = authRepository;
        this.clientRepository = clientRepository;
        this.uiState = new MutableLiveData<>(TripPaymentUiState.initial(false));
    }

    @NonNull
    public LiveData<TripPaymentUiState> getUiState() {
        return uiState;
    }

    @NonNull
    public LiveData<List<Client>> getAvailableClients() {
        return availableClients;
    }

    @NonNull
    public LiveData<Client> getTripClient() {
        return tripClient;
    }

    @NonNull
    public LiveData<List<TripTravelersAdapter.TravelerSummary>> getTravelerSummaries() {
        return travelerSummaries;
    }

    public void loadAvailableClients() {
        if (clientRepository == null) return;
        clientRepository.getClientsUnorderedFallback()
                .addOnSuccessListener(clients -> {
                    List<Client> list = clients != null ? clients : Collections.emptyList();
                    cachedClients = list;
                    availableClients.postValue(list);
                    TripPaymentUiState state = uiState.getValue();
                    if (state != null && state.getTrip() != null) {
                        publishTravelerSummaries(state.getTrip(), state.getPayments());
                    }
                });
    }

    public void setCreateMode(boolean isCreateMode) {
        updateUiState(new TripPaymentUiState(
                false,
                isCreateMode,
                null,
                null,
                Collections.emptyList(),
                null,
                null,
                false,
                false,
                null
        ));
    }

    /**
     * Loads trip details and payment installments by trip ID.
     */
    public void loadTripDetails(@Nullable String tripId) {
        if (tripId == null || tripId.trim().isEmpty()) {
            updateUiState(new TripPaymentUiState(
                    false,
                    false,
                    null,
                    null,
                    Collections.emptyList(),
                    "Invalid trip ID.",
                    null,
                    false,
                    false,
                    null
            ));
            return;
        }

        this.currentTripId = tripId.trim();
        updateUiState(TripPaymentUiState.loading(false));

        tripRepository.getTripById(currentTripId)
                .addOnSuccessListener(trip -> {
                    if (trip == null) {
                        updateUiState(new TripPaymentUiState(
                                false,
                                false,
                                null,
                                null,
                                Collections.emptyList(),
                                "Trip not found.",
                                null,
                                false,
                                false,
                                null
                        ));
                        return;
                    }

                    // Load linked client metadata for bidirectional navigation
                    if (clientRepository != null && trip.getClientId() != null) {
                        clientRepository.getClientById(trip.getClientId())
                                .addOnSuccessListener(client -> {
                                    if (client != null) {
                                        tripClient.postValue(client);
                                    }
                                });
                    }

                    // Fetch payment history for this trip
                    paymentRepository.getPaymentsByTripId(currentTripId)
                            .addOnSuccessListener(payments -> {
                                List<Payment> paymentList = payments != null ? payments : Collections.emptyList();

                                BigDecimal totalPrice = trip.getTotalPrice() != null ? trip.getTotalPrice() : BigDecimal.ZERO;
                                BigDecimal paidAmount = trip.getPaidAmount() != null ? trip.getPaidAmount() : BigDecimal.ZERO;

                                BigDecimal remainingBalance = TripCalculator.calculateRemainingBalance(totalPrice, paidAmount);
                                Date now = new Date();
                                boolean isLate = TripCalculator.isTripLate(trip.getDepartureDate(), remainingBalance, now);

                                String iata = IataCodeHelper.getIataCode(trip.getPrimaryCity());
                                TripWithDetails details = new TripWithDetails(trip, remainingBalance, isLate, paymentList.size(), null, iata);

                                publishTravelerSummaries(trip, paymentList);

                                updateUiState(new TripPaymentUiState(
                                        false,
                                        false,
                                        trip,
                                        details,
                                        paymentList,
                                        null,
                                        null,
                                        false,
                                        false,
                                        null
                                ));
                            })
                            .addOnFailureListener(e -> {
                                String errorMsg = e != null ? e.getMessage() : "Failed to load payments.";
                                setError(errorMsg);
                            });
                })
                .addOnFailureListener(e -> {
                    String errorMsg = e != null ? e.getMessage() : "Failed to load trip.";
                    setError(errorMsg);
                });
    }

    /**
     * Logs a new payment installment with instant client-side ceiling validation (PAY-03, T-04).
     */
    public void logPayment(@Nullable String amountStr,
                           @Nullable Date paymentDate,
                           @NonNull PaymentMethod method) {
        if (currentTripId == null || currentTripId.isEmpty()) {
            setError("No trip currently loaded.");
            return;
        }

        TripPaymentUiState currentState = uiState.getValue();
        TripWithDetails currentDetails = currentState != null ? currentState.getTripWithDetails() : null;
        if (currentDetails == null || currentDetails.getRemainingBalance() == null) {
            setError("Trip financial details not available.");
            return;
        }

        // 1. Amount validation
        if (amountStr == null || amountStr.trim().isEmpty()) {
            setError("Please enter a valid amount.");
            return;
        }

        BigDecimal amount;
        try {
            amount = new BigDecimal(amountStr.trim()).setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
        } catch (NumberFormatException e) {
            setError("Please enter a valid amount.");
            return;
        }

        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            setError("Please enter a valid amount.");
            return;
        }

        BigDecimal remainingBalance = currentDetails.getRemainingBalance();
        if (amount.compareTo(remainingBalance) > 0) {
            String formattedBalance = TripPaymentUiState.formatCurrencyNumber(remainingBalance);
            setError("Payment cannot exceed remaining balance (" + formattedBalance + " TND).");
            return;
        }

        // 2. Date validation (PAY-04: defaults to today, cannot be in future)
        Date effectiveDate = paymentDate != null ? paymentDate : new Date();
        Calendar calInput = Calendar.getInstance();
        calInput.setTime(effectiveDate);
        calInput.set(Calendar.HOUR_OF_DAY, 0);
        calInput.set(Calendar.MINUTE, 0);
        calInput.set(Calendar.SECOND, 0);
        calInput.set(Calendar.MILLISECOND, 0);

        Calendar calToday = Calendar.getInstance();
        calToday.set(Calendar.HOUR_OF_DAY, 23);
        calToday.set(Calendar.MINUTE, 59);
        calToday.set(Calendar.SECOND, 59);
        calToday.set(Calendar.MILLISECOND, 999);

        if (calInput.after(calToday)) {
            setError("Payment date cannot be in the future.");
            return;
        }

        // 3. Execute atomic payment transaction
        updateUiState(new TripPaymentUiState(
                true,
                false,
                currentState.getTrip(),
                currentState.getTripWithDetails(),
                currentState.getPayments(),
                null,
                null,
                false,
                false,
                null
        ));

        paymentRepository.logPaymentTransaction(currentTripId, amount, method, effectiveDate)
                .addOnSuccessListener(paymentId -> {
                    // Reload trip details to fetch fresh balance and status
                    tripRepository.getTripById(currentTripId)
                            .addOnSuccessListener(updatedTrip -> {
                                if (updatedTrip != null) {
                                    paymentRepository.getPaymentsByTripId(currentTripId)
                                            .addOnSuccessListener(updatedPayments -> {
                                                List<Payment> paymentList = updatedPayments != null ? updatedPayments : Collections.emptyList();

                                                BigDecimal updatedTotal = updatedTrip.getTotalPrice() != null ? updatedTrip.getTotalPrice() : BigDecimal.ZERO;
                                                BigDecimal updatedPaid = updatedTrip.getPaidAmount() != null ? updatedTrip.getPaidAmount() : BigDecimal.ZERO;
                                                BigDecimal updatedRemaining = TripCalculator.calculateRemainingBalance(updatedTotal, updatedPaid);
                                                boolean isLate = TripCalculator.isTripLate(updatedTrip.getDepartureDate(), updatedRemaining, new Date());
                                                String iata = IataCodeHelper.getIataCode(updatedTrip.getPrimaryCity());

                                                TripWithDetails updatedDetails = new TripWithDetails(updatedTrip, updatedRemaining, isLate, paymentList.size(), null, iata);

                                                String amountFormatted = TripPaymentUiState.formatCurrencyNumber(amount);
                                                updateUiState(new TripPaymentUiState(
                                                        false,
                                                        false,
                                                        updatedTrip,
                                                        updatedDetails,
                                                        paymentList,
                                                        null,
                                                        "Payment of " + amountFormatted + " TND recorded successfully.",
                                                        false,
                                                        true,
                                                        null
                                                ));
                                            })
                                            .addOnFailureListener(e -> setError(e != null ? e.getMessage() : "Failed to reload payments."));
                                } else {
                                    updateUiState(new TripPaymentUiState(
                                            false,
                                            false,
                                            currentState.getTrip(),
                                            currentState.getTripWithDetails(),
                                            currentState.getPayments(),
                                            null,
                                            "Payment recorded successfully.",
                                            false,
                                            true,
                                            null
                                    ));
                                }
                            })
                            .addOnFailureListener(e -> setError(e != null ? e.getMessage() : "Failed to reload trip."));
                })
                .addOnFailureListener(e -> {
                    String errorMsg = e != null ? e.getMessage() : "Failed to record payment.";
                    setError(errorMsg);
                });
    }

    /**
     * Deletes a payment installment and recalculates trip status and balance (PAY-07).
     */
    public void deletePayment(@Nullable String paymentId) {
        if (currentTripId == null || currentTripId.isEmpty() || paymentId == null || paymentId.isEmpty()) {
            setError("Invalid trip or payment ID.");
            return;
        }

        TripPaymentUiState currentState = uiState.getValue();
        updateUiState(new TripPaymentUiState(
                true,
                false,
                currentState != null ? currentState.getTrip() : null,
                currentState != null ? currentState.getTripWithDetails() : null,
                currentState != null ? currentState.getPayments() : Collections.emptyList(),
                null,
                null,
                false,
                false,
                null
        ));

        paymentRepository.deletePaymentTransaction(currentTripId, paymentId)
                .addOnSuccessListener(aVoid -> {
                    // Reload trip details to update status and remaining balance
                    loadTripDetails(currentTripId);
                })
                .addOnFailureListener(e -> {
                    String errorMsg = e != null ? e.getMessage() : "Failed to delete payment.";
                    setError(errorMsg);
                });
    }

    /**
     * Atomically deletes the current trip and all its payment records (TRP-03, BR-08).
     */
    public void deleteTrip(@NonNull Runnable onDeleted) {
        if (currentTripId == null || currentTripId.isEmpty()) {
            setError("Invalid trip ID.");
            return;
        }
        tripRepository.deleteTripCascade(currentTripId)
                .addOnSuccessListener(aVoid -> onDeleted.run())
                .addOnFailureListener(e -> {
                    String errorMsg = e != null ? e.getMessage() : "Failed to delete trip.";
                    setError(errorMsg);
                });
    }

    /**
     * Toggles whether the trip is manually marked as Trip Done vs Ongoing/Not Done.
     */
    public void toggleTripDone() {
        TripPaymentUiState current = uiState.getValue();
        Trip existing = current != null ? current.getTrip() : null;
        if (existing == null || currentTripId == null || currentTripId.isEmpty()) {
            setError("No trip loaded.");
            return;
        }
        boolean currentlyDone = existing.isTripDone(new Date());
        boolean markDone = !currentlyDone;
        existing.setManuallyCompleted(markDone);
        existing.setStatus(markDone
                ? TripStatus.COMPLETED
                : TripCalculator.evaluateTripStatus(
                        existing.getTotalPrice(),
                        existing.getPaidAmount() != null ? existing.getPaidAmount() : BigDecimal.ZERO,
                        existing.getReturnDate(),
                        new Date()));
        persistUpdatedTrip(existing, () -> {
        });
    }

    /**
     * Enrolls another existing client in the currently loaded trip, enforcing duplicate and max capacity rules.
     */
    public void addTravelerToTrip(@Nullable String newClientId) {
        TripPaymentUiState current = uiState.getValue();
        Trip existing = current != null ? current.getTrip() : null;
        if (existing == null || currentTripId == null || currentTripId.isEmpty()) {
            setError("No trip currently loaded.");
            return;
        }
        if (newClientId == null || newClientId.trim().isEmpty()) {
            setError("Please select a valid client.");
            return;
        }
        String cleanClientId = newClientId.trim();
        if (existing.hasParticipant(cleanClientId)) {
            setError("This client is already added to this trip.");
            return;
        }
        if (!existing.canAddParticipant()) {
            setError("Trip is full (max " + existing.getMaxTravelers() + " travelers).");
            return;
        }

        updateUiState(TripPaymentUiState.loading(false));
        tripRepository.addParticipantToTrip(currentTripId, cleanClientId)
                .addOnSuccessListener(aVoid -> loadTripDetails(currentTripId))
                .addOnFailureListener(e -> {
                    String msg = e != null && e.getMessage() != null ? e.getMessage() : "Failed to add traveler.";
                    setError(msg);
                });
    }

    private void publishTravelerSummaries(@NonNull Trip trip, @NonNull List<Payment> allPayments) {
        java.util.Map<String, Client> clientById = new java.util.HashMap<>();
        for (Client c : cachedClients) {
            if (c != null && c.getId() != null) {
                clientById.put(c.getId(), c);
            }
        }
        Client linkedPrimary = tripClient.getValue();
        if (linkedPrimary != null && linkedPrimary.getId() != null && !clientById.containsKey(linkedPrimary.getId())) {
            clientById.put(linkedPrimary.getId(), linkedPrimary);
        }

        List<String> participantIds = trip.getEffectiveParticipantIds();
        List<TripTravelersAdapter.TravelerSummary> summaries = new ArrayList<>(participantIds.size());
        BigDecimal perPersonPrice = trip.getEffectiveUnitPrice();
        Date now = new Date();

        for (String cid : participantIds) {
            Client c = clientById.get(cid);
            String name = c != null && c.getFullName() != null ? c.getFullName() : "Traveler";
            List<Payment> clientPayments = ClientTripPaymentViewModel.filterPaymentsForClient(trip, cid, allPayments);
            BigDecimal paid = ClientTripPaymentViewModel.sumPaymentsOrFallback(trip, cid, clientPayments);
            BigDecimal remaining = TripCalculator.calculateRemainingBalance(perPersonPrice, paid);
            boolean isLate = TripCalculator.isTripLate(trip.getDepartureDate(), remaining, now);
            String methods = ClientTripPaymentViewModel.summarizeMethods(clientPayments);
            summaries.add(new TripTravelersAdapter.TravelerSummary(
                    cid, name, paid, perPersonPrice, remaining, isLate, methods));
        }
        travelerSummaries.postValue(summaries);
    }

    /**
     * Reassigns the currently loaded trip to a different client without changing destination or prices.
     */
    public void reassignTripClient(@Nullable String newClientId, @NonNull Runnable onReassigned) {
        TripPaymentUiState current = uiState.getValue();
        Trip existing = current != null ? current.getTrip() : null;
        if (existing == null || currentTripId == null || currentTripId.isEmpty()) {
            setError("No trip loaded to reassign.");
            return;
        }
        if (newClientId == null || newClientId.trim().isEmpty()) {
            setError("Please select a valid client.");
            return;
        }
        Trip updated = new Trip(
                existing.getId(),
                existing.getAgentId(),
                newClientId.trim(),
                existing.getCountry(),
                existing.getCity(),
                existing.getDepartureDate(),
                existing.getReturnDate(),
                existing.getTotalPrice(),
                existing.getPaidAmount() != null ? existing.getPaidAmount() : BigDecimal.ZERO,
                existing.getStatus(),
                existing.getSourceSuggestionId(),
                existing.getCreatedAt()
        );
        persistUpdatedTrip(updated, onReassigned);
    }

    /**
     * Updates an existing trip's destination, dates, or total price and recalculates status.
     */
    public void updateTrip(@Nullable String country,
                           @Nullable String city,
                           @Nullable Date departureDate,
                           @Nullable Date returnDate,
                           @Nullable String priceStr,
                           @NonNull Runnable onUpdated) {
        updateTrip(null, country, city, departureDate, returnDate, priceStr, onUpdated);
    }

    /**
     * Updates an existing trip including an optional reassigned client ID.
     */
    public void updateTrip(@Nullable String newClientId,
                           @Nullable String country,
                           @Nullable String city,
                           @Nullable Date departureDate,
                           @Nullable Date returnDate,
                           @Nullable String priceStr,
                           @NonNull Runnable onUpdated) {
        updateTrip(newClientId, country, city, departureDate, returnDate, priceStr, null, onUpdated);
    }

    /**
     * Updates an existing trip's destination, dates, price per traveler, and max traveler capacity.
     */
    public void updateTrip(@Nullable String newClientId,
                           @Nullable String country,
                           @Nullable String city,
                           @Nullable Date departureDate,
                           @Nullable Date returnDate,
                           @Nullable String priceStr,
                           @Nullable String maxTravelersStr,
                           @NonNull Runnable onUpdated) {
        TripPaymentUiState current = uiState.getValue();
        Trip existing = current != null ? current.getTrip() : null;
        if (existing == null || currentTripId == null || currentTripId.isEmpty()) {
            setError("No trip loaded to update.");
            return;
        }
        if (country == null || country.trim().isEmpty()) {
            setError("Destination country is required.");
            return;
        }
        if (city == null || city.trim().isEmpty()) {
            setError("Destination city is required.");
            return;
        }
        if (departureDate == null || returnDate == null) {
            setError("Departure and return dates are required.");
            return;
        }
        if (!returnDate.after(departureDate)) {
            setError("Return date must follow departure date.");
            return;
        }
        if (priceStr == null || priceStr.trim().isEmpty()) {
            setError("Total price is required.");
            return;
        }
        BigDecimal unitPrice;
        try {
            unitPrice = new BigDecimal(priceStr.trim()).setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
        } catch (NumberFormatException e) {
            setError("Total price must be a valid number.");
            return;
        }
        if (unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            setError("Total price must be greater than zero.");
            return;
        }

        int maxTravelers = existing.getMaxTravelers();
        if (maxTravelersStr != null && !maxTravelersStr.trim().isEmpty()) {
            try {
                maxTravelers = Integer.parseInt(maxTravelersStr.trim());
            } catch (NumberFormatException e) {
                setError("Max people must be a valid whole number.");
                return;
            }
            if (maxTravelers < 1) {
                setError("Max people must be at least 1.");
                return;
            }
            int enrolledCount = existing.getEffectiveParticipantIds().size();
            if (maxTravelers < enrolledCount) {
                setError("Max people cannot be less than " + enrolledCount + " enrolled travelers.");
                return;
            }
        }

        int participantCount = Math.max(1, existing.getEffectiveParticipantIds().size());
        BigDecimal totalPrice = unitPrice.multiply(BigDecimal.valueOf(participantCount))
                .setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
        BigDecimal paid = existing.getPaidAmount() != null ? existing.getPaidAmount() : BigDecimal.ZERO;
        if (totalPrice.compareTo(paid) < 0) {
            setError("Total price cannot be less than amount already paid.");
            return;
        }

        String resolvedClientId = (newClientId != null && !newClientId.trim().isEmpty())
                ? newClientId.trim()
                : existing.getClientId();

        Trip updated = new Trip(
                existing.getId(),
                existing.getAgentId(),
                resolvedClientId,
                country.trim(),
                city.trim(),
                departureDate,
                returnDate,
                totalPrice,
                paid,
                existing.getStatus(),
                existing.getSourceSuggestionId(),
                existing.getCreatedAt()
        );
        updated.setUnitPrice(unitPrice);
        updated.setMaxTravelers(maxTravelers);
        if (newClientId == null || newClientId.trim().isEmpty()) {
            updated.setParticipantIds(existing.getEffectiveParticipantIds());
        } else if (!existing.getEffectiveParticipantIds().isEmpty()) {
            List<String> ids = new ArrayList<>(existing.getEffectiveParticipantIds());
            if (!ids.contains(resolvedClientId)) {
                ids.set(0, resolvedClientId);
            }
            updated.setParticipantIds(ids);
        }
        updated.setPaidByClient(existing.getPaidByClient());
        updated.setManuallyCompleted(existing.isManuallyCompleted());
        updated.recalculateTotalPriceForParticipants();

        persistUpdatedTrip(updated, onUpdated);
    }

    private void persistUpdatedTrip(@NonNull Trip updated, @NonNull Runnable onUpdated) {
        tripRepository.updateTrip(updated)
                .addOnSuccessListener(aVoid -> {
                    onUpdated.run();
                    loadTripDetails(currentTripId);
                })
                .addOnFailureListener(e -> {
                    String msg = e != null ? e.getMessage() : "Failed to update trip.";
                    setError(msg);
                });
    }

    /**
     * Creates a new trip domain entity, and converts AI suggestion if suggestionId is present (AI-10, T-10).
     */
    public void createTrip(@Nullable String clientId,
                           @Nullable String country,
                           @Nullable String city,
                           @Nullable Date departureDate,
                           @Nullable Date returnDate,
                           @Nullable String priceStr,
                           @Nullable String suggestionId) {
        createTrip(clientId, country, city, departureDate, returnDate, priceStr, "1", suggestionId);
    }

    /**
     * Creates a new trip with max traveler capacity (defaults to 1 if omitted).
     */
    public void createTrip(@Nullable String clientId,
                           @Nullable String country,
                           @Nullable String city,
                           @Nullable Date departureDate,
                           @Nullable Date returnDate,
                           @Nullable String priceStr,
                           @Nullable String maxTravelersStr,
                           @Nullable String suggestionId) {
        if (clientId == null || clientId.trim().isEmpty()) {
            setError("Client ID is required.");
            return;
        }
        if (country == null || country.trim().isEmpty()) {
            setError("Destination country is required.");
            return;
        }
        if (city == null || city.trim().isEmpty()) {
            setError("Destination city is required.");
            return;
        }
        if (departureDate == null) {
            setError("Departure date is required.");
            return;
        }
        if (returnDate == null) {
            setError("Return date is required.");
            return;
        }
        if (returnDate.before(departureDate)) {
            setError("Return date cannot precede departure date.");
            return;
        }
        if (priceStr == null || priceStr.trim().isEmpty()) {
            setError("Total price is required.");
            return;
        }

        BigDecimal totalPrice;
        try {
            totalPrice = new BigDecimal(priceStr.trim()).setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
        } catch (NumberFormatException e) {
            setError("Total price must be a valid number.");
            return;
        }

        if (totalPrice.compareTo(BigDecimal.ZERO) <= 0) {
            setError("Total price must be greater than zero.");
            return;
        }

        int maxTravelers = 1;
        if (maxTravelersStr != null && !maxTravelersStr.trim().isEmpty()) {
            try {
                maxTravelers = Integer.parseInt(maxTravelersStr.trim());
            } catch (NumberFormatException e) {
                setError("Max people must be a valid whole number.");
                return;
            }
            if (maxTravelers < 1) {
                setError("Max people must be at least 1.");
                return;
            }
        }

        String agentId = authRepository != null ? authRepository.getCurrentAgentId() : "";

        Trip trip = new Trip();
        trip.setClientId(clientId.trim());
        trip.setParticipantIds(Collections.singletonList(clientId.trim()));
        trip.setMaxTravelers(maxTravelers);
        trip.setAgentId(agentId);
        trip.setCountry(country.trim());
        trip.setCity(city.trim());
        trip.setDepartureDate(departureDate);
        trip.setReturnDate(returnDate);
        trip.setUnitPrice(totalPrice);
        trip.setTotalPrice(totalPrice);
        trip.setPaidAmount(BigDecimal.ZERO);
        trip.setStatus(TripStatus.PENDING);
        trip.setCreatedAt(new Date());

        updateUiState(TripPaymentUiState.loading(true));

        tripRepository.saveTrip(trip)
                .addOnSuccessListener(newTripId -> {
                    // If triggered from AI suggestion, mark it converted (AI-10, T-10)
                    if (suggestionId != null && !suggestionId.trim().isEmpty() && aiAssistantService != null) {
                        aiAssistantService.markSuggestionConverted(suggestionId.trim(), newTripId)
                                .addOnSuccessListener(aVoid -> {
                                    updateUiState(new TripPaymentUiState(
                                            false,
                                            false,
                                            trip,
                                            null,
                                            Collections.emptyList(),
                                            null,
                                            "Trip created successfully.",
                                            true,
                                            false,
                                            newTripId
                                    ));
                                })
                                .addOnFailureListener(e -> {
                                    updateUiState(new TripPaymentUiState(
                                            false,
                                            false,
                                            trip,
                                            null,
                                            Collections.emptyList(),
                                            null,
                                            "Trip created successfully.",
                                            true,
                                            false,
                                            newTripId
                                    ));
                                });
                    } else {
                        updateUiState(new TripPaymentUiState(
                                false,
                                false,
                                trip,
                                null,
                                Collections.emptyList(),
                                null,
                                "Trip created successfully.",
                                true,
                                false,
                                newTripId
                        ));
                    }
                })
                .addOnFailureListener(e -> {
                    String errorMsg = e != null ? e.getMessage() : "Failed to create trip.";
                    setError(errorMsg);
                });
    }

    public void clearMessages() {
        TripPaymentUiState currentState = uiState.getValue();
        if (currentState != null) {
            updateUiState(new TripPaymentUiState(
                    currentState.isLoading(),
                    currentState.isCreateMode(),
                    currentState.getTrip(),
                    currentState.getTripWithDetails(),
                    currentState.getPayments(),
                    null,
                    null,
                    false,
                    false,
                    null
            ));
        }
    }

    private void setError(@NonNull String message) {
        TripPaymentUiState currentState = uiState.getValue();
        updateUiState(new TripPaymentUiState(
                false,
                currentState != null && currentState.isCreateMode(),
                currentState != null ? currentState.getTrip() : null,
                currentState != null ? currentState.getTripWithDetails() : null,
                currentState != null ? currentState.getPayments() : Collections.emptyList(),
                message,
                null,
                false,
                false,
                null
        ));
    }

    private void updateUiState(@NonNull TripPaymentUiState newState) {
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                uiState.setValue(newState);
            } else {
                uiState.postValue(newState);
            }
        } catch (RuntimeException e) {
            // Fallback for JVM unit tests where Looper is not mocked
            uiState.setValue(newState);
        }
    }
}
