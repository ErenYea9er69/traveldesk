# TravelDesk Android App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the complete TravelDesk Android application according to the specifications in the Cahier des Charges and the UI design prototype in `TravelDesk App UI.html`, organized into two strictly segregated phases: Backend First, then Gated Frontend.

**Architecture:** Clean Architecture + MVVM (Model-View-ViewModel). The application is decoupled into pure Java domain logic (`TripCalculator`), Firebase repositories (Authentication, Cloud Firestore, Gemini AI via Firebase AI Logic / Vertex AI), and AndroidX ViewBinding UI Activities with Material Components.

**Tech Stack:** 
- Platform: Android SDK (Min SDK 24, Target SDK 34), Java 17
- Backend & Cloud: Firebase Authentication, Cloud Firestore (Offline Persistence Enabled), Firebase Vertex AI / Google Gemini SDK
- Architecture: Android Architecture Components (ViewModel, LiveData/StateFlow), ViewBinding
- Background & Utilities: AndroidX WorkManager (daily late payment alert), MPAndroidChart (6-month revenue chart)
- Testing: JUnit 4/5, Mockito, Robolectric, Firestore Local Emulator

**Spec Reference:** `Cahier des charges TravelDesk.docx` & UI Design in `TravelDesk App UI.html`

---

## Strict Execution Phasing & Gating Constraint

> [!IMPORTANT]
> **TWO-PHASE ARCHITECTURAL SPLIT:**
> 1. **SECTION 1: BACKEND, BUSINESS LOGIC & DATA LAYER** (Tasks 1 through 9)
>    - All models, business rules, mathematical engines, Firestore schema, security rules, repositories, Gemini AI service, offline sync, background workers, and acceptance tests.
> 2. **SECTION 2: FRONTEND, SCREENS & UI ACTIVITIES** (Tasks 10 through 17)
>    - All XML layouts, custom views, ViewModels, RecyclerView adapters, Material Components, charts, and screen interactions.
>
> 🛑 **HARD GATE:** SECTION 2 (FRONTEND) MUST NOT BE STARTED until Section 1 is 100% completed, fully tested, and the user explicitly gives the command: `"go frontend"`.

---

## Global Constraints Verbatim from Spec

- **GC-01 (Role & Isolation):** Single role ("Agent"). Every document in all collections must store `agentId`. Agents can only read, write, and delete documents with their own `agentId` (BR-01).
- **GC-02 (Financial Math):** Currency is strictly Tunisian Dinar (`TND`). All calculations must use `BigDecimal` or millimes (1 TND = 1,000 millimes) to prevent IEEE 754 floating point rounding errors (BR-09).
- **GC-03 (Payment Limit):** Payment amount must be `> 0` and `<= remainingBalance`. Any payment exceeding the remaining balance must be rejected with an error displaying the remaining balance (BR-03, PAY-03).
- **GC-04 (30% Confirmation Rule):** A trip transitions to `confirmed` status when `paidAmount >= 0.30 * totalPrice`. If a payment deletion causes `paidAmount < 0.30 * totalPrice`, status reverts to `pending` (BR-04, TRP-04, PAY-07).
- **GC-05 (Late Trip Definition):** A trip is marked `late` when departure is within 15 days or past (`departureDate <= now + 15 days`) AND `remainingBalance > 0`. Late flag is computed at runtime and never persisted (BR-05).
- **GC-06 (Late Amount):** Total late amount equals the sum of remaining balances of all late trips belonging to the agent (BR-06, DSH-03).
- **GC-07 (Deletion Cascade):** Deleting a client deletes its trips, payments, and saved AI suggestions. Deleting a trip deletes its payments (BR-08, CLI-05, TRP-03).
- **GC-08 (AI Response & Validation):** Gemini prompt must enforce JSON format with an array of exactly 3 destination objects `{country, city, reason, estimatedPrice}`. City must not match any of the client's past destinations (case-insensitive). 30-second timeout with 1 automatic retry (AI-01 to AI-09, Section 10).
- **GC-09 (Screen Scope):** Exactly 8 activities set by the course requirement: `LoginActivity`, `RegisterActivity`, `DashboardActivity`, `ClientListActivity`, `AddEditClientActivity`, `ClientDetailsActivity`, `TripPaymentActivity`, `AIAssistantActivity` (Section 6, Section 13).
- **GC-10 (Privacy):** Passport number masked showing only last 3 digits (`••••••789`) until explicitly revealed by tap. Passport number is never logged or exposed in notifications (CLI-09, Section 9).

---

