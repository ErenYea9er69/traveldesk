package com.traveldesk.app.ui.trip;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.Trip;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;

/**
 * Immutable UI state for a specific Client inside a Trip (user-trip payment section).
 */
public class ClientTripPaymentUiState {

    private final boolean isLoading;
    @Nullable
    private final Trip trip;
    @Nullable
    private final Client client;
    @NonNull
    private final List<Payment> clientPayments;
    @NonNull
    private final BigDecimal clientTotalDue;
    @NonNull
    private final BigDecimal clientPaid;
    @NonNull
    private final BigDecimal clientRemaining;
    private final boolean isLate;
    @NonNull
    private final String methodsSummary;
    @Nullable
    private final String errorMessage;
    @Nullable
    private final String infoMessage;
    private final boolean paymentLogged;

    public ClientTripPaymentUiState(boolean isLoading,
                                    @Nullable Trip trip,
                                    @Nullable Client client,
                                    @Nullable List<Payment> clientPayments,
                                    @Nullable BigDecimal clientTotalDue,
                                    @Nullable BigDecimal clientPaid,
                                    @Nullable BigDecimal clientRemaining,
                                    boolean isLate,
                                    @Nullable String methodsSummary,
                                    @Nullable String errorMessage,
                                    @Nullable String infoMessage,
                                    boolean paymentLogged) {
        this.isLoading = isLoading;
        this.trip = trip;
        this.client = client;
        this.clientPayments = clientPayments != null ? Collections.unmodifiableList(clientPayments) : Collections.emptyList();
        this.clientTotalDue = clientTotalDue != null ? clientTotalDue : BigDecimal.ZERO;
        this.clientPaid = clientPaid != null ? clientPaid : BigDecimal.ZERO;
        this.clientRemaining = clientRemaining != null ? clientRemaining : BigDecimal.ZERO;
        this.isLate = isLate;
        this.methodsSummary = methodsSummary != null ? methodsSummary : "";
        this.errorMessage = errorMessage;
        this.infoMessage = infoMessage;
        this.paymentLogged = paymentLogged;
    }

    public static ClientTripPaymentUiState loading() {
        return new ClientTripPaymentUiState(true, null, null, Collections.emptyList(),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, false, "", null, null, false);
    }

    public boolean isLoading() { return isLoading; }
    @Nullable public Trip getTrip() { return trip; }
    @Nullable public Client getClient() { return client; }
    @NonNull public List<Payment> getClientPayments() { return clientPayments; }
    @NonNull public BigDecimal getClientTotalDue() { return clientTotalDue; }
    @NonNull public BigDecimal getClientPaid() { return clientPaid; }
    @NonNull public BigDecimal getClientRemaining() { return clientRemaining; }
    public boolean isLate() { return isLate; }
    @NonNull public String getMethodsSummary() { return methodsSummary; }
    @Nullable public String getErrorMessage() { return errorMessage; }
    @Nullable public String getInfoMessage() { return infoMessage; }
    public boolean isPaymentLogged() { return paymentLogged; }

    public boolean isPaymentDone() {
        return clientTotalDue.compareTo(BigDecimal.ZERO) > 0
                && clientRemaining.compareTo(BigDecimal.ZERO) <= 0;
    }

    public int getProgressPercentage() {
        if (clientTotalDue.compareTo(BigDecimal.ZERO) <= 0) return 0;
        return clientPaid.multiply(BigDecimal.valueOf(100))
                .divide(clientTotalDue, 0, RoundingMode.HALF_UP)
                .min(BigDecimal.valueOf(100))
                .intValue();
    }
}
