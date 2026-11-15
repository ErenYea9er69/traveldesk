package com.traveldesk.app.ui.client;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.traveldesk.app.domain.model.Client;

import java.io.Serializable;
import java.util.Objects;

/**
 * Immutable UI state model for AddEditClientActivity (CLI-01 through CLI-04).
 */
public class AddEditClientUiState implements Serializable {

    private final boolean isLoading;
    private final boolean isSaved;
    private final String errorMessage;
    private final boolean isEditMode;
    private final Client loadedClient;

    public AddEditClientUiState(
            boolean isLoading,
            boolean isSaved,
            @Nullable String errorMessage,
            boolean isEditMode,
            @Nullable Client loadedClient) {
        this.isLoading = isLoading;
        this.isSaved = isSaved;
        this.errorMessage = errorMessage;
        this.isEditMode = isEditMode;
        this.loadedClient = loadedClient;
    }

    public static AddEditClientUiState initial(boolean isEditMode) {
        return new AddEditClientUiState(false, false, null, isEditMode, null);
    }

    public static AddEditClientUiState loading(boolean isEditMode, @Nullable Client client) {
        return new AddEditClientUiState(true, false, null, isEditMode, client);
    }

    public static AddEditClientUiState loaded(@NonNull Client client) {
        return new AddEditClientUiState(false, false, null, true, client);
    }

    public static AddEditClientUiState saved() {
        return new AddEditClientUiState(false, true, null, false, null);
    }

    public static AddEditClientUiState error(
            @NonNull String errorMessage,
            boolean isEditMode,
            @Nullable Client client) {
        return new AddEditClientUiState(false, false, errorMessage, isEditMode, client);
    }

    public boolean isLoading() {
        return isLoading;
    }

    public boolean isSaved() {
        return isSaved;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    public boolean isEditMode() {
        return isEditMode;
    }

    @Nullable
    public Client getLoadedClient() {
        return loadedClient;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AddEditClientUiState that = (AddEditClientUiState) o;
        return isLoading == that.isLoading &&
                isSaved == that.isSaved &&
                isEditMode == that.isEditMode &&
                Objects.equals(errorMessage, that.errorMessage) &&
                Objects.equals(loadedClient, that.loadedClient);
    }

    @Override
    public int hashCode() {
        return Objects.hash(isLoading, isSaved, errorMessage, isEditMode, loadedClient);
    }

    @Override
    public String toString() {
        return "AddEditClientUiState{" +
                "isLoading=" + isLoading +
                ", isSaved=" + isSaved +
                ", errorMessage='" + errorMessage + '\'' +
                ", isEditMode=" + isEditMode +
                ", loadedClient=" + (loadedClient != null ? loadedClient.getFullName() : "null") +
                '}';
    }
}
