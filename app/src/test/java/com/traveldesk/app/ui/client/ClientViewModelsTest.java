package com.traveldesk.app.ui.client;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.ClientValidator;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.ClientWithStats;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for ClientListViewModel, AddEditClientViewModel, and ClientAdapter helpers
 * (CLI-01 through CLI-07, T-06).
 */
public class ClientViewModelsTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Mock
    private ClientRepository mockClientRepository;

    private ClientListViewModel listViewModel;
    private AddEditClientViewModel addEditViewModel;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        listViewModel = new ClientListViewModel(mockClientRepository);
        addEditViewModel = new AddEditClientViewModel(mockClientRepository);
    }

    private static <T> Task<T> createSuccessfulTask(T result) {
        @SuppressWarnings("unchecked")
        Task<T> task = mock(Task.class);
        when(task.addOnSuccessListener(any())).thenAnswer(invocation -> {
            OnSuccessListener<T> listener = invocation.getArgument(0);
            listener.onSuccess(result);
            return task;
        });
        when(task.addOnFailureListener(any())).thenReturn(task);
        return task;
    }

    private static <T> Task<T> createFailedTask(Exception exception) {
        @SuppressWarnings("unchecked")
        Task<T> task = mock(Task.class);
        when(task.addOnSuccessListener(any())).thenReturn(task);
        when(task.addOnFailureListener(any())).thenAnswer(invocation -> {
            OnFailureListener listener = invocation.getArgument(0);
            listener.onFailure(exception);
            return task;
        });
        return task;
    }

    // =========================================================================
    // ClientListViewModel Tests (CLI-06, CLI-07, T-06)
    // =========================================================================

    @Test
    public void clientList_loadClients_sortsByNameAscending() {
        Client c1 = new Client("1", "agent1", "Salma Ben Ali", "98456123", "salma@mail.tn", "Tunis", "TN123456", Arrays.asList("beach", "culture"), null, null);
        Client c2 = new Client("2", "agent1", "Amel Mansour", "22334455", "amel@mail.tn", "Sfax", "TN654321", Collections.singletonList("shopping"), null, null);
        Client c3 = new Client("3", "agent1", "Mohamed Trabelsi", "50445566", "med@mail.tn", "Nabeul", "TN987654", Arrays.asList("nature"), null, null);

        List<ClientWithStats> data = Arrays.asList(
                new ClientWithStats(c1, 2),
                new ClientWithStats(c2, 1),
                new ClientWithStats(c3, 3)
        );

        Task<List<ClientWithStats>> task = createSuccessfulTask(data);
        when(mockClientRepository.getClientsWithStats()).thenReturn(task);

        listViewModel.loadClients();

        ClientListUiState state = listViewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isLoading());
        assertNull(state.getErrorMessage());
        assertEquals(3, state.getClientCount());

        // Verify sorted by name ascending: Amel Mansour, Mohamed Trabelsi, Salma Ben Ali
        assertEquals("Amel Mansour", state.getClients().get(0).getClient().getFullName());
        assertEquals(1, state.getClients().get(0).getTripCount());

        assertEquals("Mohamed Trabelsi", state.getClients().get(1).getClient().getFullName());
        assertEquals(3, state.getClients().get(1).getTripCount());

        assertEquals("Salma Ben Ali", state.getClients().get(2).getClient().getFullName());
        assertEquals(2, state.getClients().get(2).getTripCount());

        assertEquals(3, state.getFilteredCount());
    }

    @Test
    public void clientList_loadClients_empty_showsEmptyList() {
        Task<List<ClientWithStats>> task = createSuccessfulTask(Collections.emptyList());
        when(mockClientRepository.getClientsWithStats()).thenReturn(task);

        listViewModel.loadClients();

        ClientListUiState state = listViewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isLoading());
        assertEquals(0, state.getClientCount());
        assertTrue(state.isEmpty());
    }

    @Test
    public void clientList_loadClients_failure_emitsErrorMessage() {
        Task<List<ClientWithStats>> task = createFailedTask(new RuntimeException("Firestore error"));
        when(mockClientRepository.getClientsWithStats()).thenReturn(task);

        listViewModel.loadClients();

        ClientListUiState state = listViewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isLoading());
        assertEquals("Firestore error", state.getErrorMessage());
    }

    @Test
    public void clientList_realtimeSearch_filtersByNameSubstring() {
        Client c1 = new Client("1", "agent1", "Salma Ben Ali", "98456123", "salma@mail.tn", "Tunis", "TN123456", null, null, null);
        Client c2 = new Client("2", "agent1", "Amel Mansour", "22334455", "amel@mail.tn", "Sfax", "TN654321", null, null, null);
        Client c3 = new Client("3", "agent1", "Mohamed Trabelsi", "50445566", "med@mail.tn", "Nabeul", "TN987654", null, null, null);

        List<ClientWithStats> data = Arrays.asList(
                new ClientWithStats(c1, 2),
                new ClientWithStats(c2, 1),
                new ClientWithStats(c3, 3)
        );

        Task<List<ClientWithStats>> task = createSuccessfulTask(data);
        when(mockClientRepository.getClientsWithStats()).thenReturn(task);
        listViewModel.loadClients();

        // Search for "salma" (case-insensitive)
        listViewModel.setSearchQuery("salma");
        ClientListUiState state = listViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(3, state.getClientCount());
        assertEquals(1, state.getFilteredCount());
        assertEquals("Salma Ben Ali", state.getFilteredClients().get(0).getClient().getFullName());

        // Search for partial name "ben"
        listViewModel.setSearchQuery("ben");
        state = listViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(1, state.getFilteredCount());
        assertEquals("Salma Ben Ali", state.getFilteredClients().get(0).getClient().getFullName());
    }

    @Test
    public void clientList_realtimeSearch_filtersByPhoneSubstringAndFormatting() {
        Client c1 = new Client("1", "agent1", "Salma Ben Ali", "98456123", "salma@mail.tn", "Tunis", "TN123456", null, null, null);
        Client c2 = new Client("2", "agent1", "Amel Mansour", "+21622334455", "amel@mail.tn", "Sfax", "TN654321", null, null, null);

        List<ClientWithStats> data = Arrays.asList(
                new ClientWithStats(c1, 2),
                new ClientWithStats(c2, 1)
        );

        Task<List<ClientWithStats>> task = createSuccessfulTask(data);
        when(mockClientRepository.getClientsWithStats()).thenReturn(task);
        listViewModel.loadClients();

        // Search by unformatted phone substring "4561"
        listViewModel.setSearchQuery("4561");
        ClientListUiState state = listViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(1, state.getFilteredCount());
        assertEquals("Salma Ben Ali", state.getFilteredClients().get(0).getClient().getFullName());

        // Search with space formatting "9845 61"
        listViewModel.setSearchQuery("9845 61");
        state = listViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(1, state.getFilteredCount());
        assertEquals("Salma Ben Ali", state.getFilteredClients().get(0).getClient().getFullName());

        // Search international prefix "+216"
        listViewModel.setSearchQuery("+216");
        state = listViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(1, state.getFilteredCount());
        assertEquals("Amel Mansour", state.getFilteredClients().get(0).getClient().getFullName());

        // Reset query restores all
        listViewModel.setSearchQuery("");
        state = listViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(2, state.getFilteredCount());
    }

    // =========================================================================
    // AddEditClientViewModel Tests (CLI-01, CLI-02, CLI-03, CLI-04)
    // =========================================================================

    @Test
    public void addEdit_init_createMode() {
        addEditViewModel.init(null);
        assertFalse(addEditViewModel.isEditMode());
        assertNull(addEditViewModel.getClientId());

        AddEditClientUiState state = addEditViewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isEditMode());
        assertNull(state.getLoadedClient());
        assertFalse(state.isLoading());
    }

    @Test
    public void addEdit_init_editMode_loadsClient() {
        Client client = new Client("client-42", "agent-1", "Salma Ben Ali", "98456123", "salma@mail.tn", "Tunis", "TN123456", Arrays.asList("beach", "culture"), null, null);
        Task<Client> task = createSuccessfulTask(client);
        when(mockClientRepository.getClientById("client-42")).thenReturn(task);

        addEditViewModel.init("client-42");

        assertTrue(addEditViewModel.isEditMode());
        assertEquals("client-42", addEditViewModel.getClientId());

        AddEditClientUiState state = addEditViewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isEditMode());
        assertNotNull(state.getLoadedClient());
        assertEquals("Salma Ben Ali", state.getLoadedClient().getFullName());
    }

    @Test
    public void addEdit_saveClient_createMode_validatesRequiredFields() {
        addEditViewModel.init(null);

        // Missing full name
        addEditViewModel.saveClient("", "98456123", null, null, null, null);
        AddEditClientUiState state = addEditViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(ClientValidator.ERROR_NAME_REQUIRED, state.getErrorMessage());
        assertFalse(state.isSaved());
        verify(mockClientRepository, never()).saveClient(any());

        // Missing phone
        addEditViewModel.saveClient("Salma Ben Ali", "", null, null, null, null);
        state = addEditViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(ClientValidator.ERROR_PHONE_REQUIRED, state.getErrorMessage());
        verify(mockClientRepository, never()).saveClient(any());

        // Invalid phone format (not 8 digits, not international)
        addEditViewModel.saveClient("Salma Ben Ali", "12345", null, null, null, null);
        state = addEditViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(ClientValidator.ERROR_PHONE_INVALID, state.getErrorMessage());
        verify(mockClientRepository, never()).saveClient(any());

        // Invalid email format
        addEditViewModel.saveClient("Salma Ben Ali", "98456123", "invalid-email", null, null, null);
        state = addEditViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(ClientValidator.ERROR_EMAIL_INVALID, state.getErrorMessage());
        verify(mockClientRepository, never()).saveClient(any());

        // Invalid passport format (< 6 chars)
        addEditViewModel.saveClient("Salma Ben Ali", "98456123", null, null, "1234", null);
        state = addEditViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(ClientValidator.ERROR_PASSPORT_INVALID, state.getErrorMessage());
        verify(mockClientRepository, never()).saveClient(any());

        // Invalid tastes
        addEditViewModel.saveClient("Salma Ben Ali", "98456123", null, null, null, Collections.singletonList("extreme_sports"));
        state = addEditViewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(ClientValidator.ERROR_TASTES_INVALID, state.getErrorMessage());
        verify(mockClientRepository, never()).saveClient(any());
    }

    @Test
    public void addEdit_saveClient_createMode_success() {
        addEditViewModel.init(null);

        Task<String> saveTask = createSuccessfulTask("new-client-id");
        when(mockClientRepository.saveClient(any())).thenReturn(saveTask);

        addEditViewModel.saveClient(
                "Salma Ben Ali",
                "98456123",
                "salma@mail.tn",
                "Tunis",
                "TN4825789",
                Arrays.asList("beach", "culture", "relaxation")
        );

        ArgumentCaptor<Client> clientCaptor = ArgumentCaptor.forClass(Client.class);
        verify(mockClientRepository).saveClient(clientCaptor.capture());

        Client saved = clientCaptor.getValue();
        assertEquals("Salma Ben Ali", saved.getFullName());
        assertEquals("98456123", saved.getPhone());
        assertEquals("salma@mail.tn", saved.getEmail());
        assertEquals("Tunis", saved.getCity());
        assertEquals("TN4825789", saved.getPassportNumber());
        assertEquals(3, saved.getTastes().size());
        assertTrue(saved.getTastes().contains("beach"));
        assertTrue(saved.getTastes().contains("culture"));
        assertTrue(saved.getTastes().contains("relaxation"));

        AddEditClientUiState state = addEditViewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isSaved());
        assertNull(state.getErrorMessage());
    }

    @Test
    public void addEdit_saveClient_editMode_success() {
        Client existing = new Client("client-123", "agent-1", "Salma", "98456123", null, null, null, null, null, null);
        Task<Client> getTask = createSuccessfulTask(existing);
        when(mockClientRepository.getClientById("client-123")).thenReturn(getTask);

        Task<Void> updateTask = createSuccessfulTask(null);
        when(mockClientRepository.updateClient(any())).thenReturn(updateTask);

        addEditViewModel.init("client-123");

        addEditViewModel.saveClient(
                "Salma Ben Ali",
                "+21698456123",
                "salma.benali@mail.tn",
                "Tunis",
                "TN4825789",
                Arrays.asList("beach", "nature")
        );

        ArgumentCaptor<Client> clientCaptor = ArgumentCaptor.forClass(Client.class);
        verify(mockClientRepository).updateClient(clientCaptor.capture());

        Client updated = clientCaptor.getValue();
        assertEquals("client-123", updated.getId());
        assertEquals("Salma Ben Ali", updated.getFullName());
        assertEquals("+21698456123", updated.getPhone());
        assertEquals("salma.benali@mail.tn", updated.getEmail());

        AddEditClientUiState state = addEditViewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isSaved());
    }

    @Test
    public void addEdit_saveClient_repositoryFailure_emitsError() {
        addEditViewModel.init(null);
        Task<String> failTask = createFailedTask(new RuntimeException("Network timeout"));
        when(mockClientRepository.saveClient(any())).thenReturn(failTask);

        addEditViewModel.saveClient("Salma Ben Ali", "98456123", null, null, null, null);

        AddEditClientUiState state = addEditViewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isSaved());
        assertEquals("Network timeout", state.getErrorMessage());
    }

    // =========================================================================
    // ClientAdapter Initials Helper Tests
    // =========================================================================

    @Test
    public void clientAdapter_getInitials_formatsProperly() {
        assertEquals("SB", ClientAdapter.ClientViewHolder.getInitials("Salma Ben Ali"));
        assertEquals("AM", ClientAdapter.ClientViewHolder.getInitials("Amel Mansour"));
        assertEquals("HJ", ClientAdapter.ClientViewHolder.getInitials("Hichem Jlassi"));
        assertEquals("MT", ClientAdapter.ClientViewHolder.getInitials("Mohamed Trabelsi"));
        assertEquals("IG", ClientAdapter.ClientViewHolder.getInitials("Ines Gharbi"));
        assertEquals("KJ", ClientAdapter.ClientViewHolder.getInitials("Karim Jebali"));
        assertEquals("SA", ClientAdapter.ClientViewHolder.getInitials("Sam"));
        assertEquals("S", ClientAdapter.ClientViewHolder.getInitials("S"));
        assertEquals("?", ClientAdapter.ClientViewHolder.getInitials(""));
        assertEquals("?", ClientAdapter.ClientViewHolder.getInitials(null));
    }
}
