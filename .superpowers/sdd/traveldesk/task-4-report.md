# Task 4 Report: Authentication & User Session Service (`AuthRepository`)

## 1. Overview
Task 4 implements the Firebase Authentication service and agent session management layer according to Section 4.1 (`AUTH-01` through `AUTH-06`) of the Cahier des Charges. It provides registration with full name persistence into Firebase `displayName`, session inspection across app restarts, strict input validation (>= 8 characters password, RFC 5322 compatible email format, confirmation matching), password reset email triggering, and user-friendly error translation.

## 2. Implemented Components

### 1. Agent Domain Model (`app/src/main/java/com/traveldesk/app/domain/model/Agent.java`)
- Pure Java domain model with zero Android or Firebase dependencies.
- Fields: `uid` (String), `email` (String), `displayName` (String).
- Provides default no-arg constructor (for serialization/reflection), full constructor, getters/setters, `equals`, `hashCode`, and `toString`.

### 2. AuthRepository Interface (`app/src/main/java/com/traveldesk/app/data/repository/AuthRepository.java`)
Defines the clean authentication and session management contract:
- `Task<Agent> register(String fullName, String email, String password)`
- `Task<Agent> login(String email, String password)`
- `void logout()`
- `Task<Void> resetPassword(String email)`
- `String getCurrentAgentId()`
- `String getCurrentAgentName()`
- `Agent getCurrentAgent()`
- `boolean isUserLoggedIn()`

### 3. AuthValidator Utility (`app/src/main/java/com/traveldesk/app/data/repository/AuthValidator.java`)
Pure validation utility with zero Android dependencies, ensuring fast and reliable JVM test execution:
- `isValidEmail(String email)`: Regex-based RFC 5322 pattern check verifying local part, domain, and TLD >= 2 characters.
- `isPasswordValid(String password)`: Enforces password length >= 8 characters per `AUTH-02`.
- `doPasswordsMatch(String password, String confirmPassword)`: Validates exact equality between password and confirmation.
- `validateRegistrationInput(fullName, email, password, confirmPassword)`: Validates all registration fields and returns null if valid, or clear user-facing error message.
- `validateLoginInput(email, password)`: Validates login credentials and returns null if valid, or clear error message.

### 4. AuthErrorMapper (`app/src/main/java/com/traveldesk/app/data/repository/AuthErrorMapper.java`)
Translates Firebase exceptions into human-friendly messages per `AUTH-06`:
- **Wrong password:** `FirebaseAuthInvalidCredentialsException`, error codes `ERROR_WRONG_PASSWORD`, `INVALID_LOGIN_CREDENTIALS`, `ERROR_INVALID_CREDENTIAL` -> `"Wrong password. Try again."`
- **Unknown email:** `FirebaseAuthInvalidUserException`, error codes `ERROR_USER_NOT_FOUND`, `USER_NOT_FOUND` -> `"No account found with this email."`
- **Email already used:** `FirebaseAuthUserCollisionException`, error codes `ERROR_EMAIL_ALREADY_IN_USE`, `EMAIL_EXISTS` -> `"This email is already in use by another account."`
- **Network failure:** `FirebaseNetworkException`, error code `ERROR_NETWORK_REQUEST_FAILED`, network/timeout messages -> `"No network connection. Please check your internet."`
- **Generic fallback & nested exceptions:** Unwraps causes from `ExecutionException` / `RuntimeException` and defaults to `"An unexpected error occurred. Please try again."`

### 5. AuthRepositoryImpl (`app/src/main/java/com/traveldesk/app/data/repository/AuthRepositoryImpl.java`)
Firebase Authentication implementation:
- Supports dependency injection via `AuthRepositoryImpl(FirebaseAuth firebaseAuth)` and default `AuthRepositoryImpl()` using `FirebaseAuth.getInstance()`.
- **AUTH-01:** On `register`, creates user via `createUserWithEmailAndPassword`, builds a `UserProfileChangeRequest` with `fullName` as `displayName`, updates profile, and returns `Task<Agent>`.
- **AUTH-03:** On `login`, signs in via `signInWithEmailAndPassword`, extracts user information, and returns `Task<Agent>`.
- **AUTH-04:** On `logout`, invokes `firebaseAuth.signOut()`.
- **AUTH-05:** On `resetPassword`, delegates to `firebaseAuth.sendPasswordResetEmail(email)`.
- Session inspection: `getCurrentAgentId()` returns `currentUser.getUid()`, `getCurrentAgentName()` returns `currentUser.getDisplayName()`, `getCurrentAgent()` returns domain `Agent`, and `isUserLoggedIn()` returns `currentUser != null`.

