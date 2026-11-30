package com.traveldesk.app.ui.client;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ActivityClientListBinding;
import com.traveldesk.app.domain.model.ClientWithStats;

/**
 * Activity for Client Directory and real-time search filtering (CLI-06, CLI-07, T-06).
 */
public class ClientListActivity extends AppCompatActivity {

    private ActivityClientListBinding binding;
    private ClientListViewModel viewModel;
    private ClientAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityClientListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(ClientListViewModel.class);

        setupViews();
        setupSearch();
        observeViewModel();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Auto-refresh on return (CLI-06)
        viewModel.loadClients();
    }

    private void setupViews() {
        // Back navigation
        binding.btnBack.setOnClickListener(v -> finish());

        // Add client action triggers
        binding.btnTopAddClient.setOnClickListener(v -> openAddClient());
        binding.fabAddClient.setOnClickListener(v -> openAddClient());
        binding.btnEmptyAddClient.setOnClickListener(v -> openAddClient());

        // Setup RecyclerView
        adapter = new ClientAdapter(this::onClientClicked);
        binding.rvClients.setLayoutManager(new LinearLayoutManager(this));
        binding.rvClients.setAdapter(adapter);
    }

    private void setupSearch() {
        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // No-op
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s != null ? s.toString() : "";
                binding.btnClearSearch.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
                viewModel.setSearchQuery(query);
            }

            @Override
            public void afterTextChanged(Editable s) {
                // No-op
            }
        });

        binding.btnClearSearch.setOnClickListener(v -> {
            binding.etSearch.setText("");
            binding.etSearch.clearFocus();
        });
    }

    private void observeViewModel() {
        viewModel.getUiState().observe(this, state -> {
            if (state == null) {
                return;
            }

            // Loading indicator
            binding.progressBar.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);

            // Subtitle count format: "%1$d clients, sorted by name"
            int totalCount = state.getClientCount();
            binding.tvClientListSubtitle.setText(
                    getString(R.string.client_list_count_format, totalCount));

            // Submit filtered list to adapter
            adapter.submitList(state.getFilteredClients());

            // Handle empty state vs content visibility
            if (state.isEmpty() && !state.isLoading()) {
                binding.rvClients.setVisibility(View.GONE);
                binding.layoutEmptyState.setVisibility(View.VISIBLE);

                if (state.getSearchQuery().isEmpty()) {
                    binding.tvEmptyTitle.setText("No clients yet");
                    binding.tvEmptyMessage.setText("Tap '+ Add client' to add your first client.");
                    binding.btnEmptyAddClient.setVisibility(View.VISIBLE);
                } else {
                    binding.tvEmptyTitle.setText("No matching clients");
                    binding.tvEmptyMessage.setText(
                            "No clients found matching \"" + state.getSearchQuery() + "\"");
                    binding.btnEmptyAddClient.setVisibility(View.GONE);
                }
            } else {
                binding.rvClients.setVisibility(View.VISIBLE);
                binding.layoutEmptyState.setVisibility(View.GONE);
            }

            // Error display
            if (state.getErrorMessage() != null && !state.getErrorMessage().isEmpty()) {
                Toast.makeText(this, state.getErrorMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void onClientClicked(ClientWithStats clientWithStats) {
        if (clientWithStats != null && clientWithStats.getClient() != null) {
            String clientId = clientWithStats.getClient().getId();
            Intent intent = new Intent(this, ClientDetailsActivity.class);
            intent.putExtra(ClientDetailsActivity.EXTRA_CLIENT_ID, clientId);
            startActivity(intent);
        }
    }

    private void openAddClient() {
        Intent intent = new Intent(this, AddEditClientActivity.class);
        startActivity(intent);
    }
}