## Review Focus (Critical Edge Cases & Invariants)

1. **Floating Point Rounding in 30% Check:** A trip of 1,000.000 TND with paid amount of 299.999 TND must remain `pending`; exactly 300.000 TND becomes `confirmed`. Tested via `TripCalculatorTest`.
2. **Concurrent Payment Submission / Double-Tap:** Two rapid payment submissions must not exceed total price. Firestore atomic transaction must recalculate balance inside the transaction. Tested in `PaymentRepositoryTest`.
3. **Trip Deletion with Installments:** Deleting a trip must remove all linked payments and prevent orphaned balance records. Tested in `TripRepositoryTest`.
4. **AI Output Sanitization:** If Gemini wraps output in markdown fences (````json ... ````) or returns extra whitespace, the validator must strip it cleanly. Tested in `AIResponseValidatorTest`.
5. **Client Search Substring Matching:** Search query must match any part of client name or phone number, case-insensitive and ignoring spaces/hyphens. Tested in `ClientRepositoryTest`.

---

# SECTION 1: BACKEND, BUSINESS LOGIC & DATA LAYER

### Task 1: Android Project Scaffolding & Gradle Build Configuration

**Files:**
- Create: `settings.gradle`
- Create: `build.gradle` (root project)
- Create: `app/build.gradle`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/proguard-rules.pro`

**Interfaces:**
- Consumes: Android SDK 34, Java 17, Google Services Plugin
- Produces: Compilable Android project shell with Firebase Auth, Cloud Firestore, Firebase Vertex AI, WorkManager, MPAndroidChart, Material Components, ViewBinding enabled.

- [ ] **Step 1: Configure Root & App Gradle Build Scripts**
  Set up dependencies:
  - `com.google.firebase:firebase-bom:33.7.0`
  - `com.google.firebase:firebase-auth`
  - `com.google.firebase:firebase-firestore`
  - `com.google.firebase:firebase-vertexai` (or Gemini SDK `com.google.ai.client.generativeai:generativeai:0.9.0`)
  - `androidx.work:work-runtime:2.9.1`
  - `com.github.PhilJay:MPAndroidChart:v3.1.0`
  - `com.google.android.material:material:1.12.0`
  - `androidx.lifecycle:lifecycle-viewmodel:2.8.7`
  - Enable `viewBinding = true`
- [ ] **Step 2: Configure AndroidManifest.xml**
  Declare application package `com.traveldesk.app`, internet permission `<uses-permission android:name="android.permission.INTERNET" />`, and stub entries for the 8 activities.
- [ ] **Step 3: Verify Build Scaffolding**
  Run: `gradlew tasks` or `gradle assembleDebug`
  Expected: BUILD SUCCESSFUL

---

### Task 2: Pure Domain Data Models & Mathematical Engine (`TripCalculator`)

**Files:**
- Create: `app/src/main/java/com/traveldesk/app/domain/model/Client.java`
- Create: `app/src/main/java/com/traveldesk/app/domain/model/Trip.java`
- Create: `app/src/main/java/com/traveldesk/app/domain/model/Payment.java`
- Create: `app/src/main/java/com/traveldesk/app/domain/model/AISuggestion.java`
- Create: `app/src/main/java/com/traveldesk/app/domain/model/TripStatus.java`
- Create: `app/src/main/java/com/traveldesk/app/domain/model/PaymentMethod.java`
- Create: `app/src/main/java/com/traveldesk/app/domain/engine/TripCalculator.java`
- Test: `app/src/test/java/com/traveldesk/app/domain/engine/TripCalculatorTest.java`

**Interfaces:**
- Consumes: None (Pure Java, zero Android/Firebase dependencies)
- Produces:
  ```java
  public class TripCalculator {
      public static BigDecimal calculateRemainingBalance(BigDecimal totalPrice, BigDecimal paidAmount);
      public static boolean isPaymentAllowed(BigDecimal paymentAmount, BigDecimal remainingBalance);
      public static TripStatus evaluateTripStatus(BigDecimal totalPrice, BigDecimal paidAmount, Date returnDate, Date currentDate);
      public static boolean isTripLate(Date departureDate, BigDecimal remainingBalance, Date currentDate);
      public static BigDecimal calculateTotalLateAmount(List<Trip> trips, Date currentDate);
  }
  ```

- [ ] **Step 1: Write Unit Tests in `TripCalculatorTest.java`**
  Cover spec acceptance tests:
  - `testRemainingBalanceCalculation()`: 3000 TND - 1000 TND = 2000 TND.
  - `testPaymentRefusedWhenExceedingBalance()`: Total 1000, paid 400. Payment 700 rejected, remaining is 600 (T-04).
  - `testPaymentRefusedWhenZeroOrNegative()`: Payment <= 0 rejected.
  - `testStatusConfirmedAtThirtyPercent()`: 3000 TND trip stays pending at 800 TND, confirmed at 900 TND (T-03).
  - `testStatusCompletedWhenReturnDatePassed()`: Status is COMPLETED if returnDate < currentDate.
  - `testLateTripEvaluation()`: Departure in 10 days with balance 500 is late; departure in 20 days with balance 500 is NOT late (T-05).
  - `testTotalLateAmountAggregation()`: Sums only remaining balances of late trips.
- [ ] **Step 2: Run tests to verify failure**
  Run: `gradlew testDebugUnitTest --tests "com.traveldesk.app.domain.engine.TripCalculatorTest"`
  Expected: FAIL (class not found)
- [ ] **Step 3: Implement Domain Models and `TripCalculator`**
  Implement models with getters/setters/Firestore no-arg constructors.
  Implement `TripCalculator` using `BigDecimal.setScale(3, RoundingMode.HALF_UP)` for millimes accuracy.
- [ ] **Step 4: Run tests to verify pass**
  Run: `gradlew testDebugUnitTest --tests "com.traveldesk.app.domain.engine.TripCalculatorTest"`
  Expected: ALL TESTS PASS

---

### Task 3: Cloud Firestore Schema, Security Rules & Indexes

**Files:**
- Create: `firestore.rules`
- Create: `firestore.indexes.json`
- Test: `app/src/test/resources/firestore-rules.spec.js` (or Firebase Emulator rules test)

**Interfaces:**
- Consumes: Firestore Security Rules language v2
- Produces: Rules file enforcing BR-01 data isolation and validation rules.

- [ ] **Step 1: Write `firestore.rules`**
  ```firestore
  rules_version = '2';
  service cloud.firestore {
    match /databases/{database}/documents {
      function isAuthenticated() {
        return request.auth != null;
      }
      function isOwner(agentId) {
        return isAuthenticated() && request.auth.uid == agentId;
      }
      
      match /clients/{clientId} {
        allow create: if isOwner(request.resource.data.agentId);
        allow read, update, delete: if isOwner(resource.data.agentId);
      }
      match /trips/{tripId} {
        allow create: if isOwner(request.resource.data.agentId)
                      && request.resource.data.status in ['pending', 'confirmed', 'completed'];
        allow read, update, delete: if isOwner(resource.data.agentId);
      }
      match /payments/{paymentId} {
        allow create: if isOwner(request.resource.data.agentId)
                      && request.resource.data.amount > 0
                      && request.resource.data.method in ['cash', 'card', 'transfer'];
        allow read, update, delete: if isOwner(resource.data.agentId);
      }
      match /aiSuggestions/{suggestionId} {
        allow create: if isOwner(request.resource.data.agentId);
        allow read, update, delete: if isOwner(resource.data.agentId);
      }
    }
  }
  ```
- [ ] **Step 2: Write `firestore.indexes.json`**
  Define composite indexes:
  - `trips`: `agentId` (ASC), `departureDate` (ASC)
  - `payments`: `agentId` (ASC), `date` (DESC)
- [ ] **Step 3: Verify rules syntax**
  Run Firebase Emulator / validator.

---

### Task 4: Authentication & Agent Profile Service (`AuthRepository`)

**Files:**
- Create: `app/src/main/java/com/traveldesk/app/data/repository/AuthRepository.java`
- Create: `app/src/main/java/com/traveldesk/app/data/repository/AuthRepositoryImpl.java`
- Create: `app/src/main/java/com/traveldesk/app/domain/model/Agent.java`
- Test: `app/src/test/java/com/traveldesk/app/data/repository/AuthRepositoryTest.java`

**Interfaces:**
- Consumes: `FirebaseAuth`
- Produces:
  ```java
  public interface AuthRepository {
      Task<AuthResult> register(String fullName, String email, String password);
      Task<AuthResult> login(String email, String password);
      void logout();
      Task<Void> resetPassword(String email);
      String getCurrentAgentId();
      String getCurrentAgentName();
      boolean isUserLoggedIn();
  }
  ```

- [ ] **Step 1: Write Unit Test for Input Validation & Error Mapping**
  Test validation for minimum 8 character password (`AUTH-02`), email regex, error message mapping (`AUTH-06`).
- [ ] **Step 2: Implement `AuthRepositoryImpl`**
  Implement Firebase Auth methods, set `displayName` on registration (`AUTH-01`), maintain session (`AUTH-03`).
- [ ] **Step 3: Run Unit Tests**
  Run: `gradlew testDebugUnitTest --tests "com.traveldesk.app.data.repository.AuthRepositoryTest"`
  Expected: PASS

---

### Task 5: Client Repository & Cascade Deletion Engine (`ClientRepository`)

**Files:**
- Create: `app/src/main/java/com/traveldesk/app/data/repository/ClientRepository.java`
- Create: `app/src/main/java/com/traveldesk/app/data/repository/ClientRepositoryImpl.java`
- Test: `app/src/test/java/com/traveldesk/app/data/repository/ClientRepositoryTest.java`

**Interfaces:**
- Consumes: `FirebaseFirestore`, `AuthRepository`
- Produces:
  ```java
  public interface ClientRepository {
      LiveData<List<Client>> getClients();
      LiveData<Client> getClientById(String clientId);
      Task<String> saveClient(Client client);
      Task<Void> updateClient(Client client);
      Task<Void> deleteClientCascade(String clientId); // BR-08: Deletes client + trips + payments + suggestions
      List<Client> filterClients(List<Client> source, String query); // CLI-07
  }
  ```

- [ ] **Step 1: Write unit test for `filterClients` and cascade batch definition**
  Verify substring case-insensitive matching on name and phone (T-06).
  Verify cascade deletion batch aggregates all sub-documents (T-11).
- [ ] **Step 2: Implement `ClientRepositoryImpl`**
  Implement Firestore queries with `whereEqualTo("agentId", currentAgentId)`.
  Implement `deleteClientCascade` using a Firestore `WriteBatch` to delete the client document and query-and-delete all child records in `trips`, `payments`, and `aiSuggestions`.
- [ ] **Step 3: Run Unit Tests**
  Run: `gradlew testDebugUnitTest --tests "com.traveldesk.app.data.repository.ClientRepositoryTest"`
  Expected: PASS

---

### Task 6: Trip & Payment Transactional Repositories (`TripRepository`, `PaymentRepository`)

**Files:**
- Create: `app/src/main/java/com/traveldesk/app/data/repository/TripRepository.java`
- Create: `app/src/main/java/com/traveldesk/app/data/repository/TripRepositoryImpl.java`
- Create: `app/src/main/java/com/traveldesk/app/data/repository/PaymentRepository.java`
- Create: `app/src/main/java/com/traveldesk/app/data/repository/PaymentRepositoryImpl.java`
- Test: `app/src/test/java/com/traveldesk/app/data/repository/PaymentTransactionTest.java`

**Interfaces:**
- Consumes: `FirebaseFirestore`, `TripCalculator`
- Produces:
  ```java
  public interface TripRepository {
      LiveData<List<Trip>> getTripsByClientId(String clientId);
      LiveData<List<Trip>> getUpcomingTrips(int limit);
      Task<String> saveTrip(Trip trip);
      Task<Void> updateTrip(Trip trip);
      Task<Void> deleteTripCascade(String tripId); // Deletes trip + payments
  }

  public interface PaymentRepository {
      LiveData<List<Payment>> getPaymentsByTripId(String tripId);
      Task<Void> logPaymentTransaction(String tripId, BigDecimal amount, PaymentMethod method, Date date); // PAY-05
      Task<Void> deletePaymentTransaction(String tripId, String paymentId); // PAY-07
      LiveData<Map<String, BigDecimal>> getSixMonthRevenue(); // EXT-01
  }
  ```

- [ ] **Step 1: Write Transaction Logic Test in `PaymentTransactionTest.java`**
  Mock Firestore transaction: verify that reading trip `totalPrice` and existing `paidAmount`, then adding installment updates `paidAmount` and status, rejecting if `paidAmount + amount > totalPrice` (PAY-03, PAY-05).
- [ ] **Step 2: Implement `PaymentRepositoryImpl.logPaymentTransaction`**
  Inside `firestore.runTransaction()`:
  - Read `tripDoc`
  - Check `remaining = totalPrice - paidAmount`
  - If `amount > remaining`, throw `IllegalArgumentException("Amount exceeds remaining balance of " + remaining + " TND")`
  - Compute `newPaid = paidAmount + amount`
  - Determine `newStatus = TripCalculator.evaluateTripStatus(totalPrice, newPaid, trip.returnDate, now)`
  - Write new `Payment` document
  - Update `tripDoc` with `paidAmount: newPaid` and `status: newStatus.name()`
- [ ] **Step 3: Implement `deletePaymentTransaction`**
  Inside `firestore.runTransaction()`:
  - Read `tripDoc` and `paymentDoc`
  - Compute `newPaid = paidAmount - payment.amount`
  - Determine reverted status (e.g. falls back to `pending` if under 30%)
  - Delete `paymentDoc` and update `tripDoc`
- [ ] **Step 4: Run Transaction Tests**
  Run: `gradlew testDebugUnitTest --tests "com.traveldesk.app.data.repository.PaymentTransactionTest"`
  Expected: PASS

---

### Task 7: Gemini AI Assistant Service & Strict Validator (`AIAssistantService`)

**Files:**
- Create: `app/src/main/java/com/traveldesk/app/data/ai/AIAssistantService.java`
- Create: `app/src/main/java/com/traveldesk/app/data/ai/AIResponseValidator.java`
- Create: `app/src/main/java/com/traveldesk/app/data/ai/GeminiAIAssistantImpl.java`
- Create: `app/src/main/java/com/traveldesk/app/domain/model/AIQueryRequest.java`
- Test: `app/src/test/java/com/traveldesk/app/data/ai/AIResponseValidatorTest.java`

**Interfaces:**
- Consumes: Gemini Generative AI SDK, `aiSuggestions` collection
- Produces:
  ```java
  public interface AIAssistantService {
      Task<List<AISuggestion>> generateDestinations(AIQueryRequest request);
      Task<Void> saveSuggestion(AISuggestion suggestion);
      Task<Void> markSuggestionConverted(String suggestionId, String tripId);
  }
  ```

- [ ] **Step 1: Write Unit Tests in `AIResponseValidatorTest.java`**
  - `testValidJsonArrayOfThree()`: Correct 3-item JSON parsed successfully.
  - `testStripCodeFences()`: Strips ````json ... ```` formatting correctly.
  - `testFilterOutPastDestinations()`: Rejects suggestion if city equals any destination in client's past trips (T-09).
  - `testInvalidArrayLengthRejected()`: Array with 2 or 4 items throws validation exception.
  - `testNonPositivePriceRejected()`: Negative or zero `estimatedPrice` rejected.
- [ ] **Step 2: Implement `AIResponseValidator`**
  Implement regex fence stripping and strict Jackson/Gson JSON schema parsing.
- [ ] **Step 3: Implement Prompt Construction & Auto-Retry in `GeminiAIAssistantImpl`**
  Build system & user prompt as defined in Section 10.1 of spec.
  Configure model with 30-second timeout.
  Implement 1 automatic retry on failure (Section 10.3, T-08).
- [ ] **Step 4: Run Validator Tests**
  Run: `gradlew testDebugUnitTest --tests "com.traveldesk.app.data.ai.AIResponseValidatorTest"`
  Expected: PASS

---

### Task 8: Background Worker for Late Payments (`LatePaymentWorker`)

**Files:**
- Create: `app/src/main/java/com/traveldesk/app/worker/LatePaymentWorker.java`
- Create: `app/src/main/java/com/traveldesk/app/worker/NotificationHelper.java`
- Test: `app/src/test/java/com/traveldesk/app/worker/LatePaymentWorkerTest.java`

**Interfaces:**
- Consumes: `androidx.work.Worker`, `TripRepository`, `NotificationManager`
- Produces: Periodic background job triggered daily at 09:00 (EXT-02).

- [ ] **Step 1: Implement `LatePaymentWorker`**
  Query trips with `departureDate <= now + 15 days` and `remainingBalance > 0`.
  If late trips count > 0, post Android system notification: "You have X late payment(s) to collect."
  Ensure passport number or sensitive client data is never shown in notification (GC-10).
- [ ] **Step 2: Implement Periodic Work Scheduler**
  Configure `PeriodicWorkRequest` with daily interval at 09:00 AM.
- [ ] **Step 3: Verify Worker Execution**
  Test worker with Robolectric test harness.

---

### Task 9: Backend Integration & Acceptance Test Verification

**Files:**
- Create: `app/src/test/java/com/traveldesk/app/AcceptanceTestSuite.java`

**Interfaces:**
- Consumes: All Section 1 backend repositories and engines
- Produces: Full validation report for Acceptance Tests T-01 through T-06, T-08, T-09, T-11.

- [ ] **Step 1: Run Full Backend Test Suite**
  Run: `gradlew testDebugUnitTest`
  Expected: All Unit and Integration tests PASS with zero errors.
- [ ] **Step 2: Verify Acceptance Criteria Coverage**
  - T-01: Agent auth cycle
  - T-02: Multi-agent data isolation
  - T-03: 30% confirmation boundary
  - T-04: Remaining balance ceiling check
  - T-05: 15-day late window evaluation
  - T-06: Client search substring matching
  - T-08: AI retry on invalid JSON
  - T-09: Exclusion of previous destinations
  - T-11: Cascade deletion of client tree
- [ ] **Step 3: Document Completion of Section 1**
  All backend services, repositories, transactions, rules, and tests are verified and frozen.

---

## 🛑 HARD GATE CHECKPOINT: WAIT FOR USER INSTRUCTION

> **STATUS:** BACKEND COMPLETE.
> **RULE:** DO NOT START SECTION 2 (FRONTEND) UNTIL THE USER SAYS: `"go frontend"`.

---

# SECTION 2: FRONTEND, SCREENS & UI ACTIVITIES (GATED)

### Task 10: Design System, Colors, Styles & Reusable Layout Components

**Files:**
- Create: `app/src/main/res/values/colors.xml`
- Create: `app/src/main/res/values/themes.xml`
- Create: `app/src/main/res/values/dimens.xml`
- Create: `app/src/main/res/values/strings.xml`
- Create: `app/src/main/res/drawable/` (status badges, card backgrounds, airport pill)

**Interfaces:**
- Consumes: Design specifications extracted from `TravelDesk App UI.html`
- Produces: Material 3 theme matching prototype:
  - Primary color: Navy/Indigo (`#1E293B` / `#0F172A`)
  - Accent/Tint: Blue (`#2563EB`)
  - Warning/Late: Amber/Orange (`#D97706` / `#FEF3C7`)
  - Success/Confirmed: Emerald (`#059669` / `#D1FAE5`)
  - Pending: Slate/Gray (`#64748B` / `#F1F5F9`)
  - Typography: Plus Jakarta Sans / Roboto

