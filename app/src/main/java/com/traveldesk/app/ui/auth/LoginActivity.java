package com.traveldesk.app.ui.auth;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ActivityLoginBinding;
import com.traveldesk.app.databinding.DialogResetPasswordBinding;
import com.traveldesk.app.ui.dashboard.DashboardActivity;

/**
 * Activity handling user authentication (AUTH-03 to AUTH-06).
 */
public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private AuthViewModel viewModel;
    @Nullable
    private AlertDialog resetPasswordDialog;
    @Nullable
    private DialogResetPasswordBinding dialogBinding;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        // Auto-launch check per AUTH-03 / AUTH-06
        if (viewModel.isUserLoggedIn()) {
            navigateToDashboard();
            return;
        }

        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupViews();
        observeViewModel();
    }

    private void setupViews() {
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

        binding.etEmail.addTextChangedListener(clearErrorWatcher);
        binding.etPassword.addTextChangedListener(clearErrorWatcher);

        // Login button
        binding.btnLogin.setOnClickListener(v -> {
            String email = binding.etEmail.getText() != null ? binding.etEmail.getText().toString().trim() : "";
            String password = binding.etPassword.getText() != null ? binding.etPassword.getText().toString() : "";
            viewModel.login(email, password);
        });

        // Forgot password dialog
        binding.btnForgotPassword.setOnClickListener(v -> showResetPasswordDialog());

        // Footer: Create account
        binding.tvCreateAccountFooter.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
        });
    }

    private void observeViewModel() {
        viewModel.getUiState().observe(this, state -> {
            if (state == null) return;

            // Handle Reset Password Dialog state if open
            if (resetPasswordDialog != null && resetPasswordDialog.isShowing() && dialogBinding != null) {
                handleResetDialogState(state);
                return;
            }

            // Loading state
            if (state.isLoading()) {
                binding.btnLogin.setEnabled(false);
                binding.btnLogin.setText("");
                binding.progressBar.setVisibility(View.VISIBLE);
            } else {
                binding.btnLogin.setEnabled(true);
                binding.btnLogin.setText(R.string.auth_login_button);
                binding.progressBar.setVisibility(View.GONE);
            }

            // Error banner
            if (state.hasError()) {
                binding.layoutErrorBanner.setVisibility(View.VISIBLE);
                binding.tvErrorMessage.setText(state.getErrorMessage());
            } else {
                binding.layoutErrorBanner.setVisibility(View.GONE);
            }

            // Success state: navigate to Dashboard (only on auth success, not on info/reset email)
            if (state.isSuccess() && state.getInfoMessage() == null) {
                navigateToDashboard();
            }
        });
    }

    private void showResetPasswordDialog() {
        dialogBinding = DialogResetPasswordBinding.inflate(getLayoutInflater());

        // Pre-fill email if entered on login screen
        if (binding.etEmail.getText() != null && !binding.etEmail.getText().toString().trim().isEmpty()) {
            dialogBinding.etResetEmail.setText(binding.etEmail.getText().toString().trim());
        }

        resetPasswordDialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogBinding.getRoot())
                .setCancelable(true)
                .create();

        if (resetPasswordDialog.getWindow() != null) {
            resetPasswordDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        dialogBinding.btnCancel.setOnClickListener(v -> {
            viewModel.clearError();
            resetPasswordDialog.dismiss();
        });

        dialogBinding.btnSendReset.setOnClickListener(v -> {
            String email = dialogBinding.etResetEmail.getText() != null
                    ? dialogBinding.etResetEmail.getText().toString().trim()
                    : "";
            viewModel.resetPassword(email);
        });

        dialogBinding.etResetEmail.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (dialogBinding != null) {
                    dialogBinding.layoutErrorBanner.setVisibility(View.GONE);
                }
                viewModel.clearError();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        resetPasswordDialog.setOnDismissListener(dialog -> {
            viewModel.clearError();
            dialogBinding = null;
            resetPasswordDialog = null;
        });

        resetPasswordDialog.show();
    }

    private void handleResetDialogState(AuthUiState state) {
        if (dialogBinding == null || resetPasswordDialog == null) return;

        if (state.isLoading()) {
            dialogBinding.progressBar.setVisibility(View.VISIBLE);
            dialogBinding.btnSendReset.setEnabled(false);
            dialogBinding.layoutErrorBanner.setVisibility(View.GONE);
        } else {
            dialogBinding.progressBar.setVisibility(View.GONE);
            dialogBinding.btnSendReset.setEnabled(true);
        }

        if (state.hasError()) {
            dialogBinding.layoutErrorBanner.setVisibility(View.VISIBLE);
            dialogBinding.tvErrorMessage.setText(state.getErrorMessage());
        } else {
            dialogBinding.layoutErrorBanner.setVisibility(View.GONE);
        }

        if (state.isSuccess() && state.getInfoMessage() != null) {
            Toast.makeText(this, state.getInfoMessage(), Toast.LENGTH_LONG).show();
            viewModel.resetState();
            resetPasswordDialog.dismiss();
        }
    }

    private void navigateToDashboard() {
        Intent intent = new Intent(this, DashboardActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        if (resetPasswordDialog != null && resetPasswordDialog.isShowing()) {
            resetPasswordDialog.dismiss();
        }
        super.onDestroy();
    }
}
