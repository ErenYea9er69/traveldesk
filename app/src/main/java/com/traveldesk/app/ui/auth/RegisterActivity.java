package com.traveldesk.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ActivityRegisterBinding;
import com.traveldesk.app.ui.dashboard.DashboardActivity;

/**
 * Activity handling user registration (AUTH-01 and AUTH-02).
 */
public class RegisterActivity extends AppCompatActivity {

    private ActivityRegisterBinding binding;
    private AuthViewModel viewModel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        setupViews();
        observeViewModel();
    }

    private void setupViews() {
        // Back navigation
        binding.btnBack.setOnClickListener(v -> finish());

        // Footer: Log in
        binding.tvLoginFooter.setOnClickListener(v -> finish());

        // Clear error banner on user typing
        TextWatcher clearErrorWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.clearError();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        };

        binding.etFullName.addTextChangedListener(clearErrorWatcher);
        binding.etEmail.addTextChangedListener(clearErrorWatcher);
        binding.etPassword.addTextChangedListener(clearErrorWatcher);
        binding.etConfirmPassword.addTextChangedListener(clearErrorWatcher);

        // Register button
        binding.btnRegister.setOnClickListener(v -> {
            String fullName = binding.etFullName.getText() != null ? binding.etFullName.getText().toString().trim() : "";
            String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString().trim() : "";
            String password = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";
            String confirmPassword = binding.etConfirmPassword.getText() != null ? binding.etConfirmPassword.getText().toString() : "";

            viewModel.register(fullName, email, password, confirmPassword);
        });
    }

    private void observeViewModel() {
        viewModel.getUiState().observe(this, state -> {
            if (state == null) return;

            // Loading state
            if (state.isLoading()) {
                binding.btnRegister.setEnabled(false);
                binding.btnRegister.setText("");
                binding.progressBar.setVisibility(View.VISIBLE);
            } else {
                binding.btnRegister.setEnabled(true);
                binding.btnRegister.setText(R.string.auth_create_account);
                binding.progressBar.setVisibility(View.GONE);
            }

            // Error banner
            if (state.hasError()) {
                binding.layoutErrorBanner.setVisibility(View.VISIBLE);
                binding.tvErrorMessage.setText(state.getErrorMessage());
            } else {
                binding.layoutErrorBanner.setVisibility(View.GONE);
            }

            // Success state: navigate to Dashboard
            if (state.isSuccess()) {
                Intent intent = new Intent(RegisterActivity.this, DashboardActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
        });
    }
}
