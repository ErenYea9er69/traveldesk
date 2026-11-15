# Task 2 Brief: Domain Data Models & Pure Java Business Logic Engine (`TripCalculator`)

## Overview
Implement the pure Java domain models and the core business logic calculation engine `TripCalculator` with comprehensive unit tests according to the Cahier des Charges specifications.

## Global Constraints
- **Pure Java:** `TripCalculator` and domain models must have **zero Android or Firebase dependencies** so unit tests run cleanly in plain JVM.
- **BR-09 (Currency & Precision):** All monetary amounts are in Tunisian Dinars (`TND`). Calculations must use `BigDecimal` with scale 3 (`RoundingMode.HALF_UP`) representing exact millimes (1 TND = 1,000 millimes) to prevent floating-point rounding errors.
- **BR-02 (Remaining Balance):** `remainingBalance = totalPrice - paidAmount`. Must not be negative.
- **BR-03 / PAY-03 (Payment Limit):** Refuse any payment amount `<= 0` or `> remainingBalance`.
- **BR-04 / TRP-04 (Status Lifecycle):**
  - Starts as `PENDING`.
  - Becomes `CONFIRMED` when `paidAmount >= 0.30 * totalPrice` (e.g. 3,000 TND trip confirmed at 900 TND).
  - Reverts to `PENDING` if a payment deletion brings `paidAmount < 0.30 * totalPrice`.
  - Becomes `COMPLETED` once the `returnDate` passes (`returnDate.compareTo(currentDate) <= 0`).
- **BR-05 (Late Trip):** A trip is late if `remainingBalance > 0` AND departure is within 15 days or already past (`departureDate.getTime() <= currentDate.getTime() + 15L * 24 * 60 * 60 * 1000`).
- **BR-06 / DSH-03 (Late Amount):** Sum of remaining balances of all late trips belonging to an agent.

## Files to Create:
1. `app/src/main/java/com/traveldesk/app/domain/model/TripStatus.java`:
   - Enum with values: `PENDING`, `CONFIRMED`, `COMPLETED`. Include lowercase string serialization helper (`pending`, `confirmed`, `completed`) for Firestore compatibility.
2. `app/src/main/java/com/traveldesk/app/domain/model/PaymentMethod.java`:
   - Enum with values: `CASH`, `CARD`, `TRANSFER`. Include lowercase string serialization helper (`cash`, `card`, `transfer`).
3. `app/src/main/java/com/traveldesk/app/domain/model/Client.java`:
   - Fields: `id`, `agentId`, `fullName`, `phone`, `email`, `city`, `passportNumber`, `List<String> tastes`, `createdAt`, `updatedAt`.
   - Standard getters/setters/constructors (including no-arg constructor for Firestore deserialization).
4. `app/src/main/java/com/traveldesk/app/domain/model/Trip.java`:
   - Fields: `id`, `agentId`, `clientId`, `country`, `city`, `departureDate` (Date), `returnDate` (Date), `totalPrice` (BigDecimal), `paidAmount` (BigDecimal), `status` (TripStatus), `sourceSuggestionId` (String), `createdAt` (Date).
   - Getters/setters/constructors.
5. `app/src/main/java/com/traveldesk/app/domain/model/Payment.java`:
   - Fields: `id`, `agentId`, `clientId`, `tripId`, `amount` (BigDecimal), `date` (Date), `method` (PaymentMethod), `createdAt` (Date).
   - Getters/setters/constructors.
6. `app/src/main/java/com/traveldesk/app/domain/model/AISuggestion.java`:
   - Fields: `id`, `agentId`, `clientId`, `budget` (BigDecimal), `season` (String), `durationDays` (int), `travelers` (int), `country` (String), `city` (String), `reason` (String), `estimatedPrice` (BigDecimal), `convertedTripId` (String), `createdAt` (Date).
   - Getters/setters/constructors.
7. `app/src/main/java/com/traveldesk/app/domain/engine/TripCalculator.java`:
   - Static methods:
     ```java
     public static BigDecimal calculateRemainingBalance(BigDecimal totalPrice, BigDecimal paidAmount);
     public static boolean isPaymentAllowed(BigDecimal paymentAmount, BigDecimal remainingBalance);
     public static TripStatus evaluateTripStatus(BigDecimal totalPrice, BigDecimal paidAmount, Date returnDate, Date currentDate);
     public static boolean isTripLate(Date departureDate, BigDecimal remainingBalance, Date currentDate);
     public static BigDecimal calculateTotalLateAmount(List<Trip> trips, Date currentDate);
     ```
8. `app/src/test/java/com/traveldesk/app/domain/engine/TripCalculatorTest.java`:
   - Comprehensive tests validating T-03, T-04, T-05 and boundary precision down to millimes.

## Testing & Verification Steps:
- Execute TDD: Write `TripCalculatorTest.java` first, verify failures, then implement `TripCalculator.java`.
- Run: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.domain.engine.TripCalculatorTest"`
- Ensure all tests pass with 100% assertion success and zero warnings.
- Commit with message: `feat: implement domain models and pure java TripCalculator engine`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-2-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
