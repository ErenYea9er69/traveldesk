# Task 6 Report: Trip & Payment Transactional Repositories (`TripRepository`, `PaymentRepository`)

## 1. Overview
Task 6 implements the Trip and Payment data management layer and atomic Firestore transactional payment engine according to Sections 4.3 (`TRP-01` through `TRP-05`), 4.4 (`PAY-01` through `PAY-07`), 4.6/4.7 (`EXT-01`, `DSH-02`, `DSH-03`), and Business Rules `BR-01` through `BR-06`, `BR-08`, and `BR-09`.

It enforces strict agent data ownership across all operations (`BR-01`), verifies trip and payment parameters (`TripValidator`), manages trip lifecycles, and executes atomic transactions (`runTransaction`) for logging installments and deleting installments with automatic status transitions (`CONFIRMED` at >= 30% deposit, reversion to `PENDING` if deleted below 30%) and overpayment prevention (`T-04`). In addition, it implements atomic cascade deletion of trips and linked payments (`BR-08`, `TRP-03`), upcoming trip queries (`DSH-02`), and 6-month revenue aggregation (`EXT-01`).

## 2. Implemented Components

### 1. TripWithDetails Domain Wrapper (`app/src/main/java/com/traveldesk/app/domain/model/TripWithDetails.java`)
- Domain wrapper combining `Trip` with computed financial and schedule fields:
  - `BigDecimal remainingBalance`: computed via `TripCalculator.calculateRemainingBalance(totalPrice, paidAmount)` (`BR-02`, `BR-09`).
  - `boolean isLate`: computed via `TripCalculator.isTripLate(departureDate, remainingBalance, now)` (`BR-05`).
  - `int installmentCount`: count of recorded payment installments (`PAY-06`).
- Pure Java domain model with getters, setters, constructors, `equals`, `hashCode`, and `toString`.

### 2. TripValidator Utility (`app/src/main/java/com/traveldesk/app/data/repository/TripValidator.java`)
Pure Java validation utility for trips and payments:
- `validateExistingTrip(Trip trip)`: verifies `trip != null`, required `clientId`, `country`, `city`, positive `totalPrice > 0`, non-null dates, `returnDate.after(departureDate)`, and non-negative `paidAmount <= totalPrice`.
- `validateNewTrip(Trip trip, Date currentDate)`: verifies all existing trip criteria and ensures `departureDate >= today` (calendar day comparison preventing past departures while allowing departures scheduled for today).
- `validatePayment(Payment payment, Date currentDate)`: verifies required `tripId`, positive `amount > 0`, non-null `method` (`CASH`, `CARD`, `TRANSFER`), non-null `date`, and rejects future payment dates (`PAY-04`).

### 3. TripRepository Contract (`app/src/main/java/com/traveldesk/app/data/repository/TripRepository.java`)
Defines the clean contract for trip operations:
- `Task<String> saveTrip(Trip trip)`: validates `departureDate >= today`, initializes `paidAmount` to 0.000 TND and `status` to `PENDING`, assigns `agentId` and `createdAt`, and returns generated ID.
- `Task<Void> updateTrip(Trip trip)`: updates trip data and re-evaluates lifecycle status.
- `Task<Trip> getTripById(String tripId)`: retrieves trip by ID with `BR-01` agent isolation.
- `Task<List<Trip>> getTripsByClientId(String clientId)`: retrieves trips for a client owned by the current agent.
- `Task<List<Trip>> getUpcomingTrips(int limit)`: queries trips where `departureDate >= today` ordered by `departureDate` ascending (`DSH-02`).
- `Task<List<Trip>> getAllAgentTrips()`: retrieves all trips belonging to the agent (`DSH-03`, `BR-06`).
- `Task<Void> deleteTripCascade(String tripId)`: atomically deletes trip document and all associated child payments (`TRP-03`, `BR-08`).
- `Task<TripWithDetails> getTripWithDetails(String tripId)`: resolves trip with calculated remaining balance, late flag, and installment count.

### 4. TripRepositoryImpl (`app/src/main/java/com/traveldesk/app/data/repository/TripRepositoryImpl.java`)
Cloud Firestore implementation with full DI support:
- Enforces `BR-01` agent isolation on all read and write queries.
- Safe serialization and deserialization supporting `toObject(Trip.class)` and document field parsing with `parseBigDecimal` across `Double`, `Long`, `BigDecimal`, and `String` representations.
- Batch cascade deletion deleting the trip document and child payments in a single atomic `WriteBatch`.

### 5. PaymentRepository Contract (`app/src/main/java/com/traveldesk/app/data/repository/PaymentRepository.java`)
Defines the contract for payment installments and revenue reporting:
- `Task<String> logPaymentTransaction(String tripId, BigDecimal amount, PaymentMethod method, Date date)`: atomic installment transaction (`PAY-05`).
- `Task<Void> deletePaymentTransaction(String tripId, String paymentId)`: atomic installment deletion (`PAY-07`).
- `Task<List<Payment>> getPaymentsByTripId(String tripId)`: payment history ordered by date descending (`PAY-06`).
- `Task<Map<String, BigDecimal>> getSixMonthRevenue()`: 6-month monthly revenue aggregation (`EXT-01`).

