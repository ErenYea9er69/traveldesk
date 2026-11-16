# Task 11 Brief: Authentication Screens (`LoginActivity` & `RegisterActivity`)

## Overview
Implement the complete UI layer and ViewModels for the authentication screens: `LoginActivity` and `RegisterActivity`, matching the visual layout and user interactions in `TravelDesk App UI.html` (Tab 1 `Auth`) and satisfying Section 4.1 (`AUTH-01` through `AUTH-06`) of the Cahier des Charges.

## Global Constraints & Visual Specifications
- **Design Authority:** `TravelDesk App UI.html` (Tab 1) and `DESIGN.md`:
  - Primary button: `#3B5BFF` with min height 48dp and 10dp radius.
  - Error banner: `banner_error.xml` (`#FEE9E7` fill, `#B42318` text, icon).
  - Material 3 ViewBinding enabled across all layout files.
  - Centralized strings in `strings.xml`.
- **AUTH-01 & AUTH-02 (Registration Flow):**
  - Full name, email, password, and confirm password fields.
  - Password must be at least 8 characters; passwords must match.
  - Subtitle explicitly includes the agent privacy notice: `"One account per agent. Your clients stay private to you."` (`BR-01`).
- **AUTH-03 & AUTH-06 (Login Flow & Auto-Launch):**
  - If `authRepository.isUserLoggedIn()` is true on launch, automatically transition to `DashboardActivity` without showing login UI.
  - Displays clear error message banner on failure per `AUTH-06`:
    - Wrong password -> `"Wrong password. Try again."`
    - Unknown email -> `"No account found with this email."`
    - Email already used -> `"This email is already in use by another account."`
    - Network error -> `"No network connection. Please check your internet."`
- **AUTH-05 (Password Reset):**
  - "Forgot your password?" button opens a Material 3 dialog with an email input field and "Send reset link" action calling `authRepository.resetPassword(email)`.

## Files to Create/Update:
1. `app/src/main/res/layout/activity_login.xml`:
   - Layout matching prototype: TravelDesk brand icon, title "Welcome back", subtitle, email input, password input with toggle, error banner container, "Log in" button with progress indicator, "Forgot your password?" text button, and "New agent? Create an account" footer link.
2. `app/src/main/res/layout/activity_register.xml`:
   - Layout matching prototype: title "Create your account", subtitle, full name input, email input, password input, confirm password input, error banner, "Create account" button with progress indicator, and "Already registered? Log in" footer link.
3. `app/src/main/res/layout/dialog_reset_password.xml`:
   - Dialog layout for password reset email input.
4. `app/src/main/java/com/traveldesk/app/ui/auth/AuthUiState.java`:
   - State model: `boolean isLoading`, `String errorMessage`, `boolean isSuccess`, `String infoMessage`.
5. `app/src/main/java/com/traveldesk/app/ui/auth/AuthViewModel.java`:
   - ViewModel exposing `LiveData<AuthUiState>`:
     - `login(String email, String password)`
     - `register(String fullName, String email, String password, String confirmPassword)`
     - `resetPassword(String email)`
     - `clearError()`
6. `app/src/main/java/com/traveldesk/app/ui/auth/LoginActivity.java`:
   - ViewBinding implementation. Checks session on start, handles view state, binds error banner, opens password reset dialog, and navigates to `DashboardActivity` or `RegisterActivity`.
7. `app/src/main/java/com/traveldesk/app/ui/auth/RegisterActivity.java`:
   - ViewBinding implementation. Binds registration form, handles validation errors, and navigates to `DashboardActivity` on success.
8. `app/src/main/java/com/traveldesk/app/ui/dashboard/DashboardActivity.java` (stub):
   - Initial activity stub for navigation targets.
9. `app/src/main/AndroidManifest.xml`:
   - Configure `LoginActivity` as the main launcher activity with `android:exported="true"`.
   - Register `RegisterActivity` and `DashboardActivity`.
10. `app/src/test/java/com/traveldesk/app/ui/auth/AuthViewModelTest.java`:
    - Comprehensive unit tests:
      - Tests successful login state transition.
      - Tests login failure state and error mapping (`AUTH-06`).
      - Tests validation failures (missing name, short password, mismatched confirm password).
      - Tests successful registration state transition.
      - Tests password reset success and error states.

## Testing & Verification Steps:
- Execute: `.\gradlew.bat testDebugUnitTest --tests "com.traveldesk.app.ui.auth.AuthViewModelTest"`
- Execute full test suite: `.\gradlew.bat testDebugUnitTest`
- Verify compilation: `.\gradlew.bat compileDebugSources compileDebugUnitTestSources`
- Commit with message: `feat: implement LoginActivity, RegisterActivity, AuthViewModel, and reset password flow`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-11-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
