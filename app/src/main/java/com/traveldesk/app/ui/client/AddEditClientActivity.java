package com.traveldesk.app.ui.client;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ActivityAddEditClientBinding;
import com.traveldesk.app.domain.model.Client;

import java.util.ArrayList;
import java.util.List;

/**
 * Activity for Adding and Editing Clients (CLI-01, CLI-02, CLI-03, CLI-04).
 * Supports pre-populating fields in edit mode and validation banner feedback.
 */
public class AddEditClientActivity extends AppCompatActivity {

    public static final String EXTRA_CLIENT_ID = "extra_client_id";
    public static final String EXTRA_CREATED_CLIENT_ID = "extra_created_client_id";
    public static final String EXTRA_CREATED_CLIENT_NAME = "extra_created_client_name";

    private ActivityAddEditClientBinding binding;
    private AddEditClientViewModel viewModel;
    private boolean isClientPrepopulated = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAddEditClientBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(AddEditClientViewModel.class);

        String clientId = getIntent().getStringExtra(EXTRA_CLIENT_ID);
        viewModel.init(clientId);

        setupViews();
        observeViewModel();
    }

    private void setupViews() {
        binding.btnBack.setOnClickListener(v -> finish());

        binding.btnSaveClient.setOnClickListener(v -> onSaveClicked());

        // Update title based on initial mode
        if (viewModel.isEditMode()) {
            binding.tvTitle.setText(R.string.client_edit_title);
        } else {
            binding.tvTitle.setText(R.string.client_add_title);
        }
    }

    private void observeViewModel() {
        viewModel.getUiState().observe(this, state -> {
            if (state == null) {
                return;
            }

            // Loading state
            binding.progressBar.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
            binding.btnSaveClient.setEnabled(!state.isLoading());

            // Update title
            if (state.isEditMode()) {
                binding.tvTitle.setText(R.string.client_edit_title);
            } else {
                binding.tvTitle.setText(R.string.client_add_title);
            }

            // Pre-populate fields on edit mode load
            if (state.getLoadedClient() != null && !isClientPrepopulated) {
                isClientPrepopulated = true;
                populateClientData(state.getLoadedClient());
            }

            // Error display: error banner per DESIGN.md & CLI-01/03
            if (state.getErrorMessage() != null && !state.getErrorMessage().isEmpty()) {
                showErrorBanner(state.getErrorMessage());
            } else {
                hideErrorBanner();
            }

            // Saved state
            if (state.isSaved()) {
                String successMsg = state.isEditMode() ? "Client updated." : "Client created.";
                Toast.makeText(this, successMsg, Toast.LENGTH_SHORT).show();
                android.content.Intent result = new android.content.Intent();
                if (viewModel.getLastSavedClientId() != null) {
                    result.putExtra(EXTRA_CREATED_CLIENT_ID, viewModel.getLastSavedClientId());
                }
                if (viewModel.getLastSavedClientName() != null) {
                    result.putExtra(EXTRA_CREATED_CLIENT_NAME, viewModel.getLastSavedClientName());
                }
                setResult(RESULT_OK, result);
                finish();
            }
        });
    }

    private void populateClientData(Client client) {
        if (client == null) {
            return;
        }

        binding.etFullName.setText(client.getFullName());
        binding.etPhone.setText(client.getPhone());
        binding.etEmail.setText(client.getEmail());
        binding.etCity.setText(client.getCity());
        binding.etPassport.setText(client.getPassportNumber());

        List<String> tastes = client.getTastes();
        if (tastes != null) {
            binding.chipBeach.setChecked(containsIgnoreCase(tastes, "beach"));
            binding.chipCulture.setChecked(containsIgnoreCase(tastes, "culture"));
            binding.chipAdventure.setChecked(containsIgnoreCase(tastes, "adventure"));
            binding.chipNature.setChecked(containsIgnoreCase(tastes, "nature"));
            binding.chipShopping.setChecked(containsIgnoreCase(tastes, "shopping"));
            binding.chipRelaxation.setChecked(containsIgnoreCase(tastes, "relaxation"));
        }
    }

    private void onSaveClicked() {
        String fullName = binding.etFullName.getText() != null
                ? binding.etFullName.getText().toString().trim() : "";
        String phone = binding.etPhone.getText() != null
                ? binding.etPhone.getText().toString().trim() : "";
        String email = binding.etEmail.getText() != null
                ? binding.etEmail.getText().toString().trim() : "";
        String city = binding.etCity.getText() != null
                ? binding.etCity.getText().toString().trim() : "";
        String passport = binding.etPassport.getText() != null
                ? binding.etPassport.getText().toString().trim() : "";

        List<String> selectedTastes = new ArrayList<>();
        if (binding.chipBeach.isChecked()) selectedTastes.add("beach");
        if (binding.chipCulture.isChecked()) selectedTastes.add("culture");
        if (binding.chipAdventure.isChecked()) selectedTastes.add("adventure");
        if (binding.chipNature.isChecked()) selectedTastes.add("nature");
        if (binding.chipShopping.isChecked()) selectedTastes.add("shopping");
        if (binding.chipRelaxation.isChecked()) selectedTastes.add("relaxation");

        viewModel.saveClient(fullName, phone, email, city, passport, selectedTastes);
    }

    private void showErrorBanner(String message) {
        binding.layoutErrorBanner.getRoot().setVisibility(View.VISIBLE);
        binding.layoutErrorBanner.tvErrorMessage.setText(message);

        // Highlight matching input layout error if applicable
        clearFieldErrors();
        String lower = message.toLowerCase();
        if (lower.contains("name")) {
            binding.tilFullName.setError(message);
        } else if (lower.contains("phone")) {
            binding.tilPhone.setError(message);
        } else if (lower.contains("email")) {
            binding.tilEmail.setError(message);
        } else if (lower.contains("passport")) {
            binding.tilPassport.setError(message);
        }

        binding.scrollForm.smoothScrollTo(0, 0);
    }

    private void hideErrorBanner() {
        binding.layoutErrorBanner.getRoot().setVisibility(View.GONE);
        clearFieldErrors();
    }

    private void clearFieldErrors() {
        binding.tilFullName.setError(null);
        binding.tilPhone.setError(null);
        binding.tilEmail.setError(null);
        binding.tilPassport.setError(null);
    }

    private boolean containsIgnoreCase(List<String> list, String value) {
        if (list == null || value == null) {
            return false;
        }
        for (String item : list) {
            if (value.equalsIgnoreCase(item)) {
                return true;
            }
        }
        return false;
    }
}
