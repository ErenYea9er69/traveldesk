package com.traveldesk.app.domain.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Domain wrapper model combining Client with associated trip statistics for list views (CLI-06).
 * Pure Java with zero Android/Firebase dependencies.
 */
public class ClientWithStats implements Serializable {

    private Client client;
    private int tripCount;

    /**
     * Default constructor required for reflection / serialization.
     */
    public ClientWithStats() {
    }

    /**
     * Full constructor.
     *
     * @param client The client domain model.
     * @param tripCount Number of trips associated with this client.
     */
    public ClientWithStats(Client client, int tripCount) {
        this.client = client;
        this.tripCount = tripCount;
    }

    public Client getClient() {
        return client;
    }

    public void setClient(Client client) {
        this.client = client;
    }

    public int getTripCount() {
        return tripCount;
    }

    public void setTripCount(int tripCount) {
        this.tripCount = tripCount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ClientWithStats that = (ClientWithStats) o;
        return tripCount == that.tripCount &&
                Objects.equals(client, that.client);
    }

    @Override
    public int hashCode() {
        return Objects.hash(client, tripCount);
    }

    @Override
    public String toString() {
        return "ClientWithStats{" +
                "client=" + client +
                ", tripCount=" + tripCount +
                '}';
    }
}
