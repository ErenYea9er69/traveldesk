# Task 7 Report: Gemini AI Destination Assistant Engine (`AIAssistantService`)

## 1. Overview
Task 7 implements the Gemini AI destination recommendation engine according to Section 4.5 (`AI-01` through `AI-10`), Section 10 (AI Integration), and Acceptance Criteria `T-07`, `T-08`, `T-09`, and `T-10` of the TravelDesk Cahier des Charges.

It constructs the structured prompt from the client profile (budget in TND, season, duration, traveler count, preferences/tastes, and past destinations), invokes the Gemini generative model with a 30-second timeout, validates the response against strict JSON schema rules (stripping markdown fences, enforcing an array of exactly 3 objects, positive prices, non-empty fields, and case-insensitive past destination deduplication), provides 1 automatic retry on failure (`T-08`), and persists suggestions to the Cloud Firestore `aiSuggestions` collection (`AI-06`, `AI-10`, `BR-01`).

---

## 2. Implemented Components

### 1. `AIQueryRequest` Domain Model (`app/src/main/java/com/traveldesk/app/domain/model/AIQueryRequest.java`)
- Pure Java domain model encapsulating AI destination recommendation query parameters:
  - `String clientId`: client identifier.
  - `BigDecimal budget`: client budget in Tunisian Dinar (`TND`).
  - `String season`: travel season (`spring`, `summer`, `autumn`, `winter`).
  - `int durationDays`: duration in days (`1` to `30`).
  - `int travelers`: party size (`1` to `10` persons).
  - `List<String> tastes`: client preferences and travel tastes (e.g. "Culture", "Gastronomy", "Beach").
  - `List<String> pastDestinations`: destinations visited in past client trips (`AI-02`, `BR-07`).
- Parameter Validation (`AI-01`):
  - Validates `budget > 0`.
  - Enforces season in set `{"spring", "summer", "autumn", "winter"}` (case-insensitive).
  - Validates `durationDays` between 1 and 30.
  - Validates `travelers` between 1 and 10.
  - Validates non-empty `clientId`.
  - Includes a fluent `Builder` and no-arg constructor for serialization.

### 2. `AIPromptBuilder` (`app/src/main/java/com/traveldesk/app/data/ai/AIPromptBuilder.java`)
- Pure Java prompt generator implementing the Section 10.1 prompt template:
  - Establishes the agent persona: "You are an expert travel advisor for TravelDesk."
  - Formats all client parameters: budget in TND, season, duration in days, traveler count, tastes, and past destinations.
  - Demands a raw JSON array of exactly 3 destination objects with keys: `country`, `city`, `reason`, `estimatedPrice`.
  - Enforces `estimatedPrice` as total price covering all travelers in TND (`> 0`).
  - Forbids previous destinations (`AI-09`, `T-09`): explicit exclusion directive with past destination list.
  - Demands raw JSON output only with no markdown code fences, preamble, or trailing text.

### 3. `AIValidationException` (`app/src/main/java/com/traveldesk/app/data/ai/AIValidationException.java`)
- Checked exception thrown when an AI response fails Section 10.3 validation rules (malformed JSON, count != 3, missing/empty fields, non-positive price, or duplicate past destination).

### 4. `AIResponseValidator` (`app/src/main/java/com/traveldesk/app/data/ai/AIResponseValidator.java`)
- Pure Java response validator enforcing Section 10.3 and Acceptance Criteria `T-07`, `T-08`, `T-09`:
  - `String stripCodeFences(String raw)`: strips markdown fences (````json ... ```` or ```` ... ````) and cleans whitespace or leading/trailing text.
  - Embedded `PureJsonParser`: recursive-descent RFC 8259 parser built without Android framework stubs or external dependencies, ensuring 100% JVM testability.
  - Enforces root array of exactly 3 objects.
  - Enforces non-empty string fields for `country`, `city`, and `reason`.
  - Enforces `estimatedPrice > 0`, formatted with 3 decimal places for TND.
  - `isDestinationMatching`: case-insensitive check preventing suggestions matching past destinations in the client's file (`AI-09`, `T-09`).
  - Returns `List<AISuggestion>` initialized with `agentId`, `clientId`, client criteria, and `createdAt`.

