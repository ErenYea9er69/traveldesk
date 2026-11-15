package com.traveldesk.app.ui.auth;

import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.traveldesk.app.data.repository.AuthErrorMapper;
import com.traveldesk.app.data.repository.AuthRepository;
import com.traveldesk.app.data.repository.AuthRepositoryImpl;
import com.traveldesk.app.data.repository.AuthValidator;

import java.util.Objects;

/**
 * ViewModel managing authentication state and actions for Login and Registration flows.
 */
public class AuthViewModel extends ViewModel {

    public static final String INFO_RESET_PASSWORD_SENT = "Password reset email sent. Check your inbox.";

    private final AuthRepository authRepository;
    private final MutableLiveData<AuthUiState> uiState;

    /**
     * Default constructor for production Android lifecycle creation.
     */
    public AuthViewModel() {
        this(new AuthRepositoryImpl());
    }

    /**
     * Constructor allowing injection of AuthRepository for unit tests.
     */
    public AuthViewModel(@NonNull AuthRepository authRepository) {
        this.authRepository = Objects.requireNonNull(authRepository, "authRepository cannot be null");
        this.uiState = new MutableLiveData<>(AuthUiState.idle());
    }

    /**
     * Exposes immutable LiveData observing authentication state changes.
     */
    public LiveData<AuthUiState> getUiState() {
        return uiState;
    }

    /**
     * Checks if an agent is currently logged into the app.
     */
    public boolean isUserLoggedIn() {
        return authRepository.isUserLoggedIn();
    }

    /**
     * Authenticates an agent with email and password per AUTH-03.
     */
    public void login(@Nullable String email, @Nullable String password) {
        String validationError = AuthValidator.validateLoginInput(email, password);
        if (validationError != null) {
            updateState(AuthUiState.error(validationError));
            return;
        }

        updateState(AuthUiState.loading());
        authRepository.login(email.trim(), password)
                .addOnSuccessListener(agent -> updateState(AuthUiState.success()))
                .addOnFailureListener(e -> updateState(AuthUiState.error(AuthErrorMapper.mapError(e))));
    }

    /**
     * Registers a new agent per AUTH-01 and AUTH-02.
     */
    public void register(@Nullable String fullName,
                         @Nullable String email,
                         @Nullable String password,
                         @Nullable String confirmPassword) {
        String validationError = AuthValidator.validateRegistrationInput(fullName, email, password, confirmPassword);
        if (validationError != null) {
            updateState(AuthUiState.error(validationError));
            return;
        }

        updateState(AuthUiState.loading());
        authRepository.register(fullName.trim(), email.trim(), password)
                .addOnSuccessListener(agent -> updateState(AuthUiState.success()))
                .addOnFailureListener(e -> updateState(AuthUiState.error(AuthErrorMapper.mapError(e))));
    }

    /**
     * Requests a password reset link per AUTH-05.
     */
    public void resetPassword(@Nullable String email) {
        if (email == null || email.trim().isEmpty()) {
            updateState(AuthUiState.error(AuthValidator.ERROR_EMAIL_REQUIRED));
            return;
        }
        if (!AuthValidator.isValidEmail(email)) {
            updateState(AuthUiState.error(AuthValidator.ERROR_EMAIL_INVALID));
            return;
        }

        updateState(AuthUiState.loading());
        authRepository.resetPassword(email.trim())
                .addOnSuccessListener(aVoid -> updateState(AuthUiState.success(INFO_RESET_PASSWORD_SENT)))
                .addOnFailureListener(e -> updateState(AuthUiState.error(AuthErrorMapper.mapError(e))));
    }

    /**
     * Clears error banner if currently displayed.
     */
    public void clearError() {
        AuthUiState current = uiState.getValue();
        if (current != null && current.hasError()) {
            updateState(AuthUiState.idle());
        }
    }

    /**
     * Resets state back to idle (useful after navigation or dialog dismiss).
     */
    public void resetState() {
        updateState(AuthUiState.idle());
    }

    private void updateState(AuthUiState state) {
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                uiState.setValue(state);
            } else {
                uiState.postValue(state);
            }
        } catch (RuntimeException e) {
            // JVM unit test fallback where Android Looper is unmocked
            uiState.setValue(state);
        }
    }
}
