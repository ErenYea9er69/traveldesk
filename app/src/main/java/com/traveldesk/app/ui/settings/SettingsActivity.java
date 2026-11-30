package com.traveldesk.app.ui.settings;

import android.Manifest;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.traveldesk.app.BuildConfig;
import com.traveldesk.app.R;
import com.traveldesk.app.data.preferences.AppPreferences;
import com.traveldesk.app.data.repository.AuthRepository;
import com.traveldesk.app.data.repository.AuthRepositoryImpl;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.data.repository.TripRepositoryImpl;
import com.traveldesk.app.databinding.ActivitySettingsBinding;
import com.traveldesk.app.databinding.DialogEditProfileBinding;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Agent;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.ui.auth.LoginActivity;
import com.traveldesk.app.ui.client.AvatarHelper;
import com.traveldesk.app.ui.trip.TripListActivity;
import com.traveldesk.app.worker.LatePaymentScheduler;
import com.traveldesk.app.worker.NotificationHelper;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Full Settings & Agent Account screen covering profile editing, password reset,
 * persistent notification preferences, PDF branding, client privacy defaults, and logout.
 */
public class SettingsActivity extends AppCompatActivity {

    private static final int REQUEST_POST_NOTIFICATIONS = 102;

    private ActivitySettingsBinding binding;
    private AppPreferences prefs;
    private AuthRepository authRepository;
    private TripRepository tripRepository;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        prefs = new AppPreferences(this);
        authRepository = new AuthRepositoryImpl();
        tripRepository = new TripRepositoryImpl();

