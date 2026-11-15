package com.traveldesk.app.data.repository;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;

/**
 * Translates Firebase Authentication exceptions into user-friendly localized error messages
 * in compliance with AUTH-06.
 */
public final class AuthErrorMapper {

    public static final String ERROR_WRONG_PASSWORD = "Wrong password. Try again.";
    public static final String ERROR_USER_NOT_FOUND = "No account found with this email.";
    public static final String ERROR_EMAIL_ALREADY_IN_USE = "This email is already in use by another account.";
    public static final String ERROR_NETWORK = "No network connection. Please check your internet.";
    public static final String ERROR_GENERIC = "An unexpected error occurred. Please try again.";

    private AuthErrorMapper() {
        // Utility class
    }

    /**
     * Maps an Exception to a human-readable error message per AUTH-06.
     *
     * @param exception Exception thrown by auth operations.
     * @return User-friendly message string.
     */
    public static String mapError(Exception exception) {
        return mapError((Throwable) exception);
    }

    /**
     * Maps a Throwable to a human-readable error message per AUTH-06.
     *
     * @param throwable Throwable thrown by auth operations.
     * @return User-friendly message string.
     */
    public static String mapError(Throwable throwable) {
        if (throwable == null) {
            return ERROR_GENERIC;
        }

        // 1. Direct Firebase exception type checks
        if (throwable instanceof FirebaseNetworkException) {
            return ERROR_NETWORK;
        }

        if (throwable instanceof FirebaseAuthInvalidUserException) {
            return ERROR_USER_NOT_FOUND;
        }

        if (throwable instanceof FirebaseAuthUserCollisionException) {
            return ERROR_EMAIL_ALREADY_IN_USE;
        }

        if (throwable instanceof FirebaseAuthInvalidCredentialsException) {
            return ERROR_WRONG_PASSWORD;
        }

        // 2. Specific FirebaseAuthException error codes
        if (throwable instanceof FirebaseAuthException) {
            String errorCode = ((FirebaseAuthException) throwable).getErrorCode();
            if (errorCode != null) {
                switch (errorCode) {
                    case "ERROR_WRONG_PASSWORD":
                    case "INVALID_LOGIN_CREDENTIALS":
                    case "ERROR_INVALID_CREDENTIAL":
                    case "ERROR_WEAK_PASSWORD":
                        return ERROR_WRONG_PASSWORD;

                    case "ERROR_USER_NOT_FOUND":
                    case "USER_NOT_FOUND":
                    case "ERROR_USER_DISABLED":
                        return ERROR_USER_NOT_FOUND;

                    case "ERROR_EMAIL_ALREADY_IN_USE":
                    case "EMAIL_EXISTS":
                    case "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL":
                        return ERROR_EMAIL_ALREADY_IN_USE;

                    case "ERROR_NETWORK_REQUEST_FAILED":
                    case "NETWORK_ERROR":
                        return ERROR_NETWORK;
                }
            }
        }

        // 3. Inspect message strings for unwrapped/generic network or auth exceptions
        String message = throwable.getMessage();
        if (message != null) {
            String lowerMessage = message.toLowerCase();

            if (lowerMessage.contains("network") ||
                    lowerMessage.contains("connection") ||
                    lowerMessage.contains("offline") ||
                    lowerMessage.contains("unreachable") ||
                    lowerMessage.contains("timed out")) {
                return ERROR_NETWORK;
            }

            if (lowerMessage.contains("wrong password") ||
                    lowerMessage.contains("invalid password") ||
                    lowerMessage.contains("password is invalid") ||
                    lowerMessage.contains("invalid-credential") ||
                    lowerMessage.contains("invalid credential")) {
                return ERROR_WRONG_PASSWORD;
            }

            if (lowerMessage.contains("user not found") ||
                    lowerMessage.contains("unknown email") ||
                    lowerMessage.contains("no account") ||
                    lowerMessage.contains("user-not-found") ||
                    lowerMessage.contains("no user record")) {
                return ERROR_USER_NOT_FOUND;
            }

            if (lowerMessage.contains("already in use") ||
                    lowerMessage.contains("already exists") ||
                    lowerMessage.contains("email-already-in-use") ||
                    lowerMessage.contains("email collision")) {
                return ERROR_EMAIL_ALREADY_IN_USE;
            }
        }

        // 4. Unwrap cause if wrapped in ExecutionException / RuntimeException
        Throwable cause = throwable.getCause();
        if (cause != null && cause != throwable) {
            String causeMessage = mapError(cause);
            if (!ERROR_GENERIC.equals(causeMessage)) {
                return causeMessage;
            }
        }

        return ERROR_GENERIC;
    }
}
