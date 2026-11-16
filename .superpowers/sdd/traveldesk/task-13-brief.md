# Task 13 Brief: Client Management UI (`ClientListActivity` & `AddEditClientActivity`)

## Overview
Implement the complete Client Directory and Client Form screens: `ClientListActivity` (with real-time substring search filtering) and `AddEditClientActivity` (with travel taste chips and validation feedback), according to Section 4.2 (`CLI-01` through `CLI-07`), Tab 2/Tab 3 of `TravelDesk App UI.html`, and `DESIGN.md`.

## Global Constraints & Visual Specifications
- **Design Authority:** `TravelDesk App UI.html` (Tab 2 "Clients" tab and Tab 3 "Edit client" form) and `DESIGN.md`:
  - Mode: Operate (fast data entry, clear validation banners, touch targets $\ge 48\,\text{dp}$).
  - Theme: Material 3 with ViewBinding.
  - Colors: Brand blue `#3B5BFF`, dark surface `#0B1220`, background `#F1F3F9`.
- **CLI-06 & CLI-07, T-06 (Client List & Real-time Search):**
  - Search bar with placeholder `"Search by name or phone"`.
  - Filters in real-time as user types (case-insensitive name substring or formatted/unformatted phone substring).
  - List displays clients sorted by `fullName` ascending.
  - Item card (`item_client.xml`):
    - Circular initials avatar (e.g. "SB" for Salma Ben Ali).
    - Client full name.
    - Phone · City subtitle (e.g. `98456123 · Tunis`).
    - Trip count badge (e.g. `"2 trips"`).
  - Tapping a client card opens `ClientDetailsActivity` passing `EXTRA_CLIENT_ID`.
  - Floating Action Button (FAB) or top action `"Add client"` opens `AddEditClientActivity`.
- **CLI-01, CLI-02, CLI-03, CLI-04 (Add / Edit Client Form):**
  - Required fields: `Full name *` and `Phone *` (helper text: `"Use 8 digits, or start with +"`).
  - Optional fields: `Email`, `City`, `Passport number`.
  - Travel tastes multi-select `ChipGroup`:
    - 6 fixed chips: `Beach`, `Culture`, `Adventure`, `Nature`, `Shopping`, `Relaxation`.
    - Active chips highlighted per design.
  - Validation: Uses `ClientValidator` and displays error banner (`banner_error.xml`) on invalid input.
  - "Save client" primary button (`#3B5BFF`, min height 48dp).
  - Supports both Create mode (new client) and Edit mode (pre-populates existing fields when `EXTRA_CLIENT_ID` passed).
- **Minor Polish (from Task 12 Review):**
  - In `activity_dashboard.xml`, remove `app:menu="@menu/menu_dashboard"` on `toolbarDashboard` to prevent dual menu inflation.

## Files to Create/Update:
1. `app/src/main/res/layout/activity_client_list.xml`:
   - Layout with top app bar, search bar, RecyclerView, empty state view, and Add Client FAB.
2. `app/src/main/res/layout/item_client.xml`:
   - Client card item layout: circular avatar, full name, phone · city, and trip count badge.
3. `app/src/main/res/layout/activity_add_edit_client.xml`:
   - Form layout: title ("Add client" or "Edit client"), text input layouts for name, phone, email, city, passport, ChipGroup for tastes, error banner, and "Save client" button.
4. `app/src/main/java/com/traveldesk/app/ui/client/ClientListUiState.java`:
   - State model: `List<ClientWithStats> clients`, `List<ClientWithStats> filteredClients`, `String searchQuery`, `boolean isLoading`, `String errorMessage`.
5. `app/src/main/java/com/traveldesk/app/ui/client/ClientListViewModel.java`:
   - ViewModel managing client fetching, real-time search filtering, and state observation.
6. `app/src/main/java/com/traveldesk/app/ui/client/ClientAdapter.java`:
   - RecyclerView adapter binding `ClientWithStats` into `item_client.xml`.
7. `app/src/main/java/com/traveldesk/app/ui/client/ClientListActivity.java`:
   - Implementation connecting ViewBinding, search text listener, adapter, FAB, and item navigation.
8. `app/src/main/java/com/traveldesk/app/ui/client/AddEditClientUiState.java`:
   - State model: `boolean isLoading`, `boolean isSaved`, `String errorMessage`.
9. `app/src/main/java/com/traveldesk/app/ui/client/AddEditClientViewModel.java`:
   - ViewModel managing client loading (if edit mode), validation via `ClientValidator`, and save/update via `ClientRepository`.
10. `app/src/main/java/com/traveldesk/app/ui/client/AddEditClientActivity.java`:
    - Form activity implementation: pre-fills data if edit mode, binds chip selections, validates inputs, and saves.
11. `app/src/main/java/com/traveldesk/app/ui/client/ClientDetailsActivity.java` (stub):
    - Activity stub for navigation targets.
12. `app/src/main/AndroidManifest.xml`:
    - Register activities.
13. `app/src/test/java/com/traveldesk/app/ui/client/ClientViewModelsTest.java`:
    - Unit tests:
      - Tests `ClientListViewModel` loading and real-time filtering (`T-06`).
      - Tests `AddEditClientViewModel` create and edit mode validation and repository persistence.

## Testing & Verification Steps:
- Execute: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.ui.client.ClientViewModelsTest"`
- Execute full test suite: `.\gradlew.bat testDebugUnitTest`
- Verify compilation: `.\gradlew.bat compileDebugSources compileDebugUnitTestSources`
- Commit with message: `feat: implement ClientListActivity, AddEditClientActivity, ViewModels, and search filtering`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-13-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
