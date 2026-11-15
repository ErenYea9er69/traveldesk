package com.traveldesk.app.ui.auth;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.traveldesk.app.data.repository.AuthErrorMapper;
import com.traveldesk.app.data.repository.AuthRepository;
import com.traveldesk.app.data.repository.AuthValidator;
import com.traveldesk.app.domain.model.Agent;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Comprehensive unit tests for AuthViewModel and AuthUiState.
 */
public class AuthViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Mock
    private AuthRepository mockAuthRepository;

    private AuthViewModel viewModel;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        viewModel = new AuthViewModel(mockAuthRepository);
    }

    private static <T> Task<T> createSuccessfulTask(T result) {
        @SuppressWarnings("unchecked")
        Task<T> task = mock(Task.class);
        when(task.addOnSuccessListener(any())).thenAnswer(invocation -> {
            OnSuccessListener<T> listener = invocation.getArgument(0);
            listener.onSuccess(result);
            return task;
        });
        when(task.addOnFailureListener(any())).thenReturn(task);
        return task;
    }

    private static <T> Task<T> createFailedTask(Exception exception) {
        @SuppressWarnings("unchecked")
        Task<T> task = mock(Task.class);
        when(task.addOnSuccessListener(any())).thenReturn(task);
        when(task.addOnFailureListener(any())).thenAnswer(invocation -> {
            OnFailureListener listener = invocation.getArgument(0);
            listener.onFailure(exception);
            return task;
        });
        return task;
    }

    private static FirebaseAuthInvalidCredentialsException createWrongPasswordException() {
        FirebaseAuthInvalidCredentialsException ex = mock(FirebaseAuthInvalidCredentialsException.class);
        when(ex.getErrorCode()).thenReturn("ERROR_WRONG_PASSWORD");
        return ex;
    }

    private static FirebaseAuthInvalidUserException createUserNotFoundException() {
        FirebaseAuthInvalidUserException ex = mock(FirebaseAuthInvalidUserException.class);
        when(ex.getErrorCode()).thenReturn("ERROR_USER_NOT_FOUND");
        return ex;
    }

    private static FirebaseAuthUserCollisionException createEmailCollisionException() {
        FirebaseAuthUserCollisionException ex = mock(FirebaseAuthUserCollisionException.class);
        when(ex.getErrorCode()).thenReturn("ERROR_EMAIL_ALREADY_IN_USE");
        return ex;
    }

    private static FirebaseNetworkException createNetworkException() {
        FirebaseNetworkException ex = mock(FirebaseNetworkException.class);
        when(ex.getMessage()).thenReturn("A network error occurred. Please check connection.");
        return ex;
    }

    // =========================================================================
    // 1. Initial State
    // =========================================================================

    @Test
    public void testInitialState_isIdle() {
        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isLoading());
        assertFalse(state.isSuccess());
        assertNull(state.getErrorMessage());
        assertFalse(state.hasError());
        assertNull(state.getInfoMessage());
    }

    // =========================================================================
    // 2. Login Flow Tests (AUTH-03 & AUTH-06)
    // =========================================================================

    @Test
    public void testLogin_success() {
        Agent agent = new Agent("agent-123", "amira@traveldesk.tn", "Amira Khelifi");
        Task<Agent> successTask = createSuccessfulTask(agent);
        when(mockAuthRepository.login("amira@traveldesk.tn", "password123")).thenReturn(successTask);

        viewModel.login("amira@traveldesk.tn", "password123");

        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isSuccess());
        assertFalse(state.isLoading());
        assertNull(state.getErrorMessage());
        assertFalse(state.hasError());
    }

    @Test
    public void testLogin_failure_wrongPassword() {
        FirebaseAuthInvalidCredentialsException exception = createWrongPasswordException();
        Task<Agent> failedTask = createFailedTask(exception);
        when(mockAuthRepository.login("amira@traveldesk.tn", "wrongpass")).thenReturn(failedTask);

        viewModel.login("amira@traveldesk.tn", "wrongpass");

        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isSuccess());
        assertFalse(state.isLoading());
        assertTrue(state.hasError());
        assertEquals(AuthErrorMapper.ERROR_WRONG_PASSWORD, state.getErrorMessage());
    }

    @Test
    public void testLogin_failure_userNotFound() {
        FirebaseAuthInvalidUserException exception = createUserNotFoundException();
        Task<Agent> failedTask = createFailedTask(exception);
        when(mockAuthRepository.login("nonexistent@traveldesk.tn", "password123")).thenReturn(failedTask);

        viewModel.login("nonexistent@traveldesk.tn", "password123");

        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isSuccess());
        assertEquals(AuthErrorMapper.ERROR_USER_NOT_FOUND, state.getErrorMessage());
    }

    @Test
    public void testLogin_failure_networkError() {
        FirebaseNetworkException exception = createNetworkException();
        Task<Agent> failedTask = createFailedTask(exception);
        when(mockAuthRepository.login("amira@traveldesk.tn", "password123")).thenReturn(failedTask);

        viewModel.login("amira@traveldesk.tn", "password123");

        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isSuccess());
        assertEquals(AuthErrorMapper.ERROR_NETWORK, state.getErrorMessage());
    }

    @Test
    public void testLogin_validationFailure_emptyEmail() {
        viewModel.login("", "password123");

        verify(mockAuthRepository, never()).login(any(), any());
        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isSuccess());
        assertEquals(AuthValidator.ERROR_EMAIL_REQUIRED, state.getErrorMessage());
    }

    @Test
    public void testLogin_validationFailure_invalidEmail() {
        viewModel.login("not-a-valid-email", "password123");

        verify(mockAuthRepository, never()).login(any(), any());
        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isSuccess());
        assertEquals(AuthValidator.ERROR_EMAIL_INVALID, state.getErrorMessage());
    }

    @Test
    public void testLogin_validationFailure_emptyPassword() {
        viewModel.login("amira@traveldesk.tn", "");

        verify(mockAuthRepository, never()).login(any(), any());
        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isSuccess());
        assertEquals(AuthValidator.ERROR_PASSWORD_REQUIRED, state.getErrorMessage());
    }

    @Test
    public void testLogin_validationFailure_shortPassword() {
        viewModel.login("amira@traveldesk.tn", "1234567");

        verify(mockAuthRepository, never()).login(any(), any());
        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isSuccess());
        assertEquals(AuthValidator.ERROR_PASSWORD_TOO_SHORT, state.getErrorMessage());
    }

    // =========================================================================
    // 3. Registration Flow Tests (AUTH-01 & AUTH-02)
    // =========================================================================

    @Test
    public void testRegister_success() {
        Agent agent = new Agent("agent-new", "amira@traveldesk.tn", "Amira Khelifi");
        Task<Agent> successTask = createSuccessfulTask(agent);
        when(mockAuthRepository.register("Amira Khelifi", "amira@traveldesk.tn", "password123"))
                .thenReturn(successTask);

        viewModel.register("Amira Khelifi", "amira@traveldesk.tn", "password123", "password123");

        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isSuccess());
        assertFalse(state.isLoading());
        assertNull(state.getErrorMessage());
    }

    @Test
    public void testRegister_failure_emailCollision() {
        FirebaseAuthUserCollisionException exception = createEmailCollisionException();
        Task<Agent> failedTask = createFailedTask(exception);
        when(mockAuthRepository.register("Amira Khelifi", "amira@traveldesk.tn", "password123"))
                .thenReturn(failedTask);

        viewModel.register("Amira Khelifi", "amira@traveldesk.tn", "password123", "password123");

        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isSuccess());
        assertEquals(AuthErrorMapper.ERROR_EMAIL_ALREADY_IN_USE, state.getErrorMessage());
    }

    @Test
    public void testRegister_validationFailure_missingName() {
        viewModel.register("", "amira@traveldesk.tn", "password123", "password123");

        verify(mockAuthRepository, never()).register(any(), any(), any());
        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(AuthValidator.ERROR_FULL_NAME_REQUIRED, state.getErrorMessage());
    }

    @Test
    public void testRegister_validationFailure_shortPassword() {
        viewModel.register("Amira Khelifi", "amira@traveldesk.tn", "short", "short");

        verify(mockAuthRepository, never()).register(any(), any(), any());
        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(AuthValidator.ERROR_PASSWORD_TOO_SHORT, state.getErrorMessage());
    }

    @Test
    public void testRegister_validationFailure_mismatchedConfirmPassword() {
        viewModel.register("Amira Khelifi", "amira@traveldesk.tn", "password123", "different456");

        verify(mockAuthRepository, never()).register(any(), any(), any());
        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(AuthValidator.ERROR_PASSWORDS_DO_NOT_MATCH, state.getErrorMessage());
    }

    @Test
    public void testRegister_validationFailure_missingConfirmPassword() {
        viewModel.register("Amira Khelifi", "amira@traveldesk.tn", "password123", "");

        verify(mockAuthRepository, never()).register(any(), any(), any());
        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(AuthValidator.ERROR_CONFIRM_PASSWORD_REQUIRED, state.getErrorMessage());
    }

    // =========================================================================
    // 4. Password Reset Tests (AUTH-05)
    // =========================================================================

    @Test
    public void testResetPassword_success() {
        Task<Void> successTask = createSuccessfulTask(null);
        when(mockAuthRepository.resetPassword("amira@traveldesk.tn")).thenReturn(successTask);

        viewModel.resetPassword("amira@traveldesk.tn");

        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.isSuccess());
        assertFalse(state.isLoading());
        assertEquals(AuthViewModel.INFO_RESET_PASSWORD_SENT, state.getInfoMessage());
    }

    @Test
    public void testResetPassword_failure_network() {
        FirebaseNetworkException exception = createNetworkException();
        Task<Void> failedTask = createFailedTask(exception);
        when(mockAuthRepository.resetPassword("amira@traveldesk.tn")).thenReturn(failedTask);

        viewModel.resetPassword("amira@traveldesk.tn");

        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isSuccess());
        assertEquals(AuthErrorMapper.ERROR_NETWORK, state.getErrorMessage());
    }

    @Test
    public void testResetPassword_validationFailure_emptyEmail() {
        viewModel.resetPassword("");

        verify(mockAuthRepository, never()).resetPassword(any());
        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(AuthValidator.ERROR_EMAIL_REQUIRED, state.getErrorMessage());
    }

    @Test
    public void testResetPassword_validationFailure_invalidEmail() {
        viewModel.resetPassword("invalid-email-format");

        verify(mockAuthRepository, never()).resetPassword(any());
        AuthUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(AuthValidator.ERROR_EMAIL_INVALID, state.getErrorMessage());
    }

    // =========================================================================
    // 5. State Management & Delegation Tests
    // =========================================================================

    @Test
    public void testClearError_whenErrorPresent_resetsToIdle() {
        viewModel.login("", "password123");
        assertTrue(viewModel.getUiState().getValue().hasError());

        viewModel.clearError();

        AuthUiState state = viewModel.getUiState().getValue();
        assertFalse(state.hasError());
        assertNull(state.getErrorMessage());
    }

    @Test
    public void testClearError_whenNoError_keepsState() {
        assertFalse(viewModel.getUiState().getValue().hasError());
        viewModel.clearError();
        assertFalse(viewModel.getUiState().getValue().hasError());
    }

    @Test
    public void testResetState_resetsToIdle() {
        Agent agent = new Agent("agent-123", "amira@traveldesk.tn", "Amira");
        Task<Agent> successTask = createSuccessfulTask(agent);
        when(mockAuthRepository.login("amira@traveldesk.tn", "password123")).thenReturn(successTask);

        viewModel.login("amira@traveldesk.tn", "password123");
        assertTrue(viewModel.getUiState().getValue().isSuccess());

        viewModel.resetState();
        assertFalse(viewModel.getUiState().getValue().isSuccess());
    }

    @Test
    public void testIsUserLoggedIn_delegatesToRepository() {
        when(mockAuthRepository.isUserLoggedIn()).thenReturn(true);
        assertTrue(viewModel.isUserLoggedIn());

        when(mockAuthRepository.isUserLoggedIn()).thenReturn(false);
        assertFalse(viewModel.isUserLoggedIn());
    }
}
