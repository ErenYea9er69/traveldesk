# Task 4 Brief: Authentication & User Session Service (`AuthRepository`)

## Overview
Implement the Firebase Authentication and agent session management layer according to Section 4.1 (`AUTH-01` through `AUTH-06`) of the Cahier des Charges.

## Global Constraints & Requirements
- **AUTH-01 (Registration):** Register agent with full name, email, and password. Store the full name as the Firebase Auth `displayName` via `UserProfileChangeRequest` or `updateProfile`.
- **AUTH-02 (Validation):**
  - Check email format (valid non-empty email pattern).
  - Enforce password length `>= 8` characters.
  - In register validation, verify that `password` and `confirmPassword` match.
- **AUTH-03 (Login & Session):** Sign in with email and password. Session stays open across app restarts (`isUserLoggedIn()` checks `currentUser != null`).
- **AUTH-04 (Logout):** Agent logs out (`firebaseAuth.signOut()`).
- **AUTH-05 (Password Reset):** Send password reset email via `firebaseAuth.sendPasswordResetEmail(email)`.
- **AUTH-06 (Human-Readable Error Messages):** Map Firebase exceptions to user-friendly messages:
  - Wrong password -> "Wrong password. Try again."
  - Unknown email -> "No account found with this email."
  - Email already used -> "This email is already in use by another account."
  - Network failure -> "No network connection. Please check your internet."
  - Generic / other errors -> Clear fallback error message.

## Files to Create:
1. `app/src/main/java/com/traveldesk/app/domain/model/Agent.java`:
   - Properties: `uid` (String), `email` (String), `displayName` (String).
   - Getters/setters, constructor, `equals`, `hashCode`, `toString`.
2. `app/src/main/java/com/traveldesk/app/data/repository/AuthRepository.java`:
   - Interface defining:
     ```java
     public interface AuthRepository {
         Task<Agent> register(String fullName, String email, String password);
         Task<Agent> login(String email, String password);
         void logout();
         Task<Void> resetPassword(String email);
         String getCurrentAgentId();
         String getCurrentAgentName();
         Agent getCurrentAgent();
         boolean isUserLoggedIn();
     }
     ```
3. `app/src/main/java/com/traveldesk/app/data/repository/AuthRepositoryImpl.java`:
   - Implementation using `FirebaseAuth`.
   - Constructor allows passing `FirebaseAuth` instance for dependency injection and testing. Default no-arg constructor uses `FirebaseAuth.getInstance()`.
4. `app/src/main/java/com/traveldesk/app/data/repository/AuthValidator.java`:
   - Pure validation utility:
     - `boolean isValidEmail(String email)`
     - `boolean isPasswordValid(String password)` (length >= 8)
     - `boolean doPasswordsMatch(String password, String confirmPassword)`
     - `String validateRegistrationInput(String fullName, String email, String password, String confirmPassword)` (returns null if valid, or error message)
     - `String validateLoginInput(String email, String password)`
5. `app/src/main/java/com/traveldesk/app/data/repository/AuthErrorMapper.java`:
   - Translates `Exception` / `FirebaseAuthException` into specific error strings per AUTH-06.
6. `app/src/test/java/com/traveldesk/app/data/repository/AuthRepositoryTest.java`:
   - Comprehensive unit tests:
     - Tests `AuthValidator` (valid/invalid emails, password lengths < 8 and >= 8, password mismatch, empty fields).
     - Tests `AuthErrorMapper` for all AUTH-06 scenarios (wrong password, unknown email, collision, network error).
     - Tests `AuthRepository` session methods (`getCurrentAgentId`, `isUserLoggedIn`, `logout`) with Mockito.

## Testing & Verification Steps:
- Execute: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.data.repository.AuthRepositoryTest"`
- Ensure all tests pass with 100% assertion success and zero warnings.
- Commit with message: `feat: implement AuthRepository, AuthValidator, and error mapping`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-4-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
