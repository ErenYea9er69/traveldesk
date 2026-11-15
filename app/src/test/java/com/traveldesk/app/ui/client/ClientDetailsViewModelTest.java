package com.traveldesk.app.ui.client;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.ai.AIAssistantService;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.PaymentRepository;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.domain.model.AISuggestion;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.PaymentMethod;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;
import com.traveldesk.app.domain.model.TripWithDetails;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Comprehensive unit tests for ClientDetailsViewModel and ClientDetailsUiState
 * (CLI-05, CLI-08, CLI-09, BR-08, T-11).
 */
public class ClientDetailsViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Mock
    private ClientRepository mockClientRepository;

    @Mock
    private TripRepository mockTripRepository;

    @Mock
    private PaymentRepository mockPaymentRepository;

    @Mock
    private AIAssistantService mockAiAssistantService;

    private ClientDetailsViewModel viewModel;

    private static final String CLIENT_ID = "client_salma";
    private static final long ONE_DAY_MS = 24L * 60 * 60 * 1000L;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        viewModel = new ClientDetailsViewModel(
                mockClientRepository,
                mockTripRepository,
                mockPaymentRepository,
                mockAiAssistantService);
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
        return new Client(
                CLIENT_ID,
                "agent1",
                "Salma Ben Ali",
                "98456123",
                "salma.benali@mail.tn",
                "Tunis",
                "TN123456789",
                Arrays.asList("beach", "culture", "relaxation"),
                new Date(),
                new Date()
        );
    }

    private List<Trip> createSampleTrips() {
        Date now = new Date();
        // Trip 1 departs in 5 days (Late per BR-05: departure <= now + 15 days and balance > 0)
        Date dep1 = new Date(now.getTime() + 5L * ONE_DAY_MS);
        Date ret1 = new Date(now.getTime() + 12L * ONE_DAY_MS);
        Trip t1 = new Trip("trip1", "agent1", CLIENT_ID, "Turkey", "Istanbul",
                dep1, ret1, new BigDecimal("3000.000"), new BigDecimal("1000.000"),
                TripStatus.CONFIRMED, null, now);

        // Trip 2 departs in 30 days (Not late)
        Date dep2 = new Date(now.getTime() + 30L * ONE_DAY_MS);
        Date ret2 = new Date(now.getTime() + 37L * ONE_DAY_MS);
        Trip t2 = new Trip("trip2", "agent1", CLIENT_ID, "Portugal", "Lisbon",
                dep2, ret2, new BigDecimal("2600.000"), new BigDecimal("400.000"),
                TripStatus.PENDING, null, now);

        return Arrays.asList(t1, t2);
    }

    private List<AISuggestion> createSampleSuggestions() {
        AISuggestion s1 = new AISuggestion("sug1", "agent1", CLIENT_ID, new BigDecimal("3000.000"),
                "Autumn", 7, 2, "Portugal", "Lisbon",
                "Historic architecture and coastal views", new BigDecimal("2600.000"),
                "trip2", new Date());

        AISuggestion s2 = new AISuggestion("sug2", "agent1", CLIENT_ID, new BigDecimal("3500.000"),
                "Autumn", 8, 2, "Greece", "Athens",
                "Acropolis, Mediterranean food and islands", new BigDecimal("3200.000"),
                null, new Date());

        return Arrays.asList(s1, s2);
    }

    // =========================================================================
    // 1. Loading Client Details, Trips, and Suggestions
    // =========================================================================

    @Test
    public void loadClientDetails_success_loadsClientTripsAndSuggestions() {
        Client client = createSampleClient();
        List<Trip> trips = createSampleTrips();
        List<AISuggestion> suggestions = createSampleSuggestions();

        Task<Client> clientTask = createSuccessfulTask(client);
        Task<List<Trip>> tripsTask = createSuccessfulTask(trips);
        Task<List<AISuggestion>> suggestionsTask = createSuccessfulTask(suggestions);

        // Mock payment installment queries for trip1 (2 payments) and trip2 (1 payment)
        List<Payment> pTrip1 = Arrays.asList(
                new Payment("p1", "agent1", CLIENT_ID, "trip1", new BigDecimal("500.000"), new Date(), PaymentMethod.CASH, new Date()),
                new Payment("p2", "agent1", CLIENT_ID, "trip1", new BigDecimal("500.000"), new Date(), PaymentMethod.CARD, new Date())
        );
        List<Payment> pTrip2 = Collections.singletonList(
                new Payment("p3", "agent1", CLIENT_ID, "trip2", new BigDecimal("400.000"), new Date(), PaymentMethod.TRANSFER, new Date())
        );

        Task<List<Payment>> pTrip1Task = createSuccessfulTask(pTrip1);
        Task<List<Payment>> pTrip2Task = createSuccessfulTask(pTrip2);

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(clientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(tripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(suggestionsTask);
        when(mockPaymentRepository.getPaymentsByTripId("trip1")).thenReturn(pTrip1Task);
        when(mockPaymentRepository.getPaymentsByTripId("trip2")).thenReturn(pTrip2Task);

        viewModel.loadClientDetails(CLIENT_ID);

        ClientDetailsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isLoading());
        assertNull(state.getErrorMessage());
        assertFalse(state.isDeleted());

        // Verify Client profile
        assertNotNull(state.getClient());
        assertEquals("Salma Ben Ali", state.getClient().getFullName());
        assertEquals("98456123", state.getClient().getPhone());
        assertEquals("TN123456789", state.getClient().getPassportNumber());

        // Verify Trips
        assertEquals(2, state.getTrips().size());
        TripWithDetails trip1Details = state.getTrips().get(0);
        assertEquals("trip1", trip1Details.getTrip().getId());
        assertEquals(new BigDecimal("2000.000"), trip1Details.getRemainingBalance());
        assertTrue("Trip 1 departs in 5 days with remaining balance, must be late", trip1Details.isLate());
        assertEquals("IST", trip1Details.getDestinationCode());
        assertEquals(2, trip1Details.getInstallmentCount());

        TripWithDetails trip2Details = state.getTrips().get(1);
        assertEquals("trip2", trip2Details.getTrip().getId());
        assertEquals(new BigDecimal("2200.000"), trip2Details.getRemainingBalance());
        assertFalse("Trip 2 departs in 30 days, must not be late", trip2Details.isLate());
        assertEquals("LIS", trip2Details.getDestinationCode());
        assertEquals(1, trip2Details.getInstallmentCount());

        // Verify Suggestions
        assertEquals(2, state.getSuggestions().size());
        assertEquals("trip2", state.getSuggestions().get(0).getConvertedTripId());
        assertNull(state.getSuggestions().get(1).getConvertedTripId());
    }

    // =========================================================================
    // 2. Passport Masking and Reveal Toggle (CLI-09)
    // =========================================================================

    @Test
    public void passport_masking_showsBulletsAndTogglesCorrectly() {
        Client client = createSampleClient();
        Task<Client> clientTask = createSuccessfulTask(client);
        List<Trip> emptyTrips = Collections.emptyList();
        Task<List<Trip>> tripsTask = createSuccessfulTask(emptyTrips);
        List<AISuggestion> emptySug = Collections.emptyList();
        Task<List<AISuggestion>> suggestionsTask = createSuccessfulTask(emptySug);

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(clientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(tripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(suggestionsTask);

        viewModel.loadClientDetails(CLIENT_ID);

        // Initially masked
        ClientDetailsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse("Passport should be masked by default", state.isPassportRevealed());
        assertEquals("••••••789", viewModel.getFormattedPassport());

        // Toggle reveal -> unmasked
        viewModel.togglePassportVisibility();
        ClientDetailsUiState revealedState = viewModel.getUiState().getValue();
        assertNotNull(revealedState);
        assertTrue("Passport should be revealed", revealedState.isPassportRevealed());
        assertEquals("TN123456789", viewModel.getFormattedPassport());

        // Toggle again -> masked
        viewModel.togglePassportVisibility();
        ClientDetailsUiState maskedState = viewModel.getUiState().getValue();
        assertNotNull(maskedState);
        assertFalse("Passport should be masked again", maskedState.isPassportRevealed());
        assertEquals("••••••789", viewModel.getFormattedPassport());
    }

    @Test
    public void passport_masking_edgeCasesFormatProperly() {
        // Null or empty passport
        assertEquals("—", ClientDetailsUiState.formatPassport(null, false));
        assertEquals("—", ClientDetailsUiState.formatPassport("", false));
        assertEquals("—", ClientDetailsUiState.formatPassport("   ", false));

        // Short passport (<= 3 chars)
        assertEquals("••••••AB", ClientDetailsUiState.formatPassport("AB", false));
        assertEquals("••••••123", ClientDetailsUiState.formatPassport("123", false));

        // Long passport (> 3 chars) preserves only last 3
        assertEquals("••••••789", ClientDetailsUiState.formatPassport("TN123456789", false));
        assertEquals("••••••456", ClientDetailsUiState.formatPassport("XYZ000456", false));

        // When revealed, returns exact passport unchanged
        assertEquals("TN123456789", ClientDetailsUiState.formatPassport("TN123456789", true));
        assertEquals("AB", ClientDetailsUiState.formatPassport("AB", true));
    }

    // =========================================================================
    // 3. Child Trips and Payments Counting for Delete Dialog (CLI-05, BR-08)
    // =========================================================================

    @Test
    public void childTripsAndPaymentsCount_calculatedAccuratelyForDeleteDialog() {
        Client client = createSampleClient();
        List<Trip> trips = createSampleTrips();

        Task<Client> clientTask = createSuccessfulTask(client);
        Task<List<Trip>> tripsTask = createSuccessfulTask(trips);
        List<AISuggestion> emptySug = Collections.emptyList();
        Task<List<AISuggestion>> suggestionsTask = createSuccessfulTask(emptySug);

        // Trip 1 has 3 payments
        List<Payment> p1 = Arrays.asList(
                new Payment("p1", "agent1", CLIENT_ID, "trip1", new BigDecimal("300.000"), new Date(), PaymentMethod.CASH, new Date()),
                new Payment("p2", "agent1", CLIENT_ID, "trip1", new BigDecimal("300.000"), new Date(), PaymentMethod.CARD, new Date()),
                new Payment("p3", "agent1", CLIENT_ID, "trip1", new BigDecimal("400.000"), new Date(), PaymentMethod.CASH, new Date())
        );
        // Trip 2 has 2 payments
        List<Payment> p2 = Arrays.asList(
                new Payment("p4", "agent1", CLIENT_ID, "trip2", new BigDecimal("200.000"), new Date(), PaymentMethod.TRANSFER, new Date()),
                new Payment("p5", "agent1", CLIENT_ID, "trip2", new BigDecimal("200.000"), new Date(), PaymentMethod.TRANSFER, new Date())
        );

        Task<List<Payment>> p1Task = createSuccessfulTask(p1);
        Task<List<Payment>> p2Task = createSuccessfulTask(p2);

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(clientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(tripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(suggestionsTask);
        when(mockPaymentRepository.getPaymentsByTripId("trip1")).thenReturn(p1Task);
        when(mockPaymentRepository.getPaymentsByTripId("trip2")).thenReturn(p2Task);

        viewModel.loadClientDetails(CLIENT_ID);

        ClientDetailsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("Expected 2 child trips", 2, state.getChildTripsCount());
        assertEquals("Expected 5 total child payments (3 + 2)", 5, state.getChildPaymentsCount());
    }

    @Test
    public void childCounts_zeroTripsAndPayments_defaultsToZero() {
        Client client = createSampleClient();
        Task<Client> clientTask = createSuccessfulTask(client);
        List<Trip> emptyTrips = Collections.emptyList();
        Task<List<Trip>> tripsTask = createSuccessfulTask(emptyTrips);
        List<AISuggestion> emptySug = Collections.emptyList();
        Task<List<AISuggestion>> suggestionsTask = createSuccessfulTask(emptySug);

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(clientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(tripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(suggestionsTask);

        viewModel.loadClientDetails(CLIENT_ID);

        ClientDetailsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(0, state.getChildTripsCount());
        assertEquals(0, state.getChildPaymentsCount());
    }

    // =========================================================================
    // 4. Cascade Delete Invocation (CLI-05, BR-08, T-11)
    // =========================================================================

    @Test
    public void deleteClientCascade_success_updatesUiStateToDeleted() {
        Client client = createSampleClient();
        Task<Client> clientTask = createSuccessfulTask(client);
        List<Trip> emptyTrips = Collections.emptyList();
        Task<List<Trip>> tripsTask = createSuccessfulTask(emptyTrips);
        List<AISuggestion> emptySug = Collections.emptyList();
        Task<List<AISuggestion>> suggestionsTask = createSuccessfulTask(emptySug);

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(clientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(tripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(suggestionsTask);

        viewModel.loadClientDetails(CLIENT_ID);

        Task<Void> deleteTask = createSuccessfulTask(null);
        when(mockClientRepository.deleteClientCascade(CLIENT_ID)).thenReturn(deleteTask);

        viewModel.deleteClientCascade();

        verify(mockClientRepository).deleteClientCascade(CLIENT_ID);

        ClientDetailsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue("State isDeleted must be true after successful cascade delete", state.isDeleted());
        assertFalse(state.isLoading());
        assertNull(state.getErrorMessage());
    }

    @Test
    public void deleteClientCascade_failure_setsErrorMessage() {
        Client client = createSampleClient();
        Task<Client> clientTask = createSuccessfulTask(client);
        List<Trip> emptyTrips = Collections.emptyList();
        Task<List<Trip>> tripsTask = createSuccessfulTask(emptyTrips);
        List<AISuggestion> emptySug = Collections.emptyList();
        Task<List<AISuggestion>> suggestionsTask = createSuccessfulTask(emptySug);

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(clientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(tripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(suggestionsTask);

        viewModel.loadClientDetails(CLIENT_ID);

        Task<Void> deleteFailTask = createFailedTask(new RuntimeException("Firestore connection error"));
        when(mockClientRepository.deleteClientCascade(CLIENT_ID)).thenReturn(deleteFailTask);

        viewModel.deleteClientCascade();

        verify(mockClientRepository).deleteClientCascade(CLIENT_ID);

        ClientDetailsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse("State isDeleted must remain false upon failure", state.isDeleted());
        assertFalse(state.isLoading());
        assertNotNull(state.getErrorMessage());
        assertTrue(state.getErrorMessage().contains("Firestore connection error"));
    }

    @Test
    public void deleteClientCascade_withoutLoadedClient_setsError() {
        viewModel.deleteClientCascade();

        ClientDetailsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertNotNull(state.getErrorMessage());
    }

    // =========================================================================
    // 5. Error Handling & Validation
    // =========================================================================

    @Test
    public void loadClientDetails_nullOrEmptyId_setsError() {
        viewModel.loadClientDetails(null);
        ClientDetailsUiState s1 = viewModel.getUiState().getValue();
        assertNotNull(s1);
        assertNotNull(s1.getErrorMessage());

        viewModel.loadClientDetails("   ");
        ClientDetailsUiState s2 = viewModel.getUiState().getValue();
        assertNotNull(s2);
        assertNotNull(s2.getErrorMessage());
    }

    @Test
    public void loadClientDetails_clientNotFound_setsError() {
        Task<Client> nullClientTask = createSuccessfulTask(null);
        List<Trip> emptyTrips = Collections.emptyList();
        Task<List<Trip>> emptyTripsTask = createSuccessfulTask(emptyTrips);
        List<AISuggestion> emptySug = Collections.emptyList();
        Task<List<AISuggestion>> emptySuggestionsTask = createSuccessfulTask(emptySug);

        when(mockClientRepository.getClientById("missing_id")).thenReturn(nullClientTask);
        when(mockTripRepository.getTripsByClientId("missing_id")).thenReturn(emptyTripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId("missing_id")).thenReturn(emptySuggestionsTask);

        viewModel.loadClientDetails("missing_id");

        ClientDetailsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertNull(state.getClient());
        assertEquals("Client not found.", state.getErrorMessage());
    }

    @Test
    public void loadClientDetails_repositoryFails_setsErrorMessage() {
        Task<Client> failedClientTask = createFailedTask(new RuntimeException("Network timeout"));
        List<Trip> emptyTrips = Collections.emptyList();
        Task<List<Trip>> emptyTripsTask = createSuccessfulTask(emptyTrips);
        List<AISuggestion> emptySug = Collections.emptyList();
        Task<List<AISuggestion>> emptySuggestionsTask = createSuccessfulTask(emptySug);

        when(mockClientRepository.getClientById(CLIENT_ID)).thenReturn(failedClientTask);
        when(mockTripRepository.getTripsByClientId(CLIENT_ID)).thenReturn(emptyTripsTask);
        when(mockAiAssistantService.getSuggestionsByClientId(CLIENT_ID)).thenReturn(emptySuggestionsTask);

        viewModel.loadClientDetails(CLIENT_ID);

        ClientDetailsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertNull(state.getClient());
        assertTrue(state.getErrorMessage().contains("Network timeout"));
    }
}
