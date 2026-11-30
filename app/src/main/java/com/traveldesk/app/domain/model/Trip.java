package com.traveldesk.app.domain.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Domain model representing a booked trip with optional group capacity (maxTravelers)
 * and per-client payment tracking.
 * Pure Java with zero Android/Firebase dependencies.
 */
public class Trip implements Serializable {

    private String id;
    private String agentId;
    private String clientId;
    private String country;
    private String city;
    private List<String> cities;
    private Date departureDate;
    private Date returnDate;
    private BigDecimal totalPrice;
    private BigDecimal unitPrice;
    private BigDecimal paidAmount;
    private int maxTravelers;
    private List<String> participantIds;
    private Map<String, Double> paidByClient;
    private boolean manuallyCompleted;
    private TripStatus status;
    private String sourceSuggestionId;
    private Date createdAt;

    /**
     * Default constructor required for reflection / serialization.
     */
    public Trip() {
        this.status = TripStatus.PENDING;
        this.paidAmount = BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
        this.maxTravelers = 1;
        this.cities = new ArrayList<>();
        this.participantIds = new ArrayList<>();
        this.paidByClient = new HashMap<>();
    }

    /**
     * Full constructor.
     */
    public Trip(String id, String agentId, String clientId, String country, String city,
                Date departureDate, Date returnDate, BigDecimal totalPrice, BigDecimal paidAmount,
                TripStatus status, String sourceSuggestionId, Date createdAt) {
        this.id = id;
        this.agentId = agentId;
        this.clientId = clientId;
        this.country = country;
        this.cities = parseCityString(city);
        this.city = !this.cities.isEmpty() ? String.join(", ", this.cities) : city;
        this.departureDate = departureDate != null ? new Date(departureDate.getTime()) : null;
        this.returnDate = returnDate != null ? new Date(returnDate.getTime()) : null;
        this.totalPrice = totalPrice;
        this.unitPrice = totalPrice;
        this.paidAmount = paidAmount;
        this.maxTravelers = 1;
        this.cities = new ArrayList<>();
        this.participantIds = new ArrayList<>();
        if (clientId != null && !clientId.trim().isEmpty()) {
            this.participantIds.add(clientId.trim());
        }
        this.paidByClient = new HashMap<>();
        this.status = status != null ? status : TripStatus.PENDING;
        this.sourceSuggestionId = sourceSuggestionId;
        this.createdAt = createdAt != null ? new Date(createdAt.getTime()) : null;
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

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.cities = parseCityString(city);
        this.city = !this.cities.isEmpty() ? String.join(", ", this.cities) : city;
    }

    public List<String> getCities() {
        return cities != null ? Collections.unmodifiableList(cities) : Collections.emptyList();
    }

    public void setCities(List<String> cities) {
        List<String> normalized = normalizeCityList(cities);
        this.cities = normalized;
        this.city = normalized.isEmpty() ? null : String.join(", ", normalized);
    }

    public List<String> getEffectiveCities() {
        if (cities != null && !cities.isEmpty()) {
            return Collections.unmodifiableList(cities);
        }
        return Collections.unmodifiableList(parseCityString(city));
    }

    public String getPrimaryCity() {
        List<String> effective = getEffectiveCities();
        if (!effective.isEmpty()) {
            return effective.get(0);
        }
        return city != null ? city.trim() : "";
    }

    public static List<String> parseCityString(String rawCity) {
        if (rawCity == null || rawCity.trim().isEmpty()) {
            return new ArrayList<>();
        }
        String[] parts = rawCity.split("[,;•>]+");
        List<String> rawList = new ArrayList<>(parts.length);
        for (String p : parts) {
            rawList.add(p);
        }
        return normalizeCityList(rawList);
    }

    public static List<String> normalizeCityList(List<String> rawCities) {
        List<String> out = new ArrayList<>();
        if (rawCities == null) {
            return out;
        }
        LinkedHashSet<String> seenLower = new LinkedHashSet<>();
        for (String item : rawCities) {
            if (item == null) continue;
            String clean = item.trim();
            if (clean.isEmpty()) continue;
            if (seenLower.add(clean.toLowerCase(Locale.ROOT))) {
                out.add(clean);
            }
        }
        return out;
    }

    public Date getDepartureDate() {
        return departureDate != null ? new Date(departureDate.getTime()) : null;
    }

    public void setDepartureDate(Date departureDate) {
        this.departureDate = departureDate != null ? new Date(departureDate.getTime()) : null;
    }

    public Date getReturnDate() {
        return returnDate != null ? new Date(returnDate.getTime()) : null;
    }

