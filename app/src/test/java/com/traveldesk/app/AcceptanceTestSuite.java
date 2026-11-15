package com.traveldesk.app;

import com.google.android.gms.tasks.SuccessContinuation;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.firestore.WriteBatch;
import com.traveldesk.app.data.ai.AIResponseValidator;
import com.traveldesk.app.data.ai.AIValidationException;
import com.traveldesk.app.data.ai.GeminiAIAssistantImpl;
import com.traveldesk.app.data.repository.AuthRepository;
import com.traveldesk.app.data.repository.AuthRepositoryImpl;
import com.traveldesk.app.data.repository.ClientRepositoryImpl;
import com.traveldesk.app.data.repository.PaymentRepositoryImpl;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Agent;
import com.traveldesk.app.domain.model.AIQueryRequest;
import com.traveldesk.app.domain.model.AISuggestion;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.PaymentMethod;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
 * Unified Backend Integration & Acceptance Test Suite for Section 15
 * of the TravelDesk Cahier des Charges.
 *
 * Verifies Acceptance Criteria T-01 through T-11:
 * - T-01: Agent Auth Cycle (AUTH-01, AUTH-02, AUTH-03, AUTH-04)
 * - T-02: Multi-Agent Data Isolation (BR-01, CLI-01, CLI-06)
 * - T-03: 30% Confirmation Boundary (BR-04, TRP-04)
 * - T-04: Payment Limit & Error Message (BR-03, PAY-03)
 * - T-05: 15-Day Late Window & Aggregation (BR-05, BR-06, DSH-03)
 * - T-06: Client Search (CLI-07)
 * - T-07: Gemini Valid JSON Response (AI-05, Section 10)
 * - T-08: Gemini Validation & Auto-Retry (AI-04, Section 10.3)
 * - T-09: Past Destination Exclusion (AI-09, BR-07)
 * - T-10: Suggestion Conversion Link (AI-10)
 * - T-11: Cascade Deletion of Client Tree (CLI-05, BR-08)
 */
public class AcceptanceTestSuite {

    private static final long ONE_DAY_MS = 24L * 60 * 60 * 1000L;
    private static final String AGENT_A = "agent-alpha-001";
    private static final String AGENT_B = "agent-beta-002";

    private static final String VALID_AI_JSON = "[\n" +
            "  {\n" +
            "    \"country\": \"Italy\",\n" +
            "    \"city\": \"Rome\",\n" +
            "    \"reason\": \"Ancient Roman history, mild spring climate, scenic piazzas.\",\n" +
            "    \"estimatedPrice\": 2400.00\n" +
            "  },\n" +
            "  {\n" +
            "    \"country\": \"Spain\",\n" +
            "    \"city\": \"Barcelona\",\n" +
            "    \"reason\": \"Gothic Quarter, beaches, and vibrant gastronomy.\",\n" +
            "    \"estimatedPrice\": 2850.50\n" +
            "  },\n" +
            "  {\n" +
            "    \"country\": \"Greece\",\n" +
            "    \"city\": \"Athens\",\n" +
            "    \"reason\": \"Acropolis archaeological sites and Mediterranean cuisine.\",\n" +
            "    \"estimatedPrice\": 2100\n" +
            "  }\n" +
            "]";

    @Mock
    private FirebaseFirestore mockFirestore;

    @Mock
    private FirebaseAuth mockFirebaseAuth;

    @Mock
    private FirebaseUser mockFirebaseUser;

    @Mock
    private AuthRepository mockAuthRepository;

    @Mock
    private CollectionReference mockClientsCollection;

    @Mock
    private CollectionReference mockTripsCollection;

    @Mock
    private CollectionReference mockPaymentsCollection;

    @Mock
    private CollectionReference mockSuggestionsCollection;

    @Mock
    private DocumentReference mockDocRef;

    @Mock
    private DocumentSnapshot mockDocSnapshot;

    @Mock
    private Query mockQuery;

    @Mock
    private QuerySnapshot mockQuerySnapshot;

    @Mock
    private WriteBatch mockBatch;

    @Mock
    private Transaction mockTransaction;

    private Date now;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        now = new Date(1731697200000L); // Fixed reference timestamp: 2024-11-15 19:00:00 UTC

        // Firestore collection route mocking
        when(mockFirestore.collection(ClientRepositoryImpl.COLLECTION_CLIENTS)).thenReturn(mockClientsCollection);
        when(mockFirestore.collection(ClientRepositoryImpl.COLLECTION_TRIPS)).thenReturn(mockTripsCollection);
        when(mockFirestore.collection(ClientRepositoryImpl.COLLECTION_PAYMENTS)).thenReturn(mockPaymentsCollection);
        when(mockFirestore.collection(ClientRepositoryImpl.COLLECTION_SUGGESTIONS)).thenReturn(mockSuggestionsCollection);

        when(mockFirestore.batch()).thenReturn(mockBatch);

