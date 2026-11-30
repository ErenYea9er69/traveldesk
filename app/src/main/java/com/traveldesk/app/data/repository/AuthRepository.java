package com.traveldesk.app.data.repository;

import com.google.android.gms.tasks.Task;
import com.traveldesk.app.domain.model.Agent;

/**
 * Interface defining authentication and session operations for travel agents.
 */
public interface AuthRepository {

    /**
     * Registers a new agent with full name, email, and password.
     * Sets the Firebase user's displayName to fullName.
     *
     * @param fullName Agent full name.
     * @param email Agent email address.
     * @param password Agent password (>= 8 characters).
     * @return Task resolving to the registered Agent domain model.
     */
    Task<Agent> register(String fullName, String email, String password);

    /**
     * Authenticates an agent with email and password.
     *
     * @param email Agent email address.
     * @param password Agent password.
     * @return Task resolving to the authenticated Agent domain model.
     */
    Task<Agent> login(String email, String password);

    /**
     * Terminates the current agent session.
     */
    void logout();

    /**
     * Sends a password reset email to the specified address.
     *
     * @param email Target email address.
     * @return Task resolving when email is sent.
     */
    Task<Void> resetPassword(String email);

    /**
     * Retrieves the current agent UID if authenticated, or null otherwise.
     */
    String getCurrentAgentId();

    /**
     * Retrieves the current agent display name if authenticated, or null otherwise.
     */
    String getCurrentAgentName();

    /**
     * Retrieves the current authenticated Agent domain model, or null if no session.
     */
    Agent getCurrentAgent();

    /**
     * Updates the authenticated agent's display name.
     *
     * @param fullName New display name.
     * @return Task resolving to the updated Agent domain model.
     */
    Task<Agent> updateAgentName(String fullName);

    /**
     * Checks if an agent is currently logged in.
     */
    boolean isUserLoggedIn();
}
