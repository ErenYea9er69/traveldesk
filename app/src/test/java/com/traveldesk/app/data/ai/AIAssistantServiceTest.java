package com.traveldesk.app.data.ai;

import com.google.android.gms.tasks.SuccessContinuation;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.traveldesk.app.data.repository.AuthRepository;
import com.traveldesk.app.domain.model.AIQueryRequest;
import com.traveldesk.app.domain.model.AISuggestion;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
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
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Comprehensive test suite for Task 7: Gemini AI Destination Assistant Engine:
 * 1. AIPromptBuilder Section 10.1 prompt construction
 * 2. AIQueryRequest validation (AI-01)
 * 3. AIResponseValidator strict JSON schema validation, markdown fence stripping (T-07, Section 10.3)
 * 4. AIResponseValidator past destination exclusion (AI-09, T-09)
 * 5. GeminiAIAssistantImpl 1 automatic retry on failure (AI-04, 10.3, T-08)
 * 6. Cloud Firestore aiSuggestions operations (AI-06, AI-10, BR-01)
 */
public class AIAssistantServiceTest {

    private static final String TEST_AGENT_ID = "agent-ai-001";
    private static final String TEST_CLIENT_ID = "client-ai-002";

    private static final String VALID_RAW_JSON = "[\n" +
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
    private AuthRepository mockAuthRepository;

    @Mock
    private CollectionReference mockSuggestionsCollection;

    @Mock
    private DocumentReference mockDocRef;

    @Mock
    private Query mockQuery;

    @Mock
    private QuerySnapshot mockQuerySnapshot;

