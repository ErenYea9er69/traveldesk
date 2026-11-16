# Task 15 Brief: Trip & Payment Management Screen (`TripPaymentActivity`)

## Overview
Implement the full Trip & Payment Management screen (`TripPaymentActivity`), its ViewModel (`TripPaymentViewModel`), UI State (`TripPaymentUiState`), and RecyclerView adapter for payment installments (`PaymentHistoryAdapter`), matching Tab 4 ("Trip and payment") of `TravelDesk App UI.html` and `DESIGN.md`.

## Global Constraints & Visual Specifications
- **Design Authority:** Tab 4 ("Trip and payment") in `TravelDesk App UI.html` and `DESIGN.md`:
  - Dark slate header bar (`#0B1220`) featuring screen title (`"Trip and payment"`), back chevron button, and optional delete trip action.
  - **Trip Overview Card** (`card_background_white.xml`):
    - Circular or rounded 3-letter IATA code badge (`badge_airport.xml`, e.g. `IST` via `IataCodeHelper`).
    - Destination: City, Country (e.g. `"Istanbul, Turkey"`).
    - Date range: e.g. `"22 to 29 Nov 2026"`.
    - Status pill: Confirmed (`badge_confirmed.xml`), Pending (`badge_pending.xml`), or Completed (`badge_confirmed.xml`).
    - Countdown text: `"Departs in X days"`, `"Departs today"`, or `"Departed"`.
  - **Financial Breakdown Card** (`card_background_white.xml`):
    - 3-column stats:
      - Paid: e.g. `"1,000 TND"` (or formatted with thousand separators / millimes).
      - Total: e.g. `"3,000 TND"`.
      - Remaining: e.g. `"2,000 TND"`. Tinted `#A8470F` amber if late per `BR-05`.
    - Custom Progress Bar (`progress_bar_custom.xml`) showing percentage of total paid.
    - 30% Milestone Threshold Hint: `"White mark: 30 percent confirms the trip"` (`trip_white_mark_hint`).
  - **"Log a payment" Section Card** (`card_background_white.xml`):
    - Section header: `"Log a payment"` (`trip_log_payment_section`).
    - Amount input (TND) (`Widget.TravelDesk.TextInputLayout`):
      - Numeric decimal input.
      - Instant validation: Must be > 0 and <= remaining balance (`PAY-03`, `T-04`).
    - Date picker input:
      - Defaults to today (`PAY-04`).
      - Future dates strictly disabled (`PAY-04`).
      - Tapping opens Android `DatePickerDialog`.
    - Payment method toggle:
      - Single-select toggle group / radio buttons: Cash (`ESPECES`), Card (`CARTE`), Transfer (`VIREMENT`) (`PAY-02`).
    - `"Log payment"` Primary Button (`Widget.TravelDesk.Button`):
      - Touch target >= 48dp.
      - Calls `paymentRepository.logPaymentTransaction(tripId, payment)`.
      - Updates trip's `paidAmount` and status automatically: transitions to `CONFIRMED` when paid $\ge 30\%$ (`PAY-05`, `T-03`).
  - **"History" Payment Installments Section**:
    - Section header: `"History"` (`trip_history_section`).
    - RecyclerView using `PaymentHistoryAdapter` (`item_payment_installment.xml`):
      - Sorted newest first (reverse-chronological, `PAY-06`).
      - Installment row:
        - Amount: e.g. `"+1,000 TND"` (bold, forest emerald `#0B6B4D`).
        - Subtitle: `Date · Method` (e.g. `"15 Nov 2026 · Card"`).
        - Delete button (`btnDeleteInstallment`): trash icon button, touch target >= 48dp.
        - Deletion confirmation dialog (`PAY-07`): warns that remaining balance and trip confirmation status will be recalculated.
        - Confirm calls `paymentRepository.deletePaymentTransaction(tripId, paymentId)`.
  - **Trip Creation Mode (when opened with `EXTRA_CLIENT_ID` and no `EXTRA_TRIP_ID`)**:
    - Displays trip creation form: Destination Country, Destination City, Departure Date, Return Date, Total Price (TND).
    - Supports prefill extras from AI ideas (`EXTRA_PREFILL_COUNTRY`, `EXTRA_PREFILL_CITY`, `EXTRA_PREFILL_PRICE`, `EXTRA_SUGGESTION_ID` per `AI-08`, `T-10`).
    - Creates trip via `tripRepository.createTrip(trip)`.
    - If `EXTRA_SUGGESTION_ID` is present, marks the AI suggestion as converted (`aiAssistantService.markSuggestionConverted(suggestionId)`) (`AI-10`, `T-10`).
- **Touch Targets:**
  - All interactive buttons, chips, date fields, and icons must meet $\ge 48\,\text{dp}$ touch target constraint.
- **Material 3 & Architecture:**
  - ViewBinding across all layout files.
  - Pure Java 17, MVVM architecture with `LiveData<TripPaymentUiState>`.
  - Zero Android UI dependencies inside repository or domain engine.

## Required Deliverables
1. `app/src/main/res/layout/activity_trip_payment.xml`: Screen layout with Overview card, Financial card, Log payment card, Payment history RecyclerView, and Trip creation container.
2. `app/src/main/res/layout/item_payment_installment.xml`: Item layout for payment installment card in history.
3. `app/src/main/res/layout/dialog_delete_payment.xml`: Deletion confirmation dialog layout warning about balance and status recalculation (`PAY-07`).
4. `app/src/main/java/com/traveldesk/app/ui/trip/TripPaymentUiState.java`: Immutable UI state.
5. `app/src/main/java/com/traveldesk/app/ui/trip/TripPaymentViewModel.java`: ViewModel managing trip details, installments history, logging payment transaction, deleting payment transaction, and trip creation.
6. `app/src/main/java/com/traveldesk/app/ui/trip/PaymentHistoryAdapter.java`: Adapter binding installments in reverse-chronological order.
7. `app/src/main/java/com/traveldesk/app/ui/trip/TripPaymentActivity.java`: Activity wiring ViewBinding, observing state, date picker dialog, and delete dialog.
8. `app/src/test/java/com/traveldesk/app/ui/trip/TripPaymentViewModelTest.java`: Comprehensive unit tests.
