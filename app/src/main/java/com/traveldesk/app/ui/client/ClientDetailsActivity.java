package com.traveldesk.app.ui.client;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.chip.Chip;
import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ActivityClientDetailsBinding;
import com.traveldesk.app.databinding.DialogDeleteClientBinding;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.TripWithDetails;
import com.traveldesk.app.ui.trip.ClientTripPaymentActivity;
import com.traveldesk.app.ui.trip.TripPaymentActivity;

import java.util.List;
import java.util.Locale;

/**
 * Activity presenting the comprehensive client file screen (CLI-08, CLI-09).
 * Displays client profile, contact details with tap-to-reveal masked passport (CLI-09),
 * travel taste chips, linked trips with progress bars and late tags (CLI-08),
 * and atomic cascade deletion confirmation (CLI-05, BR-08, T-11).
 */
public class ClientDetailsActivity extends AppCompatActivity {

    public static final String EXTRA_CLIENT_ID = "extra_client_id";

    private ActivityClientDetailsBinding binding;
    private ClientDetailsViewModel viewModel;
    private ClientTripsAdapter tripsAdapter;
    private String clientId;
    private Dialog deleteDialog;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityClientDetailsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        clientId = getIntent().getStringExtra(EXTRA_CLIENT_ID);
        if (clientId == null || clientId.trim().isEmpty()) {
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(ClientDetailsViewModel.class);
        if (!new com.traveldesk.app.data.preferences.AppPreferences(this).isPassportMaskedByDefault()) {
            viewModel.setPassportRevealed(true);
        }

        initViews();
        observeUiState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (viewModel != null && clientId != null) {
            viewModel.loadClientDetails(clientId);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (deleteDialog != null && deleteDialog.isShowing()) {
            deleteDialog.dismiss();
            deleteDialog = null;
        }
    }

    private void initViews() {
        // Top Toolbar navigation & action buttons
        binding.btnBack.setOnClickListener(v -> finish());

        // Export PDF action button (EXT-03)
        binding.btnExportPdf.setOnClickListener(v -> exportClientPdf());

        binding.btnEditClient.setOnClickListener(v -> {
            Intent intent = new Intent(this, AddEditClientActivity.class);
            intent.putExtra(AddEditClientActivity.EXTRA_CLIENT_ID, clientId);
            startActivity(intent);
        });

        binding.btnDeleteClient.setOnClickListener(v -> {
            ClientDetailsUiState state = viewModel.getUiState().getValue();
            if (state != null && state.getClient() != null) {
                showDeleteClientDialog(state);
            }
        });

        // Passport tap-to-reveal toggle (CLI-09)
        binding.btnTogglePassport.setOnClickListener(v -> viewModel.togglePassportVisibility());

        // Trips section action button
        binding.btnAddTrip.setOnClickListener(v -> {
            Intent intent = new Intent(this, TripPaymentActivity.class);
            intent.putExtra(TripPaymentActivity.EXTRA_CLIENT_ID, clientId);
            startActivity(intent);
        });

        // Error retry button
        binding.btnRetry.setOnClickListener(v -> viewModel.loadClientDetails(clientId));

        // RecyclerView for Trips -> Opens dedicated user-trip payment section
        tripsAdapter = new ClientTripsAdapter(tripItem -> {
            if (tripItem.getTrip() != null && tripItem.getTrip().getId() != null) {
                Intent intent = new Intent(this, ClientTripPaymentActivity.class);
                intent.putExtra(ClientTripPaymentActivity.EXTRA_TRIP_ID, tripItem.getTrip().getId());
                intent.putExtra(ClientTripPaymentActivity.EXTRA_CLIENT_ID, clientId);
                startActivity(intent);
            }
        });
        binding.rvTrips.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTrips.setAdapter(tripsAdapter);
    }

    private void observeUiState() {
        viewModel.getUiState().observe(this, state -> {
            if (state == null) {
                return;
            }

            // 1. Check if client was cascade deleted
            if (state.isDeleted()) {
                finish();
                return;
            }

            // 2. Loading state
            if (state.isLoading() && state.getClient() == null) {
                binding.progressBar.setVisibility(View.VISIBLE);
                binding.scrollContent.setVisibility(View.GONE);
            } else {
                binding.progressBar.setVisibility(View.GONE);
                binding.scrollContent.setVisibility(View.VISIBLE);
            }

            // 3. Error state
            if (state.getErrorMessage() != null && !state.getErrorMessage().trim().isEmpty()) {
                binding.layoutError.setVisibility(View.VISIBLE);
                binding.tvErrorMessage.setText(state.getErrorMessage());
            } else {
                binding.layoutError.setVisibility(View.GONE);
            }

            // 4. Client Profile details
            Client client = state.getClient();
            if (client != null) {
                String fullName = client.getFullName() != null ? client.getFullName().trim() : "";
                binding.tvClientName.setText(fullName);
                binding.tvAvatarInitials.setText(ClientAdapter.ClientViewHolder.getInitials(fullName));

                String phone = client.getPhone() != null ? client.getPhone().trim() : "";
                String city = client.getCity() != null ? client.getCity().trim() : "";
                StringBuilder subtitle = new StringBuilder();
                if (!phone.isEmpty()) {
                    subtitle.append(phone);
                }
                if (!city.isEmpty()) {
                    if (subtitle.length() > 0) {
                        subtitle.append(" · ");
                    }
                    subtitle.append(city);
                }
                binding.tvClientSubtitle.setText(subtitle.toString());

                // Email
                String email = client.getEmail() != null ? client.getEmail().trim() : "";
                binding.tvClientEmail.setText(!email.isEmpty() ? email : "—");

                // Passport (CLI-09 masked reveal)
                String passportDisplay = ClientDetailsUiState.formatPassport(
                        client.getPassportNumber(), state.isPassportRevealed());
                binding.tvClientPassport.setText(passportDisplay);

                if (state.isPassportRevealed()) {
                    binding.btnTogglePassport.setImageResource(R.drawable.ic_visibility_off);
                    binding.btnTogglePassport.setContentDescription(getString(R.string.action_hide));
                } else {
                    binding.btnTogglePassport.setImageResource(R.drawable.ic_visibility);
                    binding.btnTogglePassport.setContentDescription(getString(R.string.action_reveal));
                }

                // Travel Taste Chips
                bindTravelTastes(client.getTastes());
            }

            // 5. Trips list & empty state
            List<TripWithDetails> trips = state.getTrips();
            tripsAdapter.submitList(trips);
            if (trips.isEmpty()) {
                binding.tvEmptyTrips.setVisibility(View.VISIBLE);
                binding.rvTrips.setVisibility(View.GONE);
            } else {
                binding.tvEmptyTrips.setVisibility(View.GONE);
                binding.rvTrips.setVisibility(View.VISIBLE);
            }
        });
    }

    private void bindTravelTastes(@Nullable List<String> tastes) {
        binding.chipGroupTastes.removeAllViews();
        if (tastes == null || tastes.isEmpty()) {
            return;
        }

        for (String taste : tastes) {
            if (taste == null || taste.trim().isEmpty()) {
                continue;
            }
            Chip chip = new Chip(this);
            chip.setText(capitalize(taste.trim()));
            chip.setCheckable(false);
            chip.setClickable(false);
            chip.setChipBackgroundColorResource(R.color.badge_ai_bg);
            chip.setTextColor(ContextCompat.getColor(this, R.color.badge_ai_text));
            chip.setTextSize(12f);
            binding.chipGroupTastes.addView(chip);
        }
    }

    private String capitalize(String text) {
        if (text == null || text.isEmpty()) return "";
        return text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1).toLowerCase(Locale.ROOT);
    }