### 6. PaymentRepositoryImpl (`app/src/main/java/com/traveldesk/app/data/repository/PaymentRepositoryImpl.java`)
Atomic Firestore transaction engine:
- **PAY-05 Atomic Installment Logging (`firestore.runTransaction`):**
  1. Reads `Trip` document inside the transaction.
  2. Computes `remainingBalance = totalPrice - paidAmount`.
  3. Rejects with `IllegalArgumentException("Amount exceeds remaining balance of " + remainingBalance + " TND")` if `amount > remainingBalance` (`BR-03`, `T-04`).
  4. Computes `newPaid = paidAmount + amount`.
  5. Evaluates new status via `TripCalculator.evaluateTripStatus(totalPrice, newPaid, returnDate, now)` (transitions to `CONFIRMED` when `newPaid >= 0.30 * totalPrice` per `BR-04`, `T-03`).
  6. Creates and writes new `Payment` document with generated ID.
  7. Updates `Trip` document with `paidAmount: newPaid` and `status: newStatus.name()`.
  8. Returns generated payment ID.
- **PAY-07 Atomic Installment Deletion (`firestore.runTransaction`):**
  1. Reads `Payment` and `Trip` documents inside transaction.
  2. Verifies `BR-01` agent ownership for both documents.
  3. Computes `newPaid = paidAmount - payment.amount` (floored at 0.000).
  4. Evaluates reverted status via `TripCalculator.evaluateTripStatus` (reverts from `CONFIRMED` to `PENDING` if `newPaid < 0.30 * totalPrice`).
  5. Updates `Trip` with `paidAmount: newPaid` and reverted status.
  6. Deletes `Payment` document.
- **EXT-01 6-Month Revenue Aggregation:**
  - `aggregateSixMonthRevenue(List<Payment> payments, Date referenceDate)`: pure logic helper initializing a chronological `LinkedHashMap<String, BigDecimal>` covering 6 calendar months (`yyyy-MM`) ending in the current month, initialized to 0.000 TND and aggregating payment amounts with scale 3 precision.
- **PAY-06 Payment History:**
  - Queries payments by `agentId` and `tripId` and sorts by `date` descending (newest first).

### 7. Cloud Firestore Indexes (`firestore.indexes.json`)
Appended composite index for `clients` `(agentId ASC, fullName ASC)` alongside existing composite indexes for `trips` `(agentId ASC, departureDate ASC)` and `payments` `(agentId ASC, date DESC)`.

## 3. Unit Test Suite (`app/src/test/java/com/traveldesk/app/data/repository/TripAndPaymentRepositoryTest.java`)
Implemented 29 comprehensive unit tests covering:
1. `TripValidator`:
   - Null trip rejection
   - Missing client ID, country, city rejection
   - Zero, negative, and null total price rejection
   - Null departure and return date rejection
   - Return date before/same as departure date rejection
   - Negative paid amount and paid amount exceeding total price rejection
   - Existing trips allowing past departure dates
   - New trips rejecting past departure dates (`departureDate < today`)
   - New trips allowing today and future departure dates
   - Payment validation (null payment, missing tripId, non-positive amount, missing method, missing date, future date rejection per `PAY-04`)
2. `TripWithDetails`:
   - Property getters/setters, `equals`, `hashCode`, and `toString` verification.
3. `TripRepository`:
   - `saveTrip`: unauthenticated failure, invalid trip failure, initialization of fields (`agentId`, `createdAt`, `paidAmount = 0.000`, `status = PENDING`) and document ID generation.
   - `updateTrip`: unauthenticated failure, valid update with status re-evaluation.
   - `getTripById`: unauthenticated failure, not-found document, `BR-01` agent mismatch rejection (returns null), and authorized retrieval.
   - `getTripsByClientId`: unauthenticated failure and query filtering by `agentId` and `clientId`.
   - `getUpcomingTrips`: unauthenticated failure, query configuration (`agentId`, `departureDate >= startOfToday`, `orderBy departureDate ASC`, `limit`).
   - `getAllAgentTrips`: unauthenticated failure and query filtering by `agentId`.
   - `deleteTripCascade`: atomic batch deletion of trip document and all child payment records (`TRP-03`, `BR-08`).
   - `getTripWithDetails`: combines trip data with remaining balance, late flag, and installment count.
4. `PaymentRepository`:
   - `logPaymentTransaction`:
     - Overpayment rejection exceeding remaining balance with remaining balance message (`BR-03`, `PAY-03`, `T-04`).
     - Foreign trip security denial (`BR-01`).
     - Successful payment: writing payment document, updating trip `paidAmount`, and transitioning status to `CONFIRMED` when reaching >= 30% (`BR-04`, `T-03`).
   - `deletePaymentTransaction`:
     - Reverting trip status from `CONFIRMED` to `PENDING` when deleted payment causes paid amount to drop below 30% (`PAY-07`, `BR-04`).
     - Deleting payment document and updating trip document.
   - `getPaymentsByTripId`: ordering payments by date descending (`PAY-06`).
   - `getSixMonthRevenue`: query delegation and mapping.
   - `aggregateSixMonthRevenue`: pure logic testing 6-month window grouping, exclusion of older payments (> 6 months), and exact TND millimes summation.

## 4. Verification Results
- **Targeted Test Execution:**
  ```powershell
  .\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.data.repository.TripAndPaymentRepositoryTest"
  ```
  **Result:** 29/29 tests passed (100% success rate, 0 failures, 0 errors, 0 skipped).
- **Full Suite Execution:**
  ```powershell
  .\gradlew.bat testDebugUnitTest
  ```
  **Result:** 135/135 tests passed (100% success rate across all test classes, 0 failures, 0 regressions).

## 5. Commits Created
- `ec99af3`: `feat: implement TripRepository, PaymentRepository with atomic transactions and cascade deletion`
