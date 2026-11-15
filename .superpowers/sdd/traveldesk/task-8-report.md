# Task 8 Report: Background Worker for Late Payment Notifications (`LatePaymentWorker`)

## 1. Overview
Task 8 implements the daily periodic background check for late payments and local notification mechanism according to Section 4.7 (`EXT-02`), Section 9 (Security & Privacy), and Business Rules `BR-05` and `BR-06` of the TravelDesk Cahier des Charges.

It leverages AndroidX `WorkManager` configured with a 24-hour interval and an isolated initial delay targeting 09:00 AM daily. When executed, `LatePaymentWorker` queries all active trips for the authenticated agent (`BR-01`), evaluates whether trips are overdue per `BR-05` (`departureDate <= now + 15 days` and `remainingBalance > 0`), aggregates the total overdue balance in Tunisian Dinar (`BR-06`), and triggers a local notification formatted with millimes precision without exposing sensitive client data or passport numbers (`GC-10`).

---

## 2. Implemented Components

### 1. `NotificationHelperWrapper` (`app/src/main/java/com/traveldesk/app/worker/NotificationHelperWrapper.java`)
- Interface abstraction for late payment notification delivery.
- Enables clean architecture and mock-driven testing without requiring Android OS notification services during unit tests:
  - `void showLatePaymentNotification(Context context, int lateTripCount, BigDecimal totalLateAmount)`

### 2. `NotificationHelper` (`app/src/main/java/com/traveldesk/app/worker/NotificationHelper.java`)
- Implements `NotificationHelperWrapper` and manages Android notification channels and display:
  - **Notification Channel:**
    - `CHANNEL_ID`: `"late_payments_channel"`
    - `CHANNEL_NAME`: `"Late Payment Alerts"`
    - `CHANNEL_DESCRIPTION`: `"Alerts for trips with overdue payments"`
    - Importance: `NotificationManager.IMPORTANCE_DEFAULT`
    - Creates channel on Android 8.0+ (Oreo, API 26+) via `createNotificationChannel(Context context)`.
  - **Copy Formatting & Privacy Invariants (`GC-10`, Section 9):**
    - `formatNotificationMessage(int lateTripCount, BigDecimal totalLateAmount)`:
      - Singular: `"You have 1 late payment to collect totaling 1,250.000 TND."`
      - Plural: `"You have 2 late payments to collect totaling 3,450.000 TND."`
      - Safe null handling defaults to `"0.000 TND"`.
      - **Zero PII**: Contains strictly late trip count and formatted TND amount. Never logs or displays client names, client IDs, or passport numbers.
  - **Notification Presentation:**
    - Small Icon: `android.R.drawable.ic_dialog_alert`
    - Title: `"TravelDesk: Late Payments"`
    - Style: `NotificationCompat.BigTextStyle`
    - Auto-cancel: `setAutoCancel(true)`
    - Defensively catches `SecurityException` if runtime notification permission is revoked on Android 13+ (API 33+).

### 3. `LatePaymentWorker` (`app/src/main/java/com/traveldesk/app/worker/LatePaymentWorker.java`)
- Extends `androidx.work.Worker` for periodic execution:
  - **Constructors & Dependency Injection:**
    - `LatePaymentWorker(@NonNull Context context, @NonNull WorkerParameters params)`: standard WorkManager constructor with lazy production fallbacks.
    - `LatePaymentWorker(@NonNull Context context, @NonNull WorkerParameters params, TripRepository tripRepository, NotificationHelperWrapper notificationHelper)`: testing constructor allowing mocked repositories and notification handlers.
    - Setters: `setTripRepository`, `setNotificationHelper`, `setCurrentDate` for deterministic unit testing.
  - **Task Awaiting Strategy (`awaitTask`):**
    - Directly extracts results if `task.isComplete()` (fast, zero Android Looper dependency for unit tests).
    - Falls back to `Tasks.await(task, 30, TimeUnit.SECONDS)` when executed asynchronously in background WorkManager threads on device.
  - **Execution Flow (`doWork()`):**
    1. Obtains reference date `now` (injected or `new Date()`).
    2. Retrieves agent trips from `TripRepository.getAllAgentTrips()`.
    3. Filters trips where `TripCalculator.isTripLate(departureDate, remainingBalance, now)` is true.
    4. Computes total late amount via `TripCalculator.calculateTotalLateAmount(trips, now)`.
    5. If `lateCount > 0`, invokes `NotificationHelperWrapper.showLatePaymentNotification(context, lateCount, totalLateAmount)`.
    6. Returns `Result.success()`.
    7. Catches network/timeout exceptions and returns `Result.retry()`.

