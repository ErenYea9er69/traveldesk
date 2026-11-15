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
import com.traveldesk.app.data.repository.PaymentRepository;
import com.traveldesk.app.data.repository.PaymentRepositoryImpl;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.data.repository.TripRepositoryImpl;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.PaymentMethod;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;
import com.traveldesk.app.domain.model.TripWithDetails;
import com.traveldesk.app.ui.dashboard.IataCodeHelper;

import java.math.BigDecimal;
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

    private final MutableLiveData<TripPaymentUiState> uiState;
    private String currentTripId;

    /**
     * Default constructor for Android runtime.
     */
    public TripPaymentViewModel() {
        this(new TripRepositoryImpl(),
                new PaymentRepositoryImpl(),
                new GeminiAIAssistantImpl(),
                new AuthRepositoryImpl());
    }

    /**
     * Full dependency injection constructor for unit testing.
     */
    public TripPaymentViewModel(@NonNull TripRepository tripRepository,
                                @NonNull PaymentRepository paymentRepository,
                                @Nullable AIAssistantService aiAssistantService,
                                @Nullable AuthRepository authRepository) {
        this.tripRepository = Objects.requireNonNull(tripRepository, "tripRepository cannot be null");
        this.paymentRepository = Objects.requireNonNull(paymentRepository, "paymentRepository cannot be null");
        this.aiAssistantService = aiAssistantService;
        this.authRepository = authRepository;
        this.uiState = new MutableLiveData<>(TripPaymentUiState.initial(false));
    }

    @NonNull
    public LiveData<TripPaymentUiState> getUiState() {
        return uiState;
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

                    // Fetch payment history for this trip
                    paymentRepository.getPaymentsByTripId(currentTripId)
                            .addOnSuccessListener(payments -> {
                                List<Payment> paymentList = payments != null ? payments : Collections.emptyList();

                                BigDecimal totalPrice = trip.getTotalPrice() != null ? trip.getTotalPrice() : BigDecimal.ZERO;
                                BigDecimal paidAmount = trip.getPaidAmount() != null ? trip.getPaidAmount() : BigDecimal.ZERO;

                                BigDecimal remainingBalance = TripCalculator.calculateRemainingBalance(totalPrice, paidAmount);
                                Date now = new Date();
                                boolean isLate = TripCalculator.isTripLate(trip.getDepartureDate(), remainingBalance, now);

                                String iata = IataCodeHelper.getIataCode(trip.getCity());
                                TripWithDetails details = new TripWithDetails(trip, remainingBalance, isLate, paymentList.size(), null, iata);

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
                                                String iata = IataCodeHelper.getIataCode(updatedTrip.getCity());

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
     * Creates a new trip domain entity, and converts AI suggestion if suggestionId is present (AI-10, T-10).
     */
    public void createTrip(@Nullable String clientId,
                           @Nullable String country,
                           @Nullable String city,
                           @Nullable Date departureDate,
                           @Nullable Date returnDate,
                           @Nullable String priceStr,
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

        String agentId = authRepository != null ? authRepository.getCurrentAgentId() : "";

        Trip trip = new Trip();
        trip.setClientId(clientId.trim());
        trip.setAgentId(agentId);
        trip.setCountry(country.trim());
        trip.setCity(city.trim());
        trip.setDepartureDate(departureDate);
        trip.setReturnDate(returnDate);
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
