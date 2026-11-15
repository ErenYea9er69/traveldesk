package com.traveldesk.app.data.repository;

import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.traveldesk.app.domain.model.Agent;

import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.concurrent.ExecutionException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for AuthRepository, AuthValidator, AuthErrorMapper, and Agent domain model.
 */
public class AuthRepositoryTest {

    @Mock
    private FirebaseAuth mockFirebaseAuth;

    @Mock
    private FirebaseUser mockFirebaseUser;

    @Mock
    private Task<AuthResult> mockAuthResultTask;

    @Mock
    private Task<Void> mockVoidTask;

    private AuthRepositoryImpl authRepository;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        authRepository = new AuthRepositoryImpl(mockFirebaseAuth);
    }

    // =========================================================================
    // 1. Agent Domain Model Tests
    // =========================================================================

    @Test
    public void testAgentDomainModel() {
        Agent agent = new Agent("uid123", "agent@traveldesk.com", "John Travel");
        assertEquals("uid123", agent.getUid());
        assertEquals("agent@traveldesk.com", agent.getEmail());
        assertEquals("John Travel", agent.getDisplayName());

        Agent agentSame = new Agent();
        agentSame.setUid("uid123");
        agentSame.setEmail("agent@traveldesk.com");
        agentSame.setDisplayName("John Travel");

        assertEquals(agent, agentSame);
        assertEquals(agent.hashCode(), agentSame.hashCode());
        assertTrue(agent.toString().contains("uid123"));
        assertTrue(agent.toString().contains("agent@traveldesk.com"));
        assertTrue(agent.toString().contains("John Travel"));

        Agent agentDifferent = new Agent("uid456", "other@traveldesk.com", "Other Agent");
        assertNotEquals(agent, agentDifferent);
    }

    // =========================================================================
    // 2. AuthValidator - Email Validation Tests
    // =========================================================================

    @Test
    public void testAuthValidator_validEmails() {
        assertTrue(AuthValidator.isValidEmail("agent@traveldesk.com"));
        assertTrue(AuthValidator.isValidEmail("user.name@domain.co"));
        assertTrue(AuthValidator.isValidEmail("user+tag@domain.org"));
        assertTrue(AuthValidator.isValidEmail("user_name@sub.domain.com"));
        assertTrue(AuthValidator.isValidEmail("  agent@traveldesk.com  "));
    }

    @Test
    public void testAuthValidator_invalidEmails() {
        assertFalse(AuthValidator.isValidEmail(null));
        assertFalse(AuthValidator.isValidEmail(""));
        assertFalse(AuthValidator.isValidEmail("   "));
        assertFalse(AuthValidator.isValidEmail("plainaddress"));
        assertFalse(AuthValidator.isValidEmail("@missingusername.com"));
        assertFalse(AuthValidator.isValidEmail("username@.com"));
        assertFalse(AuthValidator.isValidEmail("username@com"));
        assertFalse(AuthValidator.isValidEmail("username@domain..com"));
        assertFalse(AuthValidator.isValidEmail("user name@domain.com"));
    }

    // =========================================================================
    // 3. AuthValidator - Password Validation Tests (>= 8 chars per AUTH-02)
    // =========================================================================

    @Test
    public void testAuthValidator_passwordValidation() {
        assertFalse(AuthValidator.isPasswordValid(null));
        assertFalse(AuthValidator.isPasswordValid(""));
        assertFalse(AuthValidator.isPasswordValid("1234567")); // 7 chars -> invalid
        assertTrue(AuthValidator.isPasswordValid("12345678")); // 8 chars -> valid
        assertTrue(AuthValidator.isPasswordValid("Secr3t!P@ss")); // > 8 chars -> valid
    }

    @Test
    public void testAuthValidator_passwordMatching() {
        assertFalse(AuthValidator.doPasswordsMatch(null, "12345678"));
        assertFalse(AuthValidator.doPasswordsMatch("12345678", null));
        assertFalse(AuthValidator.doPasswordsMatch(null, null));
        assertFalse(AuthValidator.doPasswordsMatch("passwordA", "passwordB"));
        assertTrue(AuthValidator.doPasswordsMatch("validPassword123", "validPassword123"));
    }

    // =========================================================================
    // 4. AuthValidator - Registration Input Form Validation
    // =========================================================================

    @Test
    public void testAuthValidator_validateRegistrationInput_success() {
        String error = AuthValidator.validateRegistrationInput(
                "Jane Doe",
                "jane@traveldesk.com",
                "password123",
                "password123"
        );
        assertNull(error);
    }

    @Test
    public void testAuthValidator_validateRegistrationInput_missingFullName() {
        assertEquals(AuthValidator.ERROR_FULL_NAME_REQUIRED,
                AuthValidator.validateRegistrationInput(null, "jane@traveldesk.com", "password123", "password123"));
        assertEquals(AuthValidator.ERROR_FULL_NAME_REQUIRED,
                AuthValidator.validateRegistrationInput("   ", "jane@traveldesk.com", "password123", "password123"));
    }

    @Test
    public void testAuthValidator_validateRegistrationInput_invalidEmail() {
        assertEquals(AuthValidator.ERROR_EMAIL_REQUIRED,
                AuthValidator.validateRegistrationInput("Jane Doe", null, "password123", "password123"));
        assertEquals(AuthValidator.ERROR_EMAIL_REQUIRED,
                AuthValidator.validateRegistrationInput("Jane Doe", "", "password123", "password123"));
        assertEquals(AuthValidator.ERROR_EMAIL_INVALID,
                AuthValidator.validateRegistrationInput("Jane Doe", "not-an-email", "password123", "password123"));
    }

    @Test
    public void testAuthValidator_validateRegistrationInput_invalidPassword() {
        assertEquals(AuthValidator.ERROR_PASSWORD_REQUIRED,
                AuthValidator.validateRegistrationInput("Jane Doe", "jane@traveldesk.com", null, "password123"));
        assertEquals(AuthValidator.ERROR_PASSWORD_REQUIRED,
                AuthValidator.validateRegistrationInput("Jane Doe", "jane@traveldesk.com", "", "password123"));
        assertEquals(AuthValidator.ERROR_PASSWORD_TOO_SHORT,
                AuthValidator.validateRegistrationInput("Jane Doe", "jane@traveldesk.com", "short", "short"));
    }

    @Test
    public void testAuthValidator_validateRegistrationInput_confirmPasswordMismatch() {
        assertEquals(AuthValidator.ERROR_CONFIRM_PASSWORD_REQUIRED,
                AuthValidator.validateRegistrationInput("Jane Doe", "jane@traveldesk.com", "password123", null));
        assertEquals(AuthValidator.ERROR_CONFIRM_PASSWORD_REQUIRED,
                AuthValidator.validateRegistrationInput("Jane Doe", "jane@traveldesk.com", "password123", ""));
        assertEquals(AuthValidator.ERROR_PASSWORDS_DO_NOT_MATCH,
                AuthValidator.validateRegistrationInput("Jane Doe", "jane@traveldesk.com", "password123", "different123"));
    }

    // =========================================================================
    // 5. AuthValidator - Login Input Form Validation
    // =========================================================================

    @Test
    public void testAuthValidator_validateLoginInput_success() {
        String error = AuthValidator.validateLoginInput("jane@traveldesk.com", "password123");
        assertNull(error);
    }

    @Test
    public void testAuthValidator_validateLoginInput_invalidEmail() {
        assertEquals(AuthValidator.ERROR_EMAIL_REQUIRED,
                AuthValidator.validateLoginInput(null, "password123"));
        assertEquals(AuthValidator.ERROR_EMAIL_REQUIRED,
                AuthValidator.validateLoginInput("   ", "password123"));
        assertEquals(AuthValidator.ERROR_EMAIL_INVALID,
                AuthValidator.validateLoginInput("invalid-format", "password123"));
    }

    @Test
    public void testAuthValidator_validateLoginInput_invalidPassword() {
        assertEquals(AuthValidator.ERROR_PASSWORD_REQUIRED,
                AuthValidator.validateLoginInput("jane@traveldesk.com", null));
        assertEquals(AuthValidator.ERROR_PASSWORD_REQUIRED,
                AuthValidator.validateLoginInput("jane@traveldesk.com", ""));
        assertEquals(AuthValidator.ERROR_PASSWORD_TOO_SHORT,
                AuthValidator.validateLoginInput("jane@traveldesk.com", "1234"));
    }

    // =========================================================================
    // 6. AuthErrorMapper - Error Code & Exception Mapping (AUTH-06)
    // =========================================================================

    @Test
    public void testAuthErrorMapper_wrongPassword() {
        // FirebaseAuthInvalidCredentialsException
        FirebaseAuthInvalidCredentialsException fice = mock(FirebaseAuthInvalidCredentialsException.class);
        when(fice.getErrorCode()).thenReturn("ERROR_WRONG_PASSWORD");
        assertEquals(AuthErrorMapper.ERROR_WRONG_PASSWORD, AuthErrorMapper.mapError(fice));

        // FirebaseAuthException with code
        FirebaseAuthException fae = mock(FirebaseAuthException.class);
        when(fae.getErrorCode()).thenReturn("INVALID_LOGIN_CREDENTIALS");
        assertEquals(AuthErrorMapper.ERROR_WRONG_PASSWORD, AuthErrorMapper.mapError(fae));

        // Generic Exception with message
        Exception generic = new Exception("The password is invalid or the user does not have a password.");
        assertEquals(AuthErrorMapper.ERROR_WRONG_PASSWORD, AuthErrorMapper.mapError(generic));
    }

    @Test
    public void testAuthErrorMapper_unknownEmail() {
        // FirebaseAuthInvalidUserException
        FirebaseAuthInvalidUserException fiue = mock(FirebaseAuthInvalidUserException.class);
        when(fiue.getErrorCode()).thenReturn("ERROR_USER_NOT_FOUND");
        assertEquals(AuthErrorMapper.ERROR_USER_NOT_FOUND, AuthErrorMapper.mapError(fiue));

        // FirebaseAuthException with code
        FirebaseAuthException fae = mock(FirebaseAuthException.class);
        when(fae.getErrorCode()).thenReturn("USER_NOT_FOUND");
        assertEquals(AuthErrorMapper.ERROR_USER_NOT_FOUND, AuthErrorMapper.mapError(fae));

        // Generic Exception with message
        Exception generic = new Exception("There is no user record corresponding to this identifier.");
        assertEquals(AuthErrorMapper.ERROR_USER_NOT_FOUND, AuthErrorMapper.mapError(generic));
    }

    @Test
    public void testAuthErrorMapper_emailAlreadyUsed() {
        // FirebaseAuthUserCollisionException
        FirebaseAuthUserCollisionException fuce = mock(FirebaseAuthUserCollisionException.class);
        when(fuce.getErrorCode()).thenReturn("ERROR_EMAIL_ALREADY_IN_USE");
        assertEquals(AuthErrorMapper.ERROR_EMAIL_ALREADY_IN_USE, AuthErrorMapper.mapError(fuce));

        // FirebaseAuthException with code
        FirebaseAuthException fae = mock(FirebaseAuthException.class);
        when(fae.getErrorCode()).thenReturn("EMAIL_EXISTS");
        assertEquals(AuthErrorMapper.ERROR_EMAIL_ALREADY_IN_USE, AuthErrorMapper.mapError(fae));

        // Generic Exception with message
        Exception generic = new Exception("The email address is already in use by another account.");
        assertEquals(AuthErrorMapper.ERROR_EMAIL_ALREADY_IN_USE, AuthErrorMapper.mapError(generic));
    }

    @Test
    public void testAuthErrorMapper_networkFailure() {
        // FirebaseNetworkException
        FirebaseNetworkException fne = mock(FirebaseNetworkException.class);
        assertEquals(AuthErrorMapper.ERROR_NETWORK, AuthErrorMapper.mapError(fne));

        // FirebaseAuthException with network code
        FirebaseAuthException fae = mock(FirebaseAuthException.class);
        when(fae.getErrorCode()).thenReturn("ERROR_NETWORK_REQUEST_FAILED");
        assertEquals(AuthErrorMapper.ERROR_NETWORK, AuthErrorMapper.mapError(fae));

        // Generic Exception with network message
        Exception generic = new Exception("A network error (such as timeout, interrupted connection or unreachable host) has occurred.");
        assertEquals(AuthErrorMapper.ERROR_NETWORK, AuthErrorMapper.mapError(generic));
    }

    @Test
    public void testAuthErrorMapper_genericAndWrappedErrors() {
        // Null exception
        assertEquals(AuthErrorMapper.ERROR_GENERIC, AuthErrorMapper.mapError((Exception) null));

        // Unknown generic exception
        Exception generic = new Exception("Some internal unexpected error");
        assertEquals(AuthErrorMapper.ERROR_GENERIC, AuthErrorMapper.mapError(generic));

        // Wrapped in ExecutionException
        FirebaseNetworkException fne = mock(FirebaseNetworkException.class);
        ExecutionException executionException = new ExecutionException("Wrapper error", fne);
        assertEquals(AuthErrorMapper.ERROR_NETWORK, AuthErrorMapper.mapError(executionException));
    }

    // =========================================================================
    // 7. AuthRepository - Session Management & State Tests (AUTH-03, AUTH-04)
    // =========================================================================

    @Test
    public void testIsUserLoggedIn_whenUserExists_returnsTrue() {
        when(mockFirebaseAuth.getCurrentUser()).thenReturn(mockFirebaseUser);
        assertTrue(authRepository.isUserLoggedIn());
    }

    @Test
    public void testIsUserLoggedIn_whenUserNull_returnsFalse() {
        when(mockFirebaseAuth.getCurrentUser()).thenReturn(null);
        assertFalse(authRepository.isUserLoggedIn());
    }

    @Test
    public void testGetCurrentAgentId_whenLoggedIn_returnsUid() {
        when(mockFirebaseAuth.getCurrentUser()).thenReturn(mockFirebaseUser);
        when(mockFirebaseUser.getUid()).thenReturn("agent-xyz-987");

        assertEquals("agent-xyz-987", authRepository.getCurrentAgentId());
    }

    @Test
    public void testGetCurrentAgentId_whenLoggedOut_returnsNull() {
        when(mockFirebaseAuth.getCurrentUser()).thenReturn(null);
        assertNull(authRepository.getCurrentAgentId());
    }

    @Test
    public void testGetCurrentAgentName_whenLoggedIn_returnsDisplayName() {
        when(mockFirebaseAuth.getCurrentUser()).thenReturn(mockFirebaseUser);
        when(mockFirebaseUser.getDisplayName()).thenReturn("Alice Travel");

        assertEquals("Alice Travel", authRepository.getCurrentAgentName());
    }

    @Test
    public void testGetCurrentAgentName_whenLoggedOut_returnsNull() {
        when(mockFirebaseAuth.getCurrentUser()).thenReturn(null);
        assertNull(authRepository.getCurrentAgentName());
    }

    @Test
    public void testGetCurrentAgent_whenLoggedIn_returnsAgentModel() {
        when(mockFirebaseAuth.getCurrentUser()).thenReturn(mockFirebaseUser);
        when(mockFirebaseUser.getUid()).thenReturn("agent-xyz-987");
        when(mockFirebaseUser.getEmail()).thenReturn("alice@traveldesk.com");
        when(mockFirebaseUser.getDisplayName()).thenReturn("Alice Travel");

        Agent agent = authRepository.getCurrentAgent();
        assertNotNull(agent);
        assertEquals("agent-xyz-987", agent.getUid());
        assertEquals("alice@traveldesk.com", agent.getEmail());
        assertEquals("Alice Travel", agent.getDisplayName());
    }

    @Test
    public void testGetCurrentAgent_whenLoggedOut_returnsNull() {
        when(mockFirebaseAuth.getCurrentUser()).thenReturn(null);
        assertNull(authRepository.getCurrentAgent());
    }

    @Test
    public void testLogout_invokesSignOut() {
        authRepository.logout();
        verify(mockFirebaseAuth, times(1)).signOut();
    }

    @Test
    public void testResetPassword_delegatesToFirebaseAuth() {
        when(mockFirebaseAuth.sendPasswordResetEmail("agent@traveldesk.com")).thenReturn(mockVoidTask);

        Task<Void> task = authRepository.resetPassword("agent@traveldesk.com");
        assertNotNull(task);
        verify(mockFirebaseAuth, times(1)).sendPasswordResetEmail("agent@traveldesk.com");
    }

    @Test
    public void testLogin_delegatesToFirebaseAuth() throws Exception {
        @SuppressWarnings("unchecked")
        Task<Agent> mockAgentTask = mock(Task.class);
        doReturn(mockAgentTask).when(mockAuthResultTask).onSuccessTask(any());
        when(mockFirebaseAuth.signInWithEmailAndPassword("agent@traveldesk.com", "password123"))
                .thenReturn(mockAuthResultTask);

        Task<Agent> task = authRepository.login("agent@traveldesk.com", "password123");
        assertNotNull(task);
        assertEquals(mockAgentTask, task);
        verify(mockFirebaseAuth, times(1)).signInWithEmailAndPassword("agent@traveldesk.com", "password123");

        // Verify SuccessContinuation logic transforms AuthResult to Agent
        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<com.google.android.gms.tasks.SuccessContinuation<AuthResult, Agent>> captor =
                org.mockito.ArgumentCaptor.forClass(com.google.android.gms.tasks.SuccessContinuation.class);
        verify(mockAuthResultTask).onSuccessTask(captor.capture());

        AuthResult mockAuthResult = mock(AuthResult.class);
        when(mockAuthResult.getUser()).thenReturn(mockFirebaseUser);
        when(mockFirebaseUser.getUid()).thenReturn("agent-xyz-987");
        when(mockFirebaseUser.getEmail()).thenReturn("agent@traveldesk.com");
        when(mockFirebaseUser.getDisplayName()).thenReturn("Agent Smith");

        Task<Agent> convertedTask = captor.getValue().then(mockAuthResult);
        assertNotNull(convertedTask);
        assertTrue(convertedTask.isSuccessful());
        assertEquals("agent-xyz-987", convertedTask.getResult().getUid());
        assertEquals("agent@traveldesk.com", convertedTask.getResult().getEmail());
        assertEquals("Agent Smith", convertedTask.getResult().getDisplayName());
    }

    @Test
    public void testRegister_delegatesToFirebaseAuth() throws Exception {
        @SuppressWarnings("unchecked")
        Task<Agent> mockAgentTask = mock(Task.class);
        doReturn(mockAgentTask).when(mockAuthResultTask).onSuccessTask(any());
        when(mockFirebaseAuth.createUserWithEmailAndPassword("agent@traveldesk.com", "password123"))
                .thenReturn(mockAuthResultTask);

        Task<Agent> task = authRepository.register("Jane Doe", "agent@traveldesk.com", "password123");
        assertNotNull(task);
        assertEquals(mockAgentTask, task);
        verify(mockFirebaseAuth, times(1)).createUserWithEmailAndPassword("agent@traveldesk.com", "password123");

        // Verify SuccessContinuation logic updates profile and returns Agent
        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<com.google.android.gms.tasks.SuccessContinuation<AuthResult, Agent>> captor =
                org.mockito.ArgumentCaptor.forClass(com.google.android.gms.tasks.SuccessContinuation.class);
        verify(mockAuthResultTask).onSuccessTask(captor.capture());

        AuthResult mockAuthResult = mock(AuthResult.class);
        when(mockAuthResult.getUser()).thenReturn(mockFirebaseUser);
        when(mockFirebaseUser.getUid()).thenReturn("agent-xyz-987");
        when(mockFirebaseUser.getEmail()).thenReturn("agent@traveldesk.com");

        @SuppressWarnings("unchecked")
        Task<Void> mockProfileTask = mock(Task.class);
        when(mockFirebaseUser.updateProfile(any())).thenReturn(mockProfileTask);
        doReturn(mockAgentTask).when(mockProfileTask).onSuccessTask(any());

        try (org.mockito.MockedStatic<android.text.TextUtils> mockedTextUtils =
                     org.mockito.Mockito.mockStatic(android.text.TextUtils.class)) {
            mockedTextUtils.when(() -> android.text.TextUtils.isEmpty(any())).thenAnswer(invocation -> {
                CharSequence s = invocation.getArgument(0);
                return s == null || s.length() == 0;
            });

            Task<Agent> profileContinuationTask = captor.getValue().then(mockAuthResult);
            assertNotNull(profileContinuationTask);
            verify(mockFirebaseUser).updateProfile(any(com.google.firebase.auth.UserProfileChangeRequest.class));
        }

        // Verify nested SuccessContinuation
        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<com.google.android.gms.tasks.SuccessContinuation<Void, Agent>> profileCaptor =
                org.mockito.ArgumentCaptor.forClass(com.google.android.gms.tasks.SuccessContinuation.class);
        verify(mockProfileTask).onSuccessTask(profileCaptor.capture());

        Task<Agent> finalAgentTask = profileCaptor.getValue().then(null);
        assertNotNull(finalAgentTask);
        assertTrue(finalAgentTask.isSuccessful());
        assertEquals("agent-xyz-987", finalAgentTask.getResult().getUid());
        assertEquals("agent@traveldesk.com", finalAgentTask.getResult().getEmail());
        assertEquals("Jane Doe", finalAgentTask.getResult().getDisplayName());
    }
}
