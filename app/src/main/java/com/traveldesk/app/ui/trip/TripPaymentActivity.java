package com.traveldesk.app.ui.trip;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ActivityTripPaymentBinding;
import com.traveldesk.app.databinding.DialogDeletePaymentBinding;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.PaymentMethod;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;
import com.traveldesk.app.domain.model.TripWithDetails;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Screen managing Trip & Payment details, payment logging, and installment history (TRP-01 to TRP-05, PAY-01 to PAY-07).
 * Also supports trip creation mode when opened with client ID and without trip ID (AI-08, AI-10, T-10).
 */
public class TripPaymentActivity extends AppCompatActivity {

    public static final String EXTRA_CLIENT_ID = "extra_client_id";
    public static final String EXTRA_TRIP_ID = "extra_trip_id";
    public static final String EXTRA_PREFILL_COUNTRY = "extra_prefill_country";
    public static final String EXTRA_PREFILL_CITY = "extra_prefill_city";
    public static final String EXTRA_PREFILL_PRICE = "extra_prefill_price";
    public static final String EXTRA_SUGGESTION_ID = "extra_suggestion_id";

    private ActivityTripPaymentBinding binding;
    private TripPaymentViewModel viewModel;
    private PaymentHistoryAdapter paymentHistoryAdapter;

    private String clientId;
    private String tripId;
    private String suggestionId;

    private Date selectedPaymentDate = new Date();
    private Date createDepartureDate;
    private Date createReturnDate;

    private Dialog deletePaymentDialog;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTripPaymentBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(TripPaymentViewModel.class);

        clientId = getIntent().getStringExtra(EXTRA_CLIENT_ID);
        tripId = getIntent().getStringExtra(EXTRA_TRIP_ID);
        suggestionId = getIntent().getStringExtra(EXTRA_SUGGESTION_ID);

