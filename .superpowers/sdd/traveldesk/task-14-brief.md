# Task 14 Brief: Client Details File (`ClientDetailsActivity`)

## Overview
Implement the full Client Details File screen (`ClientDetailsActivity`), its ViewModel (`ClientDetailsViewModel`), child adapters for client trips and saved AI suggestions, masked passport reveal toggle (`CLI-09`), and the atomic cascade delete confirmation dialog (`CLI-05`, `BR-08`, `T-11`), matching Tab 3 of `TravelDesk App UI.html` and `DESIGN.md`.

## Global Constraints & Visual Specifications
- **Design Authority:** Tab 3 ("Client file") in `TravelDesk App UI.html` and `DESIGN.md`:
  - Dark slate header with title `"Client file"`, back chevron, Edit action (pencil icon), and Delete action (trash icon).
  - Client Header Card (`card_background_white.xml`):
    - Large circular initials avatar (e.g. `"SB"`).
    - Large client name header (e.g. `"Salma Ben Ali"`).
    - Subtitle: `Phone · City` (e.g. `98456123 · Tunis`).
    - Contact block:
      - Email row (`salma.benali@mail.tn`).
      - Passport row with tap-to-reveal toggle: displays masked bullets (`••••••789`) by default; tapping the eye icon reveals the unmasked number (`CLI-09`).
    - Travel taste chips: multi-chip display showing client's selected tastes (Beach, Culture, Relaxation, etc.).
  - Section "Trips":
    - Header: `"Trips"` with `"Add trip"` primary button (`+` leading to `TripPaymentActivity` with `EXTRA_CLIENT_ID`).
    - RecyclerView using `ClientTripsAdapter` (`item_client_trip.xml`):
      - 3-letter IATA badge (`badge_airport.xml`).
      - Destination city and country (e.g. `"Istanbul, Turkey"`).
      - Dates range (e.g. `"22 to 29 Nov 2026"`).
      - Status pill: Confirmed (`badge_confirmed.xml`), Pending (`badge_pending.xml`), or Completed.
      - Payment progress bar (`progress_bar_custom.xml`): e.g. `"Paid 1,000 of 3,000 TND"`.
      - Remaining balance and late tag: `"2,000 left · Late"` styled with amber/orange text if overdue (`BR-05`).
      - Tapping a trip opens `TripPaymentActivity` with `EXTRA_TRIP_ID`.
  - Section "Saved ideas" (AI Suggestions):
    - Header: `"Saved ideas"` with `"AI ideas"` button leading to `AIAssistantActivity` (`EXTRA_CLIENT_ID`).
    - RecyclerView using `SavedSuggestionsAdapter` (`item_saved_suggestion.xml`):
      - Country, City.
      - Reason description.
      - Estimated price in TND.
      - Status marker: `"Converted"` pill if converted (`AI-10`), or `"Create trip"` button pre-filling `TripPaymentActivity` (`AI-08`).
  - Delete Client Dialog (`CLI-05`, `BR-08`, `T-11`):
    - Custom dialog layout `dialog_delete_client.xml`:
      - Title: `"Delete [Client Name]?"`
      - Warning message: `"This will also delete %d trips and %d payments."`
      - Negative button: `"Cancel"`
      - Positive destructive button: `"Delete"` (Crimson `#B42318`)
      - On confirm: calls `viewModel.deleteClientCascade()`, which executes `clientRepository.deleteClientCascade(clientId)`, finishes activity, and returns to `ClientListActivity`.
- **Auto-Refresh:**
  - Reloads client file, trips, and saved suggestions on `onResume()`.

## Files to Create/Update:
1. `app/src/main/res/layout/activity_client_details.xml`:
   - Full layout matching prototype: header app bar with Edit/Delete icons, client profile card, contact details with passport toggle, travel taste chips, trips section with RecyclerView, and saved suggestions section with RecyclerView.
2. `app/src/main/res/layout/item_client_trip.xml`:
   - Trip card item layout: IATA code badge, destination, dates, status pill, progress bar, and remaining balance/late tag.
3. `app/src/main/res/layout/item_saved_suggestion.xml`:
   - Saved AI suggestion card item layout: country, city, reason, estimated price in TND, converted badge, and create trip button.
4. `app/src/main/res/layout/dialog_delete_client.xml`:
   - Custom confirmation dialog layout with explicit count of child trips and payments that disappear.
5. `app/src/main/res/drawable/ic_edit.xml`, `app/src/main/res/drawable/ic_delete.xml`, `app/src/main/res/drawable/ic_visibility.xml`, `app/src/main/res/drawable/ic_visibility_off.xml`:
   - Required vector icons.
6. `app/src/main/java/com/traveldesk/app/ui/client/ClientDetailsUiState.java`:
   - State model: `Client client`, `boolean isPassportRevealed`, `List<TripWithDetails> trips`, `List<AISuggestion> suggestions`, `int childTripsCount`, `int childPaymentsCount`, `boolean isDeleted`, `boolean isLoading`, `String errorMessage`.
7. `app/src/main/java/com/traveldesk/app/ui/client/ClientDetailsViewModel.java`:
   - ViewModel managing client details, child trips with balance/late evaluation, saved AI suggestions, passport reveal toggle, and cascade deletion.
8. `app/src/main/java/com/traveldesk/app/ui/client/ClientTripsAdapter.java`:
   - RecyclerView adapter binding `TripWithDetails` into `item_client_trip.xml`.
9. `app/src/main/java/com/traveldesk/app/ui/client/SavedSuggestionsAdapter.java`:
   - RecyclerView adapter binding `AISuggestion` into `item_saved_suggestion.xml`.
10. `app/src/main/java/com/traveldesk/app/ui/client/ClientDetailsActivity.java`:
    - Activity implementation: binds ViewBinding, observes `ClientDetailsViewModel`, wires passport reveal toggle, wires navigation to edit client, add trip, and AI ideas, and presents cascade delete confirmation dialog.
11. `app/src/test/java/com/traveldesk/app/ui/client/ClientDetailsViewModelTest.java`:
    - Comprehensive unit tests:
      - Tests loading client details, trips, and suggestions.
      - Tests passport masking and reveal toggle (`CLI-09`).
      - Tests child trips and payments counting for delete dialog.
      - Tests cascade delete invocation (`CLI-05`, `BR-08`, `T-11`).

## Testing & Verification Steps:
- Execute: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.ui.client.ClientDetailsViewModelTest"`
- Execute full test suite: `.\gradlew.bat testDebugUnitTest`
- Verify compilation: `.\gradlew.bat compileDebugSources compileDebugUnitTestSources`
- Commit with message: `feat: implement ClientDetailsActivity, passport reveal toggle, and cascade delete dialog`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-14-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
