package com.traveldesk.app.ui.auth;

import androidx.annotation.Nullable;

import java.util.Objects;

/**
 * Immutable UI state model representing the authentication screen state.
 */
public final class AuthUiState {

    private final boolean isLoading;
    @Nullable
    private final String errorMessage;
    private final boolean isSuccess;
    @Nullable
    private final String infoMessage;

    public AuthUiState(boolean isLoading,
                       @Nullable String errorMessage,
                       boolean isSuccess,
                       @Nullable String infoMessage) {
        this.isLoading = isLoading;
        this.errorMessage = errorMessage;
        this.isSuccess = isSuccess;
        this.infoMessage = infoMessage;
    }

    public static AuthUiState idle() {
        return new AuthUiState(false, null, false, null);
    }

    public static AuthUiState loading() {
        return new AuthUiState(true, null, false, null);
    }

    public static AuthUiState success() {
        return new AuthUiState(false, null, true, null);
    }

    public static AuthUiState success(@Nullable String infoMessage) {
        return new AuthUiState(false, null, true, infoMessage);
    }

    public static AuthUiState error(String errorMessage) {
        return new AuthUiState(false, errorMessage, false, null);
    }

    public boolean isLoading() {
        return isLoading;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    public boolean hasError() {
        return errorMessage != null && !errorMessage.trim().isEmpty();
    }

    public boolean isSuccess() {
        return isSuccess;
    }

    @Nullable
    public String getInfoMessage() {
        return infoMessage;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AuthUiState that = (AuthUiState) o;
        return isLoading == that.isLoading &&
                isSuccess == that.isSuccess &&
                Objects.equals(errorMessage, that.errorMessage) &&
                Objects.equals(infoMessage, that.infoMessage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(isLoading, errorMessage, isSuccess, infoMessage);
    }

    @Override
    public String toString() {
        return "AuthUiState{" +
                "isLoading=" + isLoading +
                ", errorMessage='" + errorMessage + '\'' +
                ", isSuccess=" + isSuccess +
                ", infoMessage='" + infoMessage + '\'' +
                '}';
    }
}
