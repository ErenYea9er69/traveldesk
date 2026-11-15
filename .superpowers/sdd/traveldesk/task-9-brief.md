# Task 9 Brief: Comprehensive Backend Verification & Acceptance Test Suite

## Overview
Implement the unified end-to-end Backend Acceptance Test Suite according to Section 15 (`T-01` through `T-11`) of the TravelDesk Cahier des Charges. This serves as the definitive verification gate that freezes Section 1 (Backend) prior to the Frontend hard gate.

## Global Constraints & Acceptance Criteria Mapping
- **T-01 (Agent Auth Cycle):** Verify registration with display name, logout clearing session, and login restoring session.
- **T-02 (Multi-Agent Data Isolation - BR-01):** Verify that Agent B cannot read clients created by Agent A.
- **T-03 (30% Confirmation Boundary - BR-04, TRP-04):** A 3,000 TND trip receiving 800 TND remains PENDING; receiving an additional 100 TND (total 900 TND = 30%) becomes CONFIRMED.
- **T-04 (Payment Limit & Error Message - BR-03, PAY-03):** A 1,000 TND trip with 400 TND paid rejects an installment of 700 TND, with an error message explicitly stating the remaining balance of 600 TND.
- **T-05 (15-Day Late Window - BR-05, BR-06):** Two trips with remaining balance 500 TND each depart in 10 days and 20 days. Only the 10-day trip is counted in the late amount (500 TND, not 1,000 TND).
- **T-06 (Client Search - CLI-07):** Partial name and partial phone search return matching clients (case-insensitive and format-agnostic).
- **T-07 (Gemini Valid JSON - AI-05, Section 10):** Assistant returns 3 destination objects with country, city, reason, and positive price in TND.
- **T-08 (Gemini Validation & Auto-Retry - AI-04, Section 10.3):** Malformed JSON triggers 1 automatic retry; a second failure throws a validation error while preserving form inputs.
- **T-09 (Past Destination Exclusion - AI-09, BR-07):** Assistant never proposes a destination already in the client's file (e.g. Istanbul).
- **T-10 (Suggestion Conversion - AI-10):** Suggestion is marked as converted (`convertedTripId`) when a trip is created.
- **T-11 (Cascade Deletion - CLI-05, BR-08):** Deleting a client with 2 trips and 3 payments deletes the client, all trips, all payments, and all suggestions.

## Files to Create:
1. `app/src/test/java/com/traveldesk/app/AcceptanceTestSuite.java`:
   - Unified acceptance test class with explicit test cases corresponding to `T-01` through `T-11`.
   - Uses Mockito, domain models, validators, `TripCalculator`, and repository transaction logic.

## Testing & Verification Steps:
- Execute: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.AcceptanceTestSuite"`
- Execute full test suite: `.\gradlew.bat testDebugUnitTest`
- Ensure 100% of tests pass across the entire application with 0 failures, 0 errors, and 0 warnings.
- Commit with message: `test: implement AcceptanceTestSuite verifying T-01 through T-11 criteria`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-9-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