- [ ] **Step 1: Define Theme and Color Resources**
  Extract exact hex colors, paddings, and font sizes from `TravelDesk App UI.html`.
- [ ] **Step 2: Create Custom Badges and Drawables**
  Pill drawables for trip status (`badge_confirmed.xml`, `badge_pending.xml`, `badge_late.xml`), airport code circle/pill.
- [ ] **Step 3: Populate `strings.xml`**
  Ensure all UI text sits in `strings.xml` per Section 12 Maintainability requirement.

---

### Task 11: Authentication UI (`LoginActivity` & `RegisterActivity`)

**Files:**
- Create: `app/src/main/res/layout/activity_login.xml`
- Create: `app/src/main/res/layout/activity_register.xml`
- Create: `app/src/main/java/com/traveldesk/app/ui/auth/AuthViewModel.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/auth/LoginActivity.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/auth/RegisterActivity.java`

**Interfaces:**
- Consumes: `AuthRepository`
- Produces: Screens matching prototype Tab 1 (`unpacked_page_0_69fb5fa0_template.html`):
  - Login: Welcome back, email & password inputs, inline error banner ("Wrong password. Try again."), Log in button, Forgot password dialog, Create account button.
  - Register: Full name, email, password (>= 8 chars), confirm password, Create account button.

