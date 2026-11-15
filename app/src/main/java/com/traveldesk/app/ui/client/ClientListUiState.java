package com.traveldesk.app.ui.client;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.traveldesk.app.domain.model.ClientWithStats;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable UI state model for ClientListActivity (CLI-06, CLI-07, T-06).
 */
public class ClientListUiState implements Serializable {

    private final List<ClientWithStats> clients;
    private final List<ClientWithStats> filteredClients;
    private final String searchQuery;
    private final boolean isLoading;
    private final String errorMessage;

    public ClientListUiState(
            @Nullable List<ClientWithStats> clients,
            @Nullable List<ClientWithStats> filteredClients,
            @Nullable String searchQuery,
            boolean isLoading,
            @Nullable String errorMessage) {
        this.clients = clients != null ? Collections.unmodifiableList(new ArrayList<>(clients)) : Collections.emptyList();
        this.filteredClients = filteredClients != null ? Collections.unmodifiableList(new ArrayList<>(filteredClients)) : Collections.emptyList();
        this.searchQuery = searchQuery != null ? searchQuery : "";
        this.isLoading = isLoading;
        this.errorMessage = errorMessage;
    }

    public static ClientListUiState initial() {
        return new ClientListUiState(Collections.emptyList(), Collections.emptyList(), "", false, null);
    }

    public static ClientListUiState loading() {
        return new ClientListUiState(Collections.emptyList(), Collections.emptyList(), "", true, null);
    }

    public static ClientListUiState loadingWithExisting(
            @Nullable List<ClientWithStats> clients,
            @Nullable List<ClientWithStats> filteredClients,
            @Nullable String searchQuery) {
        return new ClientListUiState(clients, filteredClients, searchQuery, true, null);
    }

    public static ClientListUiState success(
            @NonNull List<ClientWithStats> clients,
            @NonNull List<ClientWithStats> filteredClients,
            @Nullable String searchQuery) {
        return new ClientListUiState(clients, filteredClients, searchQuery, false, null);
    }

    public static ClientListUiState error(@NonNull String errorMessage) {
        return new ClientListUiState(Collections.emptyList(), Collections.emptyList(), "", false, errorMessage);
    }

    public static ClientListUiState errorWithExisting(
            @NonNull String errorMessage,
            @Nullable List<ClientWithStats> clients,
            @Nullable List<ClientWithStats> filteredClients,
            @Nullable String searchQuery) {
        return new ClientListUiState(clients, filteredClients, searchQuery, false, errorMessage);
    }

    @NonNull
    public List<ClientWithStats> getClients() {
        return clients;
    }

    @NonNull
    public List<ClientWithStats> getFilteredClients() {
        return filteredClients;
    }

    @NonNull
    public String getSearchQuery() {
        return searchQuery;
    }

    public boolean isLoading() {
        return isLoading;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }

    public int getClientCount() {
        return clients.size();
    }

    public int getFilteredCount() {
        return filteredClients.size();
    }

    public boolean isEmpty() {
        return filteredClients.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ClientListUiState that = (ClientListUiState) o;
        return isLoading == that.isLoading &&
                Objects.equals(clients, that.clients) &&
                Objects.equals(filteredClients, that.filteredClients) &&
                Objects.equals(searchQuery, that.searchQuery) &&
                Objects.equals(errorMessage, that.errorMessage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(clients, filteredClients, searchQuery, isLoading, errorMessage);
    }

    @Override
    public String toString() {
        return "ClientListUiState{" +
                "clientsCount=" + clients.size() +
                ", filteredCount=" + filteredClients.size() +
                ", searchQuery='" + searchQuery + '\'' +
                ", isLoading=" + isLoading +
                ", errorMessage='" + errorMessage + '\'' +
                '}';
    }
}