        // Transaction harness: inline apply and return Task
        when(mockFirestore.runTransaction(any())).thenAnswer(invocation -> {
            Transaction.Function<?> function = invocation.getArgument(0);
            try {
                Object result = function.apply(mockTransaction);
                return Tasks.forResult(result);
            } catch (Exception e) {
                return Tasks.forException(e);
            }
        });
    }

    // =========================================================================
    // T-01: Agent Auth Cycle (AUTH-01, AUTH-02, AUTH-03, AUTH-04)
    // =========================================================================
    @Test
    public void test_T01_agentAuthCycle() throws Exception {
        AuthRepositoryImpl authRepo = new AuthRepositoryImpl(mockFirebaseAuth);

        // 1. Registration with display name
        @SuppressWarnings("unchecked")
        Task<AuthResult> mockRegisterTask = mock(Task.class);
        when(mockFirebaseAuth.createUserWithEmailAndPassword("jane@traveldesk.com", "Password123!"))
                .thenReturn(mockRegisterTask);

        @SuppressWarnings("unchecked")
        Task<Agent> mockAgentTask = mock(Task.class);
        doReturn(mockAgentTask).when(mockRegisterTask).onSuccessTask(any());

        Task<Agent> registerResultTask = authRepo.register("Jane Doe", "jane@traveldesk.com", "Password123!");
        assertNotNull("Registration task must not be null", registerResultTask);
        verify(mockFirebaseAuth).createUserWithEmailAndPassword("jane@traveldesk.com", "Password123!");

        // Verify SuccessContinuation updates profile with display name and returns Agent model
        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<AuthResult, Agent>> regCaptor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockRegisterTask).onSuccessTask(regCaptor.capture());

        AuthResult mockAuthResult = mock(AuthResult.class);
        when(mockAuthResult.getUser()).thenReturn(mockFirebaseUser);
        when(mockFirebaseUser.getUid()).thenReturn("agent-xyz-001");
        when(mockFirebaseUser.getEmail()).thenReturn("jane@traveldesk.com");

        @SuppressWarnings("unchecked")
        Task<Void> mockProfileTask = mock(Task.class);
        when(mockFirebaseUser.updateProfile(any())).thenReturn(mockProfileTask);
        doReturn(mockAgentTask).when(mockProfileTask).onSuccessTask(any());

        try (MockedStatic<android.text.TextUtils> mockedTextUtils = Mockito.mockStatic(android.text.TextUtils.class)) {
            mockedTextUtils.when(() -> android.text.TextUtils.isEmpty(any())).thenAnswer(inv -> {
                CharSequence s = inv.getArgument(0);
                return s == null || s.length() == 0;
            });

            Task<Agent> profileContinuationTask = regCaptor.getValue().then(mockAuthResult);
            assertNotNull(profileContinuationTask);
            verify(mockFirebaseUser).updateProfile(any(UserProfileChangeRequest.class));
        }

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<Void, Agent>> profileCaptor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockProfileTask).onSuccessTask(profileCaptor.capture());

        Task<Agent> finalAgentTask = profileCaptor.getValue().then(null);
        assertNotNull(finalAgentTask);
        assertTrue(finalAgentTask.isSuccessful());
        Agent registeredAgent = finalAgentTask.getResult();
        assertEquals("agent-xyz-001", registeredAgent.getUid());
        assertEquals("jane@traveldesk.com", registeredAgent.getEmail());
        assertEquals("Jane Doe", registeredAgent.getDisplayName());

        // 2. Logout clearing session
        authRepo.logout();
        verify(mockFirebaseAuth).signOut();

        when(mockFirebaseAuth.getCurrentUser()).thenReturn(null);
        assertFalse("isUserLoggedIn must be false when currentUser is null", authRepo.isUserLoggedIn());
        assertNull("getCurrentAgentId must be null when logged out", authRepo.getCurrentAgentId());
        assertNull("getCurrentAgentName must be null when logged out", authRepo.getCurrentAgentName());
        assertNull("getCurrentAgent must be null when logged out", authRepo.getCurrentAgent());

        // 3. Login restoring session
        @SuppressWarnings("unchecked")
        Task<AuthResult> mockLoginTask = mock(Task.class);
        when(mockFirebaseAuth.signInWithEmailAndPassword("jane@traveldesk.com", "Password123!"))
                .thenReturn(mockLoginTask);
        doReturn(mockAgentTask).when(mockLoginTask).onSuccessTask(any());

        Task<Agent> loginResultTask = authRepo.login("jane@traveldesk.com", "Password123!");
        assertNotNull("Login task must not be null", loginResultTask);
        verify(mockFirebaseAuth).signInWithEmailAndPassword("jane@traveldesk.com", "Password123!");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<AuthResult, Agent>> loginCaptor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockLoginTask).onSuccessTask(loginCaptor.capture());

        when(mockFirebaseUser.getDisplayName()).thenReturn("Jane Doe");
        Task<Agent> loggedInAgentTask = loginCaptor.getValue().then(mockAuthResult);
        assertNotNull(loggedInAgentTask);
        assertTrue(loggedInAgentTask.isSuccessful());
        assertEquals("agent-xyz-001", loggedInAgentTask.getResult().getUid());
        assertEquals("Jane Doe", loggedInAgentTask.getResult().getDisplayName());

        when(mockFirebaseAuth.getCurrentUser()).thenReturn(mockFirebaseUser);
        assertTrue("isUserLoggedIn must be true when restored", authRepo.isUserLoggedIn());
        assertEquals("agent-xyz-001", authRepo.getCurrentAgentId());
        assertEquals("Jane Doe", authRepo.getCurrentAgentName());
    }

    // =========================================================================
    // T-02: Multi-Agent Data Isolation (BR-01, CLI-01, CLI-06)
    // =========================================================================
    @Test
    public void test_T02_multiAgentDataIsolation() throws Exception {
        ClientRepositoryImpl clientRepo = new ClientRepositoryImpl(mockFirestore, mockAuthRepository);

        String clientAId = "client-owned-by-agent-A";
        Client clientA = new Client(clientAId, AGENT_A, "VIP Client of Agent A", "+21611111111",
                "A12345678", "agentA@travel.com", "Prefers beach", null, now, now);

        DocumentReference clientDocRef = mock(DocumentReference.class);
        when(mockClientsCollection.document(clientAId)).thenReturn(clientDocRef);

        @SuppressWarnings("unchecked")
        Task<DocumentSnapshot> mockGetTask = mock(Task.class);
        when(clientDocRef.get()).thenReturn(mockGetTask);

        @SuppressWarnings("unchecked")
        Task<Client> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockGetTask).onSuccessTask(any());

        // Agent B attempts to read Client A
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(AGENT_B);

        Task<Client> taskForAgentB = clientRepo.getClientById(clientAId);
        assertNotNull(taskForAgentB);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<DocumentSnapshot, Client>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockGetTask).onSuccessTask(captor.capture());

        DocumentSnapshot snapshot = mock(DocumentSnapshot.class);
        when(snapshot.exists()).thenReturn(true);
        when(snapshot.getId()).thenReturn(clientAId);
        when(snapshot.toObject(Client.class)).thenReturn(clientA);

        // Evaluate continuation for Agent B
        Task<Client> resultForAgentB = captor.getValue().then(snapshot);
        assertNotNull(resultForAgentB);
        assertTrue(resultForAgentB.isSuccessful());
        assertNull("BR-01 Violation: Agent B must NOT be able to read Client belonging to Agent A",
                resultForAgentB.getResult());

        // Agent A attempts to read Client A (legitimate owner)
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(AGENT_A);
        @SuppressWarnings("unchecked")
        Task<DocumentSnapshot> mockGetTaskA = mock(Task.class);
        when(clientDocRef.get()).thenReturn(mockGetTaskA);
        @SuppressWarnings("unchecked")
        Task<Client> mockReturnTaskA = mock(Task.class);
        doReturn(mockReturnTaskA).when(mockGetTaskA).onSuccessTask(any());

        Task<Client> taskForAgentA = clientRepo.getClientById(clientAId);
        assertNotNull(taskForAgentA);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<DocumentSnapshot, Client>> captorA =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockGetTaskA).onSuccessTask(captorA.capture());

        Task<Client> resultForAgentA = captorA.getValue().then(snapshot);
        assertNotNull(resultForAgentA);
        assertTrue(resultForAgentA.isSuccessful());
        assertEquals("Agent A must be able to read their own client", clientA, resultForAgentA.getResult());

        // Verify Query Isolation in getClients()
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(AGENT_B);
        when(mockClientsCollection.whereEqualTo("agentId", AGENT_B)).thenReturn(mockQuery);
        when(mockQuery.orderBy("fullName", Query.Direction.ASCENDING)).thenReturn(mockQuery);

        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockQueryTask = mock(Task.class);
        when(mockQuery.get()).thenReturn(mockQueryTask);
        @SuppressWarnings("unchecked")
        Task<List<Client>> mockListTask = mock(Task.class);
        doReturn(mockListTask).when(mockQueryTask).onSuccessTask(any());

        Task<List<Client>> getClientsTask = clientRepo.getClients();
        assertNotNull(getClientsTask);
        verify(mockClientsCollection).whereEqualTo("agentId", AGENT_B);
        verify(mockQuery).orderBy("fullName", Query.Direction.ASCENDING);
    }

    // =========================================================================
    // T-03: 30% Confirmation Boundary (BR-04, TRP-04)
    // =========================================================================
    @Test
    public void test_T03_thirtyPercentConfirmationBoundary() throws Exception {
        BigDecimal totalPrice = new BigDecimal("3000.000");
        Date futureReturn = new Date(System.currentTimeMillis() + 30 * ONE_DAY_MS);

        // 1. 800 TND paid (800 / 3000 = 26.67% < 30%) -> PENDING
        TripStatus status800 = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("800.000"), futureReturn, now);
        assertEquals("Trip with 800 TND paid of 3,000 TND must remain PENDING",
                TripStatus.PENDING, status800);

        // 2. Precision boundary: 899.999 TND paid (< 30%) -> PENDING
        TripStatus status899 = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("899.999"), futureReturn, now);
        assertEquals("Trip with 899.999 TND paid must remain PENDING",
                TripStatus.PENDING, status899);

        // 3. Receiving additional 100 TND: total paid = 900.000 TND (exactly 30.00%) -> CONFIRMED
        TripStatus status900 = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("900.000"), futureReturn, now);
        assertEquals("Trip with 900.000 TND paid (exactly 30%) must transition to CONFIRMED",
                TripStatus.CONFIRMED, status900);

        // 4. Above threshold: 900.001 TND paid (> 30%) -> CONFIRMED
        TripStatus status900Plus = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("900.001"), futureReturn, now);
        assertEquals("Trip with 900.001 TND paid must remain CONFIRMED",
                TripStatus.CONFIRMED, status900Plus);

        // 5. Deleting payment bringing paidAmount back below 30% reverts status to PENDING
        TripStatus statusReverted = TripCalculator.evaluateTripStatus(
                totalPrice, new BigDecimal("750.000"), futureReturn, now);
        assertEquals("Trip reverting below 30% must become PENDING again",
                TripStatus.PENDING, statusReverted);

        // 6. Test PaymentRepository transaction integration confirming trip at 30%
        PaymentRepositoryImpl paymentRepo = new PaymentRepositoryImpl(mockFirestore, mockAuthRepository);
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(AGENT_A);

        String tripId = "trip-t03";
        DocumentReference tripDocRef = mock(DocumentReference.class);
        DocumentSnapshot tripSnapshot = mock(DocumentSnapshot.class);
        DocumentReference paymentDocRef = mock(DocumentReference.class);

        when(mockTripsCollection.document(tripId)).thenReturn(tripDocRef);
        when(mockPaymentsCollection.document()).thenReturn(paymentDocRef);
        when(paymentDocRef.getId()).thenReturn("pay-100");

        when(mockTransaction.get(tripDocRef)).thenReturn(tripSnapshot);
        when(tripSnapshot.exists()).thenReturn(true);
        when(tripSnapshot.getString("agentId")).thenReturn(AGENT_A);
        when(tripSnapshot.getString("clientId")).thenReturn("client-001");
        when(tripSnapshot.get("totalPrice")).thenReturn("3000.000");
        when(tripSnapshot.get("paidAmount")).thenReturn("800.000");
        when(tripSnapshot.getDate("returnDate")).thenReturn(futureReturn);

        // Installment of 100 TND pushes paidAmount from 800 to 900 (30%) -> CONFIRMED
        Task<String> transTask = paymentRepo.logPaymentTransaction(
                tripId, new BigDecimal("100.000"), PaymentMethod.CASH, now);

        assertNotNull(transTask);
        assertTrue(transTask.isSuccessful());
        assertEquals("pay-100", transTask.getResult());

        verify(mockTransaction).update(
                eq(tripDocRef),
                eq("paidAmount"),
                eq(new BigDecimal("900.000")),
                eq("status"),
                eq(TripStatus.CONFIRMED.name())
        );
    }

    // =========================================================================
    // T-04: Payment Limit & Error Message (BR-03, PAY-03)
    // =========================================================================
    @Test
    public void test_T04_paymentLimitAndErrorMessage() throws Exception {
        BigDecimal totalPrice = new BigDecimal("1000.000");
        BigDecimal paidAmount = new BigDecimal("400.000");

        // 1. Calculate remaining balance: 1,000 - 400 = 600 TND
        BigDecimal remainingBalance = TripCalculator.calculateRemainingBalance(totalPrice, paidAmount);
        assertEquals(0, new BigDecimal("600.000").compareTo(remainingBalance));
        assertEquals(3, remainingBalance.scale());

        // 2. Reject installment of 700 TND
        BigDecimal excessivePayment = new BigDecimal("700.000");
        boolean allowed = TripCalculator.isPaymentAllowed(excessivePayment, remainingBalance);
        assertFalse("Payment of 700 TND against 600 TND balance must be refused", allowed);

        // 3. Boundary checks
        assertTrue("Payment of exactly 600.000 TND must be allowed",
                TripCalculator.isPaymentAllowed(new BigDecimal("600.000"), remainingBalance));
        assertFalse("Payment of 600.001 TND (1 millime over) must be refused",
                TripCalculator.isPaymentAllowed(new BigDecimal("600.001"), remainingBalance));

        // 4. Verify Firestore transaction rejects with explicit error message stating 600 TND
        PaymentRepositoryImpl paymentRepo = new PaymentRepositoryImpl(mockFirestore, mockAuthRepository);
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(AGENT_A);

        String tripId = "trip-t04";
        DocumentReference tripDocRef = mock(DocumentReference.class);
        DocumentSnapshot tripSnapshot = mock(DocumentSnapshot.class);

        when(mockTripsCollection.document(tripId)).thenReturn(tripDocRef);
        when(mockTransaction.get(tripDocRef)).thenReturn(tripSnapshot);
        when(tripSnapshot.exists()).thenReturn(true);
        when(tripSnapshot.getString("agentId")).thenReturn(AGENT_A);
        when(tripSnapshot.get("totalPrice")).thenReturn("1000.000");
        when(tripSnapshot.get("paidAmount")).thenReturn("400.000");

        Task<String> transTask = paymentRepo.logPaymentTransaction(
                tripId, excessivePayment, PaymentMethod.CARD, now);

        assertTrue("Task should complete", transTask.isComplete());
        assertFalse("Task must fail for excessive payment", transTask.isSuccessful());
        Exception exception = transTask.getException();
        assertNotNull("Exception must not be null", exception);
        assertTrue("Exception must be IllegalArgumentException", exception instanceof IllegalArgumentException);

        String expectedMessage = "Amount exceeds remaining balance of 600.000 TND";
        assertEquals("Error message must explicitly state the remaining balance of 600.000 TND",
                expectedMessage, exception.getMessage());

        verify(mockTransaction, never()).set(any(), any());
        verify(mockTransaction, never()).update(any(), anyString(), any(), anyString(), any());
    }

    // =========================================================================
    // T-05: 15-Day Late Window & Aggregation (BR-05, BR-06, DSH-03)
    // =========================================================================
    @Test
    public void test_T05_fifteenDayLateWindow() {
        BigDecimal balance = new BigDecimal("500.000");

        // Trip 1 departs in 10 days (< 15 days) -> LATE
        Date departureIn10Days = new Date(now.getTime() + 10 * ONE_DAY_MS);
        Trip trip1 = new Trip();
        trip1.setId("trip-late-10d");
        trip1.setTotalPrice(new BigDecimal("1000.000"));
        trip1.setPaidAmount(new BigDecimal("500.000")); // remaining = 500
        trip1.setDepartureDate(departureIn10Days);

        boolean trip1IsLate = TripCalculator.isTripLate(departureIn10Days, balance, now);
        assertTrue("Trip departing in 10 days with balance 500 TND must be late", trip1IsLate);

        // Trip 2 departs in 20 days (> 15 days) -> NOT LATE
        Date departureIn20Days = new Date(now.getTime() + 20 * ONE_DAY_MS);
        Trip trip2 = new Trip();
        trip2.setId("trip-not-late-20d");
        trip2.setTotalPrice(new BigDecimal("1000.000"));
        trip2.setPaidAmount(new BigDecimal("500.000")); // remaining = 500
        trip2.setDepartureDate(departureIn20Days);

        boolean trip2IsLate = TripCalculator.isTripLate(departureIn20Days, balance, now);
        assertFalse("Trip departing in 20 days with balance 500 TND must NOT be late", trip2IsLate);

        // Exact 15-day boundary check
        Date departureIn15Days = new Date(now.getTime() + 15 * ONE_DAY_MS);
        assertTrue("Departure at exactly 15 days must be late",
                TripCalculator.isTripLate(departureIn15Days, balance, now));

        Date departureOver15Days = new Date(now.getTime() + 15 * ONE_DAY_MS + 1L);
        assertFalse("Departure over 15 days must NOT be late",
                TripCalculator.isTripLate(departureOver15Days, balance, now));

        // Aggregate total late amount across both trips
        List<Trip> trips = Arrays.asList(trip1, trip2);
        BigDecimal totalLateAmount = TripCalculator.calculateTotalLateAmount(trips, now);

        assertEquals("Only the 10-day trip (500 TND) must be counted in late amount, not 1,000 TND",
                0, new BigDecimal("500.000").compareTo(totalLateAmount));
        assertEquals(3, totalLateAmount.scale());
    }

    // =========================================================================
    // T-06: Client Search (CLI-07)
    // =========================================================================
    @Test
    public void test_T06_clientSearch() {
        ClientRepositoryImpl clientRepo = new ClientRepositoryImpl(mockFirestore, mockAuthRepository);

        Client c1 = new Client("1", AGENT_A, "Mohamed Ben Ali", "+216 98 123 456",
                null, null, null, null, null, null);
        Client c2 = new Client("2", AGENT_A, "Sarah Connor", "+216 22 987 654",
                null, null, null, null, null, null);
        Client c3 = new Client("3", AGENT_A, "Ali Mansour", "+33 6 88 77 66 55",
                null, null, null, null, null, null);

        List<Client> clients = Arrays.asList(c1, c2, c3);

        // 1. Partial name search: case-insensitive
        List<Client> matchAli = clientRepo.filterClients(clients, "ali");
        assertEquals(2, matchAli.size());
        assertTrue(matchAli.contains(c1)); // Ben Ali
        assertTrue(matchAli.contains(c3)); // Ali Mansour
        assertFalse(matchAli.contains(c2));

        List<Client> matchConnor = clientRepo.filterClients(clients, "CONNOR");
        assertEquals(1, matchConnor.size());
        assertEquals("Sarah Connor", matchConnor.get(0).getFullName());

        List<Client> matchMed = clientRepo.filterClients(clients, "med");
        assertEquals(1, matchMed.size());
        assertEquals("Mohamed Ben Ali", matchMed.get(0).getFullName());

        // 2. Partial phone search: format-agnostic (handles spaces, prefixes)
        List<Client> matchPhone1 = clientRepo.filterClients(clients, "123");
        assertEquals(1, matchPhone1.size());
        assertEquals(c1, matchPhone1.get(0));

        List<Client> matchPhone2 = clientRepo.filterClients(clients, "98 12");
        assertEquals(1, matchPhone2.size());
        assertEquals(c1, matchPhone2.get(0));

        List<Client> matchPhone3 = clientRepo.filterClients(clients, "987654");
        assertEquals(1, matchPhone3.size());
        assertEquals(c2, matchPhone3.get(0));

        List<Client> matchPhoneIntl = clientRepo.filterClients(clients, "+33");
        assertEquals(1, matchPhoneIntl.size());
        assertEquals(c3, matchPhoneIntl.get(0));

        // 3. No match and empty query
        assertTrue(clientRepo.filterClients(clients, "99999").isEmpty());
        assertEquals(clients, clientRepo.filterClients(clients, ""));
        assertEquals(clients, clientRepo.filterClients(clients, "   "));
        assertEquals(clients, clientRepo.filterClients(clients, null));
    }

    // =========================================================================
    // T-07: Gemini Valid JSON Response (AI-05, Section 10)
    // =========================================================================
    @Test
    public void test_T07_geminiValidJsonResponse() throws Exception {
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId("client-t07")
                .budget(new BigDecimal("3000"))
                .season("spring")
                .durationDays(7)
                .travelers(2)
                .build();

        // 1. Validate raw JSON
        List<AISuggestion> suggestions = AIResponseValidator.validateAndParse(VALID_AI_JSON, request, AGENT_A);

        assertNotNull(suggestions);
        assertEquals("Assistant must return exactly 3 destination objects", 3, suggestions.size());

        AISuggestion s1 = suggestions.get(0);
        assertEquals("Italy", s1.getCountry());
        assertEquals("Rome", s1.getCity());
        assertTrue(s1.getReason().contains("Ancient Roman history"));
        assertEquals(new BigDecimal("2400.000"), s1.getEstimatedPrice());
        assertEquals(AGENT_A, s1.getAgentId());
        assertEquals("client-t07", s1.getClientId());
        assertEquals(3, s1.getEstimatedPrice().scale());

        AISuggestion s2 = suggestions.get(1);
        assertEquals("Spain", s2.getCountry());
        assertEquals("Barcelona", s2.getCity());
        assertEquals(new BigDecimal("2850.500"), s2.getEstimatedPrice());

        AISuggestion s3 = suggestions.get(2);
        assertEquals("Greece", s3.getCountry());
        assertEquals("Athens", s3.getCity());
        assertEquals(new BigDecimal("2100.000"), s3.getEstimatedPrice());

        // 2. Validate JSON wrapped in markdown code fences
        String fencedJson = "```json\n" + VALID_AI_JSON + "\n```";
        List<AISuggestion> fencedSuggestions = AIResponseValidator.validateAndParse(fencedJson, request, AGENT_A);
        assertEquals(3, fencedSuggestions.size());
        assertEquals("Rome", fencedSuggestions.get(0).getCity());
    }

    // =========================================================================
    // T-08: Gemini Validation & Auto-Retry (AI-04, Section 10.3)
    // =========================================================================
    @Test
    public void test_T08_geminiValidationAndAutoRetry() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(AGENT_A);

        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId("client-t08")
                .budget(new BigDecimal("3000"))
                .season("summer")
                .durationDays(7)
                .travelers(2)
                .pastDestinations(Collections.singletonList("Paris"))
                .build();

        // Part A: Malformed JSON triggers 1 automatic retry, succeeds on attempt 2
        AtomicInteger callCount = new AtomicInteger(0);
        GeminiAIAssistantImpl.ContentGenerator retrySuccessGenerator = prompt -> {
            int attempt = callCount.incrementAndGet();
            if (attempt == 1) {
                return Tasks.forResult("INVALID_MALFORMED_NON_JSON");
            } else {
                return Tasks.forResult(VALID_AI_JSON);
            }
        };

        GeminiAIAssistantImpl assistant = new GeminiAIAssistantImpl(
                mockFirestore, mockAuthRepository, retrySuccessGenerator);

        Task<List<AISuggestion>> successTask = assistant.generateDestinations(request);
        assertTrue(successTask.isComplete());
        assertTrue("Task should succeed after automatic retry", successTask.isSuccessful());
        assertEquals("Generator must be called twice (initial + 1 retry)", 2, callCount.get());
        assertEquals(3, successTask.getResult().size());

        // Part B: Second failure throws AIValidationException while preserving form inputs
        AtomicInteger failCallCount = new AtomicInteger(0);
        GeminiAIAssistantImpl.ContentGenerator doubleFailGenerator = prompt -> {
            failCallCount.incrementAndGet();
            return Tasks.forResult("MALFORMED_JSON_STRING");
        };

        GeminiAIAssistantImpl failingAssistant = new GeminiAIAssistantImpl(
                mockFirestore, mockAuthRepository, doubleFailGenerator);

        Task<List<AISuggestion>> failTask = failingAssistant.generateDestinations(request);
        assertTrue(failTask.isComplete());
        assertFalse("Task must fail when retry also fails", failTask.isSuccessful());
        assertEquals("Generator must be invoked exactly twice before giving up", 2, failCallCount.get());
        assertTrue("Exception must be AIValidationException", failTask.getException() instanceof AIValidationException);

        // Verify form inputs preserved
        assertEquals("client-t08", request.getClientId());
        assertEquals(new BigDecimal("3000"), request.getBudget());
        assertEquals("summer", request.getSeason());
        assertEquals(7, request.getDurationDays());
        assertEquals(2, request.getTravelers());
        assertEquals(Collections.singletonList("Paris"), request.getPastDestinations());
    }

    // =========================================================================
    // T-09: Past Destination Exclusion (AI-09, BR-07)
    // =========================================================================
    @Test
    public void test_T09_pastDestinationExclusion() {
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId("client-t09")
                .budget(new BigDecimal("2500"))
                .season("spring")
                .pastDestinations(Collections.singletonList("Istanbul"))
                .build();

        String proposingIstanbul = "[\n" +
                "  {\"country\":\"Turkey\",\"city\":\"Istanbul\",\"reason\":\"Historic bazaars\",\"estimatedPrice\":1500},\n" +
                "  {\"country\":\"Spain\",\"city\":\"Madrid\",\"reason\":\"Art\",\"estimatedPrice\":1200},\n" +
                "  {\"country\":\"Greece\",\"city\":\"Athens\",\"reason\":\"Sights\",\"estimatedPrice\":1100}\n" +
                "]";

        // Must reject destination already in client file (exact and case-insensitive)
        try {
            AIResponseValidator.validateAndParse(proposingIstanbul, request, AGENT_A);
            fail("Expected AIValidationException for proposing past destination 'Istanbul'");
        } catch (AIValidationException e) {
            assertTrue("Exception message must indicate past destination collision",
                    e.getMessage().contains("matches client's past destination"));
        }

        // Must reject case-insensitively
        AIQueryRequest lowerRequest = new AIQueryRequest.Builder()
                .clientId("client-t09")
                .budget(new BigDecimal("2500"))
                .season("spring")
                .pastDestinations(Collections.singletonList("istanbul"))
                .build();
        try {
            AIResponseValidator.validateAndParse(proposingIstanbul, lowerRequest, AGENT_A);
            fail("Expected AIValidationException for case-insensitive past destination match");
        } catch (AIValidationException e) {
            assertTrue(e.getMessage().contains("matches client's past destination"));
        }

        // Must accept valid response without past destination
        try {
            List<AISuggestion> validSuggestions = AIResponseValidator.validateAndParse(VALID_AI_JSON, request, AGENT_A);
            assertEquals(3, validSuggestions.size());
        } catch (AIValidationException e) {
            fail("Valid response not containing past destination should not throw");
        }
    }

    // =========================================================================
    // T-10: Suggestion Conversion Link (AI-10)
    // =========================================================================
    @Test
    public void test_T10_suggestionConversion() {
        String suggestionId = "sug-tokyo-001";
        String createdTripId = "trip-japan-777";

        // 1. Suggestion model state prior to conversion
        AISuggestion suggestion = new AISuggestion();
        suggestion.setId(suggestionId);
        suggestion.setAgentId(AGENT_A);
        suggestion.setClientId("client-001");
        suggestion.setCountry("Japan");
        suggestion.setCity("Tokyo");
        suggestion.setEstimatedPrice(new BigDecimal("4500.000"));

        assertNull("convertedTripId must initially be null", suggestion.getConvertedTripId());
        assertFalse("isConverted must initially be false", suggestion.isConverted());

        // 2. Mark converted via AIAssistantService
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(AGENT_A);
        when(mockSuggestionsCollection.document(suggestionId)).thenReturn(mockDocRef);
        @SuppressWarnings("unchecked")
        Task<Void> mockUpdateTask = mock(Task.class);
        when(mockDocRef.update("convertedTripId", createdTripId)).thenReturn(mockUpdateTask);

        GeminiAIAssistantImpl assistant = new GeminiAIAssistantImpl(
                mockFirestore, mockAuthRepository, prompt -> Tasks.forResult(VALID_AI_JSON));

        Task<Void> task = assistant.markSuggestionConverted(suggestionId, createdTripId);
        assertEquals(mockUpdateTask, task);

        verify(mockSuggestionsCollection).document(suggestionId);
        verify(mockDocRef).update("convertedTripId", createdTripId);

        // 3. Converted state reflected on domain models
        suggestion.setConvertedTripId(createdTripId);
        assertTrue("isConverted must be true when convertedTripId is populated", suggestion.isConverted());
        assertEquals(createdTripId, suggestion.getConvertedTripId());

        Trip createdTrip = new Trip();
        createdTrip.setId(createdTripId);
        createdTrip.setSourceSuggestionId(suggestionId);
        assertEquals(suggestionId, createdTrip.getSourceSuggestionId());
    }

    // =========================================================================
    // T-11: Cascade Deletion of Client Tree (CLI-05, BR-08)
    // =========================================================================
    @Test
    public void test_T11_cascadeDeletion() throws Exception {
        ClientRepositoryImpl clientRepo = new ClientRepositoryImpl(mockFirestore, mockAuthRepository);
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(AGENT_A);

        String clientId = "client-cascade-target";

        // Setup 2 trips
        DocumentSnapshot tripDoc1 = mock(DocumentSnapshot.class);
        DocumentReference tripRef1 = mock(DocumentReference.class);
        when(tripDoc1.getReference()).thenReturn(tripRef1);

        DocumentSnapshot tripDoc2 = mock(DocumentSnapshot.class);
        DocumentReference tripRef2 = mock(DocumentReference.class);
        when(tripDoc2.getReference()).thenReturn(tripRef2);

        QuerySnapshot tripsSnapshot = mock(QuerySnapshot.class);
        when(tripsSnapshot.getDocuments()).thenReturn(Arrays.asList(tripDoc1, tripDoc2));

        // Setup 3 payments
        DocumentSnapshot paymentDoc1 = mock(DocumentSnapshot.class);
        DocumentReference paymentRef1 = mock(DocumentReference.class);
        when(paymentDoc1.getReference()).thenReturn(paymentRef1);

        DocumentSnapshot paymentDoc2 = mock(DocumentSnapshot.class);
        DocumentReference paymentRef2 = mock(DocumentReference.class);
        when(paymentDoc2.getReference()).thenReturn(paymentRef2);

        DocumentSnapshot paymentDoc3 = mock(DocumentSnapshot.class);
        DocumentReference paymentRef3 = mock(DocumentReference.class);
        when(paymentDoc3.getReference()).thenReturn(paymentRef3);

        QuerySnapshot paymentsSnapshot = mock(QuerySnapshot.class);
        when(paymentsSnapshot.getDocuments()).thenReturn(Arrays.asList(paymentDoc1, paymentDoc2, paymentDoc3));

        // Setup 1 suggestion
        DocumentSnapshot suggestionDoc1 = mock(DocumentSnapshot.class);
        DocumentReference suggestionRef1 = mock(DocumentReference.class);
        when(suggestionDoc1.getReference()).thenReturn(suggestionRef1);

        QuerySnapshot suggestionsSnapshot = mock(QuerySnapshot.class);
        when(suggestionsSnapshot.getDocuments()).thenReturn(Arrays.asList(suggestionDoc1));

        DocumentReference clientDocRef = mock(DocumentReference.class);
        when(mockClientsCollection.document(clientId)).thenReturn(clientDocRef);

        // 1. Verify batch population: deletes client, 2 trips, 3 payments, 1 suggestion (7 total)
        clientRepo.populateCascadeBatch(mockBatch, clientId, tripsSnapshot, paymentsSnapshot, suggestionsSnapshot);

        verify(mockBatch).delete(clientDocRef);
        verify(mockBatch).delete(tripRef1);
        verify(mockBatch).delete(tripRef2);
        verify(mockBatch).delete(paymentRef1);
        verify(mockBatch).delete(paymentRef2);
        verify(mockBatch).delete(paymentRef3);
        verify(mockBatch).delete(suggestionRef1);
        verify(mockBatch, times(7)).delete(any(DocumentReference.class));

        // 2. Verify deleteClientCascade query constraints and commit
        Query tripsQuery1 = mock(Query.class);
        Query tripsQuery2 = mock(Query.class);
        when(mockTripsCollection.whereEqualTo("agentId", AGENT_A)).thenReturn(tripsQuery1);
        when(tripsQuery1.whereEqualTo("clientId", clientId)).thenReturn(tripsQuery2);
        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockTripsTask = mock(Task.class);
        when(tripsQuery2.get()).thenReturn(mockTripsTask);

        Query paymentsQuery1 = mock(Query.class);
        Query paymentsQuery2 = mock(Query.class);
        when(mockPaymentsCollection.whereEqualTo("agentId", AGENT_A)).thenReturn(paymentsQuery1);
        when(paymentsQuery1.whereEqualTo("clientId", clientId)).thenReturn(paymentsQuery2);
        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockPaymentsTask = mock(Task.class);
        when(paymentsQuery2.get()).thenReturn(mockPaymentsTask);

        Query suggestionsQuery1 = mock(Query.class);
        Query suggestionsQuery2 = mock(Query.class);
        when(mockSuggestionsCollection.whereEqualTo("agentId", AGENT_A)).thenReturn(suggestionsQuery1);
        when(suggestionsQuery1.whereEqualTo("clientId", clientId)).thenReturn(suggestionsQuery2);
        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockSuggestionsTask = mock(Task.class);
        when(suggestionsQuery2.get()).thenReturn(mockSuggestionsTask);

        @SuppressWarnings("unchecked")
        Task<Void> mockFinalCommitTask = mock(Task.class);
        doReturn(mockFinalCommitTask).when(mockTripsTask).onSuccessTask(any());
        doReturn(mockFinalCommitTask).when(mockPaymentsTask).onSuccessTask(any());
        doReturn(mockFinalCommitTask).when(mockSuggestionsTask).onSuccessTask(any());
        when(mockBatch.commit()).thenReturn(mockFinalCommitTask);

        Task<Void> cascadeTask = clientRepo.deleteClientCascade(clientId);
        assertEquals(mockFinalCommitTask, cascadeTask);

        // Verify BR-01 agentId and clientId filtering on all child collections
        verify(mockTripsCollection).whereEqualTo("agentId", AGENT_A);
        verify(tripsQuery1).whereEqualTo("clientId", clientId);
        verify(mockPaymentsCollection).whereEqualTo("agentId", AGENT_A);
        verify(paymentsQuery1).whereEqualTo("clientId", clientId);
        verify(mockSuggestionsCollection).whereEqualTo("agentId", AGENT_A);
        verify(suggestionsQuery1).whereEqualTo("clientId", clientId);
    }
}
