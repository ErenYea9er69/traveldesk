package com.traveldesk.app.data.repository;

import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.Trip;

import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;

/**
 * Pure Java validator for Trip and Payment entities.
 * Enforces TRP-01, TRP-02, PAY-01 through PAY-04.
 * Zero Android framework dependencies to ensure deterministic JVM test execution.
 */
public final class TripValidator {

    public static final String ERROR_TRIP_REQUIRED = "Trip cannot be null.";
    public static final String ERROR_CLIENT_ID_REQUIRED = "Client ID is required.";
    public static final String ERROR_COUNTRY_REQUIRED = "Destination country is required.";
    public static final String ERROR_CITY_REQUIRED = "Destination city is required.";
    public static final String ERROR_PRICE_INVALID = "Total price must be greater than zero.";
    public static final String ERROR_DEPARTURE_DATE_REQUIRED = "Departure date is required.";
    public static final String ERROR_RETURN_DATE_REQUIRED = "Return date is required.";
    public static final String ERROR_RETURN_BEFORE_DEPARTURE = "Return date must be after departure date.";
    public static final String ERROR_DEPARTURE_IN_PAST = "Departure date cannot be in the past.";
    public static final String ERROR_PAID_AMOUNT_NEGATIVE = "Paid amount cannot be negative.";
    public static final String ERROR_PAID_EXCEEDS_TOTAL = "Paid amount cannot exceed total price.";

    public static final String ERROR_PAYMENT_REQUIRED = "Payment cannot be null.";
    public static final String ERROR_PAYMENT_TRIP_ID_REQUIRED = "Trip ID is required.";
    public static final String ERROR_PAYMENT_AMOUNT_INVALID = "Payment amount must be greater than zero.";
    public static final String ERROR_PAYMENT_METHOD_REQUIRED = "Payment method is required.";
    public static final String ERROR_PAYMENT_DATE_REQUIRED = "Payment date is required.";
    public static final String ERROR_PAYMENT_DATE_FUTURE = "Payment date cannot be in the future.";

    private TripValidator() {
        // Utility class
    }

    /**
     * Validates an existing Trip for update operations (TRP-01, TRP-02).
     * Does not reject past departure dates because an existing trip might have departed already.
     *
     * @param trip Trip instance to validate.
     * @return Error message if invalid, or null if valid.
     */
    public static String validateExistingTrip(Trip trip) {
        if (trip == null) {
            return ERROR_TRIP_REQUIRED;
        }
        if (trip.getClientId() == null || trip.getClientId().trim().isEmpty()) {
            return ERROR_CLIENT_ID_REQUIRED;
        }
        if (trip.getCountry() == null || trip.getCountry().trim().isEmpty()) {
            return ERROR_COUNTRY_REQUIRED;
        }
        if (trip.getEffectiveCities().isEmpty()) {
            return ERROR_CITY_REQUIRED;
        }
        if (trip.getTotalPrice() == null || trip.getTotalPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return ERROR_PRICE_INVALID;
        }
        if (trip.getDepartureDate() == null) {
            return ERROR_DEPARTURE_DATE_REQUIRED;
        }
        if (trip.getReturnDate() == null) {
            return ERROR_RETURN_DATE_REQUIRED;
        }
        if (!trip.getReturnDate().after(trip.getDepartureDate())) {
            return ERROR_RETURN_BEFORE_DEPARTURE;
        }
        if (trip.getPaidAmount() != null) {
            if (trip.getPaidAmount().compareTo(BigDecimal.ZERO) < 0) {
                return ERROR_PAID_AMOUNT_NEGATIVE;
            }
            if (trip.getPaidAmount().compareTo(trip.getTotalPrice()) > 0) {
                return ERROR_PAID_EXCEEDS_TOTAL;
            }
        }
        if (trip.getEffectiveParticipantIds().size() > trip.getMaxTravelers()) {
            return "Number of travelers exceeds trip max capacity.";
        }
        return null;
    }

    /**
     * Validates a new Trip for creation (TRP-01, TRP-02).
     * In addition to standard trip validation, ensures departureDate >= today.
     *
     * @param trip Trip instance to validate.
     * @param currentDate Reference current date (defaults to now if null).
     * @return Error message if invalid, or null if valid.
     */
    public static String validateNewTrip(Trip trip, Date currentDate) {
        String existingTripError = validateExistingTrip(trip);
        if (existingTripError != null) {
            return existingTripError;
        }

        Date refDate = (currentDate != null) ? currentDate : new Date();

        Calendar currentCal = Calendar.getInstance();
        currentCal.setTime(refDate);
        currentCal.set(Calendar.HOUR_OF_DAY, 0);
        currentCal.set(Calendar.MINUTE, 0);
        currentCal.set(Calendar.SECOND, 0);
        currentCal.set(Calendar.MILLISECOND, 0);

        Calendar departureCal = Calendar.getInstance();
        departureCal.setTime(trip.getDepartureDate());
        departureCal.set(Calendar.HOUR_OF_DAY, 0);
        departureCal.set(Calendar.MINUTE, 0);
        departureCal.set(Calendar.SECOND, 0);
        departureCal.set(Calendar.MILLISECOND, 0);

        if (departureCal.before(currentCal)) {
            return ERROR_DEPARTURE_IN_PAST;
        }

        return null;
    }

    /**
     * Validates a Payment installment (PAY-01 through PAY-04).
     *
     * @param payment Payment instance to validate.
     * @param currentDate Reference current date (defaults to now if null).
     * @return Error message if invalid, or null if valid.
     */
    public static String validatePayment(Payment payment, Date currentDate) {
        if (payment == null) {
            return ERROR_PAYMENT_REQUIRED;
        }
        if (payment.getTripId() == null || payment.getTripId().trim().isEmpty()) {
            return ERROR_PAYMENT_TRIP_ID_REQUIRED;
        }
        if (payment.getAmount() == null || payment.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return ERROR_PAYMENT_AMOUNT_INVALID;
        }
        if (payment.getMethod() == null) {
            return ERROR_PAYMENT_METHOD_REQUIRED;
        }
        if (payment.getDate() == null) {
            return ERROR_PAYMENT_DATE_REQUIRED;
        }

        Date refDate = (currentDate != null) ? currentDate : new Date();
        if (payment.getDate().after(refDate)) {
            return ERROR_PAYMENT_DATE_FUTURE;
        }

        return null;
    }
}