- [ ] **Step 1: Build XML Layouts using ViewBinding & Material Components**
  Implement exact layout from HTML design.
- [ ] **Step 2: Implement `AuthViewModel`**
  Expose `LiveData<AuthState>` handling loading, success, and error messages.
- [ ] **Step 3: Implement `LoginActivity` & `RegisterActivity`**
  Wire ViewBinding, handle text input changes, launch `DashboardActivity` on success.
- [ ] **Step 4: Verify Screen Navigation & Error States**
  Verify wrong password banner and 8-character password enforcement.

---

### Task 12: Dashboard UI (`DashboardActivity`) & Revenue Bar Chart

**Files:**
- Create: `app/src/main/res/layout/activity_dashboard.xml`
- Create: `app/src/main/res/layout/item_next_departure.xml`
- Create: `app/src/main/java/com/traveldesk/app/ui/dashboard/DashboardViewModel.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/dashboard/DashboardActivity.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/dashboard/NextDeparturesAdapter.java`

**Interfaces:**
- Consumes: `ClientRepository`, `TripRepository`, `PaymentRepository`
- Produces: Dashboard screen matching prototype Tab 2 (`unpacked_page_1_a76b01a8_template.html`):
  - Header: Date ("Sunday 15 November"), Agent greeting ("Hello, [Name]")
  - Late Payments Alert Card: Total late amount in TND (e.g. `3,450 TND`) with late trips count
  - Stats Cards: Total Clients count + "All clients" button, Upcoming Trips count + "Add client" button
  - Next Departures List: RecyclerView showing up to 5 upcoming trips with airport badge (IST, RAK, LIS), client name, departure date, balance, and Late/Pending badge
  - Revenue Chart: 6-month bar chart powered by MPAndroidChart (EXT-01)
  - Options menu with Logout button (AUTH-04)