### 4. `LatePaymentScheduler` (`app/src/main/java/com/traveldesk/app/worker/LatePaymentScheduler.java`)
- Helper class for scheduling periodic late payment monitoring:
  - **Pure Delay Calculation:**
    - `long calculateInitialDelayMillis(Calendar now, int targetHour, int targetMinute)`:
      - Validates input boundaries (`0 <= targetHour <= 23`, `0 <= targetMinute <= 59`).
      - If `now` is before target time (e.g. 07:00 -> 09:00): delay is 2 hours.
      - If `now` is exactly target time (09:00:00.000): delay is 0 milliseconds (immediate trigger today).
      - If `now` is past target time (e.g. 10:00 -> 09:00): increments target by 1 day; delay is 23 hours.
  - **WorkManager Enqueuing:**
    - `buildPeriodicWorkRequest(long initialDelayMillis)`: constructs `PeriodicWorkRequest` with 24-hour repeat interval and initial delay.
    - `scheduleDailyLatePaymentCheck(Context context)`: enqueues unique work with `ExistingPeriodicWorkPolicy.KEEP` under key `"late_payment_check_periodic_work"`.

### 5. Build Configuration & Manifest Updates
- Added `com.google.guava:guava:33.3.1-android` to `app/build.gradle` to provide `ListenableFuture` class definitions required by `androidx.work.Worker`.
- Added `<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />` to `app/src/main/AndroidManifest.xml` for Android 13+ compatibility.

---

## 3. Test Suite & Verification Results

### Unit Test Class: `LatePaymentWorkerTest` (`app/src/test/java/com/traveldesk/app/worker/LatePaymentWorkerTest.java`)
20 dedicated unit tests covering 100% of the Task 8 specifications:

| Category | Test Case | Target / Business Rule | Status |
|---|---|---|---|
| **Scheduler Delay** | `testCalculateInitialDelayMillis_beforeNineAm` | 07:00 AM -> exactly 2 hours (7,200,000 ms) | PASS |
| | `testCalculateInitialDelayMillis_beforeNineAm_withMinutes` | 08:30 AM -> exactly 30 minutes (1,800,000 ms) | PASS |
| | `testCalculateInitialDelayMillis_exactNineAm` | 09:00:00.000 AM -> 0 ms (immediate trigger today) | PASS |
| | `testCalculateInitialDelayMillis_afterNineAm` | 10:00 AM -> 23 hours to next day (82,800,000 ms) | PASS |
| | `testCalculateInitialDelayMillis_lateNight` | 23:00 PM -> 10 hours to next day (36,000,000 ms) | PASS |
| | `testCalculateInitialDelayMillis_nullCalendarThrows` | Null input throws `IllegalArgumentException` | PASS |
| | `testCalculateInitialDelayMillis_invalidHourThrows` | Out-of-bounds hour throws `IllegalArgumentException` | PASS |
| | `testBuildPeriodicWorkRequest` | PeriodicWorkRequest configuration (24h repeat) | PASS |
| **Notification Copy** | `testFormatNotificationMessage_singular` | Singular formatting: `"1 late payment ... 1,250.000 TND"` | PASS |
| | `testFormatNotificationMessage_plural` | Plural formatting: `"2 late payments ... 3,450.000 TND"` | PASS |
| | `testFormatNotificationMessage_nullAmountHandledSafely` | Fallback formatting: `"0.000 TND"` | PASS |
| | `testNotificationDoesNotContainPassportOrSensitiveClientData` | `GC-10` & Section 9: zero passport/PII in copy | PASS |
| | `testShowNotification_zeroCountIgnored` | Zero count or null context gracefully ignored | PASS |
| **Worker Execution** | `testDoWork_whenLateTripsExist_triggersNotification` | Overdue trips trigger notification with count and sum | PASS |
| | `testDoWork_whenZeroLateTripsExist_doesNotPostNotification` | Future trips (> 15 days) & fully paid trips -> no notification | PASS |
| | `testDoWork_whenTripsListIsEmpty_doesNotPostNotification` | Empty trips collection -> no notification, `Result.success()` | PASS |
| | `testDoWork_whenTripsTaskIsNull_doesNotPostNotification` | Null task handled -> no notification, `Result.success()` | PASS |
| | `testDoWork_mixedTrips_onlyLateTripsAggregated` | Aggregates only trips meeting `BR-05` criteria | PASS |
| | `testDoWork_whenRepositoryThrowsException_returnsRetry` | Firestore/network error returns `Result.retry()` | PASS |
| | `testWorkerSetters` | Dependency injection setters verify properly | PASS |

### Full Test Suite Execution
- **Command:** `.\gradlew.bat testDebugUnitTest`
- **Result:** `BUILD SUCCESSFUL in 15s`
- **Summary:**
  - `AIAssistantServiceTest`: 36 tests PASS
  - `AIResponseValidatorTest`: 7 tests PASS
  - `FirestoreRulesStructureTest`: 10 tests PASS
  - `AuthRepositoryTest`: 30 tests PASS
  - `ClientRepositoryTest`: 36 tests PASS
  - `TripAndPaymentRepositoryTest`: 29 tests PASS
  - `TripCalculatorTest`: 21 tests PASS
  - `DomainModelsTest`: 8 tests PASS
  - `ExampleUnitTest`: 1 test PASS
  - `LatePaymentWorkerTest`: 20 tests PASS
  - **Total:** 198 tests completed, 0 failures, 0 errors.

---

## 4. Git Commits Created
- `dd89d93`: `feat: implement WorkManager LatePaymentWorker and notification scheduler`
