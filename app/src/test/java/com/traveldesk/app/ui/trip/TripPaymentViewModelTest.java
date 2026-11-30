package com.traveldesk.app.ui.trip;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.ai.AIAssistantService;
import com.traveldesk.app.data.repository.AuthRepository;
import com.traveldesk.app.data.repository.PaymentRepository;
import com.traveldesk.app.data.repository.TripRepository;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Comprehensive unit test suite for TripPaymentViewModel and TripPaymentUiState.
 * Covers TRP-01 to TRP-05, PAY-01 to PAY-07, BR-02, BR-03 (PAY-03 ceiling),
 * BR-04 (30% confirmation), BR-05 (15-day late status), and AI conversion (AI-10, T-10).
 */
public class TripPaymentViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Mock
    private TripRepository mockTripRepository;

    @Mock
    private PaymentRepository mockPaymentRepository;

    @Mock
    private AIAssistantService mockAiAssistantService;

    @Mock
    private AuthRepository mockAuthRepository;

    private TripPaymentViewModel viewModel;

    private static final String TRIP_ID = "trip_istanbul";
    private static final String CLIENT_ID = "client_salma";
    private static final long ONE_DAY_MS = 24L * 60 * 60 * 1000L;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(mockAuthRepository.getCurrentAgentId()).thenReturn("agent_1");

        viewModel = new TripPaymentViewModel(
                mockTripRepository,
                mockPaymentRepository,
                mockAiAssistantService,
                mockAuthRepository
        );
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

    private Trip createSampleTrip(BigDecimal total, BigDecimal paid, int departureDaysInFuture) {
        Date now = new Date();
        Date dep = new Date(now.getTime() + departureDaysInFuture * ONE_DAY_MS);
        Date ret = new Date(now.getTime() + (departureDaysInFuture + 7) * ONE_DAY_MS);

        Trip trip = new Trip();
        trip.setId(TRIP_ID);
        trip.setClientId(CLIENT_ID);
        trip.setAgentId("agent_1");
        trip.setCountry("Turkey");
        trip.setCity("Istanbul");
        trip.setDepartureDate(dep);
        trip.setReturnDate(ret);
        trip.setTotalPrice(total);
        trip.setPaidAmount(paid);
        trip.setStatus(paid.compareTo(total.multiply(new BigDecimal("0.30"))) >= 0 ? TripStatus.CONFIRMED : TripStatus.PENDING);
        trip.setCreatedAt(now);
        return trip;
    }

    private Payment createSamplePayment(String id, BigDecimal amount, PaymentMethod method, Date date) {
        return new Payment(id, TRIP_ID, CLIENT_ID, "agent_1", amount, date, method, new Date());
    }

    // =========================================================================
    // 1. Trip Loading & Financial Calculation Tests
    // =========================================================================

    @Test
    public void loadTripDetails_success_calculatesRemainingBalanceAndLateStatus() {
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 5); // 5 days -> late per BR-05
        Payment p1 = createSamplePayment("p1", new BigDecimal("1000.000"), PaymentMethod.CARD, new Date());

        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.singletonList(p1));

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);

        viewModel.loadTripDetails(TRIP_ID);

        TripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isLoading());
        assertNull(state.getErrorMessage());
        assertNotNull(state.getTrip());
        assertEquals("Istanbul", state.getTrip().getCity());

        TripWithDetails details = state.getTripWithDetails();
        assertNotNull(details);
        assertEquals(new BigDecimal("2000.000"), details.getRemainingBalance());
        assertTrue("Trip departing in 5 days with remaining balance must be late per BR-05", details.isLate());
        assertEquals(33, state.getPaymentPercentage()); // 1000 / 3000 = 33%
        assertEquals(1, state.getPayments().size());
    }

    @Test
    public void loadTripDetails_nullOrEmptyId_setsError() {
        viewModel.loadTripDetails(null);
        TripPaymentUiState s1 = viewModel.getUiState().getValue();
        assertNotNull(s1);
        assertNotNull(s1.getErrorMessage());

        viewModel.loadTripDetails("   ");
        TripPaymentUiState s2 = viewModel.getUiState().getValue();
        assertNotNull(s2);
        assertNotNull(s2.getErrorMessage());
    }

    @Test
    public void loadTripDetails_tripNotFound_setsError() {
        Task<Trip> nullTask = createSuccessfulTask(null);
        when(mockTripRepository.getTripById("missing")).thenReturn(nullTask);

        viewModel.loadTripDetails("missing");

        TripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertNull(state.getTrip());
        assertEquals("Trip not found.", state.getErrorMessage());
    }

    // =========================================================================
    // 2. Payment Logging & Validation (PAY-01 to PAY-05, BR-03, T-04)
    // =========================================================================

    @Test
    public void logPayment_validAmount_executesTransactionAndUpdatesState() {
        Trip initialTrip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("500.000"), 20);
        Task<Trip> initTripTask = createSuccessfulTask(initialTrip);
        Task<List<Payment>> initPaymentsTask = createSuccessfulTask(new ArrayList<>());

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(initTripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(initPaymentsTask);

        viewModel.loadTripDetails(TRIP_ID);

        // Setup mock response for logPaymentTransaction
        Task<String> logTask = createSuccessfulTask("p_new");
        when(mockPaymentRepository.logPaymentTransaction(eq(TRIP_ID), any(), eq(PaymentMethod.CARD), any()))
                .thenReturn(logTask);

        // Setup reloaded trip
        Trip updatedTrip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 20);
        Task<Trip> updatedTripTask = createSuccessfulTask(updatedTrip);
        Payment pNew = createSamplePayment("p_new", new BigDecimal("500.000"), PaymentMethod.CARD, new Date());
        Task<List<Payment>> updatedPaymentsTask = createSuccessfulTask(Collections.singletonList(pNew));

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(updatedTripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(updatedPaymentsTask);

        viewModel.logPayment("500.000", new Date(), PaymentMethod.CARD);

        verify(mockPaymentRepository).logPaymentTransaction(eq(TRIP_ID), eq(new BigDecimal("500.000")), eq(PaymentMethod.CARD), any());

        TripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isPaymentLogged());
        assertNotNull(state.getInfoMessage());
        assertTrue(state.getInfoMessage().contains("recorded successfully"));
    }

    @Test
    public void logPayment_amountExceedsRemainingBalance_refusesWithCeilingError() {
        // Balance is 2000 (3000 - 1000)
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 20);
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);

        viewModel.loadTripDetails(TRIP_ID);

        // Attempt to pay 2500 TND (exceeds 2000 TND ceiling, PAY-03, T-04)
        viewModel.logPayment("2500.000", new Date(), PaymentMethod.CASH);

        TripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertNotNull(state.getErrorMessage());
        assertTrue("Error must explain payment cannot exceed remaining balance",
                state.getErrorMessage().contains("cannot exceed remaining balance"));

        // Ensure no transaction was called
        verify(mockPaymentRepository, never()).logPaymentTransaction(any(), any(), any(), any());
    }

    @Test
    public void logPayment_zeroOrNegativeAmount_refusesWithError() {
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 20);
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);

        viewModel.loadTripDetails(TRIP_ID);

        viewModel.logPayment("0", new Date(), PaymentMethod.CASH);
        TripPaymentUiState s1 = viewModel.getUiState().getValue();
        assertNotNull(s1);
        assertEquals("Please enter a valid amount.", s1.getErrorMessage());

        viewModel.logPayment("-50.000", new Date(), PaymentMethod.CASH);
        TripPaymentUiState s2 = viewModel.getUiState().getValue();
        assertNotNull(s2);
        assertEquals("Please enter a valid amount.", s2.getErrorMessage());

        verify(mockPaymentRepository, never()).logPaymentTransaction(any(), any(), any(), any());
    }

    @Test
    public void logPayment_futureDate_refusesWithError() {
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 20);
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);

        viewModel.loadTripDetails(TRIP_ID);

        // Future date (5 days ahead, PAY-04)
        Date futureDate = new Date(System.currentTimeMillis() + 5L * ONE_DAY_MS);
        viewModel.logPayment("100.000", futureDate, PaymentMethod.CASH);

        TripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("Payment date cannot be in the future.", state.getErrorMessage());
        verify(mockPaymentRepository, never()).logPaymentTransaction(any(), any(), any(), any());
    }

    // =========================================================================
    // 3. Payment Deletion & Recalculation (PAY-07)
    // =========================================================================

    @Test
    public void deletePayment_callsRepositoryAndReloadsTrip() {
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 20);
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);

        viewModel.loadTripDetails(TRIP_ID);

        Task<Void> deleteTask = createSuccessfulTask(null);
        when(mockPaymentRepository.deletePaymentTransaction(TRIP_ID, "pay_123"))
                .thenReturn(deleteTask);

        viewModel.deletePayment("pay_123");

        verify(mockPaymentRepository).deletePaymentTransaction(TRIP_ID, "pay_123");
    }

    // =========================================================================
    // 4. Trip Creation Mode & AI Conversion (AI-10, T-10)
    // =========================================================================

    @Test
    public void createTrip_validData_savesTripAndConvertsAiSuggestion() {
        Date dep = new Date(System.currentTimeMillis() + 10L * ONE_DAY_MS);
        Date ret = new Date(System.currentTimeMillis() + 17L * ONE_DAY_MS);

        Task<String> saveTask = createSuccessfulTask("trip_new_777");
        Task<Void> convertTask = createSuccessfulTask(null);

        when(mockTripRepository.saveTrip(any())).thenReturn(saveTask);
        when(mockAiAssistantService.markSuggestionConverted(eq("sug_456"), eq("trip_new_777")))
                .thenReturn(convertTask);

        viewModel.createTrip(CLIENT_ID, "Turkey", "Istanbul", dep, ret, "3200.000", "sug_456");

        verify(mockTripRepository).saveTrip(any());
        verify(mockAiAssistantService).markSuggestionConverted("sug_456", "trip_new_777");

        TripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isTripCreated());
        assertEquals("trip_new_777", state.getCreatedTripId());
    }

    @Test
    public void createTrip_invalidDates_returnBeforeDeparture_setsError() {
        Date dep = new Date(System.currentTimeMillis() + 10L * ONE_DAY_MS);
        Date ret = new Date(System.currentTimeMillis() + 5L * ONE_DAY_MS); // Return before departure

        viewModel.createTrip(CLIENT_ID, "Turkey", "Istanbul", dep, ret, "3200.000", null);

        TripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isTripCreated());
        assertEquals("Return date cannot precede departure date.", state.getErrorMessage());
        verify(mockTripRepository, never()).saveTrip(any());
    }

    @Test
    public void createTrip_zeroOrNegativePrice_setsError() {
        Date dep = new Date(System.currentTimeMillis() + 10L * ONE_DAY_MS);
        Date ret = new Date(System.currentTimeMillis() + 17L * ONE_DAY_MS);

        viewModel.createTrip(CLIENT_ID, "Turkey", "Istanbul", dep, ret, "0", null);
        TripPaymentUiState s1 = viewModel.getUiState().getValue();
        assertNotNull(s1);
        assertEquals("Total price must be greater than zero.", s1.getErrorMessage());

        viewModel.createTrip(CLIENT_ID, "Turkey", "Istanbul", dep, ret, "-500", null);
        TripPaymentUiState s2 = viewModel.getUiState().getValue();
        assertNotNull(s2);
        assertEquals("Total price must be greater than zero.", s2.getErrorMessage());

        verify(mockTripRepository, never()).saveTrip(any());
    }

    // =========================================================================
    // 5. Trip Client Reassignment & Edit Overload
    // =========================================================================

    @Test
    public void reassignTripClient_validClientId_updatesTripClientAndRunsCallback() {
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 20);
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());
        Task<Void> updateTask = createSuccessfulTask(null);

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);
        viewModel.loadTripDetails(TRIP_ID);

        when(mockTripRepository.updateTrip(any())).thenReturn(updateTask);
        final boolean[] callbackRan = {false};

        viewModel.reassignTripClient("client_new_99", () -> callbackRan[0] = true);

        assertTrue(callbackRan[0]);
        verify(mockTripRepository).updateTrip(org.mockito.ArgumentMatchers.argThat(
                updated -> "client_new_99".equals(updated.getClientId()) && TRIP_ID.equals(updated.getId())));
    }

    @Test
    public void reassignTripClient_blankClientId_setsErrorAndSkipsUpdate() {
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 20);
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);
        viewModel.loadTripDetails(TRIP_ID);

        viewModel.reassignTripClient("   ", () -> {});

        TripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("Please select a valid client.", state.getErrorMessage());
        verify(mockTripRepository, never()).updateTrip(any());
    }

    @Test
    public void updateTrip_withNewClientId_persistsUpdatedClientAndDetails() {
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 20);
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());
        Task<Void> updateTask = createSuccessfulTask(null);

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);
        viewModel.loadTripDetails(TRIP_ID);

        when(mockTripRepository.updateTrip(any())).thenReturn(updateTask);
        Date dep = new Date(System.currentTimeMillis() + 15L * ONE_DAY_MS);
        Date ret = new Date(System.currentTimeMillis() + 22L * ONE_DAY_MS);
        final boolean[] updatedCallback = {false};

        viewModel.updateTrip("client_changed", "Italy", "Rome", dep, ret, "3500.000", () -> updatedCallback[0] = true);

        assertTrue(updatedCallback[0]);
        verify(mockTripRepository).updateTrip(org.mockito.ArgumentMatchers.argThat(
                updated -> "client_changed".equals(updated.getClientId())
                        && "Italy".equals(updated.getCountry())
                        && "Rome".equals(updated.getCity())));
    }

    // =========================================================================
    // 6. Multi-Traveler Capacity & Duplicate Prevention
    // =========================================================================

    @Test
    public void addTravelerToTrip_rejectsDuplicateClient() {
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 20);
        trip.setMaxTravelers(5);
        trip.setParticipantIds(java.util.Collections.singletonList(CLIENT_ID));
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);
        viewModel.loadTripDetails(TRIP_ID);

        viewModel.addTravelerToTrip(CLIENT_ID);

        TripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("This client is already added to this trip.", state.getErrorMessage());
        verify(mockTripRepository, never()).addParticipantToTrip(any(), any());
    }

    @Test
    public void addTravelerToTrip_rejectsWhenAtMaxCapacity() {
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 20);
        trip.setMaxTravelers(1);
        trip.setParticipantIds(java.util.Collections.singletonList(CLIENT_ID));
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);
        viewModel.loadTripDetails(TRIP_ID);

        viewModel.addTravelerToTrip("client_second");

        TripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("Trip is full (max 1 travelers).", state.getErrorMessage());
        verify(mockTripRepository, never()).addParticipantToTrip(any(), any());
    }

    @Test
    public void addTravelerToTrip_validCapacityAndUniqueClient_callsRepository() {
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("1000.000"), 20);
        trip.setMaxTravelers(3);
        trip.setParticipantIds(java.util.Collections.singletonList(CLIENT_ID));
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());
        Task<Void> addTask = createSuccessfulTask(null);

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);
        when(mockTripRepository.addParticipantToTrip(TRIP_ID, "client_second")).thenReturn(addTask);

        viewModel.loadTripDetails(TRIP_ID);
        viewModel.addTravelerToTrip("client_second");

        verify(mockTripRepository).addParticipantToTrip(TRIP_ID, "client_second");
    }

    @Test
    public void updateTrip_maxTravelersBelowEnrolledCount_setsError() {
        Trip trip = createSampleTrip(new BigDecimal("6000.000"), new BigDecimal("1000.000"), 20);
        trip.setUnitPrice(new BigDecimal("3000.000"));
        trip.setMaxTravelers(4);
        trip.setParticipantIds(java.util.Arrays.asList(CLIENT_ID, "client_2"));
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);
        viewModel.loadTripDetails(TRIP_ID);

        Date dep = new Date(System.currentTimeMillis() + 15L * ONE_DAY_MS);
        Date ret = new Date(System.currentTimeMillis() + 22L * ONE_DAY_MS);
        viewModel.updateTrip(null, "Turkey", "Istanbul", dep, ret, "3000", "1", () -> {});

        TripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("Max people cannot be less than 2 enrolled travelers.", state.getErrorMessage());
        verify(mockTripRepository, never()).updateTrip(any());
    }

    @Test
    public void toggleTripDone_marksTripCompletedAndPersists() {
        Trip trip = createSampleTrip(new BigDecimal("3000.000"), new BigDecimal("3000.000"), 20);
        Task<Trip> tripTask = createSuccessfulTask(trip);
        Task<List<Payment>> paymentsTask = createSuccessfulTask(Collections.emptyList());
        Task<Void> updateTask = createSuccessfulTask(null);

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);
        when(mockTripRepository.updateTrip(any())).thenReturn(updateTask);

        viewModel.loadTripDetails(TRIP_ID);
        viewModel.toggleTripDone();

        verify(mockTripRepository).updateTrip(org.mockito.ArgumentMatchers.argThat(
                updated -> updated.isManuallyCompleted() && updated.getStatus() == TripStatus.COMPLETED));
    }
}