        initViews();
        observeUiState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tripId != null && !tripId.trim().isEmpty()) {
            viewModel.loadTripDetails(tripId);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (deletePaymentDialog != null && deletePaymentDialog.isShowing()) {
            deletePaymentDialog.dismiss();
            deletePaymentDialog = null;
        }
    }

    private void initViews() {
        binding.btnBack.setOnClickListener(v -> finish());

        // Setup RecyclerView
        paymentHistoryAdapter = new PaymentHistoryAdapter(this::showDeletePaymentDialog);
        binding.rvPaymentHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.rvPaymentHistory.setAdapter(paymentHistoryAdapter);

        boolean isCreateMode = (tripId == null || tripId.trim().isEmpty());
        viewModel.setCreateMode(isCreateMode);

        if (isCreateMode) {
            setupCreateMode();
        } else {
            setupManagementMode();
        }
    }

    private void setupManagementMode() {
        binding.layoutTripManagement.setVisibility(View.VISIBLE);
        binding.layoutTripCreate.setVisibility(View.GONE);
        binding.tvScreenTitle.setText(R.string.trip_payment_title);

        // Setup Date Picker for Payment Logging (PAY-04: defaults to today, cannot be future)
        updatePaymentDateField();
        binding.etPaymentDate.setOnClickListener(v -> showPaymentDatePicker());

        // Log payment button
        binding.btnLogPayment.setOnClickListener(v -> {
            String amountStr = binding.etPaymentAmount.getText() != null
                    ? binding.etPaymentAmount.getText().toString().trim() : "";

            PaymentMethod method = PaymentMethod.CASH;
            if (binding.rbCard.isChecked()) {
                method = PaymentMethod.CARD;
            } else if (binding.rbTransfer.isChecked()) {
                method = PaymentMethod.TRANSFER;
            }

            viewModel.logPayment(amountStr, selectedPaymentDate, method);
        });
    }

    private void setupCreateMode() {
        binding.layoutTripManagement.setVisibility(View.GONE);
        binding.layoutTripCreate.setVisibility(View.VISIBLE);
        binding.tvScreenTitle.setText(R.string.trip_create_title);

        // Handle pre-fill extras from AI assistant (AI-08)
        String prefillCountry = getIntent().getStringExtra(EXTRA_PREFILL_COUNTRY);
        String prefillCity = getIntent().getStringExtra(EXTRA_PREFILL_CITY);
        String prefillPrice = getIntent().getStringExtra(EXTRA_PREFILL_PRICE);

        if (prefillCountry != null) binding.etCreateCountry.setText(prefillCountry);
        if (prefillCity != null) binding.etCreateCity.setText(prefillCity);
        if (prefillPrice != null) binding.etCreatePrice.setText(prefillPrice);

        // Date pickers for creation
        binding.etCreateDepartureDate.setOnClickListener(v -> showDepartureDatePicker());
        binding.etCreateReturnDate.setOnClickListener(v -> showReturnDatePicker());

        // Create trip button
        binding.btnCreateTrip.setOnClickListener(v -> {
            String country = binding.etCreateCountry.getText() != null
                    ? binding.etCreateCountry.getText().toString().trim() : "";
            String city = binding.etCreateCity.getText() != null
                    ? binding.etCreateCity.getText().toString().trim() : "";
            String priceStr = binding.etCreatePrice.getText() != null
                    ? binding.etCreatePrice.getText().toString().trim() : "";

            viewModel.createTrip(clientId, country, city, createDepartureDate, createReturnDate, priceStr, suggestionId);
        });
    }

    private void observeUiState() {
        viewModel.getUiState().observe(this, state -> {
            if (state == null) return;

            // Loading indicator
            binding.loadingIndicator.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);

            // Error banner
            if (state.getErrorMessage() != null && !state.getErrorMessage().isEmpty()) {
                binding.layoutError.setVisibility(View.VISIBLE);
                binding.tvErrorMessage.setText(state.getErrorMessage());
            } else {
                binding.layoutError.setVisibility(View.GONE);
            }

            // Info messages (toast)
            if (state.getInfoMessage() != null && !state.getInfoMessage().isEmpty()) {
                Toast.makeText(this, state.getInfoMessage(), Toast.LENGTH_SHORT).show();
            }

            // Clear payment input when logged successfully
            if (state.isPaymentLogged()) {
                binding.etPaymentAmount.setText("");
                selectedPaymentDate = new Date();
                updatePaymentDateField();
            }

            // Switch to management mode when trip is created
            if (state.isTripCreated() && state.getCreatedTripId() != null) {
                this.tripId = state.getCreatedTripId();
                setupManagementMode();
                viewModel.loadTripDetails(tripId);
                return;
            }

            // Bind trip details
            Trip trip = state.getTrip();
            TripWithDetails details = state.getTripWithDetails();
            if (trip != null && details != null) {
                bindTripDetails(trip, details, state.getPaymentPercentage());
            }

            // Bind payment installments history
            paymentHistoryAdapter.submitList(state.getPayments());
            if (state.getPayments().isEmpty()) {
                binding.tvEmptyHistory.setVisibility(View.VISIBLE);
                binding.rvPaymentHistory.setVisibility(View.GONE);
            } else {
                binding.tvEmptyHistory.setVisibility(View.GONE);
                binding.rvPaymentHistory.setVisibility(View.VISIBLE);
            }
        });
    }

    private void bindTripDetails(@NonNull Trip trip, @NonNull TripWithDetails details, int progressPercent) {
        // 1. IATA Badge & Destination
        binding.tvAirportCode.setText(details.getDestinationCode());
        String city = trip.getCity() != null ? trip.getCity().trim() : "";
        String country = trip.getCountry() != null ? trip.getCountry().trim() : "";
        String destination = !country.isEmpty() ? city + ", " + country : city;
        binding.tvDestinationCityCountry.setText(destination);

        // 2. Dates range
        binding.tvTripDates.setText(formatDateRange(trip.getDepartureDate(), trip.getReturnDate()));

        // 3. Status Pill
        bindStatusBadge(trip.getStatus());

        // 4. Departure Countdown
        bindDepartureCountdown(trip.getDepartureDate());

        // 5. Financial Breakdown
        String paidStr = TripPaymentUiState.formatCurrencyNumber(trip.getPaidAmount()) + " TND";
        String totalStr = TripPaymentUiState.formatCurrencyNumber(trip.getTotalPrice()) + " TND";
        String remainingStr = TripPaymentUiState.formatCurrencyNumber(details.getRemainingBalance()) + " TND";

        binding.tvPaidAmount.setText(paidStr);
        binding.tvTotalAmount.setText(totalStr);
        binding.tvRemainingAmount.setText(remainingStr);

        // Highlight remaining balance in warm amber if late (BR-05)
        if (details.isLate()) {
            binding.tvRemainingAmount.setTextColor(ContextCompat.getColor(this, R.color.badge_late_text));
        } else {
            binding.tvRemainingAmount.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        }

        // 6. Progress bar
        binding.progressBarPayments.setProgress(progressPercent);
    }

    private void bindStatusBadge(@Nullable TripStatus status) {
        if (status == null) status = TripStatus.PENDING;

        switch (status) {
            case CONFIRMED:
                binding.tvStatusBadge.setBackgroundResource(R.drawable.badge_confirmed);
                binding.tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.badge_confirmed_text));
                binding.tvStatusBadge.setText(R.string.trip_confirmed_badge);
                break;
            case COMPLETED:
                binding.tvStatusBadge.setBackgroundResource(R.drawable.badge_confirmed);
                binding.tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.badge_confirmed_text));
                binding.tvStatusBadge.setText(R.string.trip_completed_badge);
                break;
            case PENDING:
            default:
                binding.tvStatusBadge.setBackgroundResource(R.drawable.badge_pending);
                binding.tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.badge_pending_text));
                binding.tvStatusBadge.setText(R.string.trip_pending_badge);
                break;
        }
    }

    private void bindDepartureCountdown(@Nullable Date departureDate) {
        if (departureDate == null) {
            binding.tvDepartureCountdown.setVisibility(View.GONE);
            return;
        }
        binding.tvDepartureCountdown.setVisibility(View.VISIBLE);

        Calendar todayCal = Calendar.getInstance();
        todayCal.set(Calendar.HOUR_OF_DAY, 0);
        todayCal.set(Calendar.MINUTE, 0);
        todayCal.set(Calendar.SECOND, 0);
        todayCal.set(Calendar.MILLISECOND, 0);

        Calendar depCal = Calendar.getInstance();
        depCal.setTime(departureDate);
        depCal.set(Calendar.HOUR_OF_DAY, 0);
        depCal.set(Calendar.MINUTE, 0);
        depCal.set(Calendar.SECOND, 0);
        depCal.set(Calendar.MILLISECOND, 0);

        long diffMs = depCal.getTimeInMillis() - todayCal.getTimeInMillis();
        long diffDays = diffMs / (24L * 60 * 60 * 1000L);

        if (diffDays > 0) {
            binding.tvDepartureCountdown.setText(getString(R.string.trip_departs_in_days, (int) diffDays));
        } else if (diffDays == 0) {
            binding.tvDepartureCountdown.setText(R.string.trip_departs_today);
        } else {
            binding.tvDepartureCountdown.setText(R.string.trip_departs_past);
        }
    }

    private void showPaymentDatePicker() {
        Calendar cal = Calendar.getInstance();
        if (selectedPaymentDate != null) cal.setTime(selectedPaymentDate);

        DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, dayOfMonth);
            selectedPaymentDate = selected.getTime();
            updatePaymentDateField();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));

        // Disable future dates (PAY-04)
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }

    private void updatePaymentDateField() {
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
        binding.etPaymentDate.setText(sdf.format(selectedPaymentDate != null ? selectedPaymentDate : new Date()));
    }

    private void showDepartureDatePicker() {
        Calendar cal = Calendar.getInstance();
        if (createDepartureDate != null) cal.setTime(createDepartureDate);

        DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, dayOfMonth);
            createDepartureDate = selected.getTime();
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
            binding.etCreateDepartureDate.setText(sdf.format(createDepartureDate));
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        picker.show();
    }

    private void showReturnDatePicker() {
        Calendar cal = Calendar.getInstance();
        if (createReturnDate != null) cal.setTime(createReturnDate);

        DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, dayOfMonth);
            createReturnDate = selected.getTime();
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
            binding.etCreateReturnDate.setText(sdf.format(createReturnDate));
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        picker.show();
    }

    /**
     * Presents delete installment confirmation dialog (PAY-07).
     */
    private void showDeletePaymentDialog(@NonNull Payment payment) {
        if (deletePaymentDialog != null && deletePaymentDialog.isShowing()) {
            deletePaymentDialog.dismiss();
        }

        deletePaymentDialog = new Dialog(this);
        deletePaymentDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        DialogDeletePaymentBinding dialogBinding = DialogDeletePaymentBinding.inflate(getLayoutInflater());
        deletePaymentDialog.setContentView(dialogBinding.getRoot());

        if (deletePaymentDialog.getWindow() != null) {
            deletePaymentDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            deletePaymentDialog.getWindow().setLayout(
                    (int) (getResources().getDisplayMetrics().widthPixels * 0.90),
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }

        String formattedAmount = TripPaymentUiState.formatCurrencyNumber(payment.getAmount());
        dialogBinding.tvDeleteMessage.setText(getString(R.string.payment_delete_dialog_message, formattedAmount));

        dialogBinding.btnCancelDelete.setOnClickListener(v -> deletePaymentDialog.dismiss());
        dialogBinding.btnConfirmDelete.setOnClickListener(v -> {
            deletePaymentDialog.dismiss();
            viewModel.deletePayment(payment.getId());
        });

        deletePaymentDialog.show();
    }

    @NonNull
    private static String formatDateRange(@Nullable Date departure, @Nullable Date returnDate) {
        if (departure == null && returnDate == null) return "—";
        SimpleDateFormat sdfDay = new SimpleDateFormat("dd", Locale.US);
        SimpleDateFormat sdfFull = new SimpleDateFormat("dd MMM yyyy", Locale.US);
        SimpleDateFormat sdfMonthYear = new SimpleDateFormat("MMM yyyy", Locale.US);

        if (departure != null && returnDate != null) {
            Calendar calDep = Calendar.getInstance();
            calDep.setTime(departure);
            Calendar calRet = Calendar.getInstance();
            calRet.setTime(returnDate);

            if (calDep.get(Calendar.YEAR) == calRet.get(Calendar.YEAR) &&
                    calDep.get(Calendar.MONTH) == calRet.get(Calendar.MONTH)) {
                return sdfDay.format(departure) + " to " + sdfFull.format(returnDate);
            }
            return sdfDay.format(departure) + " " + sdfMonthYear.format(departure) + " to " + sdfFull.format(returnDate);
        }

        if (departure != null) return sdfFull.format(departure);
        return sdfFull.format(returnDate);
    }
}
