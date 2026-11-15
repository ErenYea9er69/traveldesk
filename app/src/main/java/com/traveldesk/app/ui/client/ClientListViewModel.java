package com.traveldesk.app.ui.client;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.ClientRepositoryImpl;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.ClientWithStats;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * ViewModel managing client directory data fetching, real-time search filtering,
 * and UI state management (CLI-06, CLI-07, T-06).
 */
public class ClientListViewModel extends ViewModel {

    private final ClientRepository clientRepository;
    private final MutableLiveData<ClientListUiState> uiState;

    private List<ClientWithStats> cachedClients = new ArrayList<>();
    private String currentSearchQuery = "";

    /**
     * Default constructor for Android runtime.
     */
    public ClientListViewModel() {
        this(new ClientRepositoryImpl());
    }

    /**
     * Dependency injection constructor for unit testing.
     *
     * @param clientRepository Repository managing client persistence and stats.
     */
    public ClientListViewModel(@NonNull ClientRepository clientRepository) {
        this.clientRepository = Objects.requireNonNull(clientRepository, "clientRepository cannot be null");
        this.uiState = new MutableLiveData<>(ClientListUiState.initial());
    }

    /**
     * LiveData stream exposing immutable UI state.
     */
    @NonNull
    public LiveData<ClientListUiState> getUiState() {
        return uiState;
    }

    /**
     * Returns the current search query string.
     */
    @NonNull
    public String getCurrentSearchQuery() {
        return currentSearchQuery;
    }

    /**
     * Loads clients and associated trip statistics from repository (CLI-06).
     * Automatically applies any existing search query filter.
     */
    public void loadClients() {
        ClientListUiState currentState = uiState.getValue();
        if (currentState != null && !currentState.getClients().isEmpty()) {
            updateState(ClientListUiState.loadingWithExisting(
                    currentState.getClients(),
                    currentState.getFilteredClients(),
                    currentSearchQuery));
        } else {
            updateState(ClientListUiState.loading());
        }

        Task<List<ClientWithStats>> task = clientRepository.getClientsWithStats();
        if (task == null) {
            updateState(ClientListUiState.error("Failed to load clients: repository task is null."));
            return;
        }

        task.addOnSuccessListener(clientsWithStats -> {
            List<ClientWithStats> sortedList = new ArrayList<>();
            if (clientsWithStats != null) {
                sortedList.addAll(clientsWithStats);
            }

            // Ensure ascending sort by fullName (CLI-06)
            Collections.sort(sortedList, (a, b) -> {
                String nameA = (a != null && a.getClient() != null && a.getClient().getFullName() != null)
                        ? a.getClient().getFullName() : "";
                String nameB = (b != null && b.getClient() != null && b.getClient().getFullName() != null)
                        ? b.getClient().getFullName() : "";
                return nameA.compareToIgnoreCase(nameB);
            });

            cachedClients = sortedList;
            List<ClientWithStats> filtered = filterClientsWithStats(cachedClients, currentSearchQuery);
            updateState(ClientListUiState.success(cachedClients, filtered, currentSearchQuery));
        }).addOnFailureListener(e -> {
            String errorMsg = e != null && e.getMessage() != null
                    ? e.getMessage()
                    : "Failed to load clients.";
            updateState(ClientListUiState.errorWithExisting(errorMsg, cachedClients,
                    filterClientsWithStats(cachedClients, currentSearchQuery), currentSearchQuery));
        });
    }

    /**
     * Updates the search filter in real-time as the user types (CLI-07, T-06).
     * Filters by substring in client full name or phone number.
     *
     * @param query Search string entered by the user.
     */
    public void setSearchQuery(@Nullable String query) {
        this.currentSearchQuery = query != null ? query : "";
        List<ClientWithStats> filtered = filterClientsWithStats(cachedClients, currentSearchQuery);
        updateState(ClientListUiState.success(cachedClients, filtered, currentSearchQuery));
    }

    /**
     * Pure filtering logic matching substring in full name (case-insensitive)
     * or phone number (ignoring spaces/formatting) per CLI-07 and T-06.
     *
     * @param clients Source list of ClientWithStats.
     * @param query Search query string.
     * @return Filtered list of matching ClientWithStats.
     */
    @NonNull
    public static List<ClientWithStats> filterClientsWithStats(
            @Nullable List<ClientWithStats> clients,
            @Nullable String query) {
        if (clients == null) {
            return new ArrayList<>();
        }
        if (query == null || query.trim().isEmpty()) {
            return new ArrayList<>(clients);
        }

        String trimmedQuery = query.trim();
        String lowerQuery = trimmedQuery.toLowerCase(Locale.ROOT);
        String sanitizedQueryPhone = sanitizePhone(trimmedQuery);

        List<ClientWithStats> result = new ArrayList<>();
        for (ClientWithStats cws : clients) {
            if (cws == null || cws.getClient() == null) {
                continue;
            }
            Client client = cws.getClient();

            boolean matchName = client.getFullName() != null &&
                    client.getFullName().toLowerCase(Locale.ROOT).contains(lowerQuery);

            boolean matchPhone = false;
            if (!sanitizedQueryPhone.isEmpty() && client.getPhone() != null) {
                String clientPhoneSanitized = sanitizePhone(client.getPhone());
                matchPhone = clientPhoneSanitized.contains(sanitizedQueryPhone);
            }

            if (matchName || matchPhone) {
                result.add(cws);
            }
        }
        return result;
    }

    /**
     * Strips non-digit and non-plus characters to normalize phone comparisons.
     */
    private static String sanitizePhone(@Nullable String phone) {
        if (phone == null) {
            return "";
        }
        return phone.replaceAll("[^0-9+]", "");
    }

    private void updateState(ClientListUiState state) {
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                uiState.setValue(state);
            } else {
                uiState.postValue(state);
            }
        } catch (RuntimeException e) {
            // JVM unit tests where Looper is not mocked
            uiState.setValue(state);
        }
    }
}
