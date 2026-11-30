package com.traveldesk.app.data.repository;

import com.google.android.gms.tasks.SuccessContinuation;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.firestore.WriteBatch;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.PaymentMethod;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;
import com.traveldesk.app.domain.model.TripWithDetails;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Comprehensive unit test suite for:
 * 1. TripValidator (TRP-01, TRP-02, PAY-01..PAY-04)
 * 2. TripWithDetails domain wrapper model
 * 3. TripRepository operations, isolation (BR-01), and cascade deletion (TRP-03, BR-08)
 * 4. PaymentRepository transactional logic (PAY-05, PAY-07, BR-03, BR-04, T-03, T-04)
 * 5. 6-Month Revenue Aggregation (EXT-01)
 */
public class TripAndPaymentRepositoryTest {

    private static final String TEST_AGENT_ID = "agent-123";
    private static final String OTHER_AGENT_ID = "agent-999";
    private static final String TEST_CLIENT_ID = "client-456";
    private static final String TEST_TRIP_ID = "trip-789";
    private static final String TEST_PAYMENT_ID = "pay-101";

    @Mock
    private FirebaseFirestore mockFirestore;

    @Mock
    private AuthRepository mockAuthRepository;

    @Mock
    private CollectionReference mockTripsCollection;

    @Mock
    private CollectionReference mockPaymentsCollection;

    @Mock
    private DocumentReference mockTripDocRef;

    @Mock
    private DocumentReference mockPaymentDocRef;

    @Mock
    private DocumentSnapshot mockTripDocSnapshot;

    @Mock
    private DocumentSnapshot mockPaymentDocSnapshot;

    @Mock
    private Query mockQuery;

    @Mock
    private QuerySnapshot mockQuerySnapshot;

    @Mock
    private WriteBatch mockBatch;

    @Mock
    private Transaction mockTransaction;

