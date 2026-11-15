# Task 2 Report: Domain Data Models & Pure Java Business Logic Engine (`TripCalculator`)

## 1. Overview
Task 2 implemented the pure Java domain models and the central mathematical/business logic calculation engine `TripCalculator` according to the Cahier des Charges requirements. The domain layer has zero Android and zero Firebase dependencies, ensuring deterministic, lightning-fast execution in plain JVM unit test environments.

## 2. Implemented Components

### Domain Enums & Models (`app/src/main/java/com/traveldesk/app/domain/model/`)
- `TripStatus.java`:
  - Enum values: `PENDING`, `CONFIRMED`, `COMPLETED`.
  - Case-insensitive string parsing (`fromString`) and lowercase string serialization helpers (`pending`, `confirmed`, `completed`) for Firestore compatibility.
- `PaymentMethod.java`:
  - Enum values: `CASH`, `CARD`, `TRANSFER`.
  - Case-insensitive string parsing (`fromString`) and lowercase string serialization helpers (`cash`, `card`, `transfer`).
- `Client.java`:
  - Fields: `id`, `agentId`, `fullName`, `phone`, `email`, `city`, `passportNumber`, `List<String> tastes`, `Date createdAt`, `Date updatedAt`.
  - Full and no-arg constructors for Firestore deserialization, getters/setters, defensive list copy, and `equals`/`hashCode` based on `(id, agentId)`.
- `Trip.java`:
  - Fields: `id`, `agentId`, `clientId`, `country`, `city`, `departureDate`, `returnDate`, `totalPrice`, `paidAmount`, `status`, `sourceSuggestionId`, `createdAt`.
  - Default initialization to `TripStatus.PENDING` and `0.000` TND paidAmount with scale 3.
- `Payment.java`:
  - Fields: `id`, `agentId`, `clientId`, `tripId`, `amount`, `date`, `method`, `createdAt`.
  - Full and no-arg constructors, `equals`/`hashCode`, default scale 3 `amount`.
- `AISuggestion.java`:
  - Fields: `id`, `agentId`, `clientId`, `budget`, `season`, `durationDays`, `travelers`, `country`, `city`, `reason`, `estimatedPrice`, `convertedTripId`, `createdAt`.
  - Helper `isConverted()` checking non-empty `convertedTripId`.

### Business Calculation Engine (`app/src/main/java/com/traveldesk/app/domain/engine/TripCalculator.java`)
- **BR-09 (TND Precision & Millimes):** `SCALE = 3`, `RoundingMode.HALF_UP` strictly applied to all monetary operations.
- **BR-02 (Remaining Balance):** `calculateRemainingBalance(BigDecimal totalPrice, BigDecimal paidAmount)`. Enforces `remaining >= 0` and non-null/non-negative arguments.
- **BR-03 / PAY-03 / T-04 (Payment Limit):** `isPaymentAllowed(BigDecimal paymentAmount, BigDecimal remainingBalance)`. Refuses `<= 0` or `> remainingBalance`.
- **BR-04 / TRP-04 / T-03 (Status Lifecycle):** `evaluateTripStatus(BigDecimal totalPrice, BigDecimal paidAmount, Date returnDate, Date currentDate)`:
  - Transition to `COMPLETED` once `returnDate <= currentDate`.
  - Transition to `CONFIRMED` when `paidAmount >= 0.30 * totalPrice`.
  - Reversion to `PENDING` if payments deleted bring `paidAmount < 0.30 * totalPrice`.
- **BR-05 / T-05 (Late Trip Evaluation):** `isTripLate(Date departureDate, BigDecimal remainingBalance, Date currentDate)`:
  - Computed at runtime (never persisted). Returns true if `remainingBalance > 0` AND departure is within 15 days or past (`departureDate.getTime() <= currentDate.getTime() + 15 * 24 * 60 * 60 * 1000L`).
- **BR-06 / DSH-03 (Late Amount Aggregation):** `calculateTotalLateAmount(List<Trip> trips, Date currentDate)`:
  - Accurately sums remaining balances of all late trips belonging to an agent.

## 3. TDD Workflow & Verification Evidence

1. **Test-First Phase:**
   - Authored `TripCalculatorTest.java` with 21 test cases targeting all business rules, boundaries, and floating-point precision edge cases.
   - Executed `gradlew testDebugUnitTest --tests "com.traveldesk.app.domain.engine.TripCalculatorTest"`.
   - Verified compilation failure (82 errors: missing classes/symbols `Trip`, `TripStatus`, `TripCalculator`).
2. **Implementation Phase:**
   - Created all domain models, enums, and `TripCalculator.java`.
   - Ran `gradlew testDebugUnitTest --tests "com.traveldesk.app.domain.engine.TripCalculatorTest"`.
   - Result: BUILD SUCCESSFUL, all 21 tests passed.
3. **Domain Models Test Coverage:**
   - Authored `DomainModelsTest.java` covering enum conversions, unknown value handling, all model constructors, getters, setters, and `isConverted` logic.
   - Ran `gradlew testDebugUnitTest --rerun-tasks --info`.
   - Result: 29 tests executed, 0 failures, 0 errors, 0 skipped.
4. **Pure Java Invariant Check:**
   - Verified imports across `com.traveldesk.app.domain`: only `java.io.*`, `java.math.*`, `java.util.*`. Zero Android/Firebase imports.

## 4. Test Suite Summary
- `com.traveldesk.app.domain.engine.TripCalculatorTest`: 21/21 passed (0.009s)
- `com.traveldesk.app.domain.model.DomainModelsTest`: 8/8 passed (0.018s)
- Total domain tests: 29 passed, 100% assertion success rate.
