package com.traveldesk.app.ui.trip;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * ViewModel managing a single client's payment ledger inside a specific trip (user-trip section).
 */
public class ClientTripPaymentViewModel extends ViewModel {

    private final TripRepository tripRepository;
    private final ClientRepository clientRepository;
    private final PaymentRepository paymentRepository;
    private final MutableLiveData<ClientTripPaymentUiState> uiState;

    private String currentTripId;
    private String currentClientId;

    public ClientTripPaymentViewModel() {
        this(new TripRepositoryImpl(), new ClientRepositoryImpl(), new PaymentRepositoryImpl());
    }

    public ClientTripPaymentViewModel(@NonNull TripRepository tripRepository,
                                      @NonNull ClientRepository clientRepository,
                                      @NonNull PaymentRepository paymentRepository) {
        this.tripRepository = Objects.requireNonNull(tripRepository, "tripRepository cannot be null");
        this.clientRepository = Objects.requireNonNull(clientRepository, "clientRepository cannot be null");
        this.paymentRepository = Objects.requireNonNull(paymentRepository, "paymentRepository cannot be null");
        this.uiState = new MutableLiveData<>(ClientTripPaymentUiState.loading());
    }

    @NonNull
    public LiveData<ClientTripPaymentUiState> getUiState() {
        return uiState;
    }

    public void load(@Nullable String tripId, @Nullable String clientId) {
        if (tripId == null || tripId.trim().isEmpty() || clientId == null || clientId.trim().isEmpty()) {
            setError("Trip ID and Client ID are required.");
            return;
        }
        this.currentTripId = tripId.trim();
        this.currentClientId = clientId.trim();
        updateState(ClientTripPaymentUiState.loading());

        final Object lock = new Object();
        final int[] completed = new int[]{0};
        final Trip[] tripHolder = new Trip[1];
        final Client[] clientHolder = new Client[1];
        @SuppressWarnings("unchecked")
        final List<Payment>[] paymentsHolder = new List[]{Collections.emptyList()};
        final String[] firstError = new String[]{null};

        Runnable onAllDone = () -> {
            synchronized (lock) {
                completed[0]++;
                if (completed[0] < 3) return;
            }
            Trip trip = tripHolder[0];
            if (trip == null) {
                setError(firstError[0] != null ? firstError[0] : "Trip not found.");
                return;
            }
            publishComputedState(trip, clientHolder[0], paymentsHolder[0], null, null, false);
        };

        tripRepository.getTripById(currentTripId)
                .addOnSuccessListener(t -> {
                    tripHolder[0] = t;
                    onAllDone.run();
                })
                .addOnFailureListener(e -> {
                    if (firstError[0] == null && e != null) firstError[0] = e.getMessage();
                    onAllDone.run();
                });

        clientRepository.getClientById(currentClientId)
                .addOnSuccessListener(c -> {
                    clientHolder[0] = c;
                    onAllDone.run();
                })
                .addOnFailureListener(e -> {
                    if (firstError[0] == null && e != null) firstError[0] = e.getMessage();
                    onAllDone.run();
                });

        paymentRepository.getPaymentsByTripId(currentTripId)
                .addOnSuccessListener(list -> {
                    paymentsHolder[0] = list != null ? list : Collections.emptyList();
                    onAllDone.run();
                })
                .addOnFailureListener(e -> {
                    if (firstError[0] == null && e != null) firstError[0] = e.getMessage();
                    onAllDone.run();
                });
    }

