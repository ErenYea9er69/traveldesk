# Task 8 Brief: Background Worker for Late Payment Notifications (`LatePaymentWorker`)

## Overview
Implement the WorkManager periodic background worker and local notification mechanism for late payments according to Section 4.7 (`EXT-02`), Section 9 (Security & Privacy), and Business Rules `BR-05` and `BR-06` of the Cahier des Charges.

## Global Constraints & Requirements
- **EXT-02 (Late Payment Background Job):**
  - Uses AndroidX `WorkManager`.
  - Runs once daily at 09:00 AM.
  - Queries active trips belonging to the authenticated agent and determines if any are late per `BR-05` (`departureDate <= now + 15 days` and `remainingBalance > 0`).
  - If late trips exist, posts a local notification alerting the agent with the late count and total late amount in TND (`BR-06`).
- **Section 9 & GC-10 (Privacy & Data Masking):**
  - **The passport number or sensitive client data must NEVER appear in notifications or logs.**
  - Notification copy: e.g. "You have 2 late payments to collect totaling 3,450.000 TND."
- **Clean Architecture & Testability:**
  - `LatePaymentWorker` should allow injecting `TripRepository`, `TripCalculator`, and notification handler for pure, fast unit testing.
  - Initial delay calculation for 09:00 AM scheduling must be isolated and testable.

## Files to Create:
1. `app/src/main/java/com/traveldesk/app/worker/NotificationHelper.java`:
   - Sets up notification channel (`late_payments_channel`, "Late Payment Alerts", `NotificationManager.IMPORTANCE_DEFAULT`).
   - `void showLatePaymentNotification(Context context, int lateTripCount, BigDecimal totalLateAmount)`: builds notification using `NotificationCompat.Builder`, includes small icon (`android.R.drawable.ic_dialog_alert`), title "TravelDesk: Late Payments", body text formatted with count and TND amount, auto-cancel enabled.
2. `app/src/main/java/com/traveldesk/app/worker/LatePaymentWorker.java`:
   - Extends `androidx.work.Worker`:
     - Constructor: `LatePaymentWorker(@NonNull Context context, @NonNull WorkerParameters params)`
     - Optional setter or constructor for testing dependency injection (`TripRepository`, `NotificationHelperWrapper`).
     - `doWork()`:
       1. Retrieves agent trips from `TripRepository`.
       2. Filters trips where `TripCalculator.isTripLate(departureDate, remainingBalance, now)` is true.
       3. Computes total late amount via `TripCalculator.calculateTotalLateAmount`.
       4. If `lateCount > 0`, triggers notification.
       5. Returns `Result.success()`.
3. `app/src/main/java/com/traveldesk/app/worker/LatePaymentScheduler.java`:
   - Pure calculation and WorkManager enqueue helper:
     - `long calculateInitialDelayMillis(Calendar now, int targetHour, int targetMinute)`: calculates delay to 09:00 AM (if now is 07:00 -> 2 hours; if now is 10:00 -> 23 hours to next day).
     - `void scheduleDailyLatePaymentCheck(Context context)`: enqueues `PeriodicWorkRequest` (24h repeat interval, initial delay, `ExistingPeriodicWorkPolicy.KEEP`).
4. `app/src/test/java/com/traveldesk/app/worker/LatePaymentWorkerTest.java`:
   - Unit tests:
     - Verifies `calculateInitialDelayMillis` for before-9AM, exact-9AM, and after-9AM times.
     - Verifies `LatePaymentWorker` logic:
       - When late trips exist -> notifies with exact count and total late TND amount.
       - When zero late trips exist -> does not post notification.
       - Verifies that notification message contains no passport number or PII.

## Testing & Verification Steps:
- Execute: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.worker.LatePaymentWorkerTest"`
- Ensure all tests pass cleanly.
- Run full suite: `.\gradlew.bat testDebugUnitTest`
- Commit with message: `feat: implement WorkManager LatePaymentWorker and notification scheduler`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-8-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
