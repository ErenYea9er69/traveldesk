# Task 5 Brief: Client Repository & Cascade Deletion Engine (`ClientRepository`)

## Overview
Implement the Client data management layer and atomic cascade deletion engine according to Section 4.2 (`CLI-01` through `CLI-09`), `BR-01`, and `BR-08` of the Cahier des Charges.

## Global Constraints & Requirements
- **BR-01 (Data Isolation):** All operations on `clients`, `trips`, `payments`, and `aiSuggestions` must strictly filter by `agentId == currentAgentId`. An agent must never access or modify another agent's clients.
- **CLI-01 & CLI-02 (Client Fields & Tastes):**
  - Name and phone are required.
  - Optional fields: email, city, passportNumber, tastes.
  - Allowed tastes: `beach`, `culture`, `adventure`, `nature`, `shopping`, `relaxation`.
- **CLI-03 (Field Validation):**
  - Phone: exactly 8 digits OR international format with leading `+` followed by 8 to 15 digits.
  - Email: valid email format if non-empty; null/empty is allowed.
  - Passport: 6 to 9 letters and digits (`^[A-Za-z0-9]{6,9}$`) if non-empty; null/empty is allowed.
- **CLI-05, BR-08, T-11 (Cascade Deletion):**
  - Deleting a client must atomically or in a batched write remove:
    1. The client document in `clients`
    2. All trips in `trips` where `clientId == client.id` AND `agentId == currentAgentId`
    3. All payments in `payments` where `clientId == client.id` AND `agentId == currentAgentId`
    4. All suggestions in `aiSuggestions` where `clientId == client.id` AND `agentId == currentAgentId`
- **CLI-06 (Sorting & Counting):**
  - Query clients ordered by `fullName` ascending.
  - Provide helper or query to resolve the number of trips per client.
- **CLI-07, T-06 (Search Filtering):**
  - Filter by name or phone: case-insensitive, matches any substring of name, matches substring of phone (ignoring spaces or formatting).
- **CLI-09 (Passport Masking):**
  - Mask all characters except the last 3 with bullets/dots (e.g., `••••••789`).

## Files to Create:
1. `app/src/main/java/com/traveldesk/app/data/repository/ClientValidator.java`:
   - Pure Java validation utility:
     - `boolean isValidPhone(String phone)`
     - `boolean isValidEmail(String email)`
     - `boolean isValidPassport(String passport)`
     - `boolean areTastesValid(List<String> tastes)`
     - `String validateClient(Client client)` (returns null if valid, or specific error message)
     - `String maskPassport(String passportNumber)` (e.g. `••••••789`)
2. `app/src/main/java/com/traveldesk/app/domain/model/ClientWithStats.java`:
   - Wrapper model combining `Client` with `int tripCount` for list display (`CLI-06`).
3. `app/src/main/java/com/traveldesk/app/data/repository/ClientRepository.java`:
   - Interface defining:
     ```java
     public interface ClientRepository {
         Task<String> saveClient(Client client); // returns generated clientId
         Task<Void> updateClient(Client client);
         Task<Client> getClientById(String clientId);
         Task<List<Client>> getClients();
         Task<List<ClientWithStats>> getClientsWithStats();
         Task<Void> deleteClientCascade(String clientId); // BR-08, CLI-05, T-11
         List<Client> filterClients(List<Client> clients, String query); // CLI-07, T-06
     }
     ```
4. `app/src/main/java/com/traveldesk/app/data/repository/ClientRepositoryImpl.java`:
   - Implementation using `FirebaseFirestore` and `AuthRepository`.
   - In `saveClient`: sets `createdAt` and `updatedAt`, attaches `agentId`, stores in `clients` collection.
   - In `updateClient`: sets `updatedAt`, preserves `agentId`, updates document.
   - In `deleteClientCascade`: queries child trips, child payments, child aiSuggestions for this client and agent, then executes a `WriteBatch` deleting all child records and the client document.
   - In `filterClients`: pure in-memory filtering matching substring in name (case-insensitive) or phone (sanitized).
5. `app/src/test/java/com/traveldesk/app/data/repository/ClientRepositoryTest.java`:
   - Comprehensive unit tests:
     - Tests `ClientValidator` on all valid/invalid phones (8 digits, +, invalid chars, too short), emails, passports (6-9 chars, special chars rejected), and taste sets.
     - Tests `maskPassport` with various lengths.
     - Tests `filterClients` verifying T-06 (partial name, partial phone, case-insensitivity, empty query).
     - Tests `ClientWithStats` model.
     - Tests repository operations with mocked Firestore / AuthRepository.

## Testing & Verification Steps:
- Execute: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.data.repository.ClientRepositoryTest"`
- Ensure all tests pass with 100% assertion success and zero warnings.
- Commit with message: `feat: implement ClientRepository, ClientValidator, and cascade deletion engine`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-5-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
