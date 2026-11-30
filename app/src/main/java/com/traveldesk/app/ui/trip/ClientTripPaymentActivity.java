package com.traveldesk.app.ui.trip;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ActivityClientTripPaymentBinding;
import com.traveldesk.app.databinding.DialogDeletePaymentBinding;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.PaymentMethod;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.ui.client.ClientAdapter;
import com.traveldesk.app.ui.client.ClientDetailsActivity;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Dedicated user-trip section managing a specific traveler's booking and payments
 * within a trip (Cash / Card / Bank Transfer, Payment Done status, and history).
 */
public class ClientTripPaymentActivity extends AppCompatActivity {

    public static final String EXTRA_TRIP_ID = "extra_trip_id";
    public static final String EXTRA_CLIENT_ID = "extra_client_id";

    private ActivityClientTripPaymentBinding binding;
    private ClientTripPaymentViewModel viewModel;
    private PaymentHistoryAdapter historyAdapter;

    private String tripId;
    private String clientId;
    private Date selectedPaymentDate = new Date();
    private Dialog deletePaymentDialog;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityClientTripPaymentBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        tripId = getIntent().getStringExtra(EXTRA_TRIP_ID);
        clientId = getIntent().getStringExtra(EXTRA_CLIENT_ID);
        if (tripId == null || clientId == null) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(ClientTripPaymentViewModel.class);
        initViews();
        observeUiState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        viewModel.load(tripId, clientId);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (deletePaymentDialog != null && deletePaymentDialog.isShowing()) {
            deletePaymentDialog.dismiss();
        }
    }

    private void initViews() {
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnRemoveFromTrip.setOnClickListener(v -> confirmRemoveTraveler());

        binding.layoutViewTrip.setOnClickListener(v -> {
            Intent intent = new Intent(this, TripPaymentActivity.class);
            intent.putExtra(TripPaymentActivity.EXTRA_TRIP_ID, tripId);
            startActivity(intent);
        });

        binding.btnViewClientProfile.setOnClickListener(v -> {
            Intent intent = new Intent(this, ClientDetailsActivity.class);
            intent.putExtra(ClientDetailsActivity.EXTRA_CLIENT_ID, clientId);
            startActivity(intent);
        });

        updatePaymentDateField();
        binding.etPaymentDate.setOnClickListener(v -> showPaymentDatePicker());

        binding.btnMarkPaymentDone.setOnClickListener(v ->
                viewModel.markPaymentDone(getSelectedPaymentMethod(), selectedPaymentDate));

        binding.btnMarkNotPaid.setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Mark as Not Paid?")
                        .setMessage("This removes this traveler's payment record for this trip.")
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton("Mark Not Paid", (d, w) -> viewModel.markNotPaid())
                        .show());

        historyAdapter = new PaymentHistoryAdapter(this::showDeletePaymentDialog);
        binding.rvClientPayments.setLayoutManager(new LinearLayoutManager(this));
        binding.rvClientPayments.setAdapter(historyAdapter);
    }

    private void observeUiState() {
        viewModel.getUiState().observe(this, state -> {
            if (state == null) return;

            binding.loadingIndicator.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
            binding.scrollContent.setVisibility(state.isLoading() && state.getTrip() == null ? View.GONE : View.VISIBLE);

            if (state.getErrorMessage() != null && !state.getErrorMessage().trim().isEmpty()) {
                binding.layoutError.setVisibility(View.VISIBLE);
                binding.tvErrorMessage.setText(state.getErrorMessage());
            } else {
                binding.layoutError.setVisibility(View.GONE);
            }

            if (state.getInfoMessage() != null && !state.getInfoMessage().trim().isEmpty()) {
                Toast.makeText(this, state.getInfoMessage(), Toast.LENGTH_SHORT).show();
            }

            if (state.isPaymentLogged()) {
                selectedPaymentDate = new Date();
                updatePaymentDateField();
            }

            Client client = state.getClient();
            if (client != null) {
                String fullName = client.getFullName() != null ? client.getFullName().trim() : "Client";
                binding.tvClientName.setText(fullName);
                binding.tvClientInitials.setText(ClientAdapter.ClientViewHolder.getInitials(fullName));
                binding.tvClientPhone.setText(client.getPhone() != null && !client.getPhone().isEmpty()
                        ? client.getPhone() : "No phone");
            }

            Trip trip = state.getTrip();
            if (trip != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
                String dep = trip.getDepartureDate() != null ? sdf.format(trip.getDepartureDate()) : "—";
                String ret = trip.getReturnDate() != null ? sdf.format(trip.getReturnDate()) : "—";
                String tripDoneLabel = trip.isTripDone(new Date()) ? "Trip Done" : "Trip Not Done";
                binding.tvTripSummary.setText(trip.getCity() + ", " + trip.getCountry() + " · " + dep + " – " + ret + " · " + tripDoneLabel);
            }

            binding.tvClientPaid.setText(TripPaymentUiState.formatCurrencyNumber(state.getClientPaid()) + " TND");
            binding.tvClientTotal.setText(TripPaymentUiState.formatCurrencyNumber(state.getClientTotalDue()) + " TND");
            binding.tvClientRemaining.setText(TripPaymentUiState.formatCurrencyNumber(state.getClientRemaining()) + " TND");
            binding.progressClientPayment.setProgress(state.getProgressPercentage());

            if (state.getMethodsSummary().isEmpty()) {
                binding.tvPaymentMethodsUsed.setText("Methods: None yet");
            } else {
                binding.tvPaymentMethodsUsed.setText("Paid via: " + state.getMethodsSummary());
            }

            bindPaymentStatusUI(state);

            historyAdapter.submitList(state.getClientPayments());
            if (state.getClientPayments().isEmpty()) {
                binding.tvEmptyHistory.setVisibility(View.VISIBLE);
                binding.rvClientPayments.setVisibility(View.GONE);
            } else {
                binding.tvEmptyHistory.setVisibility(View.GONE);
                binding.rvClientPayments.setVisibility(View.VISIBLE);
            }
        });
    }

    private void bindPaymentStatusUI(@NonNull ClientTripPaymentUiState state) {
        if (state.isPaymentDone()) {
            binding.tvPaymentStatusBadge.setBackgroundResource(R.drawable.badge_confirmed);
            binding.tvPaymentStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.badge_confirmed_text));
            binding.tvPaymentStatusBadge.setText("Payment Done");
            binding.tvPaymentDoneBanner.setVisibility(View.VISIBLE);
            binding.btnMarkNotPaid.setVisibility(View.VISIBLE);
            binding.tvExactAmountDue.setVisibility(View.GONE);
            binding.rgPaymentMethod.setVisibility(View.GONE);
            binding.etPaymentDate.setVisibility(View.GONE);
            binding.btnMarkPaymentDone.setVisibility(View.GONE);
        } else {
            binding.tvPaymentDoneBanner.setVisibility(View.GONE);
            binding.btnMarkNotPaid.setVisibility(View.GONE);
            binding.tvExactAmountDue.setVisibility(View.VISIBLE);
            binding.rgPaymentMethod.setVisibility(View.VISIBLE);
            binding.etPaymentDate.setVisibility(View.VISIBLE);
            binding.btnMarkPaymentDone.setVisibility(View.VISIBLE);
            String remStr = TripPaymentUiState.formatCurrencyNumber(state.getClientRemaining());
            binding.tvExactAmountDue.setText("Exact amount to pay: " + remStr + " TND");
            binding.btnMarkPaymentDone.setText("Pay " + remStr + " TND & Mark Done");

            boolean hasAnyPayment = state.getClientPaid().compareTo(BigDecimal.ZERO) > 0;
            if (state.isLate()) {
                binding.tvPaymentStatusBadge.setBackgroundResource(R.drawable.badge_late);
                binding.tvPaymentStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.badge_late_text));
                binding.tvPaymentStatusBadge.setText(hasAnyPayment ? "Unpaid Balance · Late" : "Not Paid · Late");
            } else {
                binding.tvPaymentStatusBadge.setBackgroundResource(R.drawable.badge_pending);
                binding.tvPaymentStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.badge_pending_text));
                binding.tvPaymentStatusBadge.setText(hasAnyPayment ? "Balance Due" : "Not Paid");
            }
        }
    }

    @NonNull
    private PaymentMethod getSelectedPaymentMethod() {
        if (binding.rbCard.isChecked()) return PaymentMethod.CARD;
        if (binding.rbTransfer.isChecked()) return PaymentMethod.TRANSFER;
        return PaymentMethod.CASH;
    }

    private void showPaymentDatePicker() {
        Calendar cal = Calendar.getInstance();
        if (selectedPaymentDate != null) cal.setTime(selectedPaymentDate);
        DatePickerDialog picker = new DatePickerDialog(this, (view, y, m, d) -> {
            Calendar chosen = Calendar.getInstance();
            chosen.set(y, m, d);
            selectedPaymentDate = chosen.getTime();
            updatePaymentDateField();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }

    private void updatePaymentDateField() {
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
        binding.etPaymentDate.setText(sdf.format(selectedPaymentDate != null ? selectedPaymentDate : new Date()));
    }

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
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        String formattedAmount = TripPaymentUiState.formatCurrencyNumber(payment.getAmount());
        dialogBinding.tvDeleteMessage.setText(getString(R.string.payment_delete_dialog_message, formattedAmount));
        dialogBinding.btnCancelDelete.setOnClickListener(v -> deletePaymentDialog.dismiss());
        dialogBinding.btnConfirmDelete.setOnClickListener(v -> {
            deletePaymentDialog.dismiss();
            viewModel.deleteClientPayment(payment.getId());
        });
        deletePaymentDialog.show();
    }

    private void confirmRemoveTraveler() {
        new AlertDialog.Builder(this)
                .setTitle("Remove traveler from trip?")
                .setMessage("This removes the traveler and any payments they made on this trip.")
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton("Remove", (d, w) ->
                        viewModel.removeClientFromTrip(() -> {
                            Toast.makeText(this, "Traveler removed from trip.", Toast.LENGTH_SHORT).show();
                            finish();
                        }))
                .show();
    }
}
