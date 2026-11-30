package com.traveldesk.app.ui.trip;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.chip.Chip;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ActivityTripPaymentBinding;
import com.traveldesk.app.databinding.DialogDeletePaymentBinding;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;
import com.traveldesk.app.domain.model.TripWithDetails;
import com.traveldesk.app.ui.client.AddEditClientActivity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Screen managing Trip capacity, multi-traveler enrollment, group financial summary,
 * and Trip creation/editing. Per-traveler payment logging is delegated to ClientTripPaymentActivity.
 */
public class TripPaymentActivity extends AppCompatActivity {

    public static final String EXTRA_CLIENT_ID = "extra_client_id";
    public static final String EXTRA_TRIP_ID = "extra_trip_id";
    public static final String EXTRA_PREFILL_COUNTRY = "extra_prefill_country";
    public static final String EXTRA_PREFILL_CITY = "extra_prefill_city";
    public static final String EXTRA_PREFILL_PRICE = "extra_prefill_price";
    public static final String EXTRA_PREFILL_DEPARTURE_MILLIS = "extra_prefill_departure_millis";
    public static final String EXTRA_PREFILL_RETURN_MILLIS = "extra_prefill_return_millis";
    public static final String EXTRA_SUGGESTION_ID = "extra_suggestion_id";

    private ActivityTripPaymentBinding binding;
    private TripPaymentViewModel viewModel;
    private TripTravelersAdapter travelersAdapter;
    private PaymentHistoryAdapter paymentLogAdapter;
    private Dialog deletePaymentDialog;

    private String clientId;
    private String tripId;
    private String suggestionId;

    private Date createDepartureDate;
    private Date createReturnDate;
    private boolean isEditTripMode = false;
    private List<Client> cachedClients = Collections.emptyList();
    private final List<String> selectedCreateCities = new ArrayList<>();