    public void logClientPayment(@Nullable String amountStr,
                                 @Nullable Date paymentDate,
                                 @NonNull PaymentMethod method) {
        ClientTripPaymentUiState current = uiState.getValue();
        if (current == null || current.getTrip() == null || currentClientId == null) {
            setError("Trip or client is not loaded.");
            return;
        }
        if (amountStr == null || amountStr.trim().isEmpty()) {
            setError("Please enter a valid payment amount.");
            return;
        }
        BigDecimal amount;
        try {
            amount = new BigDecimal(amountStr.trim()).setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
        } catch (NumberFormatException e) {
            setError("Please enter a valid payment amount.");
            return;
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            setError("Payment amount must be greater than zero.");
            return;
        }
        Date now = new Date();
        Date effectiveDate = paymentDate != null ? paymentDate : now;
        if (effectiveDate.after(now)) {
            setError("Payment date cannot be in the future.");
            return;
        }
        BigDecimal remaining = current.getClientRemaining();
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            setError("Payment is already completed for this traveler.");
            return;
        }
        if (amount.compareTo(remaining) != 0) {
            setError("Traveler must pay the exact trip amount of "
                    + TripPaymentUiState.formatCurrencyNumber(remaining) + " TND.");
            return;
        }

        updateState(ClientTripPaymentUiState.loading());
        paymentRepository.logPaymentTransaction(currentTripId, currentClientId, amount, method, effectiveDate)
                .addOnSuccessListener(paymentId -> reloadWithMessage("Payment Done."))
                .addOnFailureListener(e -> {
                    String msg = e != null && e.getMessage() != null ? e.getMessage() : "Failed to log payment.";
                    setError(msg);
                });
    }

    public void markPaymentDone(@NonNull PaymentMethod method, @Nullable Date paymentDate) {
        ClientTripPaymentUiState current = uiState.getValue();
        if (current == null || current.getTrip() == null) {
            setError("Trip details are not loaded.");
            return;
        }
        BigDecimal remaining = current.getClientRemaining();
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        logClientPayment(remaining.toPlainString(), paymentDate, method);
    }

    public void markNotPaid() {
        ClientTripPaymentUiState current = uiState.getValue();
        if (current == null || current.getClientPayments().isEmpty()) {
            return;
        }
        deleteClientPaymentsSequentially(new ArrayList<>(current.getClientPayments()), 0);
    }

    private void deleteClientPaymentsSequentially(@NonNull List<Payment> list, int index) {
        if (index >= list.size()) {
            reloadWithMessage("Marked as Not Paid.");
            return;
        }
        String pid = list.get(index).getId();
        if (pid == null || pid.trim().isEmpty()) {
            deleteClientPaymentsSequentially(list, index + 1);
            return;
        }
        updateState(ClientTripPaymentUiState.loading());
        paymentRepository.deletePaymentTransaction(currentTripId, pid)
                .addOnSuccessListener(aVoid -> deleteClientPaymentsSequentially(list, index + 1))
                .addOnFailureListener(e -> {
                    String msg = e != null && e.getMessage() != null ? e.getMessage() : "Failed to revert payment.";
                    setError(msg);
                });
    }

    public void deleteClientPayment(@Nullable String paymentId) {
        if (currentTripId == null || paymentId == null || paymentId.trim().isEmpty()) {
            return;
        }
        updateState(ClientTripPaymentUiState.loading());
        paymentRepository.deletePaymentTransaction(currentTripId, paymentId)
                .addOnSuccessListener(aVoid -> reloadWithMessage("Payment removed."))
                .addOnFailureListener(e -> {
                    String msg = e != null && e.getMessage() != null ? e.getMessage() : "Failed to delete payment.";
                    setError(msg);
                });
    }

    public void removeClientFromTrip(@NonNull Runnable onRemoved) {
        if (currentTripId == null || currentClientId == null) {
            setError("Missing trip or client reference.");
            return;
        }
        tripRepository.removeParticipantFromTrip(currentTripId, currentClientId)
                .addOnSuccessListener(aVoid -> onRemoved.run())
                .addOnFailureListener(e -> {
                    String msg = e != null && e.getMessage() != null ? e.getMessage() : "Could not remove traveler.";
                    setError(msg);
                });
    }

    private void reloadWithMessage(String infoMsg) {
        load(currentTripId, currentClientId);
        ClientTripPaymentUiState current = uiState.getValue();
        if (current != null && !current.isLoading() && current.getTrip() != null) {
            publishComputedState(
                    current.getTrip(), current.getClient(), current.getClientPayments(),
                    null, infoMsg, true);
        }
    }

    private void publishComputedState(@NonNull Trip trip,
                                      @Nullable Client client,
                                      @NonNull List<Payment> allTripPayments,
                                      @Nullable String error,
                                      @Nullable String info,
                                      boolean paymentLogged) {
        List<Payment> clientPayments = filterPaymentsForClient(trip, currentClientId, allTripPayments);
        BigDecimal totalDue = trip.getEffectiveUnitPrice();
        BigDecimal paid = sumPaymentsOrFallback(trip, currentClientId, clientPayments);
        BigDecimal remaining = TripCalculator.calculateRemainingBalance(totalDue, paid);
        boolean isLate = TripCalculator.isTripLate(trip.getDepartureDate(), remaining, new Date());
        String methodsSummary = summarizeMethods(clientPayments);

        updateState(new ClientTripPaymentUiState(
                false, trip, client, clientPayments,
                totalDue, paid, remaining, isLate, methodsSummary,
                error, info, paymentLogged
        ));
    }

    @NonNull
    public static List<Payment> filterPaymentsForClient(@NonNull Trip trip,
                                                        @NonNull String clientId,
                                                        @Nullable List<Payment> allPayments) {
        if (allPayments == null || allPayments.isEmpty()) {
            return Collections.emptyList();
        }
        List<Payment> filtered = new ArrayList<>();
        boolean isSingleLegacyOwner = clientId.equals(trip.getClientId()) && trip.getEffectiveParticipantIds().size() <= 1;
        for (Payment p : allPayments) {
            if (p == null) continue;
            if (clientId.equals(p.getClientId()) || (p.getClientId() == null && isSingleLegacyOwner)) {
                filtered.add(p);
            }
        }
        return filtered;
    }

    @NonNull
    public static BigDecimal sumPaymentsOrFallback(@NonNull Trip trip,
                                                   @NonNull String clientId,
                                                   @NonNull List<Payment> clientPayments) {
        if (!clientPayments.isEmpty()) {
            BigDecimal sum = BigDecimal.ZERO.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
            for (Payment p : clientPayments) {
                if (p.getAmount() != null) {
                    sum = sum.add(p.getAmount());
                }
            }
            return sum.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);
        }
        return trip.getClientPaidAmount(clientId);
    }

    @NonNull
    public static String summarizeMethods(@NonNull List<Payment> payments) {
        if (payments.isEmpty()) {
            return "";
        }
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (Payment p : payments) {
            if (p.getMethod() == null) continue;
            switch (p.getMethod()) {
                case CASH:
                    names.add("Cash");
                    break;
                case CARD:
                    names.add("Card");
                    break;
                case TRANSFER:
                    names.add("Bank Transfer");
                    break;
            }
        }
        return String.join(", ", names);
    }

    private void setError(@NonNull String message) {
        ClientTripPaymentUiState current = uiState.getValue();
        updateState(new ClientTripPaymentUiState(
                false,
                current != null ? current.getTrip() : null,
                current != null ? current.getClient() : null,
                current != null ? current.getClientPayments() : Collections.emptyList(),
                current != null ? current.getClientTotalDue() : BigDecimal.ZERO,
                current != null ? current.getClientPaid() : BigDecimal.ZERO,
                current != null ? current.getClientRemaining() : BigDecimal.ZERO,
                current != null && current.isLate(),
                current != null ? current.getMethodsSummary() : "",
                message,
                null,
                false
        ));
    }

    private void updateState(@NonNull ClientTripPaymentUiState newState) {
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                uiState.setValue(newState);
            } else {
                uiState.postValue(newState);
            }
        } catch (RuntimeException e) {
            uiState.setValue(newState);
        }
    }
}
