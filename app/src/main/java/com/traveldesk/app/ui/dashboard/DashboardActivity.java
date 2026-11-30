package com.traveldesk.app.ui.dashboard;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.traveldesk.app.R;
import com.traveldesk.app.data.preferences.AppPreferences;
import com.traveldesk.app.databinding.ActivityDashboardBinding;
import com.traveldesk.app.domain.model.TripWithDetails;
import com.traveldesk.app.ui.ai.AgencyInsightsActivity;
import com.traveldesk.app.ui.auth.LoginActivity;
import com.traveldesk.app.ui.client.AddEditClientActivity;
import com.traveldesk.app.ui.client.ClientDetailsActivity;
import com.traveldesk.app.ui.client.ClientListActivity;
import com.traveldesk.app.ui.settings.SettingsActivity;
import com.traveldesk.app.ui.trip.TripListActivity;
import com.traveldesk.app.ui.trip.TripPaymentActivity;
import com.traveldesk.app.worker.LatePaymentScheduler;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Main Central Dashboard for TravelDesk (DSH-01 through DSH-05, EXT-01).
 * Displays client count, upcoming trips, late payments alert, next 5 departures,
 * 6-month monthly revenue bar chart, and handles logout action.
 */
public class DashboardActivity extends AppCompatActivity {

    private ActivityDashboardBinding binding;
    private DashboardViewModel viewModel;
    private NextDeparturesAdapter departuresAdapter;

    private final ActivityResultLauncher<Intent> addClientLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String newClientId = result.getData().getStringExtra(AddEditClientActivity.EXTRA_CREATED_CLIENT_ID);
                    if (newClientId != null && !newClientId.trim().isEmpty()) {
                        Intent intent = new Intent(DashboardActivity.this, ClientDetailsActivity.class);
                        intent.putExtra(ClientDetailsActivity.EXTRA_CLIENT_ID, newClientId);
                        startActivity(intent);
                    }
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(DashboardViewModel.class);

        setupToolbar();
        setupRecyclerView();
        setupNavigationButtons();
        setupBarChart();

