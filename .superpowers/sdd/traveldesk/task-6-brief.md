# Task 6 Brief: Trip & Payment Transactional Repositories (`TripRepository`, `PaymentRepository`)

## Overview
Implement the Trip and Payment data management layer and atomic Firestore transactional payment engine according to Sections 4.3 (`TRP-01` through `TRP-05`), 4.4 (`PAY-01` through `PAY-07`), 4.6/4.7 (`EXT-01`, `DSH-02`, `DSH-03`), and Business Rules `BR-01` through `BR-06`, `BR-08`, and `BR-09`.

## Global Constraints & Requirements
- **BR-01 (Agent Data Isolation):** All queries and mutations in `trips` and `payments` must strictly bind to `agentId == authRepository.getCurrentAgentId()`.
- **TRP-01 & TRP-02 (Trip Validation):**
  - Country and city required.
  - `totalPrice > 0` (BigDecimal with scale 3 in TND).
  - `returnDate` must be after `departureDate`.
  - When creating a trip, `departureDate` must not be in the past (`departureDate >= today`).
- **TRP-03 & BR-08 (Trip Cascade Deletion):**
  - Deleting a trip must delete the trip document AND all linked payments in `payments` collection (`tripId == trip.id`).
- **TRP-04, BR-04, TRP-05, BR-05 (Trip Status & Late Evaluation):**
  - Uses `TripCalculator.evaluateTripStatus(totalPrice, paidAmount, returnDate, now)`:
    - `COMPLETED` if return date has passed.
    - `CONFIRMED` if `paidAmount >= 0.30 * totalPrice`.
    - `PENDING` otherwise.
  - Runtime computation: remaining balance (`totalPrice - paidAmount`) and late flag (`isTripLate`).
- **PAY-01 through PAY-05, BR-03, T-04 (Atomic Payment Transaction):**
  - Amount must be `> 0` and `<= remainingBalance`.
  - Payment date defaults to today and must not fall in the future (`PAY-04`).
  - Method must be `cash`, `card`, or `transfer`.
  - **Firestore Transaction (`runTransaction`):**
    1. Read `Trip` document inside the transaction.
    2. Compute `remainingBalance = totalPrice - paidAmount`.
    3. If `amount > remainingBalance`, throw `IllegalArgumentException` stating remaining balance (PAY-03, T-04).
    4. Compute `newPaid = paidAmount + amount`.
    5. Determine `newStatus = TripCalculator.evaluateTripStatus(totalPrice, newPaid, returnDate, now)`.
    6. Write new `Payment` document with generated ID.
    7. Update `Trip` document with `paidAmount: newPaid` and `status: newStatus.name()`.
- **PAY-06 (Payment History):**
  - Query payments for a trip ordered by `date` descending (newest first).
- **PAY-07 (Atomic Payment Deletion Transaction):**
  - Inside a transaction:
    1. Read `Payment` document and linked `Trip` document.
    2. Compute `newPaid = paidAmount - payment.amount`.
    3. Determine reverted status (`TripCalculator.evaluateTripStatus(totalPrice, newPaid, returnDate, now)` - e.g. reverts from CONFIRMED to PENDING if drops below 30%).
    4. Update `Trip` document with `newPaid` and reverted status.
    5. Delete `Payment` document.
- **EXT-01 (6-Month Revenue Aggregation):**
  - Aggregate total payments logged per month for the last 6 months for the dashboard chart.
- **Upcoming Trips & Late Trips (DSH-02, DSH-03, BR-06):**
  - Query upcoming trips (departureDate >= today) ordered by departureDate ascending.
  - Query all agent trips and compute total late amount via `TripCalculator.calculateTotalLateAmount`.

## Files to Create/Update:
1. `app/src/main/java/com/traveldesk/app/domain/model/TripWithDetails.java`:
   - Domain wrapper model for a `Trip` containing computed fields:
     - `BigDecimal remainingBalance`
     - `boolean isLate`
     - `int installmentCount`
2. `app/src/main/java/com/traveldesk/app/data/repository/TripValidator.java`:
   - Pure Java validator:
     - `String validateNewTrip(Trip trip, Date currentDate)`
     - `String validateExistingTrip(Trip trip)`
     - `String validatePayment(Payment payment, Date currentDate)`
3. `app/src/main/java/com/traveldesk/app/data/repository/TripRepository.java`:
   - Interface defining:
     ```java
     public interface TripRepository {
         Task<String> saveTrip(Trip trip);
         Task<Void> updateTrip(Trip trip);
         Task<Trip> getTripById(String tripId);
         Task<List<Trip>> getTripsByClientId(String clientId);
         Task<List<Trip>> getUpcomingTrips(int limit);
         Task<List<Trip>> getAllAgentTrips();
         Task<Void> deleteTripCascade(String tripId);
         Task<TripWithDetails> getTripWithDetails(String tripId);
     }
     ```
4. `app/src/main/java/com/traveldesk/app/data/repository/TripRepositoryImpl.java`:
   - Firestore implementation using `TripValidator`, `TripCalculator`, and `AuthRepository`.
5. `app/src/main/java/com/traveldesk/app/data/repository/PaymentRepository.java`:
   - Interface defining:
     ```java
     public interface PaymentRepository {
         Task<String> logPaymentTransaction(String tripId, BigDecimal amount, PaymentMethod method, Date date);
         Task<Void> deletePaymentTransaction(String tripId, String paymentId);
         Task<List<Payment>> getPaymentsByTripId(String tripId);
         Task<Map<String, BigDecimal>> getSixMonthRevenue();
     }
     ```
6. `app/src/main/java/com/traveldesk/app/data/repository/PaymentRepositoryImpl.java`:
   - Transactional Firestore implementation executing atomic transactions for logging and deleting payments.
7. Append composite index for `clients` `(agentId ASC, fullName ASC)` in `firestore.indexes.json`.
8. `app/src/test/java/com/traveldesk/app/data/repository/TripAndPaymentRepositoryTest.java`:
   - Comprehensive unit tests:
     - Tests `TripValidator` (valid/invalid dates, prices, future payment checks, method checks).
     - Tests `TripWithDetails` computed values.
     - Tests `TripRepository` operations and cascade deletion logic.
     - Tests `PaymentRepository` transactional logic (payment success, rejection when exceeding balance T-04, 30% status update T-03, payment deletion reversion, and 6-month revenue grouping).

## Testing & Verification Steps:
- Execute: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.data.repository.TripAndPaymentRepositoryTest"`
- Ensure all tests pass with 100% assertion success and zero warnings.
- Run full suite: `.\gradlew.bat testDebugUnitTest`
- Commit with message: `feat: implement TripRepository, PaymentRepository with atomic transactions and cascade deletion`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-6-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