- [ ] **Step 1: Build Dashboard Layout & RecyclerView Item**
  Implement exact layout matching prototype cards, badges, and chart container.
- [ ] **Step 2: Implement `DashboardViewModel`**
  Aggregate client count, upcoming departures, late amount calculation via `TripCalculator`, and monthly revenue.
- [ ] **Step 3: Configure MPAndroidChart BarChart**
  Set up bar colors, month labels on X-axis (Jun-Nov), value formatting in TND.
- [ ] **Step 4: Implement `DashboardActivity` with Lifecycle Auto-Refresh**
  Refresh data in `onResume()` (DSH-05).

---

### Task 13: Client Directory & Form (`ClientListActivity` & `AddEditClientActivity`)

**Files:**
- Create: `app/src/main/res/layout/activity_client_list.xml`
- Create: `app/src/main/res/layout/item_client.xml`
- Create: `app/src/main/res/layout/activity_add_edit_client.xml`
- Create: `app/src/main/java/com/traveldesk/app/ui/client/ClientListViewModel.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/client/ClientListActivity.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/client/ClientAdapter.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/client/AddEditClientActivity.java`

**Interfaces:**
- Consumes: `ClientRepository`
- Produces:
  - `ClientListActivity`: Search bar with real-time text listener (CLI-07), RecyclerView of clients sorted by name (CLI-06), avatar with initials (e.g. "SB"), phone, city, trips count pill.
  - `AddEditClientActivity`: Full name*, Phone* (validated 8-digits or + international), Email, City, Passport number, Multi-select Material ChipGroup for tastes (Beach, Culture, Adventure, Nature, Shopping, Relaxation) (CLI-01, CLI-02).

