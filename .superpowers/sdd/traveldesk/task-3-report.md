# Task 3 Report: Cloud Firestore Schema, Security Rules & Local Emulator Setup

## 1. Overview
Task 3 implemented the Cloud Firestore security rules, composite indexes, and Firebase emulator configuration according to Section 7 and Section 9 of the Cahier des Charges. A dedicated pure JUnit test suite (`FirestoreRulesStructureTest`) was created to programmatically validate the security rules syntax, ownership invariants, data immutability constraints, composite index configurations, and emulator port mappings.

## 2. Implemented Files & Configurations

### Firestore Security Rules (`firestore.rules`)
- **Engine Version:** Declared `rules_version = '2';`.
- **Global Helper Functions:**
  - `isAuthenticated()`: Ensures `request.auth != null`.
  - `isOwner(agentId)`: Enforces `isAuthenticated() && request.auth.uid == agentId`.
  - `agentIdUnchanged()`: Enforces `request.resource.data.agentId == resource.data.agentId`.
- **BR-01 Data Isolation & Ownership Invariants:**
  - `clients` collection: Read, create, update, and delete restricted strictly to the document's owning agent.
  - `trips` collection: Restricted strictly to the owning agent. Validates `status in ['pending', 'confirmed', 'completed']` and `totalPrice > 0`.
  - `payments` collection: Restricted strictly to the owning agent. Validates `amount > 0`, `method in ['cash', 'card', 'transfer']`, and verifies cross-document trip ownership:
    `get(/databases/$(database)/documents/trips/$(request.resource.data.tripId)).data.agentId == request.auth.uid`
  - `aiSuggestions` collection: Restricted strictly to the owning agent.
- **Immutability of `agentId`:** Enforced across updates on all collections (`clients`, `trips`, `payments`, `aiSuggestions`).

### Composite Indexes (`firestore.indexes.json`)
Configured the composite indexes per Section 7.4 of the specification:
1. `trips` collection:
   - `agentId`: ASCENDING
   - `departureDate`: ASCENDING
2. `payments` collection:
   - `agentId`: ASCENDING
   - `date`: DESCENDING

### Firebase Emulator Suite Configuration (`firebase.json`)
- Points `firestore.rules` to `./firestore.rules`.
- Points `firestore.indexes` to `./firestore.indexes.json`.
- Configures local emulator suite ports:
  - Firestore Emulator: port `8080`
  - Auth Emulator: port `9099`
  - Emulator UI: enabled

### Automated Verification Test Suite (`app/src/test/java/com/traveldesk/app/data/firestore/FirestoreRulesStructureTest.java`)
Created 10 comprehensive JUnit tests:
1. `testRulesVersionIsV2`: Verifies `rules_version = '2';`.
2. `testCloudFirestoreServiceAndDocumentRoot`: Verifies service declaration and document path root.
3. `testRequiredMatchBlocksPresent`: Verifies match blocks for `clients`, `trips`, `payments`, and `aiSuggestions`.
4. `testAgentIdOwnershipFunctionDefined`: Verifies authentication and ownership helper functions.
5. `testAgentIdOwnershipEnforcedInAllCollections`: Verifies ownership checks on create, read, and delete.
6. `testAgentIdImmutabilityEnforcedOnUpdates`: Verifies `agentId` immutability check on update operations.
7. `testTripsSecurityConstraints`: Verifies `status` whitelist and positive `totalPrice` constraint.
8. `testPaymentsSecurityConstraints`: Verifies positive `amount`, `method` whitelist, and cross-document trip verification.
9. `testFirestoreIndexesStructure`: Verifies composite indexes on `trips` (agentId, departureDate) and `payments` (agentId, date).
10. `testFirebaseJsonStructure`: Verifies rules and indexes paths, and emulator port configurations (Firestore 8080, Auth 9099).

## 3. Test Suite Verification & Execution Evidence

Ran:
```powershell
.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.data.firestore.FirestoreRulesStructureTest"
```
Output:
```
BUILD SUCCESSFUL in 14s
22 actionable tasks: 2 executed, 20 up-to-date
```
Test results from `TEST-com.traveldesk.app.data.firestore.FirestoreRulesStructureTest.xml`:
- `testPaymentsSecurityConstraints`: PASSED
- `testRulesVersionIsV2`: PASSED
- `testTripsSecurityConstraints`: PASSED
- `testAgentIdImmutabilityEnforcedOnUpdates`: PASSED
- `testFirestoreIndexesStructure`: PASSED
- `testAgentIdOwnershipEnforcedInAllCollections`: PASSED
- `testAgentIdOwnershipFunctionDefined`: PASSED
- `testRequiredMatchBlocksPresent`: PASSED
- `testCloudFirestoreServiceAndDocumentRoot`: PASSED
- `testFirebaseJsonStructure`: PASSED
- Tests run: 10, Failures: 0, Errors: 0, Skipped: 0.

Full test suite execution (`.\gradlew.bat testDebugUnitTest`):
- All 40 unit tests in the project passed:
  - `FirestoreRulesStructureTest`: 10 passed
  - `TripCalculatorTest`: 21 passed
  - `DomainModelsTest`: 8 passed
  - `ExampleUnitTest`: 1 passed

## 4. Status Summary
- **Status:** DONE
- **Concerns:** None
