package com.traveldesk.app.data.repository;

import com.google.android.gms.tasks.Task;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.ClientWithStats;

import java.util.List;

/**
 * Interface defining client data management and cascade deletion operations.
 * Enforces BR-01 agent isolation and atomic cascade deletion (BR-08, CLI-05, T-11).
 */
public interface ClientRepository {

    /**
     * Saves a new client document in Firestore.
     * Sets createdAt and updatedAt timestamps, attaches current agentId.
     *
     * @param client Client domain model to save.
     * @return Task resolving to the assigned client document ID.
     */
    Task<String> saveClient(Client client);

    /**
     * Updates an existing client document.
     * Sets updatedAt timestamp and preserves agentId.
     *
     * @param client Client domain model with updated fields.
     * @return Task resolving when the update completes.
     */
    Task<Void> updateClient(Client client);

    /**
     * Retrieves a single client by its unique ID.
     * Enforces BR-01: only returns the client if owned by current agent.
     *
     * @param clientId Client document ID.
     * @return Task resolving to the Client model or null if not found/unauthorized.
     */
    Task<Client> getClientById(String clientId);

    /**
     * Retrieves all clients owned by current agent, ordered by fullName ascending (CLI-06).
     *
     * @return Task resolving to list of clients.
     */
    Task<List<Client>> getClients();

    /**
     * Fallback client query that avoids composite index requirements by sorting in memory.
     *
     * @return Task resolving to list of clients sorted by fullName ascending.
     */
    default Task<List<Client>> getClientsUnorderedFallback() {
        return getClients();
    }

    /**
     * Retrieves all clients owned by current agent along with their associated trip count (CLI-06).
     *
     * @return Task resolving to list of ClientWithStats wrappers.
     */
    Task<List<ClientWithStats>> getClientsWithStats();

    /**
     * Atomically deletes a client document and all of its associated child records:
     * trips, payments, and AI suggestions belonging to this client and agent (BR-08, CLI-05, T-11).
     *
     * @param clientId ID of the client to delete.
     * @return Task resolving when atomic cascade deletion completes.
     */
    Task<Void> deleteClientCascade(String clientId);

    /**
     * In-memory search filter matching substring in full name (case-insensitive)
     * or phone number (ignoring spaces/formatting) per CLI-07 and T-06.
     *
     * @param clients Source list of clients.
     * @param query Search query string.
     * @return Filtered list of matching clients.
     */
    List<Client> filterClients(List<Client> clients, String query);
}
