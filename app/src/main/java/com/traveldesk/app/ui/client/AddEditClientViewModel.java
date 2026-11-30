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
import com.traveldesk.app.data.repository.ClientValidator;
import com.traveldesk.app.domain.model.Client;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * ViewModel managing client creation and updating, input validation,
 * and state management (CLI-01, CLI-02, CLI-03, CLI-04).
 */
public class AddEditClientViewModel extends ViewModel {

    private final ClientRepository clientRepository;
    private final MutableLiveData<AddEditClientUiState> uiState;

    private String clientId;
    private Client existingClient;
    private String lastSavedClientId;
    private String lastSavedClientName;

    /**
     * Default constructor for Android runtime.
     */
    public AddEditClientViewModel() {
        this(new ClientRepositoryImpl());
    }

    /**
     * Dependency injection constructor for unit testing.
     *
     * @param clientRepository Repository managing client persistence.
     */
    public AddEditClientViewModel(@NonNull ClientRepository clientRepository) {
        this.clientRepository = Objects.requireNonNull(clientRepository, "clientRepository cannot be null");
        this.uiState = new MutableLiveData<>(AddEditClientUiState.initial(false));
    }

    /**
     * LiveData stream observing Add/Edit UI state.
     */
    @NonNull
    public LiveData<AddEditClientUiState> getUiState() {
        return uiState;
    }

    /**
     * Returns true if currently operating in edit mode.
     */
    public boolean isEditMode() {
        return clientId != null && !clientId.trim().isEmpty();
    }

    @Nullable
    public String getClientId() {
        return clientId;
    }

    @Nullable
    public Client getExistingClient() {
        return existingClient;
    }

    @Nullable
    public String getLastSavedClientId() {
        return lastSavedClientId;
    }

    @Nullable
    public String getLastSavedClientName() {
        return lastSavedClientName;
    }

    /**
     * Initializes the ViewModel with an optional client ID.
     * If clientId is provided, loads the existing client for editing (CLI-04).
     *
     * @param id Document ID of existing client, or null/empty for new client.
     */
    public void init(@Nullable String id) {
        if (id != null && !id.trim().isEmpty()) {
            this.clientId = id.trim();
            updateState(AddEditClientUiState.loading(true, existingClient));

            Task<Client> task = clientRepository.getClientById(this.clientId);
            if (task == null) {
                updateState(AddEditClientUiState.error("Failed to load client: task is null.", true, null));
                return;
            }

            task.addOnSuccessListener(client -> {
                if (client != null) {
                    this.existingClient = client;
                    updateState(AddEditClientUiState.loaded(client));
                } else {
                    updateState(AddEditClientUiState.error("Client not found.", true, null));
                }
            }).addOnFailureListener(e -> {
                String errorMsg = e != null && e.getMessage() != null
                        ? e.getMessage()
                        : "Failed to load client.";
                updateState(AddEditClientUiState.error(errorMsg, true, null));
            });
        } else {
            this.clientId = null;
            this.existingClient = null;
            updateState(AddEditClientUiState.initial(false));
        }
    }

    /**
     * Validates input fields and saves or updates the client document.
     * Enforces CLI-01, CLI-02, CLI-03, and CLI-04 rules.
     *
     * @param fullName Full name of client (required).
     * @param phone Phone number (required).
     * @param email Optional email address.
     * @param city Optional city name.
     * @param passportNumber Optional passport number.
     * @param tastes Selected travel taste tags.
     */
    public void saveClient(
            @Nullable String fullName,
            @Nullable String phone,
            @Nullable String email,
            @Nullable String city,
            @Nullable String passportNumber,
            @Nullable List<String> tastes) {

        Client client = existingClient != null ? existingClient : new Client();
        if (isEditMode()) {
            client.setId(clientId);
        }

        client.setFullName(fullName != null ? fullName.trim() : null);
        client.setPhone(phone != null ? phone.trim() : null);
        client.setEmail(email != null && !email.trim().isEmpty() ? email.trim() : null);
        client.setCity(city != null && !city.trim().isEmpty() ? city.trim() : null);
        client.setPassportNumber(passportNumber != null && !passportNumber.trim().isEmpty() ? passportNumber.trim() : null);
        client.setTastes(tastes != null ? new ArrayList<>(tastes) : new ArrayList<>());

        // Validation against ClientValidator (CLI-01, CLI-02, CLI-03)
        String validationError = ClientValidator.validateClient(client);
        if (validationError != null) {
            updateState(AddEditClientUiState.error(validationError, isEditMode(), existingClient));
            return;
        }

        updateState(AddEditClientUiState.loading(isEditMode(), existingClient));

        if (isEditMode()) {
            Task<Void> updateTask = clientRepository.updateClient(client);
            if (updateTask == null) {
                updateState(AddEditClientUiState.error("Failed to update client: task is null.", true, existingClient));
                return;
            }
            updateTask.addOnSuccessListener(unused -> {
                        lastSavedClientId = client.getId();
                        lastSavedClientName = client.getFullName();
                        updateState(AddEditClientUiState.saved());
                    })
                    .addOnFailureListener(e -> {
                        String msg = e != null && e.getMessage() != null ? e.getMessage() : "Failed to update client.";
                        updateState(AddEditClientUiState.error(msg, true, existingClient));
                    });
        } else {
            Task<String> saveTask = clientRepository.saveClient(client);
            if (saveTask == null) {
                updateState(AddEditClientUiState.error("Failed to save client: task is null.", false, null));
                return;
            }
            saveTask.addOnSuccessListener(newId -> {
                        lastSavedClientId = newId;
                        lastSavedClientName = client.getFullName();
                        updateState(AddEditClientUiState.saved());
                    })
                    .addOnFailureListener(e -> {
                        String msg = e != null && e.getMessage() != null ? e.getMessage() : "Failed to save client.";
                        updateState(AddEditClientUiState.error(msg, false, null));
                    });
        }
    }

    private void updateState(AddEditClientUiState state) {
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