    public void setReturnDate(Date returnDate) {
        this.returnDate = returnDate != null ? new Date(returnDate.getTime()) : null;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(BigDecimal totalPrice) {
        this.totalPrice = totalPrice;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public void setPaidAmount(BigDecimal paidAmount) {
        this.paidAmount = paidAmount;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public int getMaxTravelers() {
        return maxTravelers > 0 ? maxTravelers : Math.max(1, getEffectiveParticipantIds().size());
    }

    public void setMaxTravelers(int maxTravelers) {
        this.maxTravelers = maxTravelers > 0 ? maxTravelers : 1;
    }

    public List<String> getParticipantIds() {
        return participantIds != null ? participantIds : new ArrayList<>();
    }

    public void setParticipantIds(List<String> participantIds) {
        if (participantIds == null) {
            this.participantIds = new ArrayList<>();
            return;
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String pid : participantIds) {
            if (pid != null && !pid.trim().isEmpty()) {
                unique.add(pid.trim());
            }
        }
        this.participantIds = new ArrayList<>(unique);
    }

    public Map<String, Double> getPaidByClient() {
        return paidByClient != null ? paidByClient : new HashMap<>();
    }

    public void setPaidByClient(Map<String, Double> paidByClient) {
        this.paidByClient = paidByClient != null ? new HashMap<>(paidByClient) : new HashMap<>();
    }

    public boolean isManuallyCompleted() {
        return manuallyCompleted;
    }

    public void setManuallyCompleted(boolean manuallyCompleted) {
        this.manuallyCompleted = manuallyCompleted;
    }

    public boolean isTripDone(Date now) {
        return manuallyCompleted
                || status == TripStatus.COMPLETED
                || (returnDate != null && now != null && !returnDate.after(now));
    }

    /**
     * Returns deduplicated participant IDs, falling back to legacy primary clientId when needed.
     */
    public List<String> getEffectiveParticipantIds() {
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        if (participantIds != null) {
            for (String pid : participantIds) {
                if (pid != null && !pid.trim().isEmpty()) {
                    unique.add(pid.trim());
                }
            }
        }
        if (unique.isEmpty() && clientId != null && !clientId.trim().isEmpty()) {
            unique.add(clientId.trim());
        }
        return Collections.unmodifiableList(new ArrayList<>(unique));
    }

    public boolean hasParticipant(String targetClientId) {
        if (targetClientId == null || targetClientId.trim().isEmpty()) {
            return false;
        }
        String trimmed = targetClientId.trim();
        for (String pid : getEffectiveParticipantIds()) {
            if (trimmed.equals(pid)) {
                return true;
            }
        }
        return false;
    }

    public boolean canAddParticipant() {
        return getEffectiveParticipantIds().size() < getMaxTravelers();
    }

    public BigDecimal getEffectiveUnitPrice() {
        if (unitPrice != null && unitPrice.compareTo(BigDecimal.ZERO) > 0) {
            return unitPrice.setScale(3, RoundingMode.HALF_UP);
        }
        if (totalPrice != null && totalPrice.compareTo(BigDecimal.ZERO) > 0) {
            int count = Math.max(1, getEffectiveParticipantIds().size());
            return totalPrice.divide(BigDecimal.valueOf(count), 3, RoundingMode.HALF_UP);
        }
        return BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
    }

    public BigDecimal getClientPaidAmount(String targetClientId) {
        if (targetClientId == null || targetClientId.trim().isEmpty()) {
            return BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
        }
        String trimmed = targetClientId.trim();
        if (paidByClient != null && paidByClient.containsKey(trimmed)) {
            Double val = paidByClient.get(trimmed);
            return BigDecimal.valueOf(val != null ? val : 0.0).setScale(3, RoundingMode.HALF_UP);
        }
        if ((paidByClient == null || paidByClient.isEmpty())
                && trimmed.equals(clientId)
                && getEffectiveParticipantIds().size() <= 1
                && paidAmount != null) {
            return paidAmount.setScale(3, RoundingMode.HALF_UP);
        }
        return BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
    }

    public void recalculateTotalPriceForParticipants() {
        BigDecimal perPerson = getEffectiveUnitPrice();
        if (perPerson.compareTo(BigDecimal.ZERO) > 0) {
            this.unitPrice = perPerson;
            int count = Math.max(1, getEffectiveParticipantIds().size());
            this.totalPrice = perPerson.multiply(BigDecimal.valueOf(count)).setScale(3, RoundingMode.HALF_UP);
        }
    }

    public TripStatus getStatus() {
        return status;
    }

    public void setStatus(TripStatus status) {
        this.status = status;
    }

    public String getSourceSuggestionId() {
        return sourceSuggestionId;
    }

    public void setSourceSuggestionId(String sourceSuggestionId) {
        this.sourceSuggestionId = sourceSuggestionId;
    }

    public Date getCreatedAt() {
        return createdAt != null ? new Date(createdAt.getTime()) : null;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt != null ? new Date(createdAt.getTime()) : null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Trip trip = (Trip) o;
        return Objects.equals(id, trip.id) &&
                Objects.equals(agentId, trip.agentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, agentId);
    }

    @Override
    public String toString() {
        return "Trip{" +
                "id='" + id + '\'' +
                ", agentId='" + agentId + '\'' +
                ", clientId='" + clientId + '\'' +
                ", country='" + country + '\'' +
                ", city='" + city + '\'' +
                ", departureDate=" + departureDate +
                ", returnDate=" + returnDate +
                ", totalPrice=" + totalPrice +
                ", paidAmount=" + paidAmount +
                ", status=" + status +
                ", sourceSuggestionId='" + sourceSuggestionId + '\'' +
                ", createdAt=" + createdAt +
                '}';
    }
}
