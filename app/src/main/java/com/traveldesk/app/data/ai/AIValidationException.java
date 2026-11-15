package com.traveldesk.app.data.ai;

/**
 * Exception thrown when a Gemini AI response fails validation according to Section 10.3
 * (malformed JSON, count != 3, empty fields, non-positive price, or duplicate past destination).
 */
public class AIValidationException extends Exception {

    public AIValidationException(String message) {
        super(message);
    }

    public AIValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