### 5. `AIAssistantService` Contract (`app/src/main/java/com/traveldesk/app/data/ai/AIAssistantService.java`)
- Clean service interface:
  - `Task<List<AISuggestion>> generateDestinations(AIQueryRequest request)`: generates 3 destinations with validation and retry.
  - `Task<String> saveSuggestion(AISuggestion suggestion)`: persists suggestion to `aiSuggestions` collection (`AI-06`).
  - `Task<Void> markSuggestionConverted(String suggestionId, String tripId)`: records `convertedTripId` when converted to a trip (`AI-10`).
  - `Task<List<AISuggestion>> getSuggestionsByClientId(String clientId)`: retrieves saved suggestions for a client with `BR-01` agent isolation.

### 6. `GeminiAIAssistantImpl` (`app/src/main/java/com/traveldesk/app/data/ai/GeminiAIAssistantImpl.java`)
- Production and testable implementation:
  - `ContentGenerator` functional interface: allows injection of mocked generator functions in unit tests without network or API key dependencies.
  - Integrates `GenerativeModel` with `responseMimeType = "application/json"` and 30-second timeout (`AI-07`).
  - **1 Automatic Retry Engine (`T-08`, Section 10.3):**
    - Executes Attempt 1: if generation fails (network, timeout) or validation fails (`AIValidationException`), automatically retries once (Attempt 2) with the exact same prompt.
    - If Attempt 2 succeeds, returns results. If Attempt 2 fails, propagates the failure while preserving client form inputs.
    - If Attempt 1 succeeds, no retry is executed.
  - **Cloud Firestore Persistence (`aiSuggestions`):**
    - `saveSuggestion`: assigns document ID, sets `agentId` and `createdAt`, saves to Firestore, returns document ID.
    - `markSuggestionConverted`: updates `convertedTripId` on the suggestion document.
    - `getSuggestionsByClientId`: queries by `agentId == currentAgentId` and `clientId`, enforcing `BR-01` agent isolation.

---

## 3. Testing & Verification

### Unit Test Suites:
1. `AIAssistantServiceTest.java` (Comprehensive suite covering all components):
   - `testPromptBuilderContainsAllRequiredFields`: verifies Section 10.1 prompt fields (role, budget, season, duration, travelers, tastes, past destinations, forbidden exclusion, raw JSON format).
   - `testPromptBuilderHandlesEmptyTastesAndPastDestinations`: verifies empty collections handled gracefully.
   - `testQueryRequestValidationSuccess`: verifies valid query request.
   - `testQueryRequestRejects...`: verifies invalid budget (<= 0), invalid season, invalid duration (0 or > 30), invalid travelers (0 or > 10), and missing clientId.
   - `testResponseValidatorParsesValidThreeItems` (`T-07`): verifies parsing of 3 destinations into `AISuggestion` models with scale 3 currency precision.
   - `testResponseValidatorStripsMarkdownCodeFences`: verifies ````json ... ```` stripping.
   - `testResponseValidatorStripsGenericCodeFencesAndSurroundingText`: verifies generic fences with preamble/footer text.
   - `testResponseValidatorRejectsMalformedJson`: malformed JSON triggers `AIValidationException`.
   - `testResponseValidatorRejectsRootObjectNotArray`: root object rejected.
   - `testResponseValidatorRejectsArrayLengthNotThree`: arrays of 2 or 4 items rejected.
   - `testResponseValidatorRejectsEmptyCountry`, `EmptyCity`, `EmptyReason`, `MissingPrice`: empty/missing fields rejected.
   - `testResponseValidatorRejectsZeroPrice`, `NegativePrice`: non-positive prices rejected.
   - `testResponseValidatorRejectsPastDestinationExactMatch` (`T-09`): verifies exclusion of past destinations (e.g. Istanbul).
   - `testResponseValidatorRejectsPastDestinationCaseInsensitive` (`T-09`): case-insensitive exclusion (e.g. "rome" vs "Rome").
   - `testResponseValidatorRejectsPastDestinationFormattedWithCountry`: formatted past destinations (e.g. "Rome, Italy").
   - `testAutoRetrySucceedsOnSecondAttemptWhenFirstFailsValidation` (`T-08`): verifies 1 automatic retry succeeds when first attempt fails validation.
   - `testAutoRetryFailsWhenBothAttemptsFailValidation` (`T-08`): verifies failure after 2 failed attempts.
   - `testNoRetryWhenFirstAttemptSucceeds`: verifies generator called only once when first attempt succeeds.
   - `testAutoRetryOnFirstAttemptExceptionThenSuccess`: verifies retry on generation exception.
   - `testGenerateDestinationsFailsWhenUnauthenticated`: verifies `IllegalStateException` on unauthenticated call.
   - `testSaveSuggestionAssignsIdAndAgentId`: verifies Firestore `saveSuggestion` assigns ID and `agentId`.
   - `testMarkSuggestionConvertedUpdatesTripId`: verifies Firestore `markSuggestionConverted` sets `convertedTripId`.
   - `testGetSuggestionsByClientIdEnforcesAgentIsolation`: verifies `whereEqualTo("agentId", agentId)` isolation.
