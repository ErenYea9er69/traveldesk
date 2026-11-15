# Task 3 Brief: Cloud Firestore Schema, Security Rules & Local Emulator Setup

## Overview
Author the Cloud Firestore security rules, composite indexes, and Firebase emulator configuration according to Section 7 and Section 9 of the Cahier des Charges.

## Global Constraints
- **BR-01 (Data Isolation):** Every read, write, and delete requires an authenticated agent (`request.auth != null`). Agents can only read/modify documents where `resource.data.agentId == request.auth.uid`, and create documents where `request.resource.data.agentId == request.auth.uid`.
- **Immutability of `agentId`:** On update across all collections, the rules must forbid changing `agentId` (`request.resource.data.agentId == resource.data.agentId`).
- **Payments Security:**
  - `amount > 0`
  - `method in ['cash', 'card', 'transfer']`
  - Verify that the referenced `tripId` belongs to the same agent:
    `get(/databases/$(database)/documents/trips/$(request.resource.data.tripId)).data.agentId == request.auth.uid`
- **Trips Security:**
  - `status in ['pending', 'confirmed', 'completed']`
  - `totalPrice > 0`
- **Composite Indexes (Section 7.4):**
  - Collection `trips`: fields `agentId` (ASCENDING), `departureDate` (ASCENDING)
  - Collection `payments`: fields `agentId` (ASCENDING), `date` (DESCENDING)

## Files to Create:
1. `firestore.rules`:
   - Comprehensive rules file enforcing authentication, ownership, immutability, method whitelist, status whitelist, and cross-document trip ownership check.
2. `firestore.indexes.json`:
   - Definitions for the two required composite indexes.
3. `firebase.json`:
   - Configures firestore rules path, indexes path, and local emulator suite settings (Firestore on port 8080, Auth on port 9099).
4. `app/src/test/java/com/traveldesk/app/data/firestore/FirestoreRulesStructureTest.java`:
   - Pure JUnit test that programmatically reads and asserts the contents of `firestore.rules`, `firestore.indexes.json`, and `firebase.json`:
     - Verifies `rules_version = '2';`
     - Asserts presence of `clients`, `trips`, `payments`, `aiSuggestions` match blocks
     - Verifies `agentId` check in all match blocks
     - Verifies status check in `trips` block
     - Verifies method and amount check in `payments` block
     - Verifies cross-document `get(...)` check on parent trip in `payments` block
     - Verifies composite indexes on `trips` (agentId, departureDate) and `payments` (agentId, date) in `firestore.indexes.json`

## Testing & Verification:
- Run: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.data.firestore.FirestoreRulesStructureTest"`
- Ensure all assertions pass cleanly.
- Commit with message: `feat: configure firestore security rules, composite indexes, and emulator settings`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-3-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