        initViews();
        bindCurrentState();
    }

    private void initViews() {
        binding.btnBack.setOnClickListener(v -> finish());

        binding.rowEditProfile.setOnClickListener(v -> showEditProfileDialog());
        binding.rowChangePassword.setOnClickListener(v -> sendPasswordResetEmail());

        binding.switchLateAlerts.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!buttonView.isPressed()) return;
            prefs.setLateAlertsEnabled(isChecked);
            if (isChecked) {
                ensureNotificationPermission();
                LatePaymentScheduler.scheduleDailyLatePaymentCheck(this);
                showBanner("Daily late payment alerts enabled (9:00 AM).");
            } else {
                LatePaymentScheduler.cancelDailyLatePaymentCheck(this);
                showBanner("Daily late payment alerts paused.");
            }
        });

        binding.rowTestLateAlert.setOnClickListener(v -> runImmediateLateCheck());

        binding.switchMaskPassports.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!buttonView.isPressed()) return;
            prefs.setPassportMaskedByDefault(isChecked);
            showBanner(isChecked
                    ? "Passports will stay masked by default."
                    : "Passports will be shown when opening client files.");
        });

        binding.rowAllTripsShortcut.setOnClickListener(v ->
                startActivity(new Intent(this, TripListActivity.class)));

        binding.btnLogout.setOnClickListener(v -> handleLogout());
    }

    private void bindCurrentState() {
        Agent agent = authRepository.getCurrentAgent();
        String name = (agent != null && agent.getDisplayName() != null && !agent.getDisplayName().trim().isEmpty())
                ? agent.getDisplayName().trim() : "Travel Agent";
        String email = (agent != null && agent.getEmail() != null && !agent.getEmail().trim().isEmpty())
                ? agent.getEmail().trim() : "Not signed in";

        binding.tvSettingsName.setText(name);
        binding.tvSettingsEmail.setText(email);
        binding.tvSettingsAvatar.setText(AvatarHelper.getInitials(name));
        binding.tvSettingsAgency.setText(prefs.getAgencyName());

        binding.switchLateAlerts.setChecked(prefs.isLateAlertsEnabled());
        binding.switchMaskPassports.setChecked(prefs.isPassportMaskedByDefault());

        long lastSync = prefs.getLastSyncTimestamp();
        if (lastSync > 0L) {
            String formatted = new SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(new Date(lastSync));
            binding.tvSyncStatusDetail.setText("Cloud Firestore cache · Last sync " + formatted);
        } else {
            binding.tvSyncStatusDetail.setText("Cloud Firestore persistent cache");
        }

        binding.tvAppVersion.setText(getString(R.string.app_name) + " v" + BuildConfig.VERSION_NAME);
    }

    private void showEditProfileDialog() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        DialogEditProfileBinding dialogBinding = DialogEditProfileBinding.inflate(LayoutInflater.from(this));
        dialog.setContentView(dialogBinding.getRoot());
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        Agent agent = authRepository.getCurrentAgent();
        String currentName = (agent != null && agent.getDisplayName() != null) ? agent.getDisplayName() : "";
        dialogBinding.etAgentName.setText(currentName);
        dialogBinding.etAgencyName.setText(prefs.getAgencyName());
        dialogBinding.etAgencyPhone.setText(prefs.getAgencyPhone());

        dialogBinding.btnCancelEdit.setOnClickListener(v -> dialog.dismiss());
        dialogBinding.btnSaveEdit.setOnClickListener(v -> {
            String newName = dialogBinding.etAgentName.getText() != null
                    ? dialogBinding.etAgentName.getText().toString().trim() : "";
            String newAgency = dialogBinding.etAgencyName.getText() != null
                    ? dialogBinding.etAgencyName.getText().toString().trim() : "";
            String newPhone = dialogBinding.etAgencyPhone.getText() != null
                    ? dialogBinding.etAgencyPhone.getText().toString().trim() : "";

            if (newName.isEmpty()) {
                dialogBinding.tilAgentName.setError("Agent name cannot be empty");
                return;
            }

            prefs.setAgencyName(newAgency);
            prefs.setAgencyPhone(newPhone);

            authRepository.updateAgentName(newName)
                    .addOnSuccessListener(updated -> {
                        dialog.dismiss();
                        bindCurrentState();
                        showBanner("Profile and PDF agency branding updated.");
                    })
                    .addOnFailureListener(e -> {
                        dialog.dismiss();
                        bindCurrentState();
                        showBanner("Agency branding saved locally.");
                    });
        });

        dialog.show();
    }

    private void sendPasswordResetEmail() {
        Agent agent = authRepository.getCurrentAgent();
        if (agent == null || agent.getEmail() == null || agent.getEmail().trim().isEmpty()) {
            Toast.makeText(this, "No agent email found for this session.", Toast.LENGTH_SHORT).show();
            return;
        }
        String email = agent.getEmail().trim();
        authRepository.resetPassword(email)
                .addOnSuccessListener(aVoid -> showBanner("Password reset link sent to " + email))
                .addOnFailureListener(e -> Toast.makeText(
                        this,
                        e.getMessage() != null ? e.getMessage() : "Could not send reset email.",
                        Toast.LENGTH_LONG).show());
    }

    private void runImmediateLateCheck() {
        ensureNotificationPermission();
        Toast.makeText(this, "Checking upcoming trips for late payments...", Toast.LENGTH_SHORT).show();

        tripRepository.getAllAgentTrips()
                .addOnSuccessListener(trips -> {
                    Date now = new Date();
                    int lateCount = 0;
                    if (trips != null) {
                        for (Trip trip : trips) {
                            if (trip == null || trip.getTotalPrice() == null) continue;
                            BigDecimal paid = trip.getPaidAmount() != null ? trip.getPaidAmount() : BigDecimal.ZERO;
                            try {
                                BigDecimal remaining = TripCalculator.calculateRemainingBalance(trip.getTotalPrice(), paid);
                                if (TripCalculator.isTripLate(trip.getDepartureDate(), remaining, now)) {
                                    lateCount++;
                                }
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                    }
                    if (lateCount > 0) {
                        BigDecimal totalLate = TripCalculator.calculateTotalLateAmount(trips, now);
                        new NotificationHelper().showLatePaymentNotification(this, lateCount, totalLate);
                        showBanner("Notification posted for " + lateCount + " overdue trip(s).");
                    } else {
                        showBanner("All clear: 0 overdue trips departing within 15 days.");
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(
                        this,
                        "Could not check trips: " + e.getMessage(),
                        Toast.LENGTH_SHORT).show());
    }

    private void ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQUEST_POST_NOTIFICATIONS
                );
            }
        }
    }

    private void showBanner(@NonNull String message) {
        binding.tvStatusBanner.setText(message);
        binding.tvStatusBanner.setVisibility(View.VISIBLE);
    }

    private void handleLogout() {
        authRepository.logout();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