## 3. Comprehensive Unit Test Suite (`app/src/test/java/com/traveldesk/app/data/repository/AuthRepositoryTest.java`)
Created 30 targeted unit tests:
1. `testAgentDomainModel`: Verifies constructor, getters, setters, equals, hashCode, and toString.
2. `testAuthValidator_validEmails`: Tests valid email formats.
3. `testAuthValidator_invalidEmails`: Tests null, empty, whitespace, missing username, missing domain, missing TLD, and double dots.
4. `testAuthValidator_passwordValidation`: Tests null, empty, length 7 (< 8), length 8, and long passwords.
5. `testAuthValidator_passwordMatching`: Tests nulls, mismatches, and matches.
6. `testAuthValidator_validateRegistrationInput_success`: Validates successful registration input.
7. `testAuthValidator_validateRegistrationInput_missingFullName`: Tests missing/blank full name.
8. `testAuthValidator_validateRegistrationInput_invalidEmail`: Tests null, empty, and malformed emails.
9. `testAuthValidator_validateRegistrationInput_invalidPassword`: Tests null, empty, and < 8 char passwords.
10. `testAuthValidator_validateRegistrationInput_confirmPasswordMismatch`: Tests missing confirm password and mismatched passwords.
11. `testAuthValidator_validateLoginInput_success`: Validates successful login input.
12. `testAuthValidator_validateLoginInput_invalidEmail`: Tests null, blank, and malformed emails.
13. `testAuthValidator_validateLoginInput_invalidPassword`: Tests null, empty, and < 8 char passwords.
14. `testAuthErrorMapper_wrongPassword`: Tests `FirebaseAuthInvalidCredentialsException`, error codes, and message matching.
15. `testAuthErrorMapper_unknownEmail`: Tests `FirebaseAuthInvalidUserException`, error codes, and message matching.
16. `testAuthErrorMapper_emailAlreadyUsed`: Tests `FirebaseAuthUserCollisionException`, error codes, and message matching.
17. `testAuthErrorMapper_networkFailure`: Tests `FirebaseNetworkException`, error codes, and network timeout messages.
18. `testAuthErrorMapper_genericAndWrappedErrors`: Tests null, generic errors, and wrapped exceptions.
19. `testIsUserLoggedIn_whenUserExists_returnsTrue`: Verifies session check with active user.
20. `testIsUserLoggedIn_whenUserNull_returnsFalse`: Verifies session check with null user.
21. `testGetCurrentAgentId_whenLoggedIn_returnsUid`: Verifies UID extraction.
22. `testGetCurrentAgentId_whenLoggedOut_returnsNull`: Verifies null UID on logged out state.
23. `testGetCurrentAgentName_whenLoggedIn_returnsDisplayName`: Verifies display name extraction.
24. `testGetCurrentAgentName_whenLoggedOut_returnsNull`: Verifies null display name on logged out state.
25. `testGetCurrentAgent_whenLoggedIn_returnsAgentModel`: Verifies Agent model instantiation from session.
26. `testGetCurrentAgent_whenLoggedOut_returnsNull`: Verifies null Agent model when logged out.
27. `testLogout_invokesSignOut`: Verifies `firebaseAuth.signOut()` invocation.
28. `testResetPassword_delegatesToFirebaseAuth`: Verifies `sendPasswordResetEmail` delegation.
29. `testLogin_delegatesToFirebaseAuth`: Verifies `signInWithEmailAndPassword` delegation and `SuccessContinuation` transformation.
30. `testRegister_delegatesToFirebaseAuth`: Verifies `createUserWithEmailAndPassword`, `UserProfileChangeRequest` build, profile update, and `Agent` result.

## 4. Test Verification & Execution Evidence

Ran:
```powershell
.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.data.repository.AuthRepositoryTest"
```
Output:
```
BUILD SUCCESSFUL in 15s
22 actionable tasks: 2 executed, 20 up-to-date
```
Test results from `TEST-com.traveldesk.app.data.repository.AuthRepositoryTest.xml`:
- Tests run: 30, Failures: 0, Errors: 0, Skipped: 0.

Full project test suite execution (`.\gradlew.bat testDebugUnitTest`):
- All 70 unit tests in the project passed:
  - `AuthRepositoryTest`: 30 passed
  - `TripCalculatorTest`: 21 passed
  - `FirestoreRulesStructureTest`: 10 passed
  - `DomainModelsTest`: 8 passed
  - `ExampleUnitTest`: 1 passed

## 5. Status Summary
- **Status:** DONE
- **Concerns:** None