    /**
     * Displays the custom cascade delete confirmation dialog specifying exact counts
     * of child trips and payments that will disappear (CLI-05, BR-08, T-11).
     */
    private void showDeleteClientDialog(@NonNull ClientDetailsUiState state) {
        if (deleteDialog != null && deleteDialog.isShowing()) {
            deleteDialog.dismiss();
        }

        deleteDialog = new Dialog(this);
        deleteDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        DialogDeleteClientBinding dialogBinding = DialogDeleteClientBinding.inflate(LayoutInflater.from(this));
        deleteDialog.setContentView(dialogBinding.getRoot());

        if (deleteDialog.getWindow() != null) {
            deleteDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        Client client = state.getClient();
        String clientName = (client != null && client.getFullName() != null) ? client.getFullName() : "Client";

        // Title: "Delete [Client Name]?"
        dialogBinding.tvDeleteTitle.setText(getString(R.string.client_delete_dialog_title, clientName));

        // Warning message: "This will also delete %d trips and %d payments."
        String warningMsg = getString(R.string.client_delete_dialog_warning,
                state.getChildTripsCount(), state.getChildPaymentsCount());
        dialogBinding.tvDeleteMessage.setText(warningMsg);

        // Negative cancel button
        dialogBinding.btnCancelDelete.setOnClickListener(v -> {
            if (deleteDialog != null) {
                deleteDialog.dismiss();
            }
        });

        // Positive destructive delete button (Crimson #B42318)
        dialogBinding.btnConfirmDelete.setOnClickListener(v -> {
            if (deleteDialog != null) {
                deleteDialog.dismiss();
            }
            viewModel.deleteClientCascade();
        });

        deleteDialog.show();
    }

    private void exportClientPdf() {
        ClientDetailsUiState state = viewModel.getUiState().getValue();
        if (state == null || state.getClient() == null) {
            android.widget.Toast.makeText(this, "Client data is not loaded yet.", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }

        android.widget.Toast.makeText(this, "Generating client PDF...", android.widget.Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                java.util.List<com.traveldesk.app.domain.model.Payment> allPayments = new java.util.ArrayList<>();
                com.traveldesk.app.data.repository.PaymentRepositoryImpl paymentRepo =
                        new com.traveldesk.app.data.repository.PaymentRepositoryImpl();
                for (TripWithDetails twd : state.getTrips()) {
                    if (twd != null && twd.getTrip() != null && twd.getTrip().getId() != null) {
                        try {
                            java.util.List<com.traveldesk.app.domain.model.Payment> tripPayments =
                                    com.google.android.gms.tasks.Tasks.await(
                                            paymentRepo.getPaymentsByTripId(twd.getTrip().getId()),
                                            10,
                                            java.util.concurrent.TimeUnit.SECONDS);
                            if (tripPayments != null) {
                                allPayments.addAll(com.traveldesk.app.ui.trip.ClientTripPaymentViewModel
                                        .filterPaymentsForClient(twd.getTrip(), clientId, tripPayments));
                            }
                        } catch (Exception ignored) {
                        }
                    }
                }
                java.io.File pdfFile = com.traveldesk.app.util.PdfExportHelper.generateClientPdf(
                        this,
                        state.getClient(),
                        state.getTrips(),
                        allPayments,
                        state.getSuggestions()
                );
                runOnUiThread(() -> com.traveldesk.app.util.PdfExportHelper.openOrSharePdf(this, pdfFile));
            } catch (Exception e) {
                runOnUiThread(() -> android.widget.Toast.makeText(this, "Failed to export PDF: " + e.getMessage(), android.widget.Toast.LENGTH_LONG).show());
            }
        }).start();
    }
}
