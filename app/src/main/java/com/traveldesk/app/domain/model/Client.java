package com.traveldesk.app.domain.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * Domain model representing a client managed by a travel agent.
 * Pure Java with zero Android/Firebase dependencies.
 */
public class Client implements Serializable {

    private String id;
    private String agentId;
    private String fullName;
    private String phone;
    private String email;
    private String city;
    private String passportNumber;
    private List<String> tastes;
    private Date createdAt;
    private Date updatedAt;

    /**
     * Default constructor required for serialization / reflection.
     */
    public Client() {
        this.tastes = new ArrayList<>();
    }

    /**
     * Full constructor.
     */
    public Client(String id, String agentId, String fullName, String phone, String email,
                  String city, String passportNumber, List<String> tastes,
                  Date createdAt, Date updatedAt) {
        this.id = id;
        this.agentId = agentId;
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
        this.city = city;
        this.passportNumber = passportNumber;
        this.tastes = tastes != null ? new ArrayList<>(tastes) : new ArrayList<>();
        this.createdAt = createdAt != null ? new Date(createdAt.getTime()) : null;
        this.updatedAt = updatedAt != null ? new Date(updatedAt.getTime()) : null;
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getPassportNumber() {
        return passportNumber;
    }

    public void setPassportNumber(String passportNumber) {
        this.passportNumber = passportNumber;
    }

    public List<String> getTastes() {
        if (tastes == null) {
            tastes = new ArrayList<>();
        }
        return tastes;
    }

    public void setTastes(List<String> tastes) {
        this.tastes = tastes != null ? new ArrayList<>(tastes) : new ArrayList<>();
    }

    public Date getCreatedAt() {
        return createdAt != null ? new Date(createdAt.getTime()) : null;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt != null ? new Date(createdAt.getTime()) : null;
    }

    public Date getUpdatedAt() {
        return updatedAt != null ? new Date(updatedAt.getTime()) : null;
    }

    public void setUpdatedAt(Date updatedAt) {
        this.updatedAt = updatedAt != null ? new Date(updatedAt.getTime()) : null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Client client = (Client) o;
        return Objects.equals(id, client.id) &&
                Objects.equals(agentId, client.agentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, agentId);
    }

    @Override
    public String toString() {
        return "Client{" +
                "id='" + id + '\'' +
                ", agentId='" + agentId + '\'' +
                ", fullName='" + fullName + '\'' +
                ", phone='" + phone + '\'' +
                ", email='" + email + '\'' +
                ", city='" + city + '\'' +
                ", passportNumber='" + (passportNumber != null ? "***" : "null") + '\'' +
                ", tastes=" + tastes +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
