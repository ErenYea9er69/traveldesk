package com.traveldesk.app.ui.ai;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.ai.AIAssistantService;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.domain.model.AIQueryRequest;
import com.traveldesk.app.domain.model.AISuggestion;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Trip;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeoutException;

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
 * Unit test suite for AIAssistantViewModel and AIAssistantUiState.
 * Covers Section 4.5 (AI-01 to AI-10), Section 10, and Acceptance Criteria T-07, T-08, T-09, T-10.
 */
public class AIAssistantViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Mock
    private ClientRepository mockClientRepository;

    @Mock
    private TripRepository mockTripRepository;

    @Mock
    private AIAssistantService mockAiAssistantService;

    private AIAssistantViewModel viewModel;

    private static final String CLIENT_ID = "client_salma";

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        viewModel = new AIAssistantViewModel(mockClientRepository, mockTripRepository, mockAiAssistantService);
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

    private Client createSampleClient() {
        Client client = new Client();
        client.setId(CLIENT_ID);
        client.setAgentId("agent_1");
        client.setFullName("Salma Ben Ali");
        client.setPhone("+216 98 123 456");
        client.setTastes(Arrays.asList("Beach", "Culture", "Relaxation"));
        return client;
    }

    private List<Trip> createSampleTrips() {
        List<Trip> trips = new ArrayList<>();
        Trip t1 = new Trip();
        t1.setId("trip_1");
        t1.setCity("Istanbul");
        t1.setCountry("Turkey");
        trips.add(t1);

        Trip t2 = new Trip();
        t2.setId("trip_2");
        t2.setCity("Lisbon");
        t2.setCountry("Portugal");
        trips.add(t2);
        return trips;
    }

    private List<AISuggestion> createSampleSuggestions() {
        List<AISuggestion> list = new ArrayList<>();
        list.add(new AISuggestion("sug_1", "agent_1", CLIENT_ID, new BigDecimal("4000"), "winter", 7, 2,
                "Morocco", "Marrakech", "Riads and souks suit her taste.", new BigDecimal("2900.000"), null, new Date()));
        list.add(new AISuggestion("sug_2", "agent_1", CLIENT_ID, new BigDecimal("4000"), "winter", 7, 2,
                "Italy", "Rome", "Museums and mild winter weather.", new BigDecimal("3600.000"), null, new Date()));
        list.add(new AISuggestion("sug_3", "agent_1", CLIENT_ID, new BigDecimal("4000"), "winter", 7, 2,
                "Oman", "Muscat", "Calm beaches and warm winter sun.", new BigDecimal("3900.000"), null, new Date()));
        return list;
    }

    // =========================================================================
    // 1. Client Context Loading (AI-09, T-09)
    // =========================================================================

    @Test
    public void loadClientContext_success_loadsClientPastDestinationsAndSavedSuggestions() {
        Client client = createSampleClient();
        List<Trip> trips = createSampleTrips();
        List<AISuggestion> savedSuggestions = Collections.singletonList(
                new AISuggestion("saved_old_1", "agent_1", CLIENT_ID, new BigDecimal("3000"), "summer", 7, 2,
                        "Spain", "Barcelona", "Beaches", new BigDecimal("2800"), null, new Date())
        );

        Task<Client> clientTask = createSuccessfulTask(client);
        Task<List<Trip>> tripsTask = createSuccessfulTask(trips);
        Task<List<AISuggestion>> suggestionsTask = createSuccessfulTask(savedSuggestions);

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(clientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(tripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(suggestionsTask);

        viewModel.loadClientContext(CLIENT_ID);

        AIAssistantUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isLoading());
        assertNull(state.getErrorMessage());
        assertNotNull(state.getClient());
        assertEquals("Salma Ben Ali", state.getClient().getFullName());

        // Verify past destinations contains Istanbul and Lisbon (AI-09, T-09)
        assertEquals(2, state.getPastDestinations().size());
        assertTrue(state.getPastDestinations().contains("Istanbul"));
        assertTrue(state.getPastDestinations().contains("Lisbon"));

        // Verify saved suggestion key is tracked
        assertTrue(state.getSavedSuggestionKeys().contains("saved_old_1"));
        assertTrue(state.getSavedSuggestionKeys().contains("Barcelona_Spain"));
    }

    @Test
    public void loadClientContext_nullOrEmptyId_setsError() {
        viewModel.loadClientContext(null);
        AIAssistantUiState s1 = viewModel.getUiState().getValue();
        assertNotNull(s1);
        assertEquals("Client profile not found.", s1.getErrorMessage());

        viewModel.loadClientContext("   ");
        AIAssistantUiState s2 = viewModel.getUiState().getValue();
        assertNotNull(s2);
        assertEquals("Client profile not found.", s2.getErrorMessage());
    }

    @Test
    public void loadClientContext_clientNotFound_setsError() {
        Task<Client> nullClientTask = createSuccessfulTask(null);
        when(mockClientRepository.getClientById("missing_id")).thenReturn(nullClientTask);

        viewModel.loadClientContext("missing_id");

        AIAssistantUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("Client profile not found.", state.getErrorMessage());
        assertNull(state.getClient());
    }

    // =========================================================================
    // 2. Steppers & Parameter Controls
    // =========================================================================

    @Test
    public void steppers_adjustDurationAndTravelersWithinBounds() {
        // Duration bounds: 1 to 30
        viewModel.setDurationDays(29);
        assertEquals(29, viewModel.getUiState().getValue().getDurationDays());

        viewModel.incrementDays();
        assertEquals(30, viewModel.getUiState().getValue().getDurationDays());

        viewModel.incrementDays(); // Cannot exceed 30
        assertEquals(30, viewModel.getUiState().getValue().getDurationDays());

        viewModel.setDurationDays(2);
        viewModel.decrementDays();
        assertEquals(1, viewModel.getUiState().getValue().getDurationDays());

        viewModel.decrementDays(); // Cannot drop below 1
        assertEquals(1, viewModel.getUiState().getValue().getDurationDays());

        // Travelers bounds: 1 to 10
        viewModel.setTravelers(9);
        assertEquals(9, viewModel.getUiState().getValue().getTravelers());

        viewModel.incrementTravelers();
        assertEquals(10, viewModel.getUiState().getValue().getTravelers());

        viewModel.incrementTravelers(); // Cannot exceed 10
        assertEquals(10, viewModel.getUiState().getValue().getTravelers());

        viewModel.setTravelers(2);
        viewModel.decrementTravelers();
        assertEquals(1, viewModel.getUiState().getValue().getTravelers());

        viewModel.decrementTravelers(); // Cannot drop below 1
        assertEquals(1, viewModel.getUiState().getValue().getTravelers());
    }

    // =========================================================================
    // 3. AI Query Execution, Validation, and Timeout (AI-01..AI-10, T-07, T-08)
    // =========================================================================

    @Test
    public void generateDestinations_validParams_dispatchesQueryAndPopulatesSuggestions() {
        Client client = createSampleClient();
        Task<Client> clientTask = createSuccessfulTask(client);
        Task<List<Trip>> tripsTask = createSuccessfulTask(Collections.emptyList());
        Task<List<AISuggestion>> emptySavedTask = createSuccessfulTask(Collections.emptyList());

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(clientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(tripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(emptySavedTask);

        viewModel.loadClientContext(CLIENT_ID);

        viewModel.setBudget("4000");
        viewModel.setSeason("winter");
        viewModel.setDurationDays(7);
        viewModel.setTravelers(2);

        List<AISuggestion> mockSuggestions = createSampleSuggestions();
        Task<List<AISuggestion>> aiTask = createSuccessfulTask(mockSuggestions);
        when(mockAiAssistantService.generateDestinations(any())).thenReturn(aiTask);

        viewModel.generateDestinations();

        // Verify request payload
        ArgumentCaptor<AIQueryRequest> captor = ArgumentCaptor.forClass(AIQueryRequest.class);
        verify(mockAiAssistantService).generateDestinations(captor.capture());
        AIQueryRequest request = captor.getValue();

        assertEquals(CLIENT_ID, request.getClientId());
        assertEquals(new BigDecimal("4000"), request.getBudget());
        assertEquals("winter", request.getSeason());
        assertEquals(7, request.getDurationDays());
        assertEquals(2, request.getTravelers());
        assertEquals(Arrays.asList("Beach", "Culture", "Relaxation"), request.getTastes());

        // Verify state results
        AIAssistantUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isQueryingAi());
        assertNull(state.getErrorMessage());
        assertEquals(3, state.getSuggestions().size());
        assertEquals("Marrakech", state.getSuggestions().get(0).getCity());
        assertEquals("Rome", state.getSuggestions().get(1).getCity());
        assertEquals("Muscat", state.getSuggestions().get(2).getCity());
    }

    @Test
    public void generateDestinations_invalidBudget_refusesWithError() {
        Client client = createSampleClient();
        Task<Client> clientTask = createSuccessfulTask(client);
        Task<List<Trip>> tripsTask = createSuccessfulTask(Collections.emptyList());
        Task<List<AISuggestion>> emptySavedTask = createSuccessfulTask(Collections.emptyList());

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(clientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(tripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(emptySavedTask);

        viewModel.loadClientContext(CLIENT_ID);

        viewModel.setBudget("0");
        viewModel.generateDestinations();
        AIAssistantUiState s1 = viewModel.getUiState().getValue();
        assertNotNull(s1);
        assertEquals("Budget must be greater than 0 TND.", s1.getErrorMessage());

        viewModel.setBudget("-500");
        viewModel.generateDestinations();
        AIAssistantUiState s2 = viewModel.getUiState().getValue();
        assertNotNull(s2);
        assertEquals("Budget must be greater than 0 TND.", s2.getErrorMessage());

        verify(mockAiAssistantService, never()).generateDestinations(any());
    }

    @Test
    public void generateDestinations_missingSeason_refusesWithError() {
        Client client = createSampleClient();
        Task<Client> clientTask = createSuccessfulTask(client);
        Task<List<Trip>> tripsTask = createSuccessfulTask(Collections.emptyList());
        Task<List<AISuggestion>> emptySavedTask = createSuccessfulTask(Collections.emptyList());

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(clientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(tripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(emptySavedTask);

        viewModel.loadClientContext(CLIENT_ID);

        viewModel.setSeason("monsoon"); // invalid season
        viewModel.generateDestinations();

        AIAssistantUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("Please select a season.", state.getErrorMessage());
        verify(mockAiAssistantService, never()).generateDestinations(any());
    }

    @Test
    public void generateDestinations_timeoutException_setsTimedOutState() {
        Client client = createSampleClient();
        Task<Client> clientTask = createSuccessfulTask(client);
        Task<List<Trip>> tripsTask = createSuccessfulTask(Collections.emptyList());
        Task<List<AISuggestion>> emptySavedTask = createSuccessfulTask(Collections.emptyList());

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(clientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(tripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(emptySavedTask);

        viewModel.loadClientContext(CLIENT_ID);

        // Simulate 30s timeout (AI-07, T-08)
        Task<List<AISuggestion>> timeoutTask = createFailedTask(new TimeoutException("Gemini generation timed out"));
        when(mockAiAssistantService.generateDestinations(any())).thenReturn(timeoutTask);

        viewModel.generateDestinations();

        AIAssistantUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isQueryingAi());
        assertTrue(state.isTimedOut());
        assertTrue(state.getErrorMessage().contains("timed out after 30 seconds"));
    }

    @Test
    public void cancelAiQuery_resetsQueryingState() {
        viewModel.cancelAiQuery();
        AIAssistantUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isQueryingAi());
    }

    // =========================================================================
    // 4. Suggestion Persistence (AI-06)
    // =========================================================================

    @Test
    public void saveSuggestion_success_updatesSavedKeysAndSetsSuccessMessage() {
        AISuggestion suggestion = new AISuggestion("temp_sug_1", "agent_1", CLIENT_ID, new BigDecimal("4000"),
                "winter", 7, 2, "Morocco", "Marrakech", "Riads and souks", new BigDecimal("2900.000"), null, new Date());

        Task<String> saveTask = createSuccessfulTask("firestore_doc_rak_999");
        when(mockAiAssistantService.saveSuggestion(suggestion)).thenReturn(saveTask);

        viewModel.saveSuggestion(suggestion);

        AIAssistantUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("Destination idea saved.", state.getSuccessMessage());
        assertTrue(state.isSuggestionSaved(suggestion));
        assertTrue(state.getSavedSuggestionKeys().contains("firestore_doc_rak_999"));
        assertTrue(state.getSavedSuggestionKeys().contains("Marrakech_Morocco"));
    }
}
