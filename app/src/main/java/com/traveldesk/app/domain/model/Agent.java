package com.traveldesk.app.domain.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Domain model representing an authenticated travel agent.
 * Pure Java with zero Android/Firebase dependencies.
 */
public class Agent implements Serializable {

    private String uid;
    private String email;
    private String displayName;

    /**
     * Default constructor required for serialization / reflection.
     */
    public Agent() {
    }

    /**
     * Full constructor.
     *
     * @param uid Unique user ID from auth provider.
     * @param email Agent email address.
     * @param displayName Agent display/full name.
     */
    public Agent(String uid, String email, String displayName) {
        this.uid = uid;
        this.email = email;
        this.displayName = displayName;
    }

    public String getUid() {
        return uid;
    }

    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Agent agent = (Agent) o;
        return Objects.equals(uid, agent.uid) &&
                Objects.equals(email, agent.email);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uid, email);
    }

    @Override
    public String toString() {
        return "Agent{" +
                "uid='" + uid + '\'' +
                ", email='" + email + '\'' +
                ", displayName='" + displayName + '\'' +
                '}';
    }
}