    private final ActivityResultLauncher<Intent> quickClientLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String newClientId = result.getData().getStringExtra(AddEditClientActivity.EXTRA_CREATED_CLIENT_ID);
                    String newClientName = result.getData().getStringExtra(AddEditClientActivity.EXTRA_CREATED_CLIENT_NAME);
                    if (newClientId != null && !newClientId.trim().isEmpty()) {
                        this.clientId = newClientId;
                        binding.etSelectClient.setText(newClientName != null ? newClientName : "Selected client");
                        viewModel.loadAvailableClients();
                    }
                }
            });

    private final ActivityResultLauncher<Intent> addTravelerNewClientLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String newClientId = result.getData().getStringExtra(AddEditClientActivity.EXTRA_CREATED_CLIENT_ID);
                    if (newClientId != null && !newClientId.trim().isEmpty()) {
                        viewModel.loadAvailableClients();
                        viewModel.addTravelerToTrip(newClientId);
                    }
                }
            });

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
            viewModel.loadAvailableClients();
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
        binding.btnBack.setOnClickListener(v -> {
            if (isEditTripMode && tripId != null && !tripId.trim().isEmpty()) {
                isEditTripMode = false;
                setupManagementMode();
                viewModel.loadTripDetails(tripId);
            } else {
                finish();
            }
        });

        travelersAdapter = new TripTravelersAdapter(traveler -> {
            if (tripId == null || traveler.getClientId() == null) return;
            Intent intent = new Intent(this, ClientTripPaymentActivity.class);
            intent.putExtra(ClientTripPaymentActivity.EXTRA_TRIP_ID, tripId);
            intent.putExtra(ClientTripPaymentActivity.EXTRA_CLIENT_ID, traveler.getClientId());
            startActivity(intent);
        });
        binding.rvTripTravelers.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTripTravelers.setAdapter(travelersAdapter);

        paymentLogAdapter = new PaymentHistoryAdapter(this::showDeletePaymentDialog);
        binding.rvTripPaymentLog.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTripPaymentLog.setAdapter(paymentLogAdapter);

        viewModel.getAvailableClients().observe(this, clients -> {
            cachedClients = clients != null ? clients : Collections.emptyList();
            java.util.Map<String, String> namesMap = new java.util.HashMap<>();
            for (Client c : cachedClients) {
                if (c != null && c.getId() != null && c.getFullName() != null) {
                    namesMap.put(c.getId(), c.getFullName());
                }
            }
            paymentLogAdapter.setClientNames(namesMap);
            if (clientId != null && !clientId.trim().isEmpty()) {
                for (Client c : cachedClients) {
                    if (clientId.equals(c.getId())) {
                        binding.etSelectClient.setText(c.getFullName());
                        break;
                    }
                }
            }
        });

        viewModel.getTravelerSummaries().observe(this, summaries -> {
            if (summaries != null) {
                travelersAdapter.submitList(summaries);
            }
        });

        boolean isCreateMode = (tripId == null || tripId.trim().isEmpty());
        viewModel.setCreateMode(isCreateMode);

        if (isCreateMode) {
            setupCreateMode();
        } else {
            setupManagementMode();
        }
    }

    private void setupManagementMode() {
        isEditTripMode = false;
        binding.layoutTripManagement.setVisibility(View.VISIBLE);
        binding.layoutTripCreate.setVisibility(View.GONE);
        binding.tvScreenTitle.setText("Trip & travelers");
        binding.btnEditTrip.setVisibility(View.VISIBLE);
        binding.btnEditTrip.setOnClickListener(v -> enterEditTripMode());
        binding.btnDeleteTrip.setVisibility(View.VISIBLE);
        binding.btnDeleteTrip.setOnClickListener(v -> showDeleteTripDialog());

        viewModel.loadAvailableClients();
        binding.btnTripAddTraveler.setOnClickListener(v -> onAddTravelerClicked());
        binding.btnToggleTripDone.setOnClickListener(v -> viewModel.toggleTripDone());
    }

    private void setupCreateMode() {
        isEditTripMode = false;
        binding.layoutTripManagement.setVisibility(View.GONE);
        binding.layoutTripCreate.setVisibility(View.VISIBLE);
        binding.btnEditTrip.setVisibility(View.GONE);
        binding.btnDeleteTrip.setVisibility(View.GONE);
        binding.tvScreenTitle.setText(R.string.trip_create_title);
        binding.tvCreateFormTitle.setText(R.string.trip_create_title);
        binding.btnCreateTrip.setText(R.string.trip_create_button);

        binding.layoutClientSelector.setVisibility(View.VISIBLE);
        viewModel.loadAvailableClients();
        binding.etSelectClient.setOnClickListener(v -> showInitialClientPickerDialog());
        binding.btnQuickNewClient.setOnClickListener(v ->
                quickClientLauncher.launch(new Intent(this, AddEditClientActivity.class)));

        String prefillCountry = getIntent().getStringExtra(EXTRA_PREFILL_COUNTRY);
        String prefillCity = getIntent().getStringExtra(EXTRA_PREFILL_CITY);
        String prefillPrice = getIntent().getStringExtra(EXTRA_PREFILL_PRICE);
        long depMillis = getIntent().getLongExtra(EXTRA_PREFILL_DEPARTURE_MILLIS, -1L);
        long retMillis = getIntent().getLongExtra(EXTRA_PREFILL_RETURN_MILLIS, -1L);

        if (prefillCountry != null) binding.etCreateCountry.setText(prefillCountry);
        selectedCreateCities.clear();
        if (prefillCity != null && !prefillCity.trim().isEmpty()) {
            addCitiesFromText(prefillCity);
        } else {
            refreshCityChips();
        }
        binding.etCreateCity.setText("");
        if (prefillPrice != null) binding.etCreatePrice.setText(prefillPrice);

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
        if (depMillis > 0L) {
            createDepartureDate = new Date(depMillis);
            binding.etCreateDepartureDate.setText(sdf.format(createDepartureDate));
        }
        if (retMillis > 0L) {
            createReturnDate = new Date(retMillis);
            binding.etCreateReturnDate.setText(sdf.format(createReturnDate));
        }

        bindCityInputControls();
        binding.etCreateDepartureDate.setOnClickListener(v -> showDepartureDatePicker());
        binding.etCreateReturnDate.setOnClickListener(v -> showReturnDatePicker());
        binding.btnCreateTrip.setOnClickListener(v -> submitTripForm());
    }

    private void enterEditTripMode() {
        TripPaymentUiState state = viewModel.getUiState().getValue();
        Trip existing = state != null ? state.getTrip() : null;
        if (existing == null) return;

        isEditTripMode = true;
        binding.layoutTripManagement.setVisibility(View.GONE);
        binding.layoutTripCreate.setVisibility(View.VISIBLE);
        binding.layoutClientSelector.setVisibility(View.GONE);
        binding.btnEditTrip.setVisibility(View.GONE);
        binding.btnDeleteTrip.setVisibility(View.GONE);
        binding.tvScreenTitle.setText("Edit trip");
        binding.tvCreateFormTitle.setText("Edit trip details");
        binding.btnCreateTrip.setText(R.string.action_save);

        binding.etCreateCountry.setText(existing.getCountry());
        selectedCreateCities.clear();
        selectedCreateCities.addAll(existing.getEffectiveCities());
        refreshCityChips();
        binding.etCreateCity.setText("");
        createDepartureDate = existing.getDepartureDate();
        createReturnDate = existing.getReturnDate();
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
        binding.etCreateDepartureDate.setText(createDepartureDate != null ? sdf.format(createDepartureDate) : "");
        binding.etCreateReturnDate.setText(createReturnDate != null ? sdf.format(createReturnDate) : "");
        binding.etCreateMaxTravelers.setText(String.valueOf(existing.getMaxTravelers()));
        binding.etCreatePrice.setText(existing.getEffectiveUnitPrice().stripTrailingZeros().toPlainString());

        bindCityInputControls();
        binding.etCreateDepartureDate.setOnClickListener(v -> showDepartureDatePicker());
        binding.etCreateReturnDate.setOnClickListener(v -> showReturnDatePicker());
        binding.btnCreateTrip.setOnClickListener(v -> submitTripForm());
    }

    private void bindCityInputControls() {
        binding.btnAddCity.setOnClickListener(v -> commitCityInput());
        binding.etCreateCity.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                commitCityInput();
                return true;
            }
            return false;
        });
    }

    private void commitCityInput() {
        String raw = binding.etCreateCity.getText() != null
                ? binding.etCreateCity.getText().toString().trim() : "";
        if (raw.isEmpty()) return;
        addCitiesFromText(raw);
        binding.etCreateCity.setText("");
    }

    private void addCitiesFromText(@NonNull String rawText) {
        List<String> parsed = Trip.parseCityString(rawText);
        if (parsed.isEmpty()) return;
        List<String> combined = new ArrayList<>(selectedCreateCities);
        combined.addAll(parsed);
        selectedCreateCities.clear();
        selectedCreateCities.addAll(Trip.normalizeCityList(combined));
        refreshCityChips();
    }

    private void refreshCityChips() {
        binding.chipGroupCreateCities.removeAllViews();
        if (selectedCreateCities.isEmpty()) {
            binding.chipGroupCreateCities.setVisibility(View.GONE);
            return;
        }
        binding.chipGroupCreateCities.setVisibility(View.VISIBLE);
        for (int i = 0; i < selectedCreateCities.size(); i++) {
            final int index = i;
            String cityName = selectedCreateCities.get(i);
            Chip chip = new Chip(this);
            chip.setText(cityName);
            chip.setCloseIconVisible(true);
            chip.setCheckable(false);
            chip.setChipBackgroundColorResource(R.color.primary_tint);
            chip.setTextColor(ContextCompat.getColor(this, R.color.primary_variant));
            chip.setCloseIconTintResource(R.color.primary_variant);
            chip.setOnCloseIconClickListener(v -> {
                if (index >= 0 && index < selectedCreateCities.size()) {
                    selectedCreateCities.remove(index);
                    refreshCityChips();
                }
            });
            binding.chipGroupCreateCities.addView(chip);
        }
    }

    private void submitTripForm() {
        commitCityInput();
        String country = binding.etCreateCountry.getText() != null
                ? binding.etCreateCountry.getText().toString().trim() : "";
        String city = String.join(", ", selectedCreateCities);
        String priceStr = binding.etCreatePrice.getText() != null
                ? binding.etCreatePrice.getText().toString().trim() : "";
        String maxStr = binding.etCreateMaxTravelers.getText() != null
                ? binding.etCreateMaxTravelers.getText().toString().trim() : "";

        if (isEditTripMode) {
            viewModel.updateTrip(null, country, city, createDepartureDate, createReturnDate, priceStr, maxStr, () -> {
                Toast.makeText(this, "Trip updated.", Toast.LENGTH_SHORT).show();
                setupManagementMode();
            });
        } else {
            viewModel.createTrip(clientId, country, city, createDepartureDate, createReturnDate, priceStr, maxStr, suggestionId);
        }
    }

    private void showInitialClientPickerDialog() {
        List<String> labels = new ArrayList<>();
        for (Client c : cachedClients) {
            String name = c.getFullName() != null ? c.getFullName() : "Client";
            String phone = c.getPhone() != null && !c.getPhone().isEmpty() ? " (" + c.getPhone() + ")" : "";
            labels.add(name + phone);
        }
        labels.add("+ Create new client");

        new AlertDialog.Builder(this)
                .setTitle("Assign first traveler")
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    if (which == cachedClients.size()) {
                        quickClientLauncher.launch(new Intent(this, AddEditClientActivity.class));
                    } else {
                        Client chosen = cachedClients.get(which);
                        this.clientId = chosen.getId();
                        binding.etSelectClient.setText(chosen.getFullName());
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void onAddTravelerClicked() {
        TripPaymentUiState state = viewModel.getUiState().getValue();
        Trip trip = state != null ? state.getTrip() : null;
        if (trip == null) return;

        if (!trip.canAddParticipant()) {
            Toast.makeText(this,
                    "Trip is full (" + trip.getEffectiveParticipantIds().size() + " / " + trip.getMaxTravelers()
                            + "). Edit trip to raise max people.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        List<Client> eligible = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (Client c : cachedClients) {
            if (c == null || c.getId() == null) continue;
            if (trip.hasParticipant(c.getId())) {
                continue;
            }
            eligible.add(c);
            String name = c.getFullName() != null ? c.getFullName() : "Client";
            String phone = c.getPhone() != null && !c.getPhone().isEmpty() ? " (" + c.getPhone() + ")" : "";
            labels.add(name + phone);
        }
        labels.add("+ Create new client");

        int spotsLeft = Math.max(0, trip.getMaxTravelers() - trip.getEffectiveParticipantIds().size());
        new AlertDialog.Builder(this)
                .setTitle("Add traveler (" + spotsLeft + (spotsLeft == 1 ? " spot left)" : " spots left)"))
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    if (which == eligible.size()) {
                        addTravelerNewClientLauncher.launch(new Intent(this, AddEditClientActivity.class));
                    } else {
                        Client chosen = eligible.get(which);
                        viewModel.addTravelerToTrip(chosen.getId());
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void observeUiState() {
        viewModel.getUiState().observe(this, state -> {
            if (state == null) return;

            binding.loadingIndicator.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);

            if (state.getErrorMessage() != null && !state.getErrorMessage().isEmpty()) {
                binding.layoutError.setVisibility(View.VISIBLE);
                binding.tvErrorMessage.setText(state.getErrorMessage());
            } else {
                binding.layoutError.setVisibility(View.GONE);
            }

            if (state.getInfoMessage() != null && !state.getInfoMessage().isEmpty()) {
                Toast.makeText(this, state.getInfoMessage(), Toast.LENGTH_SHORT).show();
            }

            if (state.isTripCreated() && state.getCreatedTripId() != null) {
                this.tripId = state.getCreatedTripId();
                setupManagementMode();
                viewModel.loadTripDetails(tripId);
                return;
            }

            Trip trip = state.getTrip();
            TripWithDetails details = state.getTripWithDetails();
            if (trip != null && details != null) {
                bindTripDetails(trip, details, state.getPaymentPercentage());
            }

            paymentLogAdapter.submitList(state.getPayments());
            if (state.getPayments().isEmpty()) {
                binding.tvEmptyTripLog.setVisibility(View.VISIBLE);
                binding.rvTripPaymentLog.setVisibility(View.GONE);
            } else {
                binding.tvEmptyTripLog.setVisibility(View.GONE);
                binding.rvTripPaymentLog.setVisibility(View.VISIBLE);
            }
        });
    }

    private void bindTripDetails(@NonNull Trip trip, @NonNull TripWithDetails details, int progressPercent) {
        binding.tvAirportCode.setText(details.getDestinationCode());
        String city = trip.getCity() != null ? trip.getCity().trim() : "";
        String country = trip.getCountry() != null ? trip.getCountry().trim() : "";
        binding.tvDestinationCityCountry.setText(!country.isEmpty() ? city + ", " + country : city);
        binding.tvTripDates.setText(formatDateRange(trip.getDepartureDate(), trip.getReturnDate()));
        bindStatusBadge(trip.getStatus());
        bindDepartureCountdown(trip.getDepartureDate());

        int enrolledCount = trip.getEffectiveParticipantIds().size();
        int maxCount = trip.getMaxTravelers();
        int spotsLeft = Math.max(0, maxCount - enrolledCount);
        String perPerson = TripPaymentUiState.formatCurrencyNumber(trip.getEffectiveUnitPrice());

        binding.tvTripCapacitySummary.setText(
                "Travelers: " + enrolledCount + " / " + maxCount + " · " + perPerson + " TND / person");
        binding.tvSpotsRemainingBadge.setText(spotsLeft == 0 ? "Full" : spotsLeft + (spotsLeft == 1 ? " spot left" : " spots left"));
        binding.tvSpotsRemainingBadge.setTextColor(ContextCompat.getColor(this,
                spotsLeft == 0 ? R.color.badge_late_text : R.color.primary));
        binding.tvTravelersHeader.setText("Travelers (" + enrolledCount + " / " + maxCount + ")");
        binding.btnTripAddTraveler.setEnabled(spotsLeft > 0);
        binding.btnTripAddTraveler.setAlpha(spotsLeft > 0 ? 1f : 0.5f);

        boolean tripDone = trip.isTripDone(new Date());
        if (tripDone) {
            binding.tvTripDoneLabel.setText("✓ Trip Done");
            binding.tvTripDoneLabel.setTextColor(ContextCompat.getColor(this, R.color.badge_confirmed_text));
            binding.btnToggleTripDone.setText("Reopen trip");
        } else {
            binding.tvTripDoneLabel.setText("Trip status: Not done yet");
            binding.tvTripDoneLabel.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            binding.btnToggleTripDone.setText("Mark Trip Done");
        }

        binding.tvPaidAmount.setText(TripPaymentUiState.formatCurrencyNumber(trip.getPaidAmount()) + " TND");
        binding.tvTotalAmount.setText(TripPaymentUiState.formatCurrencyNumber(trip.getTotalPrice()) + " TND");
        binding.tvRemainingAmount.setText(TripPaymentUiState.formatCurrencyNumber(details.getRemainingBalance()) + " TND");
        binding.tvRemainingAmount.setTextColor(ContextCompat.getColor(this,
                details.isLate() ? R.color.badge_late_text : R.color.text_primary));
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
                binding.tvStatusBadge.setText("Trip Done");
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

        long diffDays = (depCal.getTimeInMillis() - todayCal.getTimeInMillis()) / (24L * 60 * 60 * 1000L);
        if (diffDays == 1) {
            binding.tvDepartureCountdown.setText("Departs tomorrow");
        } else if (diffDays > 1) {
            binding.tvDepartureCountdown.setText(getString(R.string.trip_departs_in_days, (int) diffDays));
        } else if (diffDays == 0) {
            binding.tvDepartureCountdown.setText(R.string.trip_departs_today);
        } else {
            binding.tvDepartureCountdown.setText(R.string.trip_departs_past);
        }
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
            viewModel.deletePayment(payment.getId());
        });
        deletePaymentDialog.show();
    }

    private void showDepartureDatePicker() {
        Calendar cal = Calendar.getInstance();
        if (createDepartureDate != null) cal.setTime(createDepartureDate);
        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, dayOfMonth);
            createDepartureDate = selected.getTime();
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
            binding.etCreateDepartureDate.setText(sdf.format(createDepartureDate));
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void showReturnDatePicker() {
        Calendar cal = Calendar.getInstance();
        if (createReturnDate != null) cal.setTime(createReturnDate);
        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, dayOfMonth);
            createReturnDate = selected.getTime();
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
            binding.etCreateReturnDate.setText(sdf.format(createReturnDate));
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void showDeleteTripDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.trip_delete_dialog_title)
                .setMessage(R.string.trip_delete_dialog_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) ->
                        viewModel.deleteTrip(() -> {
                            Toast.makeText(this, "Trip deleted.", Toast.LENGTH_SHORT).show();
                            finish();
                        }))
                .show();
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
            if (calDep.get(Calendar.YEAR) == calRet.get(Calendar.YEAR)
                    && calDep.get(Calendar.MONTH) == calRet.get(Calendar.MONTH)) {
                return sdfDay.format(departure) + " to " + sdfFull.format(returnDate);
            }
            return sdfDay.format(departure) + " " + sdfMonthYear.format(departure) + " to " + sdfFull.format(returnDate);
        }
        return departure != null ? sdfFull.format(departure) : sdfFull.format(returnDate);
    }
}