    @Mock
    private DocumentSnapshot mockDocSnapshot;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);

        when(mockAuthRepository.getCurrentAgentId()).thenReturn(TEST_AGENT_ID);
        when(mockFirestore.collection(GeminiAIAssistantImpl.COLLECTION_AI_SUGGESTIONS)).thenReturn(mockSuggestionsCollection);
        when(mockSuggestionsCollection.document()).thenReturn(mockDocRef);
        when(mockSuggestionsCollection.document(anyString())).thenReturn(mockDocRef);
        when(mockDocRef.getId()).thenReturn("suggestion-doc-123");
    }

    // =========================================================================
    // 1. AIPromptBuilder Tests (Section 10.1)
    // =========================================================================

    @Test
    public void testPromptBuilderContainsAllRequiredFields() {
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId(TEST_CLIENT_ID)
                .budget(new BigDecimal("3500.000"))
                .season("spring")
                .durationDays(7)
                .travelers(2)
                .tastes(Arrays.asList("Culture", "Historical monuments", "Gastronomy"))
                .pastDestinations(Arrays.asList("Istanbul", "Rome"))
                .build();

        String prompt = AIPromptBuilder.buildPrompt(request);

        assertNotNull(prompt);
        assertTrue("Must state role as travel advisor", prompt.contains("expert travel advisor"));
        assertTrue("Must include budget in TND", prompt.contains("3500.000 TND"));
        assertTrue("Must include season", prompt.contains("spring"));
        assertTrue("Must include duration in days", prompt.contains("7 days"));
        assertTrue("Must include traveler count", prompt.contains("2 persons"));
        assertTrue("Must include client tastes", prompt.contains("Culture, Historical monuments, Gastronomy"));
        assertTrue("Must list past destinations to exclude", prompt.contains("Istanbul, Rome"));
        assertTrue("Must demand raw JSON array of 3 objects", prompt.contains("raw JSON array of exactly 3 destination objects"));
        assertTrue("Must define country key", prompt.contains("\"country\""));
        assertTrue("Must define city key", prompt.contains("\"city\""));
        assertTrue("Must define reason key", prompt.contains("\"reason\""));
        assertTrue("Must define estimatedPrice key", prompt.contains("\"estimatedPrice\""));
        assertTrue("Must state estimatedPrice covers all travelers", prompt.contains("covering all 2 travelers"));
        assertTrue("Must state price > 0", prompt.contains("must be > 0"));
        assertTrue("Must forbid previous destinations", prompt.contains("DO NOT suggest any destination listed in past destinations"));
        assertTrue("Must demand raw JSON only without markdown or extra text", prompt.contains("Do not include markdown code fences"));
    }

    @Test
    public void testPromptBuilderHandlesEmptyTastesAndPastDestinations() {
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId(TEST_CLIENT_ID)
                .budget(new BigDecimal("1200"))
                .season("summer")
                .durationDays(5)
                .travelers(1)
                .build();

        String prompt = AIPromptBuilder.buildPrompt(request);

        assertNotNull(prompt);
        assertTrue("Should handle empty tastes", prompt.contains("None specified"));
        assertTrue("Should handle empty past destinations", prompt.contains("None"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testPromptBuilderThrowsOnNullRequest() {
        AIPromptBuilder.buildPrompt(null);
    }

    // =========================================================================
    // 2. AIQueryRequest Parameter Validation Tests (AI-01)
    // =========================================================================

    @Test
    public void testQueryRequestValidationSuccess() {
        AIQueryRequest request = new AIQueryRequest(
                "client-1", new BigDecimal("1500"), "winter", 10, 4,
                Collections.singletonList("Ski"), Collections.singletonList("Chamonix")
        );
        request.validate();
        assertEquals("client-1", request.getClientId());
        assertEquals(new BigDecimal("1500"), request.getBudget());
        assertEquals("winter", request.getSeason());
        assertEquals(10, request.getDurationDays());
        assertEquals(4, request.getTravelers());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testQueryRequestRejectsNullClientId() {
        new AIQueryRequest(null, new BigDecimal("1000"), "spring", 7, 2, null, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testQueryRequestRejectsEmptyClientId() {
        new AIQueryRequest("   ", new BigDecimal("1000"), "spring", 7, 2, null, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testQueryRequestRejectsZeroBudget() {
        new AIQueryRequest("client-1", BigDecimal.ZERO, "spring", 7, 2, null, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testQueryRequestRejectsNegativeBudget() {
        new AIQueryRequest("client-1", new BigDecimal("-100"), "spring", 7, 2, null, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testQueryRequestRejectsInvalidSeason() {
        new AIQueryRequest("client-1", new BigDecimal("1000"), "monsoon", 7, 2, null, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testQueryRequestRejectsZeroDuration() {
        new AIQueryRequest("client-1", new BigDecimal("1000"), "autumn", 0, 2, null, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testQueryRequestRejectsDurationOver30() {
        new AIQueryRequest("client-1", new BigDecimal("1000"), "autumn", 31, 2, null, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testQueryRequestRejectsZeroTravelers() {
        new AIQueryRequest("client-1", new BigDecimal("1000"), "summer", 7, 0, null, null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testQueryRequestRejectsTravelersOver10() {
        new AIQueryRequest("client-1", new BigDecimal("1000"), "summer", 7, 11, null, null);
    }

    // =========================================================================
    // 3. AIResponseValidator Tests (Section 10.3, T-07, T-09)
    // =========================================================================

    @Test
    public void testResponseValidatorParsesValidThreeItems() throws Exception {
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId(TEST_CLIENT_ID)
                .budget(new BigDecimal("3000"))
                .season("spring")
                .durationDays(7)
                .travelers(2)
                .build();

        List<AISuggestion> list = AIResponseValidator.validateAndParse(VALID_RAW_JSON, request, TEST_AGENT_ID);

        assertNotNull(list);
        assertEquals(3, list.size());

        AISuggestion s1 = list.get(0);
        assertEquals("Italy", s1.getCountry());
        assertEquals("Rome", s1.getCity());
        assertTrue(s1.getReason().contains("Ancient Roman history"));
        assertEquals(new BigDecimal("2400.000"), s1.getEstimatedPrice());
        assertEquals(TEST_AGENT_ID, s1.getAgentId());
        assertEquals(TEST_CLIENT_ID, s1.getClientId());
        assertEquals("spring", s1.getSeason());
        assertEquals(7, s1.getDurationDays());
        assertEquals(2, s1.getTravelers());
        assertNull(s1.getConvertedTripId());
        assertFalse(s1.isConverted());

        AISuggestion s2 = list.get(1);
        assertEquals("Spain", s2.getCountry());
        assertEquals("Barcelona", s2.getCity());
        assertEquals(new BigDecimal("2850.500"), s2.getEstimatedPrice());

        AISuggestion s3 = list.get(2);
        assertEquals("Greece", s3.getCountry());
        assertEquals("Athens", s3.getCity());
        assertEquals(new BigDecimal("2100.000"), s3.getEstimatedPrice());
    }

    @Test
    public void testResponseValidatorStripsMarkdownCodeFences() throws Exception {
        String wrappedJson = "```json\n" + VALID_RAW_JSON + "\n```";

        List<AISuggestion> list = AIResponseValidator.validateAndParse(wrappedJson, null, TEST_AGENT_ID);
        assertEquals(3, list.size());
        assertEquals("Rome", list.get(0).getCity());
    }

    @Test
    public void testResponseValidatorStripsGenericCodeFencesAndSurroundingText() throws Exception {
        String fencedWithPreamble = "Here are 3 recommendations for your client:\n```\n" +
                VALID_RAW_JSON + "\n```\nHope this helps!";

        List<AISuggestion> list = AIResponseValidator.validateAndParse(fencedWithPreamble, null, TEST_AGENT_ID);
        assertEquals(3, list.size());
        assertEquals("Barcelona", list.get(1).getCity());
    }

    @Test(expected = AIValidationException.class)
    public void testResponseValidatorRejectsMalformedJson() throws Exception {
        String malformed = "[{\"country\": \"France\", \"city\": \"Paris\"";
        AIResponseValidator.validateAndParse(malformed, null, TEST_AGENT_ID);
    }

    @Test(expected = AIValidationException.class)
    public void testResponseValidatorRejectsRootObjectNotArray() throws Exception {
        String rootObject = "{\"destinations\": []}";
        AIResponseValidator.validateAndParse(rootObject, null, TEST_AGENT_ID);
    }

    @Test
    public void testResponseValidatorRejectsArrayLengthNotThree() {
        // 2 items
        String twoItems = "[\n" +
                "  {\"country\":\"A\",\"city\":\"B\",\"reason\":\"R\",\"estimatedPrice\":100},\n" +
                "  {\"country\":\"C\",\"city\":\"D\",\"reason\":\"R\",\"estimatedPrice\":200}\n" +
                "]";
        try {
            AIResponseValidator.validateAndParse(twoItems, null, TEST_AGENT_ID);
            fail("Expected AIValidationException for 2 items");
        } catch (AIValidationException e) {
            assertTrue(e.getMessage().contains("Expected exactly 3 destination objects"));
        }

        // 4 items
        String fourItems = "[\n" +
                "  {\"country\":\"A\",\"city\":\"B\",\"reason\":\"R\",\"estimatedPrice\":100},\n" +
                "  {\"country\":\"C\",\"city\":\"D\",\"reason\":\"R\",\"estimatedPrice\":200},\n" +
                "  {\"country\":\"E\",\"city\":\"F\",\"reason\":\"R\",\"estimatedPrice\":300},\n" +
                "  {\"country\":\"G\",\"city\":\"H\",\"reason\":\"R\",\"estimatedPrice\":400}\n" +
                "]";
        try {
            AIResponseValidator.validateAndParse(fourItems, null, TEST_AGENT_ID);
            fail("Expected AIValidationException for 4 items");
        } catch (AIValidationException e) {
            assertTrue(e.getMessage().contains("Expected exactly 3 destination objects"));
        }
    }

    @Test(expected = AIValidationException.class)
    public void testResponseValidatorRejectsEmptyCountry() throws Exception {
        String json = "[\n" +
                "  {\"country\":\"\",\"city\":\"Rome\",\"reason\":\"Hist\",\"estimatedPrice\":1000},\n" +
                "  {\"country\":\"Spain\",\"city\":\"Madrid\",\"reason\":\"Art\",\"estimatedPrice\":1200},\n" +
                "  {\"country\":\"Greece\",\"city\":\"Athens\",\"reason\":\"Sights\",\"estimatedPrice\":1100}\n" +
                "]";
        AIResponseValidator.validateAndParse(json, null, TEST_AGENT_ID);
    }

    @Test(expected = AIValidationException.class)
    public void testResponseValidatorRejectsEmptyCity() throws Exception {
        String json = "[\n" +
                "  {\"country\":\"Italy\",\"city\":\"   \",\"reason\":\"Hist\",\"estimatedPrice\":1000},\n" +
                "  {\"country\":\"Spain\",\"city\":\"Madrid\",\"reason\":\"Art\",\"estimatedPrice\":1200},\n" +
                "  {\"country\":\"Greece\",\"city\":\"Athens\",\"reason\":\"Sights\",\"estimatedPrice\":1100}\n" +
                "]";
        AIResponseValidator.validateAndParse(json, null, TEST_AGENT_ID);
    }

    @Test(expected = AIValidationException.class)
    public void testResponseValidatorRejectsEmptyReason() throws Exception {
        String json = "[\n" +
                "  {\"country\":\"Italy\",\"city\":\"Rome\",\"reason\":\"\",\"estimatedPrice\":1000},\n" +
                "  {\"country\":\"Spain\",\"city\":\"Madrid\",\"reason\":\"Art\",\"estimatedPrice\":1200},\n" +
                "  {\"country\":\"Greece\",\"city\":\"Athens\",\"reason\":\"Sights\",\"estimatedPrice\":1100}\n" +
                "]";
        AIResponseValidator.validateAndParse(json, null, TEST_AGENT_ID);
    }

    @Test(expected = AIValidationException.class)
    public void testResponseValidatorRejectsMissingPrice() throws Exception {
        String json = "[\n" +
                "  {\"country\":\"Italy\",\"city\":\"Rome\",\"reason\":\"Hist\"},\n" +
                "  {\"country\":\"Spain\",\"city\":\"Madrid\",\"reason\":\"Art\",\"estimatedPrice\":1200},\n" +
                "  {\"country\":\"Greece\",\"city\":\"Athens\",\"reason\":\"Sights\",\"estimatedPrice\":1100}\n" +
                "]";
        AIResponseValidator.validateAndParse(json, null, TEST_AGENT_ID);
    }

    @Test(expected = AIValidationException.class)
    public void testResponseValidatorRejectsZeroPrice() throws Exception {
        String json = "[\n" +
                "  {\"country\":\"Italy\",\"city\":\"Rome\",\"reason\":\"Hist\",\"estimatedPrice\":0},\n" +
                "  {\"country\":\"Spain\",\"city\":\"Madrid\",\"reason\":\"Art\",\"estimatedPrice\":1200},\n" +
                "  {\"country\":\"Greece\",\"city\":\"Athens\",\"reason\":\"Sights\",\"estimatedPrice\":1100}\n" +
                "]";
        AIResponseValidator.validateAndParse(json, null, TEST_AGENT_ID);
    }

    @Test(expected = AIValidationException.class)
    public void testResponseValidatorRejectsNegativePrice() throws Exception {
        String json = "[\n" +
                "  {\"country\":\"Italy\",\"city\":\"Rome\",\"reason\":\"Hist\",\"estimatedPrice\":-250},\n" +
                "  {\"country\":\"Spain\",\"city\":\"Madrid\",\"reason\":\"Art\",\"estimatedPrice\":1200},\n" +
                "  {\"country\":\"Greece\",\"city\":\"Athens\",\"reason\":\"Sights\",\"estimatedPrice\":1100}\n" +
                "]";
        AIResponseValidator.validateAndParse(json, null, TEST_AGENT_ID);
    }

    @Test
    public void testResponseValidatorRejectsPastDestinationExactMatch() {
        // T-09: A client already has an Istanbul trip. Suggestion proposing Istanbul must be rejected.
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId(TEST_CLIENT_ID)
                .budget(new BigDecimal("2000"))
                .season("spring")
                .pastDestinations(Collections.singletonList("Istanbul"))
                .build();

        String json = "[\n" +
                "  {\"country\":\"Turkey\",\"city\":\"Istanbul\",\"reason\":\"Historic bazaars\",\"estimatedPrice\":1500},\n" +
                "  {\"country\":\"Spain\",\"city\":\"Madrid\",\"reason\":\"Art\",\"estimatedPrice\":1200},\n" +
                "  {\"country\":\"Greece\",\"city\":\"Athens\",\"reason\":\"Sights\",\"estimatedPrice\":1100}\n" +
                "]";

        try {
            AIResponseValidator.validateAndParse(json, request, TEST_AGENT_ID);
            fail("Expected AIValidationException for matching past destination 'Istanbul'");
        } catch (AIValidationException e) {
            assertTrue(e.getMessage().contains("matches client's past destination"));
        }
    }

    @Test
    public void testResponseValidatorRejectsPastDestinationCaseInsensitive() {
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId(TEST_CLIENT_ID)
                .budget(new BigDecimal("2000"))
                .season("spring")
                .pastDestinations(Collections.singletonList("rome"))
                .build();

        try {
            AIResponseValidator.validateAndParse(VALID_RAW_JSON, request, TEST_AGENT_ID);
            fail("Expected AIValidationException for case-insensitive matching past destination 'rome'");
        } catch (AIValidationException e) {
            assertTrue(e.getMessage().contains("matches client's past destination"));
        }
    }

    @Test
    public void testResponseValidatorRejectsPastDestinationFormattedWithCountry() {
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId(TEST_CLIENT_ID)
                .budget(new BigDecimal("2000"))
                .season("spring")
                .pastDestinations(Collections.singletonList("Rome, Italy"))
                .build();

        try {
            AIResponseValidator.validateAndParse(VALID_RAW_JSON, request, TEST_AGENT_ID);
            fail("Expected AIValidationException for matching past destination 'Rome, Italy'");
        } catch (AIValidationException e) {
            assertTrue(e.getMessage().contains("matches client's past destination"));
        }
    }

    // =========================================================================
    // 4. Auto-Retry Logic Tests (T-08, Section 10.3)
    // =========================================================================

    @Test
    public void testAutoRetrySucceedsOnSecondAttemptWhenFirstFailsValidation() {
        AtomicInteger callCount = new AtomicInteger(0);

        GeminiAIAssistantImpl.ContentGenerator mockGenerator = prompt -> {
            int attempt = callCount.incrementAndGet();
            if (attempt == 1) {
                // Return invalid / malformed JSON on first attempt
                return Tasks.forResult("This is not valid JSON text!");
            } else {
                // Return valid JSON on second attempt
                return Tasks.forResult(VALID_RAW_JSON);
            }
        };

        GeminiAIAssistantImpl service = new GeminiAIAssistantImpl(
                mockFirestore, mockAuthRepository, mockGenerator
        );

        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId(TEST_CLIENT_ID)
                .budget(new BigDecimal("3000"))
                .season("summer")
                .durationDays(7)
                .travelers(2)
                .build();

        Task<List<AISuggestion>> task = service.generateDestinations(request);

        assertTrue("Task should complete", task.isComplete());
        assertTrue("Task should succeed on second attempt", task.isSuccessful());
        assertEquals("Generator must be called twice (initial + 1 retry)", 2, callCount.get());

        List<AISuggestion> result = task.getResult();
        assertNotNull(result);
        assertEquals(3, result.size());
        assertEquals("Rome", result.get(0).getCity());
    }

    @Test
    public void testAutoRetryFailsWhenBothAttemptsFailValidation() {
        AtomicInteger callCount = new AtomicInteger(0);

        GeminiAIAssistantImpl.ContentGenerator mockGenerator = prompt -> {
            callCount.incrementAndGet();
            return Tasks.forResult("INVALID_NON_JSON_RESPONSE");
        };

        GeminiAIAssistantImpl service = new GeminiAIAssistantImpl(
                mockFirestore, mockAuthRepository, mockGenerator
        );

        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId(TEST_CLIENT_ID)
                .budget(new BigDecimal("2500"))
                .season("winter")
                .durationDays(5)
                .travelers(2)
                .build();

        Task<List<AISuggestion>> task = service.generateDestinations(request);

        assertTrue("Task should complete", task.isComplete());
        assertFalse("Task should fail when both attempts fail", task.isSuccessful());
        assertEquals("Generator must be called exactly twice before failing", 2, callCount.get());
        assertTrue("Exception must be AIValidationException", task.getException() instanceof AIValidationException);
    }

    @Test
    public void testNoRetryWhenFirstAttemptSucceeds() {
        AtomicInteger callCount = new AtomicInteger(0);

        GeminiAIAssistantImpl.ContentGenerator mockGenerator = prompt -> {
            callCount.incrementAndGet();
            return Tasks.forResult(VALID_RAW_JSON);
        };

        GeminiAIAssistantImpl service = new GeminiAIAssistantImpl(
                mockFirestore, mockAuthRepository, mockGenerator
        );

        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId(TEST_CLIENT_ID)
                .budget(new BigDecimal("3000"))
                .season("autumn")
                .durationDays(10)
                .travelers(2)
                .build();

        Task<List<AISuggestion>> task = service.generateDestinations(request);

        assertTrue("Task should complete", task.isComplete());
        assertTrue("Task should succeed", task.isSuccessful());
        assertEquals("Generator must be called only once when first attempt succeeds", 1, callCount.get());
        assertEquals(3, task.getResult().size());
    }

    @Test
    public void testAutoRetryOnFirstAttemptExceptionThenSuccess() {
        AtomicInteger callCount = new AtomicInteger(0);

        GeminiAIAssistantImpl.ContentGenerator mockGenerator = prompt -> {
            int attempt = callCount.incrementAndGet();
            if (attempt == 1) {
                return Tasks.forException(new RuntimeException("Simulated network timeout"));
            } else {
                return Tasks.forResult(VALID_RAW_JSON);
            }
        };

        GeminiAIAssistantImpl service = new GeminiAIAssistantImpl(
                mockFirestore, mockAuthRepository, mockGenerator
        );

        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId(TEST_CLIENT_ID)
                .budget(new BigDecimal("2000"))
                .season("spring")
                .durationDays(6)
                .travelers(1)
                .build();

        Task<List<AISuggestion>> task = service.generateDestinations(request);

        assertTrue("Task should complete", task.isComplete());
        assertTrue("Task should succeed on retry", task.isSuccessful());
        assertEquals(2, callCount.get());
        assertEquals(3, task.getResult().size());
    }

    @Test
    public void testGenerateDestinationsFailsWhenUnauthenticated() {
        when(mockAuthRepository.getCurrentAgentId()).thenReturn(null);

        GeminiAIAssistantImpl service = new GeminiAIAssistantImpl(
                mockFirestore, mockAuthRepository, prompt -> Tasks.forResult(VALID_RAW_JSON)
        );

        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId(TEST_CLIENT_ID)
                .budget(new BigDecimal("2000"))
                .season("spring")
                .build();

        Task<List<AISuggestion>> task = service.generateDestinations(request);

        assertTrue("Task should complete", task.isComplete());
        assertFalse("Task should fail", task.isSuccessful());
        assertTrue("Exception should be IllegalStateException", task.getException() instanceof IllegalStateException);
    }

    // =========================================================================
    // 5. Cloud Firestore Operations Tests (AI-06, AI-10, BR-01)
    // =========================================================================

    @Test
    public void testSaveSuggestionAssignsIdAndAgentId() throws Exception {
        @SuppressWarnings("unchecked")
        Task<Void> mockSetTask = mock(Task.class);
        when(mockDocRef.set(any(java.util.Map.class))).thenReturn(mockSetTask);

        @SuppressWarnings("unchecked")
        Task<String> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockSetTask).onSuccessTask(any());

        GeminiAIAssistantImpl service = new GeminiAIAssistantImpl(
                mockFirestore, mockAuthRepository, prompt -> Tasks.forResult(VALID_RAW_JSON)
        );

        AISuggestion suggestion = new AISuggestion();
        suggestion.setClientId(TEST_CLIENT_ID);
        suggestion.setCountry("Italy");
        suggestion.setCity("Rome");
        suggestion.setEstimatedPrice(new BigDecimal("2400.000"));

        Task<String> task = service.saveSuggestion(suggestion);
        assertNotNull(task);
        assertEquals(mockReturnTask, task);

        assertEquals(TEST_AGENT_ID, suggestion.getAgentId());
        assertEquals("suggestion-doc-123", suggestion.getId());
        assertNotNull(suggestion.getCreatedAt());
        verify(mockDocRef).set(any(java.util.Map.class));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<Void, String>> captor = ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockSetTask).onSuccessTask(captor.capture());

        Task<String> continuationTask = captor.getValue().then(null);
        assertNotNull(continuationTask);
        assertTrue(continuationTask.isSuccessful());
        assertEquals("suggestion-doc-123", continuationTask.getResult());
    }

    @Test
    public void testMarkSuggestionConvertedUpdatesTripId() {
        @SuppressWarnings("unchecked")
        Task<Void> mockUpdateTask = mock(Task.class);
        when(mockDocRef.update("convertedTripId", "trip-abc-999")).thenReturn(mockUpdateTask);

        GeminiAIAssistantImpl service = new GeminiAIAssistantImpl(
                mockFirestore, mockAuthRepository, prompt -> Tasks.forResult(VALID_RAW_JSON)
        );

        Task<Void> task = service.markSuggestionConverted("suggestion-doc-123", "trip-abc-999");
        assertEquals(mockUpdateTask, task);

        verify(mockSuggestionsCollection).document("suggestion-doc-123");
        verify(mockDocRef).update("convertedTripId", "trip-abc-999");
    }

    @Test
    public void testGetSuggestionsByClientIdEnforcesAgentIsolation() throws Exception {
        when(mockSuggestionsCollection.whereEqualTo("agentId", TEST_AGENT_ID)).thenReturn(mockQuery);
        when(mockQuery.whereEqualTo("clientId", TEST_CLIENT_ID)).thenReturn(mockQuery);

        @SuppressWarnings("unchecked")
        Task<QuerySnapshot> mockQueryTask = mock(Task.class);
        when(mockQuery.get()).thenReturn(mockQueryTask);

        @SuppressWarnings("unchecked")
        Task<List<AISuggestion>> mockReturnTask = mock(Task.class);
        doReturn(mockReturnTask).when(mockQueryTask).onSuccessTask(any());

        AISuggestion sample = new AISuggestion();
        sample.setId("sug-1");
        sample.setAgentId(TEST_AGENT_ID);
        sample.setClientId(TEST_CLIENT_ID);
        sample.setCountry("Japan");
        sample.setCity("Tokyo");
        sample.setEstimatedPrice(new BigDecimal("4500.000"));

        when(mockDocSnapshot.toObject(AISuggestion.class)).thenReturn(sample);
        when(mockDocSnapshot.getId()).thenReturn("sug-1");
        when(mockQuerySnapshot.getDocuments()).thenReturn(Collections.singletonList(mockDocSnapshot));

        GeminiAIAssistantImpl service = new GeminiAIAssistantImpl(
                mockFirestore, mockAuthRepository, prompt -> Tasks.forResult(VALID_RAW_JSON)
        );

        Task<List<AISuggestion>> task = service.getSuggestionsByClientId(TEST_CLIENT_ID);
        assertEquals(mockReturnTask, task);

        verify(mockSuggestionsCollection).whereEqualTo("agentId", TEST_AGENT_ID);
        verify(mockQuery).whereEqualTo("clientId", TEST_CLIENT_ID);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<SuccessContinuation<QuerySnapshot, List<AISuggestion>>> captor =
                ArgumentCaptor.forClass(SuccessContinuation.class);
        verify(mockQueryTask).onSuccessTask(captor.capture());

        Task<List<AISuggestion>> continuationTask = captor.getValue().then(mockQuerySnapshot);
        assertNotNull(continuationTask);
        assertTrue(continuationTask.isSuccessful());
        assertEquals(1, continuationTask.getResult().size());
        assertEquals("Tokyo", continuationTask.getResult().get(0).getCity());
    }
}