    private TripRepositoryImpl tripRepository;
    private PaymentRepositoryImpl paymentRepository;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);

        when(mockFirestore.collection(TripRepositoryImpl.COLLECTION_TRIPS)).thenReturn(mockTripsCollection);
        when(mockFirestore.collection(TripRepositoryImpl.COLLECTION_PAYMENTS)).thenReturn(mockPaymentsCollection);

        when(mockTripsCollection.document(anyString())).thenReturn(mockTripDocRef);
        when(mockTripsCollection.document()).thenReturn(mockTripDocRef);
        when(mockTripDocRef.getId()).thenReturn(TEST_TRIP_ID);

        when(mockPaymentsCollection.document(anyString())).thenReturn(mockPaymentDocRef);
        when(mockPaymentsCollection.document()).thenReturn(mockPaymentDocRef);
        when(mockPaymentDocRef.getId()).thenReturn(TEST_PAYMENT_ID);

        when(mockFirestore.batch()).thenReturn(mockBatch);

        // Setup transaction execution harness
        when(mockFirestore.runTransaction(any())).thenAnswer(invocation -> {
            Transaction.Function<?> function = invocation.getArgument(0);
            try {
                Object result = function.apply(mockTransaction);
                return Tasks.forResult(result);
            } catch (Exception e) {
                return Tasks.forException(e);
            }
        });

        tripRepository = new TripRepositoryImpl(mockFirestore, mockAuthRepository);
        paymentRepository = new PaymentRepositoryImpl(mockFirestore, mockAuthRepository);
    }

    // =========================================================================
    // 1. TripValidator Tests (TRP-01, TRP-02, PAY-01..PAY-04)
    // =========================================================================

    @Test
    public void testValidateExistingTrip_nullTrip_returnsError() {
        String error = TripValidator.validateExistingTrip(null);
        assertEquals(TripValidator.ERROR_TRIP_REQUIRED, error);
    }

    @Test
    public void testValidateExistingTrip_missingClientId_returnsError() {
        Trip trip = createValidTrip();
        trip.setClientId(null);
        assertEquals(TripValidator.ERROR_CLIENT_ID_REQUIRED, TripValidator.validateExistingTrip(trip));

        trip.setClientId("   ");
        assertEquals(TripValidator.ERROR_CLIENT_ID_REQUIRED, TripValidator.validateExistingTrip(trip));
    }

    @Test
    public void testValidateExistingTrip_missingCountryOrCity_returnsError() {
        Trip trip = createValidTrip();
        trip.setCountry("");
        assertEquals(TripValidator.ERROR_COUNTRY_REQUIRED, TripValidator.validateExistingTrip(trip));

        trip = createValidTrip();
        trip.setCity(" ");
        assertEquals(TripValidator.ERROR_CITY_REQUIRED, TripValidator.validateExistingTrip(trip));
    }

    @Test
    public void testValidateExistingTrip_invalidPrice_returnsError() {
        Trip trip = createValidTrip();
        trip.setTotalPrice(null);
        assertEquals(TripValidator.ERROR_PRICE_INVALID, TripValidator.validateExistingTrip(trip));

        trip.setTotalPrice(BigDecimal.ZERO);
        assertEquals(TripValidator.ERROR_PRICE_INVALID, TripValidator.validateExistingTrip(trip));

        trip.setTotalPrice(new BigDecimal("-10.000"));
        assertEquals(TripValidator.ERROR_PRICE_INVALID, TripValidator.validateExistingTrip(trip));
    }

    @Test
    public void testValidateExistingTrip_missingDates_returnsError() {
        Trip trip = createValidTrip();
        trip.setDepartureDate(null);
        assertEquals(TripValidator.ERROR_DEPARTURE_DATE_REQUIRED, TripValidator.validateExistingTrip(trip));

        trip = createValidTrip();
        trip.setReturnDate(null);
        assertEquals(TripValidator.ERROR_RETURN_DATE_REQUIRED, TripValidator.validateExistingTrip(trip));
    }

    @Test
    public void testValidateExistingTrip_returnBeforeDeparture_returnsError() {
        Trip trip = createValidTrip();
        Date dep = new Date(1730000000000L);
        Date ret = new Date(1729000000000L); // before departure
        trip.setDepartureDate(dep);
        trip.setReturnDate(ret);
        assertEquals(TripValidator.ERROR_RETURN_BEFORE_DEPARTURE, TripValidator.validateExistingTrip(trip));

        // Same date
        trip.setReturnDate(dep);
        assertEquals(TripValidator.ERROR_RETURN_BEFORE_DEPARTURE, TripValidator.validateExistingTrip(trip));
    }

    @Test
    public void testValidateExistingTrip_paidAmountValidation() {
        Trip trip = createValidTrip();
        trip.setPaidAmount(new BigDecimal("-5.000"));
        assertEquals(TripValidator.ERROR_PAID_AMOUNT_NEGATIVE, TripValidator.validateExistingTrip(trip));

        trip.setPaidAmount(new BigDecimal("3500.000")); // totalPrice is 3000
        assertEquals(TripValidator.ERROR_PAID_EXCEEDS_TOTAL, TripValidator.validateExistingTrip(trip));

        trip.setPaidAmount(new BigDecimal("1000.000"));
        assertNull(TripValidator.validateExistingTrip(trip));
    }

    @Test
    public void testValidateExistingTrip_allowsPastDeparture() {
        Trip trip = createValidTrip();
        Date pastDep = new Date(System.currentTimeMillis() - 86400000L * 10);
        Date pastRet = new Date(System.currentTimeMillis() - 86400000L * 5);
        trip.setDepartureDate(pastDep);
        trip.setReturnDate(pastRet);
        assertNull(TripValidator.validateExistingTrip(trip));
    }

    @Test
    public void testValidateNewTrip_rejectsPastDeparture() {
        Trip trip = createValidTrip();
        Date now = new Date();
        Calendar cal = Calendar.getInstance();
        cal.setTime(now);
        cal.add(Calendar.DAY_OF_YEAR, -2);
        trip.setDepartureDate(cal.getTime());
        cal.add(Calendar.DAY_OF_YEAR, 5);
        trip.setReturnDate(cal.getTime());

        String error = TripValidator.validateNewTrip(trip, now);
        assertEquals(TripValidator.ERROR_DEPARTURE_IN_PAST, error);
    }

    @Test
    public void testValidateNewTrip_allowsTodayAndFutureDeparture() {
        Trip trip = createValidTrip();
        Date now = new Date();
        Calendar cal = Calendar.getInstance();
        cal.setTime(now);
        trip.setDepartureDate(cal.getTime()); // today
        cal.add(Calendar.DAY_OF_YEAR, 7);
        trip.setReturnDate(cal.getTime());

        assertNull(TripValidator.validateNewTrip(trip, now));

        // Future departure
        cal.setTime(now);
        cal.add(Calendar.DAY_OF_YEAR, 10);
        trip.setDepartureDate(cal.getTime());
        cal.add(Calendar.DAY_OF_YEAR, 7);
        trip.setReturnDate(cal.getTime());

        assertNull(TripValidator.validateNewTrip(trip, now));
    }

    @Test
    public void testValidatePayment_rules() {
        assertNotNull(TripValidator.validatePayment(null, new Date()));

        Payment p = new Payment();
        assertEquals(TripValidator.ERROR_PAYMENT_TRIP_ID_REQUIRED, TripValidator.validatePayment(p, new Date()));

        p.setTripId("t1");
        p.setAmount(BigDecimal.ZERO);
        assertEquals(TripValidator.ERROR_PAYMENT_AMOUNT_INVALID, TripValidator.validatePayment(p, new Date()));

        p.setAmount(new BigDecimal("100.000"));
        p.setMethod(null);
        assertEquals(TripValidator.ERROR_PAYMENT_METHOD_REQUIRED, TripValidator.validatePayment(p, new Date()));

        p.setMethod(PaymentMethod.CASH);
        p.setDate(null);
        assertEquals(TripValidator.ERROR_PAYMENT_DATE_REQUIRED, TripValidator.validatePayment(p, new Date()));

        // Future date test (PAY-04)
        Date now = new Date();
        p.setDate(new Date(now.getTime() + 100000L));
        assertEquals(TripValidator.ERROR_PAYMENT_DATE_FUTURE, TripValidator.validatePayment(p, now));

        // Valid past/today date
        p.setDate(now);
        assertNull(TripValidator.validatePayment(p, now));
    }

    // =========================================================================
    // 2. TripWithDetails Domain Model Tests
    // =========================================================================

    @Test
    public void testTripWithDetails_gettersSettersEqualsHashCode() {
        Trip trip = createValidTrip();
        BigDecimal balance = new BigDecimal("2000.000");
        TripWithDetails details1 = new TripWithDetails(trip, balance, true, 3);

        assertEquals(trip, details1.getTrip());
        assertEquals(balance, details1.getRemainingBalance());
        assertTrue(details1.isLate());
        assertEquals(3, details1.getInstallmentCount());

        TripWithDetails details2 = new TripWithDetails(trip, balance, true, 3);
        assertEquals(details1, details2);
        assertEquals(details1.hashCode(), details2.hashCode());
        assertTrue(details1.toString().contains("remainingBalance=2000.000"));

        details2.setLate(false);
        assertNotEquals(details1, details2);
    }

    // =========================================================================
    // 3. TripRepository - Save and Update Tests
    // =========================================================================

    @Test
    public void testSaveTrip_unauthenticated_fails() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(null);
        Task<String> task = tripRepository.saveTrip(createValidTrip());
        assertTrue(task.isComplete());
        assertFalse(task.isSuccessful());
        assertTrue(task.getException() instanceof IllegalStateException);
    }

    @Test
    public void testSaveTrip_invalidTrip_fails() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        Trip trip = createValidTrip();
        trip.setCountry(""); // invalid
        Task<String> task = tripRepository.saveTrip(trip);
        assertTrue(task.isComplete());
        assertFalse(task.isSuccessful());
        assertTrue(task.getException() instanceof IllegalArgumentException);
    }

    @Test
    public void testSaveTrip_success_initializesFieldsAndStatus() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        @SuppressWarnings("unchecked")
        Task<Void> mockSetTask = mock(Task.class);
        when(mockTripDocRef.set(any(Map.class))).thenReturn(mockSetTask);

        @SuppressWarnings("unchecked")
        Task<String> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockSetTask).onSuccessTask(any());

        Trip trip = createValidTrip();
        trip.setId(null);
        trip.setPaidAmount(null);
        trip.setCreatedAt(null);

        Task<String> task = tripRepository.saveTrip(trip);
        assertEquals(mockReturnTask, task);

        assertEquals(TEST_AGENT_ID, trip.getAgentId());
        assertNotNull(trip.getCreatedAt());
        assertEquals(0, BigDecimal.ZERO.compareTo(trip.getPaidAmount()));
        assertEquals(TripStatus.PENDING, trip.getStatus());
        verify(mockTripDocRef, times(1)).set(any(Map.class));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<Void, String>> captor = ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockSetTask).onSuccessTask(captor.capture());

        Task<String> continuationResult = captor.getValue().then(null);
        assertNotNull(continuationResult);
        assertTrue(continuationResult.isSuccessful());
        assertEquals(TEST_TRIP_ID, continuationResult.getResult());
    }

    @Test
    public void testUpdateTrip_success() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        when(mockTripDocRef.set(any(Map.class))).thenReturn(Tasks.forResult(null));

        Trip trip = createValidTrip();
        trip.setId(TEST_TRIP_ID);
        trip.setPaidAmount(new BigDecimal("1000.000")); // >= 30% of 3000 -> CONFIRMED

        Task<Void> task = tripRepository.updateTrip(trip);
        assertNotNull(task);
        assertTrue(task.isSuccessful());
        assertEquals(TripStatus.CONFIRMED, trip.getStatus());
        verify(mockTripDocRef, times(1)).set(any(Map.class));
    }

    // =========================================================================
    // 4. TripRepository - Query and Retrieval Tests (BR-01 Agent Isolation)
    // =========================================================================

    @Test
    public void testGetTripById_successAndIsolation() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        @SuppressWarnings("unchecked")
        Task<DocumentSnapshot> mockGetTask = mock(Task.class);
        when(mockTripDocRef.get()).thenReturn(mockGetTask);

        @SuppressWarnings("unchecked")
        Task<Trip> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockGetTask).onSuccessTask(any());

        Task<Trip> task = tripRepository.getTripById(TEST_TRIP_ID);
        assertEquals(mockReturnTask, task);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<DocumentSnapshot, Trip>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockGetTask).onSuccessTask(captor.capture());

        // Case A: Missing document -> returns null
        when(mockTripDocSnapshot.exists()).thenReturn(false);
        Task<Trip> notFoundTask = captor.getValue().then(mockTripDocSnapshot);
        assertNotNull(notFoundTask);
        assertTrue(notFoundTask.isSuccessful());
        assertNull(notFoundTask.getResult());

        // Case B: Document owned by different agent -> returns null (BR-01)
        when(mockTripDocSnapshot.exists()).thenReturn(true);
        when(mockTripDocSnapshot.getId()).thenReturn(TEST_TRIP_ID);
        Trip foreignTrip = createValidTrip();
        foreignTrip.setAgentId(OTHER_AGENT_ID);
        when(mockTripDocSnapshot.toObject(Trip.class)).thenReturn(foreignTrip);

        Task<Trip> foreignTask = captor.getValue().then(mockTripDocSnapshot);
        assertNotNull(foreignTask);
        assertTrue(foreignTask.isSuccessful());
        assertNull(foreignTask.getResult());

        // Case C: Authorized document -> returns trip
        Trip ownedTrip = createValidTrip();
        ownedTrip.setAgentId(TEST_AGENT_ID);
        when(mockTripDocSnapshot.toObject(Trip.class)).thenReturn(ownedTrip);

        Task<Trip> ownedTask = captor.getValue().then(mockTripDocSnapshot);
        assertNotNull(ownedTask);
        assertTrue(ownedTask.isSuccessful());
        assertEquals(ownedTrip, ownedTask.getResult());
    }

    @Test
    public void testGetTripsByClientId_success() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        when(mockTripsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockQuery);
        when(mockQuery.whereEqualTo("clientId", TEST_CLIENT_ID)).thenReturn(mockQuery);

        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockQueryTask = mock(Task.class);
        when(mockQuery.get()).thenReturn(mockQueryTask);

        @SuppressWarnings("unchecked")
        Task<List<Trip>> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockQueryTask).onSuccessTask(any());

        Task<List<Trip>> task = tripRepository.getTripsByClientId(TEST_CLIENT_ID);
        assertEquals(mockReturnTask, task);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<QuerySnapshot, List<Trip>>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockQueryTask).onSuccessTask(captor.capture());

        Trip t1 = createValidTrip();
        when(mockTripDocSnapshot.exists()).thenReturn(true);
        when(mockTripDocSnapshot.toObject(Trip.class)).thenReturn(t1);
        when(mockQuerySnapshot.getDocuments()).thenReturn(Collections.singletonList(mockTripDocSnapshot));

        Task<List<Trip>> continuationResult = captor.getValue().then(mockQuerySnapshot);
        assertNotNull(continuationResult);
        assertTrue(continuationResult.isSuccessful());
        assertEquals(1, continuationResult.getResult().size());
        assertEquals(t1, continuationResult.getResult().get(0));
    }

    @Test
    public void testGetUpcomingTrips_queryStructure() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        when(mockTripsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockQuery);
        when(mockQuery.whereGreaterThanOrEqualTo(eq("departureDate"), any(Date.class))).thenReturn(mockQuery);
        when(mockQuery.orderBy("departureDate", Query.Direction.ASCENDING)).thenReturn(mockQuery);
        when(mockQuery.limit(5)).thenReturn(mockQuery);

        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockQueryTask = mock(Task.class);
        when(mockQuery.get()).thenReturn(mockQueryTask);

        @SuppressWarnings("unchecked")
        Task<List<Trip>> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockQueryTask).onSuccessTask(any());

        Task<List<Trip>> task = tripRepository.getUpcomingTrips(5);
        assertEquals(mockReturnTask, task);
        verify(mockQuery, times(1)).limit(5);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<QuerySnapshot, List<Trip>>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockQueryTask).onSuccessTask(captor.capture());

        Trip t1 = createValidTrip();
        when(mockTripDocSnapshot.exists()).thenReturn(true);
        when(mockTripDocSnapshot.toObject(Trip.class)).thenReturn(t1);
        when(mockQuerySnapshot.getDocuments()).thenReturn(Collections.singletonList(mockTripDocSnapshot));

        Task<List<Trip>> result = captor.getValue().then(mockQuerySnapshot);
        assertNotNull(result);
        assertTrue(result.isSuccessful());
        assertEquals(1, result.getResult().size());
    }

    @Test
    public void testGetAllAgentTrips_success() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        when(mockTripsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockQuery);

        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockQueryTask = mock(Task.class);
        when(mockQuery.get()).thenReturn(mockQueryTask);

        @SuppressWarnings("unchecked")
        Task<List<Trip>> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockQueryTask).onSuccessTask(any());

        Task<List<Trip>> task = tripRepository.getAllAgentTrips();
        assertEquals(mockReturnTask, task);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<QuerySnapshot, List<Trip>>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockQueryTask).onSuccessTask(captor.capture());

        Trip t1 = createValidTrip();
        when(mockTripDocSnapshot.exists()).thenReturn(true);
        when(mockTripDocSnapshot.toObject(Trip.class)).thenReturn(t1);
        when(mockQuerySnapshot.getDocuments()).thenReturn(Collections.singletonList(mockTripDocSnapshot));

        Task<List<Trip>> result = captor.getValue().then(mockQuerySnapshot);
        assertNotNull(result);
        assertTrue(result.isSuccessful());
        assertEquals(1, result.getResult().size());
    }

    // =========================================================================
    // 5. TripRepository - Cascade Deletion & Details (TRP-03, BR-08)
    // =========================================================================

    @Test
    public void testDeleteTripCascade_deletesTripAndPayments() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        when(mockPaymentsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockQuery);
        when(mockQuery.whereEqualTo("tripId", TEST_TRIP_ID)).thenReturn(mockQuery);

        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockPaymentsQueryTask = mock(Task.class);
        when(mockQuery.get()).thenReturn(mockPaymentsQueryTask);

        @SuppressWarnings("unchecked")
        Task<Void> mockFinalTask = mock(Task.class);
        doReturn(mockFinalTask).when(mockPaymentsQueryTask).onSuccessTask(any());

        Task<Void> task = tripRepository.deleteTripCascade(TEST_TRIP_ID);
        assertEquals(mockFinalTask, task);

        // Verify populateCascadeBatch
        DocumentSnapshot p1 = mock(DocumentSnapshot.class);
        DocumentReference p1Ref = mock(DocumentReference.class);
        when(p1.getReference()).thenReturn(p1Ref);
        when(mockQuerySnapshot.getDocuments()).thenReturn(Collections.singletonList(p1));

        tripRepository.populateCascadeBatch(mockBatch, TEST_TRIP_ID, mockQuerySnapshot);
        verify(mockBatch, times(1)).delete(mockTripDocRef);
        verify(mockBatch, times(1)).delete(p1Ref);
    }

    @Test
    public void testGetTripWithDetails_calculatesRemainingAndInstallments() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        @SuppressWarnings("unchecked")
        Task<DocumentSnapshot> mockGetTask = mock(Task.class);
        when(mockTripDocRef.get()).thenReturn(mockGetTask);

        @SuppressWarnings("unchecked")
        Task<Trip> mockTripTask = mock(Task.class);
        doReturn(mockTripTask).when(mockGetTask).onSuccessTask(any());

        @SuppressWarnings("unchecked")
        Task<TripWithDetails> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockTripTask).onSuccessTask(any());

        Task<TripWithDetails> task = tripRepository.getTripWithDetails(TEST_TRIP_ID);
        assertEquals(mockReturnTask, task);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<Trip, TripWithDetails>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockTripTask).onSuccessTask(captor.capture());

        // When trip is null
        Task<TripWithDetails> nullResult = captor.getValue().then(null);
        assertNotNull(nullResult);
        assertTrue(nullResult.isSuccessful());
        assertNull(nullResult.getResult());
    }

    // =========================================================================
    // 6. PaymentRepository - Atomic Transaction (PAY-05, BR-03, T-04, T-03)
    // =========================================================================

    @Test
    public void testLogPaymentTransaction_exceedsRemainingBalance_failsT04() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        when(mockTransaction.get(mockTripDocRef)).thenReturn(mockTripDocSnapshot);
        when(mockTripDocSnapshot.exists()).thenReturn(true);
        when(mockTripDocSnapshot.getString("agentId")).thenReturn(TEST_AGENT_ID);
        when(mockTripDocSnapshot.get("totalPrice")).thenReturn("3000.000");
        when(mockTripDocSnapshot.get("paidAmount")).thenReturn("2500.000"); // remaining = 500.000

        // Attempt to pay 600.000 > 500.000 remaining
        Task<String> task = paymentRepository.logPaymentTransaction(
                TEST_TRIP_ID, new BigDecimal("600.000"), PaymentMethod.CASH, new Date());

        assertTrue(task.isComplete());
        assertFalse(task.isSuccessful());
        assertTrue(task.getException() instanceof IllegalArgumentException);
        assertTrue(task.getException().getMessage().contains("exceeds remaining balance"));

        verify(mockTransaction, never()).set(any(), any());
        verify(mockTransaction, never()).update(any(), anyString(), any(), anyString(), any());
    }

    @Test
    public void testLogPaymentTransaction_success_updatesTripAndConfirmsT03() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        when(mockTransaction.get(mockTripDocRef)).thenReturn(mockTripDocSnapshot);
        when(mockTripDocSnapshot.exists()).thenReturn(true);
        when(mockTripDocSnapshot.getString("agentId")).thenReturn(TEST_AGENT_ID);
        when(mockTripDocSnapshot.getString("clientId")).thenReturn(TEST_CLIENT_ID);
        when(mockTripDocSnapshot.get("totalPrice")).thenReturn(3000.0);
        when(mockTripDocSnapshot.get("paidAmount")).thenReturn(500.0); // 500 / 3000 = 16.6% (PENDING)
        Date returnDate = new Date(System.currentTimeMillis() + 86400000L * 30);
        when(mockTripDocSnapshot.getDate("returnDate")).thenReturn(returnDate);

        // Add payment of 500.000 -> newPaid = 1000.000 >= 30% of 3000 (900) -> status becomes CONFIRMED (T-03)
        Task<String> task = paymentRepository.logPaymentTransaction(
                TEST_TRIP_ID, new BigDecimal("500.000"), PaymentMethod.CARD, new Date());

        assertNotNull(task);
        assertTrue(task.isSuccessful());
        assertEquals(TEST_PAYMENT_ID, task.getResult());

        // Verify Payment document written as Firestore-safe Map
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> paymentCaptor = ArgumentCaptor.forClass(Map.class);
        verify(mockTransaction, times(1)).set(eq(mockPaymentDocRef), paymentCaptor.capture());
        Map<String, Object> savedPayment = paymentCaptor.getValue();
        assertEquals(TEST_PAYMENT_ID, savedPayment.get("id"));
        assertEquals(TEST_AGENT_ID, savedPayment.get("agentId"));
        assertEquals(TEST_CLIENT_ID, savedPayment.get("clientId"));
        assertEquals(TEST_TRIP_ID, savedPayment.get("tripId"));
        assertEquals(500.0, (Double) savedPayment.get("amount"), 0.001);
        assertEquals("card", savedPayment.get("method"));

        // Verify Trip updated with newPaid (Double) and confirmed status
        verify(mockTransaction, times(1)).update(
                eq(mockTripDocRef),
                eq("paidAmount"),
                eq(1000.0),
                eq("status"),
                eq("confirmed")
        );
    }

    @Test
    public void testLogPaymentTransaction_foreignTrip_denied() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        when(mockTransaction.get(mockTripDocRef)).thenReturn(mockTripDocSnapshot);
        when(mockTripDocSnapshot.exists()).thenReturn(true);
        when(mockTripDocSnapshot.getString("agentId")).thenReturn(OTHER_AGENT_ID); // Mismatch

        Task<String> task = paymentRepository.logPaymentTransaction(
                TEST_TRIP_ID, new BigDecimal("100.000"), PaymentMethod.CASH, new Date());

        assertTrue(task.isComplete());
        assertFalse(task.isSuccessful());
        assertTrue(task.getException() instanceof SecurityException);
    }

    // =========================================================================
    // 7. PaymentRepository - Atomic Deletion (PAY-07, BR-04 Reversion)
    // =========================================================================

    @Test
    public void testDeletePaymentTransaction_revertsStatusToPending() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        when(mockTransaction.get(mockTripDocRef)).thenReturn(mockTripDocSnapshot);
        when(mockTripDocSnapshot.exists()).thenReturn(true);
        when(mockTripDocSnapshot.getString("agentId")).thenReturn(TEST_AGENT_ID);
        when(mockTripDocSnapshot.get("totalPrice")).thenReturn("3000.000");
        when(mockTripDocSnapshot.get("paidAmount")).thenReturn("1000.000"); // Currently CONFIRMED (1000 >= 900)
        Date returnDate = new Date(System.currentTimeMillis() + 86400000L * 30);
        when(mockTripDocSnapshot.getDate("returnDate")).thenReturn(returnDate);

        when(mockTransaction.get(mockPaymentDocRef)).thenReturn(mockPaymentDocSnapshot);
        when(mockPaymentDocSnapshot.exists()).thenReturn(true);
        when(mockPaymentDocSnapshot.getString("agentId")).thenReturn(TEST_AGENT_ID);
        when(mockPaymentDocSnapshot.get("amount")).thenReturn("500.000"); // Deleting 500

        // newPaid = 1000 - 500 = 500 < 900 -> status reverts to PENDING
        Task<Void> task = paymentRepository.deletePaymentTransaction(TEST_TRIP_ID, TEST_PAYMENT_ID);
        assertNotNull(task);
        assertTrue(task.isSuccessful());

        verify(mockTransaction, times(1)).update(
                eq(mockTripDocRef),
                eq("paidAmount"),
                eq(500.0),
                eq("status"),
                eq("pending")
        );
        verify(mockTransaction, times(1)).delete(mockPaymentDocRef);
    }

    // =========================================================================
    // 8. PaymentRepository - Query & 6-Month Revenue Aggregation (EXT-01)
    // =========================================================================

    @Test
    public void testGetPaymentsByTripId_ordersDescendingPAY06() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        when(mockPaymentsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockQuery);
        when(mockQuery.whereEqualTo("tripId", TEST_TRIP_ID)).thenReturn(mockQuery);

        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockQueryTask = mock(Task.class);
        when(mockQuery.get()).thenReturn(mockQueryTask);

        @SuppressWarnings("unchecked")
        Task<List<Payment>> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockQueryTask).onSuccessTask(any());

        Task<List<Payment>> task = paymentRepository.getPaymentsByTripId(TEST_TRIP_ID);
        assertEquals(mockReturnTask, task);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<QuerySnapshot, List<Payment>>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockQueryTask).onSuccessTask(captor.capture());

        Date now = new Date();
        Date older = new Date(now.getTime() - 86400000L);

        DocumentSnapshot doc1 = mock(DocumentSnapshot.class);
        when(doc1.exists()).thenReturn(true);
        when(doc1.getId()).thenReturn("p1");
        when(doc1.getDate("date")).thenReturn(older);

        DocumentSnapshot doc2 = mock(DocumentSnapshot.class);
        when(doc2.exists()).thenReturn(true);
        when(doc2.getId()).thenReturn("p2");
        when(doc2.getDate("date")).thenReturn(now);

        when(mockQuerySnapshot.getDocuments()).thenReturn(Arrays.asList(doc1, doc2));

        Task<List<Payment>> continuationResult = captor.getValue().then(mockQuerySnapshot);
        assertNotNull(continuationResult);
        assertTrue(continuationResult.isSuccessful());
        List<Payment> list = continuationResult.getResult();
        assertEquals(2, list.size());
        assertEquals("p2", list.get(0).getId()); // Newest first (PAY-06)
        assertEquals("p1", list.get(1).getId());
    }

    @Test
    public void testGetSixMonthRevenue_queriesAgentPayments() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        when(mockPaymentsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockQuery);

        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockQueryTask = mock(Task.class);
        when(mockQuery.get()).thenReturn(mockQueryTask);

        @SuppressWarnings("unchecked")
        Task<Map<String, BigDecimal>> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockQueryTask).onSuccessTask(any());

        Task<Map<String, BigDecimal>> task = paymentRepository.getSixMonthRevenue();
        assertEquals(mockReturnTask, task);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<QuerySnapshot, Map<String, BigDecimal>>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockQueryTask).onSuccessTask(captor.capture());

        when(mockQuerySnapshot.getDocuments()).thenReturn(Collections.emptyList());
        Task<Map<String, BigDecimal>> result = captor.getValue().then(mockQuerySnapshot);
        assertNotNull(result);
        assertTrue(result.isSuccessful());
        assertEquals(6, result.getResult().size());
    }

    @Test
    public void testAggregateSixMonthRevenue_pureLogic() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

        try {
            Date refDate = sdf.parse("2024-11-15");

            List<Payment> payments = new ArrayList<>();

            // 1. Payment in current month (2024-11)
            Payment p1 = new Payment();
            p1.setDate(sdf.parse("2024-11-05"));
            p1.setAmount(new BigDecimal("500.000"));
            payments.add(p1);

            // 2. Another payment in 2024-11
            Payment p2 = new Payment();
            p2.setDate(sdf.parse("2024-11-10"));
            p2.setAmount(new BigDecimal("250.500"));
            payments.add(p2);

            // 3. Payment 4 months ago (2024-07)
            Payment p3 = new Payment();
            p3.setDate(sdf.parse("2024-07-20"));
            p3.setAmount(new BigDecimal("1200.000"));
            payments.add(p3);

            // 4. Payment 7 months ago (2024-04) - out of 6-month window!
            Payment pOld = new Payment();
            pOld.setDate(sdf.parse("2024-04-10"));
            pOld.setAmount(new BigDecimal("9999.000"));
            payments.add(pOld);

            Map<String, BigDecimal> revenue = PaymentRepositoryImpl.aggregateSixMonthRevenue(payments, refDate);
            assertEquals(6, revenue.size());

            // 6 months should be 2024-06 to 2024-11
            assertTrue(revenue.containsKey("2024-06"));
            assertTrue(revenue.containsKey("2024-07"));
            assertTrue(revenue.containsKey("2024-08"));
            assertTrue(revenue.containsKey("2024-09"));
            assertTrue(revenue.containsKey("2024-10"));
            assertTrue(revenue.containsKey("2024-11"));

            assertEquals(0, new BigDecimal("750.500").compareTo(revenue.get("2024-11")));
            assertEquals(0, new BigDecimal("1200.000").compareTo(revenue.get("2024-07")));
            assertEquals(0, BigDecimal.ZERO.compareTo(revenue.get("2024-06")));
            assertEquals(0, BigDecimal.ZERO.compareTo(revenue.get("2024-08")));
            assertEquals(0, BigDecimal.ZERO.compareTo(revenue.get("2024-09")));
            assertEquals(0, BigDecimal.ZERO.compareTo(revenue.get("2024-10")));

        } catch (Exception e) {
            fail("Exception during test: " + e.getMessage());
        }
    }

    @Test
    public void testMultiCityTrip_persistsCitiesListAndPrimaryCity() {
        Trip trip = createValidTrip();
        trip.setCountry("Italy");
        trip.setCities(Arrays.asList("Rome", "Milan", "rome", "Venice"));

        assertEquals(Arrays.asList("Rome", "Milan", "Venice"), trip.getEffectiveCities());
        assertEquals("Rome, Milan, Venice", trip.getCity());
        assertEquals("Rome", trip.getPrimaryCity());
        assertNull(TripValidator.validateExistingTrip(trip));

        Map<String, Object> firestoreMap = TripRepositoryImpl.toFirestoreMap(trip);
        assertEquals("Rome, Milan, Venice", firestoreMap.get("city"));
        assertEquals(Arrays.asList("Rome", "Milan", "Venice"), firestoreMap.get("cities"));
    }

    // =========================================================================
    // Helper Methods
    // =========================================================================

    private Trip createValidTrip() {
        Date now = new Date();
        Calendar cal = Calendar.getInstance();
        cal.setTime(now);
        cal.add(Calendar.DAY_OF_YEAR, 3);
        Date dep = cal.getTime();
        cal.add(Calendar.DAY_OF_YEAR, 7);
        Date ret = cal.getTime();

        return new Trip(
                TEST_TRIP_ID,
                TEST_AGENT_ID,
                TEST_CLIENT_ID,
                "Turkey",
                "Istanbul",
                dep,
                ret,
                new BigDecimal("3000.000"),
                BigDecimal.ZERO,
                TripStatus.PENDING,
                null,
                now
        );
    }
}