- [ ] **Step 1: Implement `ClientListActivity` with Search Filter**
  Wire `SearchView` or `EditText` with `TextWatcher` to filter client list dynamically.
- [ ] **Step 2: Implement `AddEditClientActivity` with Taste Chips**
  Set up ChipGroup with pre-defined chips. Handle create and edit mode from intent extras.
- [ ] **Step 3: Test Form Validation**
  Verify required name and phone, international phone format validation (CLI-03).

---

### Task 14: Client Details & Deletion Dialog (`ClientDetailsActivity`)

**Files:**
- Create: `app/src/main/res/layout/activity_client_details.xml`
- Create: `app/src/main/res/layout/item_client_trip.xml`
- Create: `app/src/main/res/layout/item_saved_suggestion.xml`
- Create: `app/src/main/java/com/traveldesk/app/ui/client/ClientDetailsViewModel.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/client/ClientDetailsActivity.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/client/ClientTripsAdapter.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/client/SavedSuggestionsAdapter.java`

**Interfaces:**
- Consumes: `ClientRepository`, `TripRepository`, `AIAssistantService`
- Produces: Detailed file screen matching prototype Tab 3 (`unpacked_page_2_7d43d06d_template.html`):
  - Client header card: Initials avatar, name, phone, city
  - Passport masking: `••••••789` with tap-to-reveal toggle (CLI-09)
  - Travel tastes chip display
  - Trips list: cards with destination, dates, status badge, progress bar ("Paid 1,000 of 3,000 TND", "2,000 left · Late")
  - Saved AI suggestions list: cards with country, city, price, and "Converted" marker (AI-10)
  - Action buttons: "Add trip", "AI ideas", "Edit", "Delete"
  - Deletion confirmation dialog stating how many trips and payments will be removed (CLI-05, BR-08)

