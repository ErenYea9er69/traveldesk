# Task 7 Brief: Gemini AI Destination Assistant Engine (`AIAssistantService`)

## Overview
Implement the Gemini AI destination recommendation engine according to Section 4.5 (`AI-01` through `AI-10`), Section 10 (AI Integration), and Acceptance Criteria `T-07`, `T-08`, `T-09`, and `T-10` of the Cahier des Charges.

## Global Constraints & Requirements
- **AI-01 (Query Parameters):**
  - Budget in TND (`> 0`).
  - Season: `spring`, `summer`, `autumn`, `winter`.
  - Duration: `1 to 30` days.
  - Travelers: `1 to 10` persons.
- **AI-02 & BR-07 (Client Context Auto-Injection):**
  - Includes client tastes and all destinations from the client's past/existing trips in the prompt.
- **Section 10.1 (Prompt Construction):**
  - Role: expert travel advisor.
  - Demands output as a raw JSON array of exactly 3 objects with keys: `country`, `city`, `reason`, `estimatedPrice`.
  - Forbids any destination listed in past trips.
  - States that `estimatedPrice` is the total price for all travelers in TND.
  - Strictly requires JSON output only (no introductory text, no explanations).
- **Section 10.3 & Acceptance Tests (Strict Response Validation):**
  1. Strip markdown code fences if present (e.g., ````json ... ```` or ```` ... ````).
  2. Parse JSON; malformed JSON triggers validation failure.
  3. Validate root element is an array of exactly 3 objects.
  4. Validate non-empty string fields for `country`, `city`, and `reason`.
  5. Validate `estimatedPrice > 0`.
  6. **AI-09 & T-09:** Ensure no returned city matches any past/existing destination in the client's file (case-insensitive).
  7. **AI-04, 10.3 & T-08 (1 Automatic Retry):** If the first attempt fails validation (or times out/errors), retry ONCE with the same prompt. If the second attempt fails, throw an error while retaining form inputs.
- **AI-07 (Timeout):** Request times out after 30 seconds.
- **AI-06 (Persistence):** Store saved destination in `aiSuggestions` collection with `agentId == currentAgentId`.
- **AI-10 (Conversion):** Mark suggestion with `convertedTripId` when a trip is created.

## Files to Create/Update:
1. `app/src/main/java/com/traveldesk/app/domain/model/AIQueryRequest.java`:
   - Pure Java request model:
     - `String clientId`, `BigDecimal budget`, `String season`, `int durationDays`, `int travelers`, `List<String> tastes`, `List<String> pastDestinations`.
     - Parameter validation (`budget > 0`, `durationDays 1..30`, `travelers 1..10`, valid season).
2. `app/src/main/java/com/traveldesk/app/data/ai/AIPromptBuilder.java`:
   - Pure Java prompt generator implementing Section 10.1 template.
3. `app/src/main/java/com/traveldesk/app/data/ai/AIResponseValidator.java`:
   - Pure Java response validator:
     - `String stripCodeFences(String raw)`
     - `List<AISuggestion> validateAndParse(String rawJson, AIQueryRequest request, String agentId)`
     - Throws `AIValidationException` on malformed JSON, wrong count (!= 3), empty fields, non-positive price, or duplicate past destination.
4. `app/src/main/java/com/traveldesk/app/data/ai/AIAssistantService.java`:
   - Interface defining:
     ```java
     public interface AIAssistantService {
         Task<List<AISuggestion>> generateDestinations(AIQueryRequest request);
         Task<String> saveSuggestion(AISuggestion suggestion);
         Task<Void> markSuggestionConverted(String suggestionId, String tripId);
         Task<List<AISuggestion>> getSuggestionsByClientId(String clientId);
     }
     ```
5. `app/src/main/java/com/traveldesk/app/data/ai/GeminiAIAssistantImpl.java`:
   - Implementation integrating prompt building, Gemini / GenerativeModel client call, 30s timeout, auto-retry logic (T-08), response validation, and Firestore `aiSuggestions` operations.
   - Injectable `GenerativeModel` / generator function for clean unit test mocking.
6. `app/src/test/java/com/traveldesk/app/data/ai/AIAssistantServiceTest.java`:
   - Comprehensive unit tests:
     - Tests `AIPromptBuilder` (contains budget, season, duration, travelers, tastes, forbidden past destinations).
     - Tests `AIResponseValidator` on valid 3-item JSON (T-07).
     - Tests `AIResponseValidator` stripping markdown fences.
     - Tests `AIResponseValidator` rejecting malformed JSON, 2 items, 4 items, non-positive price.
     - Tests `AIResponseValidator` rejecting city matching past destination (T-09).
     - Tests auto-retry: retry once on failure, success on second attempt (T-08).
     - Tests auto-retry: failure on both attempts throws appropriate error (T-08).
     - Tests Firestore operations (`saveSuggestion`, `markSuggestionConverted`, `getSuggestionsByClientId`).

## Testing & Verification Steps:
- Execute: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.data.ai.AIAssistantServiceTest"`
- Ensure all tests pass with 100% assertion success and zero warnings.
- Run full suite: `.\gradlew.bat testDebugUnitTest`
- Commit with message: `feat: implement Gemini AIAssistantService with strict validation, auto-retry, and suggestion persistence`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-7-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
