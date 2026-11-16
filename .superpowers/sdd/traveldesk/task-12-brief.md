# Task 12 Brief: Main Dashboard (`DashboardActivity`) & Revenue Bar Chart

## Overview
Implement the central agent Dashboard screen (`DashboardActivity`), its ViewModel (`DashboardViewModel`), the next departures list (`NextDeparturesAdapter`), and the 6-month revenue bar chart using `MPAndroidChart`, according to Sections 4.6 (`DSH-01` through `DSH-05`), 4.7 (`EXT-01`), and Tab 2 (`Tabs`) of `TravelDesk App UI.html`.

## Global Constraints & Visual Specifications
- **Design Authority:** Tab 2 (`Tabs`) in `TravelDesk App UI.html` and `DESIGN.md`:
  - Header: Formatted date (e.g. "Sunday 15 November") and agent greeting ("Hello, [DisplayName]").
  - Late Payments Alert Card (`card_background_late_alert.xml` / peach `#FDF0D5`):
    - Title: "Late payments to collect"
    - Big hero metric: e.g. "3,450 TND"
    - Subtitle: "2 trips depart within 15 days"
    - Visible only when `totalLateAmount > 0` (or shows "No overdue payments" when 0).
  - Quick Stats Grid:
    - Card 1: "Clients" count + "All clients" button leading to `ClientListActivity` (`DSH-04`).
    - Card 2: "Upcoming" count + "Add client" button leading to `AddEditClientActivity` (`DSH-04`).
  - Next Departures Section (`DSH-02`):
    - Top 5 upcoming departures sorted by departure date ascending.
    - Card layout (`item_next_departure.xml`):
      - 3-letter IATA code badge (e.g. `IST`, `RAK`, `LIS`) in rounded pill container.
      - Destination city.
      - Client name & formatted date (e.g. "Salma Ben Ali · 22 Nov").
      - Remaining balance amount.
      - Status pill: "Late" (`badge_late.xml`) if overdue, "Confirmed" (`badge_confirmed.xml`), or "Pending" (`badge_pending.xml`).
  - Revenue Bar Chart (`EXT-01`):
    - Section heading: "Revenue, 6 months" with total 6-month revenue formatted in TND.
    - `com.github.mikephil.charting.charts.BarChart`:
      - 6 bars styled with `#3B5BFF`.
      - Month labels on X-axis (e.g. Jun, Jul, Aug, Sep, Oct, Nov).
      - Value format in TND, subtle or hidden grid lines matching prototype.
  - Options Menu (`AUTH-04`):
    - Logout action calling `authRepository.logout()` and navigating back to `LoginActivity` with cleared back stack.
- **DSH-05 (Lifecycle Auto-Refresh):**
  - Dashboard reloads its statistics and trips in `onResume()`.

## Files to Create/Update:
1. `app/src/main/res/layout/activity_dashboard.xml`:
   - Full dashboard layout with header, late alert card, stat cards, next departures RecyclerView, MPAndroidChart BarChart container, and SwipeRefreshLayout / progress indicator.
2. `app/src/main/res/layout/item_next_departure.xml`:
   - Item layout for upcoming departure cards.
3. `app/src/main/res/menu/menu_dashboard.xml`:
   - Menu containing Logout item.
4. `app/src/main/java/com/traveldesk/app/ui/dashboard/DashboardUiState.java`:
   - Immutable UI state model with counts, late amount, upcoming departures, revenue map, and loading flag.
5. `app/src/main/java/com/traveldesk/app/ui/dashboard/DashboardViewModel.java`:
   - ViewModel aggregating data from `ClientRepository`, `TripRepository`, `PaymentRepository`, `AuthRepository`, and `TripCalculator`.
6. `app/src/main/java/com/traveldesk/app/ui/dashboard/NextDeparturesAdapter.java`:
   - RecyclerView adapter binding `TripWithDetails` into `item_next_departure.xml`.
7. `app/src/main/java/com/traveldesk/app/ui/dashboard/DashboardActivity.java`:
   - Implementation configuring ViewBinding, observing `DashboardViewModel`, setting up `BarChart`, wiring button navigation, and handling logout.
8. Activity Stubs:
   - `app/src/main/java/com/traveldesk/app/ui/client/ClientListActivity.java` (stub)
   - `app/src/main/java/com/traveldesk/app/ui/client/AddEditClientActivity.java` (stub)
   - `app/src/main/java/com/traveldesk/app/ui/trip/TripPaymentActivity.java` (stub)
9. `app/src/main/AndroidManifest.xml`:
   - Register the activity stubs.
10. `app/src/test/java/com/traveldesk/app/ui/dashboard/DashboardViewModelTest.java`:
    - Unit tests:
      - Verifies aggregation of client count (`DSH-01`), upcoming trips count (`DSH-02`), and late amount (`DSH-03`, `BR-06`).
      - Verifies formatting of current date and agent greeting.
      - Verifies monthly revenue mapping.

## Testing & Verification Steps:
- Execute: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.ui.dashboard.DashboardViewModelTest"`
- Execute full test suite: `.\gradlew.bat testDebugUnitTest`
- Verify compilation: `.\gradlew.bat compileDebugSources compileDebugUnitTestSources`
- Commit with message: `feat: implement DashboardActivity, DashboardViewModel, NextDeparturesAdapter, and MPAndroidChart integration`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-12-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