- [ ] **Step 1: Build Layout and Adapters**
  Implement nested RecyclerViews for trips and suggestions.
- [ ] **Step 2: Implement Masked Passport Toggle**
  Show masked string initially, reveal on click listener.
- [ ] **Step 3: Implement Delete Confirmation Dialog**
  Count child trips and payments, display warning message, execute `deleteClientCascade` on confirm.

---

### Task 15: Trip & Payment Management Screen (`TripPaymentActivity`)

**Files:**
- Create: `app/src/main/res/layout/activity_trip_payment.xml`
- Create: `app/src/main/res/layout/item_payment_installment.xml`
- Create: `app/src/main/java/com/traveldesk/app/ui/trip/TripPaymentViewModel.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/trip/TripPaymentActivity.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/trip/PaymentHistoryAdapter.java`

**Interfaces:**
- Consumes: `TripRepository`, `PaymentRepository`, `TripCalculator`
- Produces: Screen matching prototype Tab 4 (`unpacked_page_3_a2af6c83_template.html`):
  - Trip overview: Destination badge, city, dates, status badge, countdown ("Departs in X days")
  - Financial card: Paid amount, Total price, Remaining balance, progress bar with milestone mark at 30% ("White mark: 30 percent confirms the trip")
  - Payment logging form: Amount input, Date picker (default today, future disabled PAY-04), Payment method toggle (Cash, Card, Transfer), "Log payment" button
  - Payment history list: Installment cards (Amount, Date · Method), delete button with recalculation confirmation

