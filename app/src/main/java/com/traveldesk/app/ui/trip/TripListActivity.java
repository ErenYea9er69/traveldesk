package com.traveldesk.app.ui.trip;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ActivityTripListBinding;
import com.traveldesk.app.ui.dashboard.NextDeparturesAdapter;

/**
 * Full All Trips directory screen with status filter chips (All / Late / Pending / Confirmed)
 * and live destination/client search.
 */
public class TripListActivity extends AppCompatActivity {

    private ActivityTripListBinding binding;
    private TripListViewModel viewModel;
    private NextDeparturesAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTripListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(TripListViewModel.class);

        initViews();
        observeState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        viewModel.loadTrips();
    }

    private void initViews() {
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnTopAddTrip.setOnClickListener(v ->
                startActivity(new Intent(this, TripPaymentActivity.class)));
        binding.fabAddTrip.setOnClickListener(v ->
                startActivity(new Intent(this, TripPaymentActivity.class)));
        binding.btnEmptyAddTrip.setOnClickListener(v ->
                startActivity(new Intent(this, TripPaymentActivity.class)));

        adapter = new NextDeparturesAdapter(departure -> {
            if (departure.getTrip() != null && departure.getTrip().getId() != null) {
                Intent intent = new Intent(this, TripPaymentActivity.class);
                intent.putExtra(TripPaymentActivity.EXTRA_TRIP_ID, departure.getTrip().getId());
                if (departure.getTrip().getClientId() != null) {
                    intent.putExtra(TripPaymentActivity.EXTRA_CLIENT_ID, departure.getTrip().getClientId());
                }
                startActivity(intent);
            }
        });
        binding.rvTrips.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTrips.setAdapter(adapter);

        binding.chipGroupFilters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipFilterLate) {
                viewModel.setFilter(TripListUiState.FilterType.LATE);
            } else if (id == R.id.chipFilterPending) {
                viewModel.setFilter(TripListUiState.FilterType.PENDING);
            } else if (id == R.id.chipFilterConfirmed) {
                viewModel.setFilter(TripListUiState.FilterType.CONFIRMED);
            } else {
                viewModel.setFilter(TripListUiState.FilterType.ALL);
            }
        });

        binding.etSearchTrips.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.setSearchQuery(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void observeState() {
        viewModel.getUiState().observe(this, state -> {
            if (state == null) return;

            binding.progressBar.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);

            binding.tvTripListSubtitle.setText(getString(R.string.trips_upcoming_departures, state.getTotalCount()));
            binding.chipFilterAll.setText(getString(R.string.trips_filter_all, state.getTotalCount()));
            binding.chipFilterLate.setText(getString(R.string.trips_filter_late, state.getLateCount()));
            binding.chipFilterPending.setText(getString(R.string.trips_filter_pending, state.getPendingCount()));
            binding.chipFilterConfirmed.setText(getString(R.string.trips_filter_confirmed, state.getConfirmedCount()));

            if (state.isLoading()) {
                binding.layoutEmpty.setVisibility(View.GONE);
                return;
            }

            adapter.submitList(state.getFilteredTrips());
            boolean isEmpty = state.getFilteredTrips().isEmpty();
            binding.layoutEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            binding.rvTrips.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        });
    }
}