        observeViewModel();
        checkNotificationPermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // DSH-05: Lifecycle Auto-Refresh
        viewModel.loadDashboardData();
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbarDashboard);
        binding.toolbarDashboard.setOnMenuItemClickListener(this::onOptionsItemSelected);
    }

    private void setupRecyclerView() {
        departuresAdapter = new NextDeparturesAdapter(departure -> {
            Intent intent = new Intent(DashboardActivity.this, TripPaymentActivity.class);
            if (departure != null && departure.getTrip() != null && departure.getTrip().getId() != null) {
                intent.putExtra(TripPaymentActivity.EXTRA_TRIP_ID, departure.getTrip().getId());
                if (departure.getTrip().getClientId() != null) {
                    intent.putExtra(TripPaymentActivity.EXTRA_CLIENT_ID, departure.getTrip().getClientId());
                }
            }
            startActivity(intent);
        });
        binding.rvNextDepartures.setLayoutManager(new LinearLayoutManager(this));
        binding.rvNextDepartures.setAdapter(departuresAdapter);
    }

    private void setupNavigationButtons() {
        // DSH-04: Quick navigation to client list, trips directory, and add client form
        binding.btnAllClients.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, ClientListActivity.class)));

        binding.cardClients.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, ClientListActivity.class)));

        binding.btnAddClient.setOnClickListener(v ->
                addClientLauncher.launch(new Intent(DashboardActivity.this, AddEditClientActivity.class)));

        binding.btnAllTrips.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, TripListActivity.class)));

        binding.btnAddTrip.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, TripPaymentActivity.class)));

        binding.cardAiInsights.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, AgencyInsightsActivity.class)));

        binding.cardUpcoming.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, TripListActivity.class)));

        binding.cardLateAlert.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, TripListActivity.class)));

        binding.tvSeeAllDepartures.setOnClickListener(v ->
                startActivity(new Intent(DashboardActivity.this, TripListActivity.class)));

        binding.tvDashboardGreeting.setOnClickListener(v -> showAccountDialog());
    }

    private void setupBarChart() {
        BarChart chart = binding.chartRevenue;
        chart.getDescription().setEnabled(false);
        chart.getLegend().setEnabled(false);
        chart.setDrawGridBackground(false);
        chart.setDrawBarShadow(false);
        chart.setTouchEnabled(false);
        chart.setPinchZoom(false);
        chart.setDoubleTapToZoomEnabled(false);
        chart.setDrawValueAboveBar(true);

        XAxis xAxis = chart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setDrawAxisLine(true);
        xAxis.setAxisLineColor(Color.parseColor("#E3E7F0"));
        xAxis.setTextColor(Color.parseColor("#5A6478"));
        xAxis.setTextSize(11f);
        xAxis.setGranularity(1f);

        YAxis leftAxis = chart.getAxisLeft();
        leftAxis.setDrawGridLines(true);
        leftAxis.setGridColor(Color.parseColor("#E3E7F0"));
        leftAxis.setDrawAxisLine(false);
        leftAxis.setTextColor(Color.parseColor("#5A6478"));
        leftAxis.setTextSize(10f);
        leftAxis.setAxisMinimum(0f);

        chart.getAxisRight().setEnabled(false);
    }

    private void observeViewModel() {
        viewModel.getUiState().observe(this, this::renderUiState);
    }

    private void renderUiState(@NonNull DashboardUiState state) {
        // Loading indicator
        binding.progressBar.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
        if (!state.isLoading() && state.getErrorMessage() == null) {
            new AppPreferences(this).setLastSyncTimestamp(System.currentTimeMillis());
        }

        // Header Date & Greeting
        if (state.getCurrentDateFormatted() != null) {
            binding.tvDashboardDate.setText(state.getCurrentDateFormatted());
        }
        binding.tvDashboardGreeting.setText(state.getGreeting());

        // Quick Stats
        binding.tvClientCount.setText(String.valueOf(state.getClientCount()));
        binding.tvUpcomingCount.setText(String.valueOf(state.getUpcomingTripsCount()));

        // Late Payments Alert Card (DSH-03, BR-06)
        if (state.hasLatePayments()) {
            binding.cardLateAlert.setVisibility(View.VISIBLE);
            binding.tvLateAmount.setText(formatCurrency(state.getTotalLateAmount()));
            int count = state.getLateTripsCount();
            if (count == 1) {
                binding.tvLateSubtitle.setText(getString(R.string.dashboard_late_trips_single));
            } else {
                binding.tvLateSubtitle.setText(getString(R.string.dashboard_late_trips_subtitle, count));
            }
        } else {
            // Shows "No overdue payments" when 0
            binding.cardLateAlert.setVisibility(View.VISIBLE);
            binding.tvLateAmount.setText(formatCurrency(BigDecimal.ZERO));
            binding.tvLateSubtitle.setText(getString(R.string.dashboard_no_late_payments));
        }

        // Next Departures List (DSH-02)
        List<TripWithDetails> departures = state.getUpcomingDepartures();
        if (departures == null || departures.isEmpty()) {
            binding.tvEmptyDepartures.setVisibility(View.VISIBLE);
            binding.rvNextDepartures.setVisibility(View.GONE);
            departuresAdapter.submitList(null);
        } else {
            binding.tvEmptyDepartures.setVisibility(View.GONE);
            binding.rvNextDepartures.setVisibility(View.VISIBLE);
            departuresAdapter.submitList(departures);
        }

        // 6-Month Revenue Bar Chart (EXT-01)
        binding.tvRevenueTotal.setText(formatCurrency(state.getTotalRevenue()));
        updateRevenueChart(state.getMonthlyRevenue());
    }

    private void updateRevenueChart(@Nullable Map<String, BigDecimal> monthlyRevenue) {
        BarChart chart = binding.chartRevenue;
        List<BarEntry> entries = new ArrayList<>();
        List<String> monthLabels = new ArrayList<>();

        SimpleDateFormat inFormat = new SimpleDateFormat("yyyy-MM", Locale.US);
        SimpleDateFormat outFormat = new SimpleDateFormat("MMM", Locale.ENGLISH);

        int index = 0;
        if (monthlyRevenue != null && !monthlyRevenue.isEmpty()) {
            for (Map.Entry<String, BigDecimal> entry : monthlyRevenue.entrySet()) {
                float val = entry.getValue() != null ? entry.getValue().floatValue() : 0f;
                entries.add(new BarEntry(index, val));

                String label = entry.getKey();
                try {
                    Date d = inFormat.parse(entry.getKey());
                    if (d != null) {
                        label = outFormat.format(d);
                    }
                } catch (Exception ignored) {
                }
                monthLabels.add(label);
                index++;
            }
        } else {
            for (int i = 0; i < 6; i++) {
                entries.add(new BarEntry(i, 0f));
                monthLabels.add("");
            }
        }

        BarDataSet dataSet = new BarDataSet(entries, "Revenue");
        dataSet.setColor(Color.parseColor("#3B5BFF"));
        dataSet.setValueTextColor(Color.parseColor("#0B1220"));
        dataSet.setValueTextSize(10f);
        dataSet.setDrawValues(true);
        dataSet.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                if (value <= 0) return "";
                return String.format(Locale.US, "%,.0f", value);
            }
        });

        BarData barData = new BarData(dataSet);
        barData.setBarWidth(0.5f);
        chart.setData(barData);
        chart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(monthLabels));
        chart.getXAxis().setLabelCount(monthLabels.size());
        chart.fitScreen();
        chart.invalidate();
    }

    private String formatCurrency(@Nullable BigDecimal amount) {
        if (amount == null) return "0 TND";
        DecimalFormat df;
        if (amount.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) == 0) {
            df = new DecimalFormat("#,##0", new DecimalFormatSymbols(Locale.US));
        } else {
            df = new DecimalFormat("#,##0.###", new DecimalFormatSymbols(Locale.US));
        }
        return df.format(amount) + " TND";
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_dashboard, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        } else if (item.getItemId() == R.id.action_account) {
            showAccountDialog();
            return true;
        } else if (item.getItemId() == R.id.action_logout) {
            handleLogout();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showAccountDialog() {
        com.google.android.material.bottomsheet.BottomSheetDialog dialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        com.traveldesk.app.databinding.DialogAccountBinding accountBinding =
                com.traveldesk.app.databinding.DialogAccountBinding.inflate(getLayoutInflater());
        dialog.setContentView(accountBinding.getRoot());

        AppPreferences prefs = new AppPreferences(this);

        // Agent info
        com.traveldesk.app.domain.model.Agent currentAgent = viewModel.getCurrentAgent();
        String name = currentAgent != null && currentAgent.getDisplayName() != null ? currentAgent.getDisplayName() : "Travel Agent";
        String email = currentAgent != null && currentAgent.getEmail() != null ? currentAgent.getEmail() : "agent@traveldesk.tn";

        accountBinding.tvAgentName.setText(name);
        accountBinding.tvAgentEmail.setText(email);
        accountBinding.tvAgentAvatar.setText(com.traveldesk.app.ui.client.AvatarHelper.getInitials(name));

        // Synced late payment alert switch
        accountBinding.switchLateAlert.setChecked(prefs.isLateAlertsEnabled());
        accountBinding.switchLateAlert.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!buttonView.isPressed()) return;
            prefs.setLateAlertsEnabled(isChecked);
            if (isChecked) {
                checkNotificationPermission();
                LatePaymentScheduler.scheduleDailyLatePaymentCheck(this);
            } else {
                LatePaymentScheduler.cancelDailyLatePaymentCheck(this);
            }
        });

        // Export shortcut
        accountBinding.btnExportShortcut.setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(this, ClientListActivity.class));
        });

        // Full Settings shortcut
        accountBinding.rowOpenSettings.setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(this, SettingsActivity.class));
        });

        // Logout
        accountBinding.btnLogoutDialog.setOnClickListener(v -> {
            dialog.dismiss();
            handleLogout();
        });

        dialog.show();
    }

    private void checkNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                androidx.core.app.ActivityCompat.requestPermissions(
                        this,
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                        101
                );
            }
        }
    }

    private void handleLogout() {
        // AUTH-04: Logout and clear back stack
        viewModel.logout();
        Intent intent = new Intent(DashboardActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