- [ ] **Step 1: Build Activity Layout and Payment Progress Bar**
  Custom progress bar showing paid progress and 30% threshold tick.
- [ ] **Step 2: Implement `TripPaymentViewModel`**
  Observe trip details, payment history, compute balance dynamically.
- [ ] **Step 3: Wire Payment Logging Form with Instant Validation**
  Disable log button or show error immediately if amount > remaining balance or <= 0 (PAY-03).
- [ ] **Step 4: Implement Payment Deletion with Status Recalculation**
  Call `deletePaymentTransaction` and update UI.

---

### Task 16: AI Destination Assistant Screen (`AIAssistantActivity`)

**Files:**
- Create: `app/src/main/res/layout/activity_ai_assistant.xml`
- Create: `app/src/main/res/layout/item_destination_card.xml`
- Create: `app/src/main/java/com/traveldesk/app/ui/ai/AIAssistantViewModel.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/ai/AIAssistantActivity.java`
- Create: `app/src/main/java/com/traveldesk/app/ui/ai/DestinationCardsAdapter.java`

**Interfaces:**
- Consumes: `AIAssistantService`, `ClientRepository`, `TripRepository`
- Produces: AI Assistant screen matching prototype Tab 4 (`unpacked_page_3_a2af6c83_template.html`):
  - Client context header: Client name, auto-injected tastes chips, excluded past destinations ("Not proposed again: ...")
  - Query form: Budget input (TND), Season selector (Spring, Summer, Autumn, Winter), Duration (days, 1-30), Number of travelers (1-10), "Get 3 ideas" button
  - Loading screen: "Finding 3 destinations", animated indicator, 30s timeout handler with Cancel / Retry button (AI-07)
  - Results state: "3 ideas for [Client Name]", 3 destination cards (Country, City, Reason, Estimated price in TND, "Estimated price, check with suppliers" label)
  - Card buttons: "Save" (stores in `aiSuggestions`), "Create trip" (opens `TripPaymentActivity` with pre-filled destination & price)

- [ ] **Step 1: Build Form, Loading, and Result Layouts**
  Include ViewFlipper or visibility states for Form -> Loading -> Results.
- [ ] **Step 2: Implement `AIAssistantViewModel`**
  Load client tastes & past trip destinations automatically.
  Handle 30-second countdown timer and error retry.
- [ ] **Step 3: Implement "Create Trip" Shortcut (AI-08)**
  Pre-fill country, city, and price into `TripPaymentActivity` intent.

---

### Task 17: UI Polish, Better Design Verification & End-to-End Walkthrough

**Files:**
- Modify: Layouts and drawables across all 8 activities for pixel-perfection against `TravelDesk App UI.html`
- Create: `app/src/androidTest/java/com/traveldesk/app/EndToEndFlowTest.java`

**Interfaces:**
- Consumes: Better Design rules & UI audit guidelines
- Produces: Polished, verified Android application matching both the Cahier des Charges and the prototype UI.

- [ ] **Step 1: Run Better Design UI Verification**
  Check touch targets (>= 48 dp), text contrast, spacing consistency, and responsive portrait scaling.
- [ ] **Step 2: Execute End-to-End Instrumentation Test**
  - Flow: Register -> Dashboard -> Add Client -> Run AI Assistant -> Save Suggestion -> Create Trip -> Log Installment to 30% -> Verify Status change -> Verify Late payment alert on Dashboard.
- [ ] **Step 3: Build Signed APK**
  Run: `gradlew assembleRelease` or `gradlew assembleDebug`
  Expected: APK generated cleanly.
