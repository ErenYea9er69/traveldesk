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
import com.google.firebase.firestore.WriteBatch;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.ClientWithStats;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Comprehensive unit test suite for:
 * 1. ClientWithStats domain model
 * 2. ClientValidator (phone, email, passport, tastes, full client validation, passport masking)
 * 3. ClientRepository filterClients (CLI-07, T-06)
 * 4. ClientRepositoryImpl operations & BR-01 isolation & cascade deletion (CLI-05, BR-08, T-11)
 */
public class ClientRepositoryTest {

    @Mock
    private FirebaseFirestore mockFirestore;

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

    private ClientRepositoryImpl repository;

    private static final String TEST_AGENT_ID = "agent-xyz-123";
    private static final String OTHER_AGENT_ID = "agent-other-999";

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);

        when(mockFirestore.collection(ClientRepositoryImpl.COLLECTION_CLIENTS)).thenReturn(mockClientsCollection);
        when(mockFirestore.collection(ClientRepositoryImpl.COLLECTION_TRIPS)).thenReturn(mockTripsCollection);
        when(mockFirestore.collection(ClientRepositoryImpl.COLLECTION_PAYMENTS)).thenReturn(mockPaymentsCollection);
        when(mockFirestore.collection(ClientRepositoryImpl.COLLECTION_SUGGESTIONS)).thenReturn(mockSuggestionsCollection);

        when(mockFirestore.batch()).thenReturn(mockBatch);

        repository = new ClientRepositoryImpl(mockFirestore, mockAuthRepository);
    }

    // =========================================================================
    // 1. ClientWithStats Domain Model Tests
    // =========================================================================

    @Test
    public void testClientWithStats_constructorsAndProperties() {
        Client client = new Client("c1", TEST_AGENT_ID, "John Doe", "12345678",
                "john@test.com", "Tunis", "AB123456", Arrays.asList("beach"), new Date(), new Date());

        ClientWithStats stats = new ClientWithStats(client, 3);
        assertEquals(client, stats.getClient());
        assertEquals(3, stats.getTripCount());

        Client client2 = new Client("c2", TEST_AGENT_ID, "Jane Doe", "87654321",
                "jane@test.com", "Paris", "CD654321", Arrays.asList("culture"), new Date(), new Date());

        stats.setClient(client2);
        stats.setTripCount(5);
        assertEquals(client2, stats.getClient());
        assertEquals(5, stats.getTripCount());

        ClientWithStats statsCopy = new ClientWithStats(client2, 5);
        assertEquals(stats, statsCopy);
        assertEquals(stats.hashCode(), statsCopy.hashCode());
        assertTrue(stats.toString().contains("tripCount=5"));
        assertTrue(stats.toString().contains("Jane Doe"));

        ClientWithStats emptyStats = new ClientWithStats();
        assertNull(emptyStats.getClient());
        assertEquals(0, emptyStats.getTripCount());
        assertNotEquals(stats, emptyStats);
    }

    // =========================================================================
    // 2. ClientValidator - Phone Validation (CLI-03)
    // =========================================================================

    @Test
    public void testClientValidator_isValidPhone_validCases() {
        // Exactly 8 digits
        assertTrue(ClientValidator.isValidPhone("12345678"));
        assertTrue(ClientValidator.isValidPhone("87654321"));
        assertTrue(ClientValidator.isValidPhone("  98765432  ")); // whitespace trimmed

        // International format: leading '+' followed by 8 to 15 digits
        assertTrue(ClientValidator.isValidPhone("+12345678")); // '+' + 8 digits
        assertTrue(ClientValidator.isValidPhone("+21612345678")); // '+' + 11 digits
        assertTrue(ClientValidator.isValidPhone("+33123456789")); // '+' + 11 digits
        assertTrue(ClientValidator.isValidPhone("+123456789012345")); // '+' + 15 digits (max)
    }

    @Test
    public void testClientValidator_isValidPhone_invalidCases() {
        // Null or empty
        assertFalse(ClientValidator.isValidPhone(null));
        assertFalse(ClientValidator.isValidPhone(""));
        assertFalse(ClientValidator.isValidPhone("   "));

        // Too short / too long for local 8 digits
        assertFalse(ClientValidator.isValidPhone("1234567")); // 7 digits
        assertFalse(ClientValidator.isValidPhone("123456789")); // 9 digits without '+'

        // Too short / too long for international format
        assertFalse(ClientValidator.isValidPhone("+1234567")); // '+' + 7 digits (< 8)
        assertFalse(ClientValidator.isValidPhone("+1234567890123456")); // '+' + 16 digits (> 15)
        assertFalse(ClientValidator.isValidPhone("+")); // just '+'

        // Invalid characters
        assertFalse(ClientValidator.isValidPhone("1234abcd"));
        assertFalse(ClientValidator.isValidPhone("+1234567a"));
        assertFalse(ClientValidator.isValidPhone("1234-5678"));
        assertFalse(ClientValidator.isValidPhone("+216 12 34 56 78"));
    }

    // =========================================================================
    // 3. ClientValidator - Email Validation (CLI-03)
    // =========================================================================

    @Test
    public void testClientValidator_isValidEmail_optionalAllowed() {
        // CLI-03: null or empty is explicitly allowed
        assertTrue(ClientValidator.isValidEmail(null));
        assertTrue(ClientValidator.isValidEmail(""));
        assertTrue(ClientValidator.isValidEmail("   "));
    }

    @Test
    public void testClientValidator_isValidEmail_validFormats() {
        assertTrue(ClientValidator.isValidEmail("client@domain.com"));
        assertTrue(ClientValidator.isValidEmail("first.last@company.org"));
        assertTrue(ClientValidator.isValidEmail("user+tag@domain.net"));
        assertTrue(ClientValidator.isValidEmail("  user@domain.com  "));
    }

    @Test
    public void testClientValidator_isValidEmail_invalidFormats() {
        assertFalse(ClientValidator.isValidEmail("plainaddress"));
        assertFalse(ClientValidator.isValidEmail("client@"));
        assertFalse(ClientValidator.isValidEmail("@domain.com"));
        assertFalse(ClientValidator.isValidEmail("client@domain"));
        assertFalse(ClientValidator.isValidEmail("client@.com"));
        assertFalse(ClientValidator.isValidEmail("client@domain..com"));
    }

    // =========================================================================
    // 4. ClientValidator - Passport Validation (CLI-03)
    // =========================================================================

    @Test
    public void testClientValidator_isValidPassport_optionalAllowed() {
        // CLI-03: null or empty is explicitly allowed
        assertTrue(ClientValidator.isValidPassport(null));
        assertTrue(ClientValidator.isValidPassport(""));
        assertTrue(ClientValidator.isValidPassport("   "));
    }

    @Test
    public void testClientValidator_isValidPassport_validFormats() {
        // 6 to 9 letters and digits
        assertTrue(ClientValidator.isValidPassport("A12345")); // 6 chars
        assertTrue(ClientValidator.isValidPassport("AB12345")); // 7 chars
        assertTrue(ClientValidator.isValidPassport("AB123456")); // 8 chars
        assertTrue(ClientValidator.isValidPassport("ABC123456")); // 9 chars
        assertTrue(ClientValidator.isValidPassport("123456")); // 6 digits
        assertTrue(ClientValidator.isValidPassport("ABCDEF")); // 6 letters
        assertTrue(ClientValidator.isValidPassport("  AB123456  ")); // trimmed
    }

    @Test
    public void testClientValidator_isValidPassport_invalidFormats() {
        assertFalse(ClientValidator.isValidPassport("A1234")); // 5 chars (< 6)
        assertFalse(ClientValidator.isValidPassport("ABCDEFGHI1")); // 10 chars (> 9)
        assertFalse(ClientValidator.isValidPassport("AB-12345")); // contains hyphen
        assertFalse(ClientValidator.isValidPassport("AB 12345")); // contains space
        assertFalse(ClientValidator.isValidPassport("AB@12345")); // contains special char
    }

    // =========================================================================
    // 5. ClientValidator - Tastes Validation (CLI-02)
    // =========================================================================

    @Test
    public void testClientValidator_areTastesValid_optionalAllowed() {
        // Optional: null or empty list is valid
        assertTrue(ClientValidator.areTastesValid(null));
        assertTrue(ClientValidator.areTastesValid(Collections.emptyList()));
    }

    @Test
    public void testClientValidator_areTastesValid_validSets() {
        assertTrue(ClientValidator.areTastesValid(Arrays.asList("beach")));
        assertTrue(ClientValidator.areTastesValid(Arrays.asList("beach", "culture")));
        assertTrue(ClientValidator.areTastesValid(Arrays.asList(
                "beach", "culture", "adventure", "nature", "shopping", "relaxation"
        )));
        // Case-insensitivity and trimming
        assertTrue(ClientValidator.areTastesValid(Arrays.asList("BEACH", "Culture ", " adventure")));
    }

    @Test
    public void testClientValidator_areTastesValid_invalidSets() {
        assertFalse(ClientValidator.areTastesValid(Arrays.asList("space_travel")));
        assertFalse(ClientValidator.areTastesValid(Arrays.asList("beach", "unsupported_taste")));
        assertFalse(ClientValidator.areTastesValid(Arrays.asList("beach", null)));
    }

    // =========================================================================
    // 6. ClientValidator - Full Client Validation (validateClient)
    // =========================================================================

    @Test
    public void testClientValidator_validateClient_success() {
        Client client = new Client();
        client.setFullName("Jane Doe");
        client.setPhone("12345678");
        client.setEmail("jane@traveldesk.com");
        client.setPassportNumber("AB123456");
        client.setTastes(Arrays.asList("beach", "relaxation"));

        assertNull(ClientValidator.validateClient(client));
    }

    @Test
    public void testClientValidator_validateClient_successWithOnlyRequiredFields() {
        Client client = new Client();
        client.setFullName("Jane Doe");
        client.setPhone("+21612345678");
        // Optional fields left null
        assertNull(ClientValidator.validateClient(client));
    }

    @Test
    public void testClientValidator_validateClient_failureCases() {
        // Null client
        assertEquals(ClientValidator.ERROR_CLIENT_REQUIRED, ClientValidator.validateClient(null));

        // Missing full name
        Client client = new Client();
        client.setPhone("12345678");
        assertEquals(ClientValidator.ERROR_NAME_REQUIRED, ClientValidator.validateClient(client));
        client.setFullName("   ");
        assertEquals(ClientValidator.ERROR_NAME_REQUIRED, ClientValidator.validateClient(client));

        // Missing phone
        client.setFullName("Jane Doe");
        client.setPhone(null);
        assertEquals(ClientValidator.ERROR_PHONE_REQUIRED, ClientValidator.validateClient(client));
        client.setPhone("   ");
        assertEquals(ClientValidator.ERROR_PHONE_REQUIRED, ClientValidator.validateClient(client));

        // Invalid phone
        client.setPhone("12345");
        assertEquals(ClientValidator.ERROR_PHONE_INVALID, ClientValidator.validateClient(client));

        // Invalid email
        client.setPhone("12345678");
        client.setEmail("invalid-email");
        assertEquals(ClientValidator.ERROR_EMAIL_INVALID, ClientValidator.validateClient(client));

        // Invalid passport
        client.setEmail("jane@test.com");
        client.setPassportNumber("INVALID-TOO-LONG-123456");
        assertEquals(ClientValidator.ERROR_PASSPORT_INVALID, ClientValidator.validateClient(client));

        // Invalid tastes
        client.setPassportNumber("AB123456");
        client.setTastes(Arrays.asList("invalid_category"));
        assertEquals(ClientValidator.ERROR_TASTES_INVALID, ClientValidator.validateClient(client));
    }

    // =========================================================================
    // 7. ClientValidator - Passport Masking (CLI-09)
    // =========================================================================

    @Test
    public void testClientValidator_maskPassport() {
        assertNull(ClientValidator.maskPassport(null));
        assertEquals("", ClientValidator.maskPassport(""));
        assertEquals("12", ClientValidator.maskPassport("12"));
        assertEquals("123", ClientValidator.maskPassport("123"));

        // 6 characters -> 3 bullets + last 3
        assertEquals("\u2022\u2022\u2022456", ClientValidator.maskPassport("A12456"));
        // 8 characters -> 5 bullets + last 3
        assertEquals("\u2022\u2022\u2022\u2022\u2022456", ClientValidator.maskPassport("AB123456"));
        // 9 characters per CLI-09 brief example: "••••••789"
        assertEquals("\u2022\u2022\u2022\u2022\u2022\u2022789", ClientValidator.maskPassport("123456789"));
        assertEquals("••••••789", ClientValidator.maskPassport("123456789"));
    }

    // =========================================================================
    // 8. ClientRepository - Search Filtering (CLI-07, T-06)
    // =========================================================================

    @Test
    public void testFilterClients_emptyOrNullQuery_returnsAll() {
        List<Client> clients = Arrays.asList(
                new Client("1", TEST_AGENT_ID, "Alice Smith", "11112222", null, null, null, null, null, null),
                new Client("2", TEST_AGENT_ID, "Bob Jones", "33334444", null, null, null, null, null, null)
        );

        assertEquals(clients, repository.filterClients(clients, null));
        assertEquals(clients, repository.filterClients(clients, ""));
        assertEquals(clients, repository.filterClients(clients, "   "));
        assertTrue(repository.filterClients(null, "Alice").isEmpty());
    }

    @Test
    public void testFilterClients_byName_caseInsensitiveSubstring() {
        Client c1 = new Client("1", TEST_AGENT_ID, "Alice Wonderland", "11112222", null, null, null, null, null, null);
        Client c2 = new Client("2", TEST_AGENT_ID, "Bob Dylan", "33334444", null, null, null, null, null, null);
        Client c3 = new Client("3", TEST_AGENT_ID, "Charlie Brown", "55556666", null, null, null, null, null, null);

        List<Client> list = Arrays.asList(c1, c2, c3);

        // Case-insensitive full match
        List<Client> match1 = repository.filterClients(list, "alice");
        assertEquals(1, match1.size());
        assertEquals("Alice Wonderland", match1.get(0).getFullName());

        // Case-insensitive uppercase partial match
        List<Client> match2 = repository.filterClients(list, "WONDER");
        assertEquals(1, match2.size());
        assertEquals("Alice Wonderland", match2.get(0).getFullName());

        // Middle substring match
        List<Client> match3 = repository.filterClients(list, "lan");
        assertEquals(2, match3.size()); // Wonder'lan'd and Dy'lan'
        assertTrue(match3.contains(c1));
        assertTrue(match3.contains(c2));
    }

    @Test
    public void testFilterClients_byPhone_sanitizedSubstring() {
        Client c1 = new Client("1", TEST_AGENT_ID, "Alice", "+216 12 34 56 78", null, null, null, null, null, null);
        Client c2 = new Client("2", TEST_AGENT_ID, "Bob", "98765432", null, null, null, null, null, null);
        List<Client> list = Arrays.asList(c1, c2);

        // Match formatted phone with raw digits
        List<Client> match1 = repository.filterClients(list, "1234");
        assertEquals(1, match1.size());
        assertEquals("Alice", match1.get(0).getFullName());

        // Match formatted phone with formatted query
        List<Client> match2 = repository.filterClients(list, "12 34");
        assertEquals(1, match2.size());
        assertEquals("Alice", match2.get(0).getFullName());

        // Match with leading plus
        List<Client> match3 = repository.filterClients(list, "+216");
        assertEquals(1, match3.size());
        assertEquals("Alice", match3.get(0).getFullName());

        // Match raw phone with spaced query
        List<Client> match4 = repository.filterClients(list, "98 76");
        assertEquals(1, match4.size());
        assertEquals("Bob", match4.get(0).getFullName());

        // No match
        List<Client> noMatch = repository.filterClients(list, "0000");
        assertTrue(noMatch.isEmpty());
    }

    // =========================================================================
    // 9. ClientRepositoryImpl - Save Client Tests (CLI-01, BR-01)
    // =========================================================================

    @Test
    public void testSaveClient_unauthenticated_fails() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(null);

        Client client = new Client();
        client.setFullName("Jane Doe");
        client.setPhone("12345678");

        Task<String> task = repository.saveClient(client);
        assertNotNull(task);
        assertFalse(task.isSuccessful());
        assertTrue(task.getException() instanceof IllegalStateException);
    }

    @Test
    public void testSaveClient_validationFailure_fails() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        Client client = new Client(); // Missing required fullName and phone

        Task<String> task = repository.saveClient(client);
        assertNotNull(task);
        assertFalse(task.isSuccessful());
        assertTrue(task.getException() instanceof IllegalArgumentException);
    }

    @Test
    public void testSaveClient_success_generatesIdAndPersists() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        when(mockClientsCollection.document()).thenReturn(mockDocRef);
        when(mockDocRef.getId()).thenReturn("generated-client-id-777");

        @SuppressWarnings("unchecked")
        Task<Void> mockSetTask = mock(Task.class);
        when(mockDocRef.set(any(Client.class))).thenReturn(mockSetTask);

        @SuppressWarnings("unchecked")
        Task<String> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockSetTask).onSuccessTask(any());

        Client client = new Client();
        client.setFullName("Jane Doe");
        client.setPhone("12345678");

        Task<String> task = repository.saveClient(client);
        assertNotNull(task);
        assertEquals(mockReturnTask, task);

        // Verify agentId was set, timestamps were generated, and document ID was populated
        assertEquals(TEST_AGENT_ID, client.getAgentId());
        assertNotNull(client.getCreatedAt());
        assertNotNull(client.getUpdatedAt());
        assertEquals("generated-client-id-777", client.getId());
        verify(mockDocRef, times(1)).set(client);

        // Verify SuccessContinuation returns generated clientId
        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<Void, String>> captor = ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockSetTask).onSuccessTask(captor.capture());

        Task<String> continuationTask = captor.getValue().then(null);
        assertNotNull(continuationTask);
        assertTrue(continuationTask.isSuccessful());
        assertEquals("generated-client-id-777", continuationTask.getResult());
    }

    @Test
    public void testSaveClient_success_preservesExistingId() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        when(mockClientsCollection.document("custom-id-888")).thenReturn(mockDocRef);
        when(mockDocRef.getId()).thenReturn("custom-id-888");

        @SuppressWarnings("unchecked")
        Task<Void> mockSetTask = mock(Task.class);
        when(mockDocRef.set(any(Client.class))).thenReturn(mockSetTask);

        @SuppressWarnings("unchecked")
        Task<String> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockSetTask).onSuccessTask(any());

        Client client = new Client();
        client.setId("custom-id-888");
        client.setFullName("Jane Doe");
        client.setPhone("12345678");

        Task<String> task = repository.saveClient(client);
        assertNotNull(task);
        verify(mockClientsCollection, times(1)).document("custom-id-888");
        verify(mockDocRef, times(1)).set(client);
    }

    // =========================================================================
    // 10. ClientRepositoryImpl - Update Client Tests (CLI-01, BR-01)
    // =========================================================================

    @Test
    public void testUpdateClient_unauthenticated_fails() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(null);

        Client client = new Client();
        client.setId("client-123");
        client.setFullName("Jane Doe");
        client.setPhone("12345678");

        Task<Void> task = repository.updateClient(client);
        assertNotNull(task);
        assertFalse(task.isSuccessful());
        assertTrue(task.getException() instanceof IllegalStateException);
    }

    @Test
    public void testUpdateClient_missingIdOrInvalid_fails() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        // Missing ID
        Client noId = new Client();
        noId.setFullName("Jane Doe");
        noId.setPhone("12345678");
        Task<Void> task1 = repository.updateClient(noId);
        assertNotNull(task1);
        assertFalse(task1.isSuccessful());

        // Invalid fields
        Client invalidPhone = new Client();
        invalidPhone.setId("client-123");
        invalidPhone.setFullName("Jane Doe");
        invalidPhone.setPhone("short");
        Task<Void> task2 = repository.updateClient(invalidPhone);
        assertNotNull(task2);
        assertFalse(task2.isSuccessful());
    }

    @Test
    public void testUpdateClient_success_updatesDocumentAndTimestamp() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        when(mockClientsCollection.document("client-123")).thenReturn(mockDocRef);

        @SuppressWarnings("unchecked")
        Task<Void> mockSetTask = mock(Task.class);
        when(mockDocRef.set(any(Client.class))).thenReturn(mockSetTask);

        Client client = new Client();
        client.setId("client-123");
        client.setFullName("Jane Doe Updated");
        client.setPhone("+21612345678");

        Task<Void> task = repository.updateClient(client);
        assertEquals(mockSetTask, task);
        assertEquals(TEST_AGENT_ID, client.getAgentId());
        assertNotNull(client.getUpdatedAt());
        verify(mockClientsCollection).document("client-123");
        verify(mockDocRef).set(client);
    }

    // =========================================================================
    // 11. ClientRepositoryImpl - Get Client By ID Tests (BR-01 Isolation)
    // =========================================================================

    @Test
    public void testGetClientById_unauthenticatedOrEmptyId_fails() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(null);
        Task<Client> task1 = repository.getClientById("client-123");
        assertFalse(task1.isSuccessful());

        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        Task<Client> task2 = repository.getClientById(null);
        assertFalse(task2.isSuccessful());
        Task<Client> task3 = repository.getClientById("   ");
        assertFalse(task3.isSuccessful());
    }

    @Test
    public void testGetClientById_successAndIsolation() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        when(mockClientsCollection.document("client-123")).thenReturn(mockDocRef);

        @SuppressWarnings("unchecked")
        Task<DocumentSnapshot> mockGetTask = mock(Task.class);
        when(mockDocRef.get()).thenReturn(mockGetTask);

        @SuppressWarnings("unchecked")
        Task<Client> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockGetTask).onSuccessTask(any());

        Task<Client> task = repository.getClientById("client-123");
        assertEquals(mockReturnTask, task);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<DocumentSnapshot, Client>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockGetTask).onSuccessTask(captor.capture());

        // Case A: Non-existent document -> returns null
        when(mockDocSnapshot.exists()).thenReturn(false);
        Task<Client> notFoundTask = captor.getValue().then(mockDocSnapshot);
        assertNotNull(notFoundTask);
        assertTrue(notFoundTask.isSuccessful());
        assertNull(notFoundTask.getResult());

        // Case B: Document owned by DIFFERENT agent (BR-01 isolation) -> returns null
        when(mockDocSnapshot.exists()).thenReturn(true);
        when(mockDocSnapshot.getId()).thenReturn("client-123");
        Client otherAgentClient = new Client("client-123", OTHER_AGENT_ID, "Intruder", "12345678",
                null, null, null, null, null, null);
        when(mockDocSnapshot.toObject(Client.class)).thenReturn(otherAgentClient);

        Task<Client> isolatedTask = captor.getValue().then(mockDocSnapshot);
        assertNotNull(isolatedTask);
        assertTrue(isolatedTask.isSuccessful());
        assertNull(isolatedTask.getResult()); // Cross-agent data isolated!

        // Case C: Document owned by current agent -> returns client
        Client ownedClient = new Client("client-123", TEST_AGENT_ID, "Alice", "12345678",
                null, null, null, null, null, null);
        when(mockDocSnapshot.toObject(Client.class)).thenReturn(ownedClient);

        Task<Client> ownedTask = captor.getValue().then(mockDocSnapshot);
        assertNotNull(ownedTask);
        assertTrue(ownedTask.isSuccessful());
        assertEquals(ownedClient, ownedTask.getResult());
        assertEquals("client-123", ownedTask.getResult().getId());
    }

    // =========================================================================
    // 12. ClientRepositoryImpl - Get Clients Tests (CLI-06 Sorting & BR-01)
    // =========================================================================

    @Test
    public void testGetClients_unauthenticated_fails() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(null);
        Task<List<Client>> task = repository.getClients();
        assertFalse(task.isSuccessful());
    }

    @Test
    public void testGetClients_success_queriesWithIsolationAndAscendingOrder() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);

        when(mockClientsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockQuery);
        when(mockQuery.orderBy("fullName", Query.Direction.ASCENDING)).thenReturn(mockQuery);

        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockQueryTask = mock(Task.class);
        when(mockQuery.get()).thenReturn(mockQueryTask);

        @SuppressWarnings("unchecked")
        Task<List<Client>> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockQueryTask).onSuccessTask(any());

        Task<List<Client>> task = repository.getClients();
        assertEquals(mockReturnTask, task);

        verify(mockClientsCollection).whereEqualTo("agentId", TEST_AGENT_ID);
        verify(mockQuery).orderBy("fullName", Query.Direction.ASCENDING);

        // Verify continuation transforms QuerySnapshot to List<Client>
        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<QuerySnapshot, List<Client>>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockQueryTask).onSuccessTask(captor.capture());

        DocumentSnapshot doc1 = mock(DocumentSnapshot.class);
        when(doc1.getId()).thenReturn("c1");
        Client client1 = new Client("c1", TEST_AGENT_ID, "Alice", "11112222", null, null, null, null, null, null);
        when(doc1.toObject(Client.class)).thenReturn(client1);

        DocumentSnapshot doc2 = mock(DocumentSnapshot.class);
        when(doc2.getId()).thenReturn("c2");
        Client client2 = new Client("c2", TEST_AGENT_ID, "Bob", "33334444", null, null, null, null, null, null);
        when(doc2.toObject(Client.class)).thenReturn(client2);

        when(mockQuerySnapshot.getDocuments()).thenReturn(Arrays.asList(doc1, doc2));

        Task<List<Client>> resultTask = captor.getValue().then(mockQuerySnapshot);
        assertNotNull(resultTask);
        assertTrue(resultTask.isSuccessful());
        assertEquals(2, resultTask.getResult().size());
        assertEquals("Alice", resultTask.getResult().get(0).getFullName());
        assertEquals("Bob", resultTask.getResult().get(1).getFullName());
    }

    // =========================================================================
    // 13. ClientRepositoryImpl - Get Clients With Stats Tests (CLI-06)
    // =========================================================================

    @Test
    public void testGetClientsWithStats_unauthenticated_fails() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(null);
        Task<List<ClientWithStats>> task = repository.getClientsWithStats();
        assertFalse(task.isSuccessful());
    }

    @Test
    public void testCombineClientsWithTripCounts_resolvesTripCounts() {
        Client c1 = new Client("c1", TEST_AGENT_ID, "Alice", "11112222", null, null, null, null, null, null);
        Client c2 = new Client("c2", TEST_AGENT_ID, "Bob", "33334444", null, null, null, null, null, null);
        Client c3 = new Client("c3", TEST_AGENT_ID, "Charlie", "55556666", null, null, null, null, null, null);

        DocumentSnapshot t1 = mock(DocumentSnapshot.class);
        when(t1.getString("clientId")).thenReturn("c1");
        DocumentSnapshot t2 = mock(DocumentSnapshot.class);
        when(t2.getString("clientId")).thenReturn("c1");
        DocumentSnapshot t3 = mock(DocumentSnapshot.class);
        when(t3.getString("clientId")).thenReturn("c2");

        QuerySnapshot tripsSnapshot = mock(QuerySnapshot.class);
        when(tripsSnapshot.getDocuments()).thenReturn(Arrays.asList(t1, t2, t3));

        List<ClientWithStats> stats = repository.combineClientsWithTripCounts(Arrays.asList(c1, c2, c3), tripsSnapshot);

        assertEquals(3, stats.size());
        // c1 has 2 trips
        assertEquals("Alice", stats.get(0).getClient().getFullName());
        assertEquals(2, stats.get(0).getTripCount());

        // c2 has 1 trip
        assertEquals("Bob", stats.get(1).getClient().getFullName());
        assertEquals(1, stats.get(1).getTripCount());

        // c3 has 0 trips
        assertEquals("Charlie", stats.get(2).getClient().getFullName());
        assertEquals(0, stats.get(2).getTripCount());
    }

    @Test
    public void testCombineClientsWithTripCounts_nullSnapshotOrEmptyClients() {
        List<ClientWithStats> emptyStats = repository.combineClientsWithTripCounts(null, null);
        assertTrue(emptyStats.isEmpty());

        Client c1 = new Client("c1", TEST_AGENT_ID, "Alice", "11112222", null, null, null, null, null, null);
        List<ClientWithStats> stats = repository.combineClientsWithTripCounts(Arrays.asList(c1), null);
        assertEquals(1, stats.size());
        assertEquals(0, stats.get(0).getTripCount());
    }

    // =========================================================================
    // 14. ClientRepositoryImpl - Cascade Deletion Engine (BR-08, CLI-05, T-11)
    // =========================================================================

    @Test
    public void testDeleteClientCascade_unauthenticatedOrEmptyId_fails() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(null);
        Task<Void> task1 = repository.deleteClientCascade("client-123");
        assertFalse(task1.isSuccessful());

        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        Task<Void> task2 = repository.deleteClientCascade(null);
        assertFalse(task2.isSuccessful());
        Task<Void> task3 = repository.deleteClientCascade("   ");
        assertFalse(task3.isSuccessful());
    }

    @Test
    public void testPopulateCascadeBatch_deletesClientAndAllChildRecords() {
        String clientId = "client-to-delete";

        // Setup mock DocumentReferences for trips, payments, suggestions
        DocumentReference clientDocRef = mock(DocumentReference.class);
        when(mockClientsCollection.document(clientId)).thenReturn(clientDocRef);

        DocumentSnapshot tripDoc1 = mock(DocumentSnapshot.class);
        DocumentReference tripRef1 = mock(DocumentReference.class);
        when(tripDoc1.getReference()).thenReturn(tripRef1);

        DocumentSnapshot tripDoc2 = mock(DocumentSnapshot.class);
        DocumentReference tripRef2 = mock(DocumentReference.class);
        when(tripDoc2.getReference()).thenReturn(tripRef2);

        QuerySnapshot tripsSnapshot = mock(QuerySnapshot.class);
        when(tripsSnapshot.getDocuments()).thenReturn(Arrays.asList(tripDoc1, tripDoc2));

        DocumentSnapshot paymentDoc1 = mock(DocumentSnapshot.class);
        DocumentReference paymentRef1 = mock(DocumentReference.class);
        when(paymentDoc1.getReference()).thenReturn(paymentRef1);

        QuerySnapshot paymentsSnapshot = mock(QuerySnapshot.class);
        when(paymentsSnapshot.getDocuments()).thenReturn(Arrays.asList(paymentDoc1));

        DocumentSnapshot suggestionDoc1 = mock(DocumentSnapshot.class);
        DocumentReference suggestionRef1 = mock(DocumentReference.class);
        when(suggestionDoc1.getReference()).thenReturn(suggestionRef1);

        QuerySnapshot suggestionsSnapshot = mock(QuerySnapshot.class);
        when(suggestionsSnapshot.getDocuments()).thenReturn(Arrays.asList(suggestionDoc1));

        // Execute batch population
        repository.populateCascadeBatch(mockBatch, clientId, tripsSnapshot, paymentsSnapshot, suggestionsSnapshot);

        // Verify client document delete
        verify(mockClientsCollection).document(clientId);
        verify(mockBatch, times(1)).delete(clientDocRef);

        // Verify all child trip documents deleted
        verify(mockBatch, times(1)).delete(tripRef1);
        verify(mockBatch, times(1)).delete(tripRef2);

        // Verify all child payment documents deleted
        verify(mockBatch, times(1)).delete(paymentRef1);

        // Verify all child suggestion documents deleted
        verify(mockBatch, times(1)).delete(suggestionRef1);

        // Total batch deletes = 1 client + 2 trips + 1 payment + 1 suggestion = 5 deletes
        verify(mockBatch, times(5)).delete(any(DocumentReference.class));
    }

    @Test
    public void testDeleteClientCascade_queriesChildCollectionsAndCommitsBatch() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        String clientId = "target-client-id";

        // Mock trips query
        Query mockTripsQuery1 = mock(Query.class);
        Query mockTripsQuery2 = mock(Query.class);
        when(mockTripsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockTripsQuery1);
        when(mockTripsQuery1.whereEqualTo("clientId", clientId)).thenReturn(mockTripsQuery2);
        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockTripsTask = mock(Task.class);
        when(mockTripsQuery2.get()).thenReturn(mockTripsTask);

        // Mock payments query
        Query mockPaymentsQuery1 = mock(Query.class);
        Query mockPaymentsQuery2 = mock(Query.class);
        when(mockPaymentsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockPaymentsQuery1);
        when(mockPaymentsQuery1.whereEqualTo("clientId", clientId)).thenReturn(mockPaymentsQuery2);
        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockPaymentsTask = mock(Task.class);
        when(mockPaymentsQuery2.get()).thenReturn(mockPaymentsTask);

        // Mock suggestions query
        Query mockSuggestionsQuery1 = mock(Query.class);
        Query mockSuggestionsQuery2 = mock(Query.class);
        when(mockSuggestionsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockSuggestionsQuery1);
        when(mockSuggestionsQuery1.whereEqualTo("clientId", clientId)).thenReturn(mockSuggestionsQuery2);
        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockSuggestionsTask = mock(Task.class);
        when(mockSuggestionsQuery2.get()).thenReturn(mockSuggestionsTask);

        @SuppressWarnings("unchecked")
        Task<Void> mockFinalTask = mock(Task.class);
        doReturn(mockFinalTask).when(mockTripsTask).onSuccessTask(any());
        doReturn(mockFinalTask).when(mockPaymentsTask).onSuccessTask(any());
        doReturn(mockFinalTask).when(mockSuggestionsTask).onSuccessTask(any());
        when(mockBatch.commit()).thenReturn(mockFinalTask);

        Task<Void> resultTask = repository.deleteClientCascade(clientId);
        assertEquals(mockFinalTask, resultTask);

        // Verify all 3 child queries enforced BR-01 agentId == currentAgentId and clientId == clientId
        verify(mockTripsCollection).whereEqualTo("agentId", TEST_AGENT_ID);
        verify(mockTripsQuery1).whereEqualTo("clientId", clientId);

        verify(mockPaymentsCollection).whereEqualTo("agentId", TEST_AGENT_ID);
        verify(mockPaymentsQuery1).whereEqualTo("clientId", clientId);

        verify(mockSuggestionsCollection).whereEqualTo("agentId", TEST_AGENT_ID);
        verify(mockSuggestionsQuery1).whereEqualTo("clientId", clientId);

        // Verify continuation nesting leads to batch commit
        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<QuerySnapshot, Void>> tripsCaptor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockTripsTask).onSuccessTask(tripsCaptor.capture());

        tripsCaptor.getValue().then(mock(QuerySnapshot.class));
        verify(mockPaymentsTask).onSuccessTask(any());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<QuerySnapshot, Void>> paymentsCaptor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockPaymentsTask).onSuccessTask(paymentsCaptor.capture());

        paymentsCaptor.getValue().then(mock(QuerySnapshot.class));
        verify(mockSuggestionsTask).onSuccessTask(any());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<QuerySnapshot, Void>> suggestionsCaptor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockSuggestionsTask).onSuccessTask(suggestionsCaptor.capture());

        // Simulating the final continuation inside suggestions
        when(mockClientsCollection.document(clientId)).thenReturn(mockDocRef);
        Task<Void> commitTask = suggestionsCaptor.getValue().then(mock(QuerySnapshot.class));
        assertEquals(mockFinalTask, commitTask);
        verify(mockBatch).commit();
    }

    @Test
    public void testGetClientsUnorderedFallback_queriesWithoutOrderByAndSortsInMemory() throws Exception {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        when(mockClientsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockQuery);

        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockQueryTask = mock(Task.class);
        when(mockQuery.get()).thenReturn(mockQueryTask);

        @SuppressWarnings("unchecked")
        Task<List<Client>> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockQueryTask).onSuccessTask(any());

        Task<List<Client>> task = repository.getClientsUnorderedFallback();
        assertEquals(mockReturnTask, task);

        verify(mockClientsCollection).whereEqualTo("agentId", TEST_AGENT_ID);
        verify(mockQuery, org.mockito.Mockito.never()).orderBy(anyString(), any());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<QuerySnapshot, List<Client>>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockQueryTask).onSuccessTask(captor.capture());

        DocumentSnapshot docZ = mock(DocumentSnapshot.class);
        when(docZ.getId()).thenReturn("c2");
        Client clientZ = new Client("c2", TEST_AGENT_ID, "Zied", "33334444", null, null, null, null, null, null);
        when(docZ.toObject(Client.class)).thenReturn(clientZ);

        DocumentSnapshot docA = mock(DocumentSnapshot.class);
        when(docA.getId()).thenReturn("c1");
        Client clientA = new Client("c1", TEST_AGENT_ID, "Amira", "11112222", null, null, null, null, null, null);
        when(docA.toObject(Client.class)).thenReturn(clientA);

        when(mockQuerySnapshot.getDocuments()).thenReturn(Arrays.asList(docZ, docA));

        Task<List<Client>> resultTask = captor.getValue().then(mockQuerySnapshot);
        assertNotNull(resultTask);
        assertTrue(resultTask.isSuccessful());
        assertEquals(2, resultTask.getResult().size());
        assertEquals("Amira", resultTask.getResult().get(0).getFullName());
        assertEquals("Zied", resultTask.getResult().get(1).getFullName());
    }
}
