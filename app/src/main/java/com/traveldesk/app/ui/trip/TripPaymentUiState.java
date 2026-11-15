package com.traveldesk.app.ui.trip;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripWithDetails;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Immutable UI State representing the Trip & Payment Management screen (TRP-01 to TRP-05, PAY-01 to PAY-07).
 */
public class TripPaymentUiState {

    private final boolean isLoading;
    private final boolean isCreateMode;
    @Nullable
    private final Trip trip;
    @Nullable
    private final TripWithDetails tripWithDetails;
    @NonNull
    private final List<Payment> payments;
    @Nullable
    private final String errorMessage;
    @Nullable
    private final String infoMessage;
    private final boolean isTripCreated;
    private final boolean isPaymentLogged;
    @Nullable
    private final String createdTripId;

    public TripPaymentUiState(boolean isLoading,
                              boolean isCreateMode,
                              @Nullable Trip trip,
                              @Nullable TripWithDetails tripWithDetails,
                              @Nullable List<Payment> payments,
                              @Nullable String errorMessage,
                              @Nullable String infoMessage,
                              boolean isTripCreated,
                              boolean isPaymentLogged,
                              @Nullable String createdTripId) {
        this.isLoading = isLoading;
        this.isCreateMode = isCreateMode;
        this.trip = trip;
        this.tripWithDetails = tripWithDetails;
        this.payments = payments != null ? Collections.unmodifiableList(new ArrayList<>(payments)) : Collections.emptyList();
        this.errorMessage = errorMessage;
        this.infoMessage = infoMessage;
        this.isTripCreated = isTripCreated;
        this.isPaymentLogged = isPaymentLogged;
        this.createdTripId = createdTripId;
    }

    public static TripPaymentUiState initial(boolean isCreateMode) {
        return new TripPaymentUiState(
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
        );
    }

    public static TripPaymentUiState loading(boolean isCreateMode) {
        return new TripPaymentUiState(
                true,
                isCreateMode,
                null,
                null,
                Collections.emptyList(),
                null,
                null,
                false,
                false,
                null
        );
    }

    public boolean isLoading() {
        return isLoading;
    }

    public boolean isCreateMode() {
        return isCreateMode;
    }

    @Nullable
    public Trip getTrip() {
        return trip;
    }

    @Nullable
    public TripWithDetails getTripWithDetails() {
        return tripWithDetails;
    }

    @NonNull
    public List<Payment> getPayments() {
        return payments;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    @Nullable
    public String getInfoMessage() {
        return infoMessage;
    }

    public boolean isTripCreated() {
        return isTripCreated;
    }

    public boolean isPaymentLogged() {
        return isPaymentLogged;
    }

    @Nullable
    public String getCreatedTripId() {
        return createdTripId;
    }

    /**
     * Calculates payment progress percentage (0 to 100).
     */
    public int getPaymentPercentage() {
        if (trip == null || trip.getTotalPrice() == null || trip.getTotalPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        BigDecimal paid = trip.getPaidAmount() != null ? trip.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal ratio = paid.divide(trip.getTotalPrice(), 4, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        int percent = ratio.intValue();
        return Math.max(0, Math.min(100, percent));
    }

    /**
     * Helper to format currency numbers without excessive trailing zeros.
     */
    @NonNull
    public static String formatCurrencyNumber(@Nullable BigDecimal amount) {
        if (amount == null) {
            return "0";
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');
        DecimalFormat df = new DecimalFormat("#,##0.###", symbols);
        return df.format(amount.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE));
    }
}