2. `AIResponseValidatorTest.java`:
   - Dedicated schema, fence-stripping, array length, and pricing validator tests.

### Test Execution Summary:
- Command: `.\gradlew.bat testDebugUnitTest`
- **Total Tests Executed:** 178 tests
- **Failures:** 0
- **Skipped:** 0
- **Success Rate:** 100%
- **Build Duration:** 16s

---

## 4. Acceptance Criteria Traceability

| Criterion | Requirement Description | Verification in Task 7 | Status |
|---|---|---|---|
| **AI-01** | Query parameters: budget > 0, valid season, duration 1..30, travelers 1..10 | Validated in `AIQueryRequest.validate()` and unit tests | **PASS** |
| **AI-02 / BR-07** | Client tastes and past trips auto-injected | Built into prompt via `AIPromptBuilder.buildPrompt()` | **PASS** |
| **AI-03 / 10.1** | Raw JSON array of exactly 3 objects requested | Enforced in `AIPromptBuilder` and `AIResponseValidator` | **PASS** |
| **AI-04 / 10.3** | Strict response validation before showing results | Validated via `AIResponseValidator.validateAndParse()` | **PASS** |
| **AI-06** | Saved destination stored in `aiSuggestions` collection | Implemented in `GeminiAIAssistantImpl.saveSuggestion()` | **PASS** |
| **AI-07** | 30-second request timeout | Configured in `createModelGenerator` with `TIMEOUT_SECONDS = 30` | **PASS** |
| **AI-09 / T-09** | Never propose a past destination | Enforced in `AIResponseValidator.isDestinationMatching` | **PASS** |
| **AI-10** | Mark suggestion with `convertedTripId` | Implemented in `GeminiAIAssistantImpl.markSuggestionConverted()` | **PASS** |
| **T-07** | Gemini returns valid JSON -> 3 cards parsed | Tested in `testResponseValidatorParsesValidThreeItems` | **PASS** |
| **T-08** | Gemini returns invalid JSON twice -> retries once, then errors | Tested in `testAutoRetrySucceedsOnSecondAttempt...` and `testAutoRetryFails...` | **PASS** |
| **BR-01** | Agent data isolation on all suggestions | Enforced in `saveSuggestion` and `getSuggestionsByClientId` | **PASS** |

---

## 5. Artifacts Created
- `app/src/main/java/com/traveldesk/app/domain/model/AIQueryRequest.java`
- `app/src/main/java/com/traveldesk/app/data/ai/AIPromptBuilder.java`
- `app/src/main/java/com/traveldesk/app/data/ai/AIValidationException.java`
- `app/src/main/java/com/traveldesk/app/data/ai/AIResponseValidator.java`
- `app/src/main/java/com/traveldesk/app/data/ai/AIAssistantService.java`
- `app/src/main/java/com/traveldesk/app/data/ai/GeminiAIAssistantImpl.java`
- `app/src/test/java/com/traveldesk/app/data/ai/AIAssistantServiceTest.java`
- `app/src/test/java/com/traveldesk/app/data/ai/AIResponseValidatorTest.java`
