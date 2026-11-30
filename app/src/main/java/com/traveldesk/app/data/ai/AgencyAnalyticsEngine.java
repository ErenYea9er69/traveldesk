package com.traveldesk.app.data.ai;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.ui.dashboard.IataCodeHelper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java analytics engine deriving agency-wide destination trends, travel genres,
 * client origin-city travel patterns, and actionable follow-ups directly from live DB models.
 */
public final class AgencyAnalyticsEngine {

    private AgencyAnalyticsEngine() {
    }

    public static final class DestinationInsight {
        private final String country;
        private final String city;
        private final String iataCode;
        private final int bookingCount;
        private final BigDecimal totalRevenue;
        private final BigDecimal averagePrice;
        private final int collectionRatePercent;
        private final List<String> topGenres;

        public DestinationInsight(String country, String city, String iataCode, int bookingCount,
                                  BigDecimal totalRevenue, BigDecimal averagePrice,
                                  int collectionRatePercent, List<String> topGenres) {
            this.country = country;
            this.city = city;
            this.iataCode = iataCode;
            this.bookingCount = bookingCount;
            this.totalRevenue = totalRevenue;
            this.averagePrice = averagePrice;
            this.collectionRatePercent = collectionRatePercent;
            this.topGenres = topGenres != null ? Collections.unmodifiableList(topGenres) : Collections.emptyList();
        }

        public String getCountry() { return country; }
        public String getCity() { return city; }
        public String getIataCode() { return iataCode; }
        public int getBookingCount() { return bookingCount; }
        public BigDecimal getTotalRevenue() { return totalRevenue; }
        public BigDecimal getAveragePrice() { return averagePrice; }
        public int getCollectionRatePercent() { return collectionRatePercent; }
        public List<String> getTopGenres() { return topGenres; }

        public String getDisplayDestination() {
            return (country != null && !country.isEmpty()) ? city + ", " + country : city;
        }
    }

    public static final class GenreInsight {
        private final String genre;
        private final int tripCount;
        private final int clientCount;
        private final BigDecimal totalRevenue;
        private final String topDestination;

        public GenreInsight(String genre, int tripCount, int clientCount,
                            BigDecimal totalRevenue, String topDestination) {
            this.genre = genre;
            this.tripCount = tripCount;
            this.clientCount = clientCount;
            this.totalRevenue = totalRevenue;
            this.topDestination = topDestination;
        }

        public String getGenre() { return genre; }
        public int getTripCount() { return tripCount; }
        public int getClientCount() { return clientCount; }
        public BigDecimal getTotalRevenue() { return totalRevenue; }
        public String getTopDestination() { return topDestination; }
    }

    public static final class ClientRegionInsight {
        private final String originCity;
        private final int clientCount;
        private final int bookedTripCount;
        private final String topGenre;
        private final String topDestination;
        private final BigDecimal averageSpend;

        public ClientRegionInsight(String originCity, int clientCount, int bookedTripCount,
                                   String topGenre, String topDestination, BigDecimal averageSpend) {
            this.originCity = originCity;
            this.clientCount = clientCount;
            this.bookedTripCount = bookedTripCount;
            this.topGenre = topGenre;
            this.topDestination = topDestination;
            this.averageSpend = averageSpend;
        }

        public String getOriginCity() { return originCity; }
        public int getClientCount() { return clientCount; }
        public int getBookedTripCount() { return bookedTripCount; }
        public String getTopGenre() { return topGenre; }
        public String getTopDestination() { return topDestination; }
        public BigDecimal getAverageSpend() { return averageSpend; }
    }

    public enum OpportunityType {
        LATE_PAYMENT,
        BOOKING_MATCH
    }

    public static final class ContactOpportunity {
        private final String clientId;
        private final String clientName;
        private final String clientCity;
        private final String clientPhone;
        private final OpportunityType type;
        private final String headline;
        private final String subtitle;
        private final String recommendedCountry;
        private final String recommendedCity;
        private final BigDecimal recommendedPrice;
        private final String smsDraft;

        public ContactOpportunity(String clientId, String clientName, String clientCity, String clientPhone,
                                  OpportunityType type, String headline, String subtitle,
                                  String recommendedCountry, String recommendedCity,
                                  BigDecimal recommendedPrice, String smsDraft) {
            this.clientId = clientId;
            this.clientName = clientName;
            this.clientCity = clientCity;
            this.clientPhone = clientPhone;
            this.type = type;
            this.headline = headline;
            this.subtitle = subtitle;
            this.recommendedCountry = recommendedCountry;
            this.recommendedCity = recommendedCity;
            this.recommendedPrice = recommendedPrice;
            this.smsDraft = smsDraft;
        }

        public String getClientId() { return clientId; }
        public String getClientName() { return clientName; }
        public String getClientCity() { return clientCity; }
        public String getClientPhone() { return clientPhone; }
        public OpportunityType getType() { return type; }
        public String getHeadline() { return headline; }
        public String getSubtitle() { return subtitle; }
        public String getRecommendedCountry() { return recommendedCountry; }
        public String getRecommendedCity() { return recommendedCity; }
        public BigDecimal getRecommendedPrice() { return recommendedPrice; }
        public String getSmsDraft() { return smsDraft; }
    }

    public static final class WorldEventInsight {
        private final String country;
        private final String city;
        private final String iataCode;
        private final String eventName;
        private final String dateWindow;
        private final String matchingReason;
        private final List<String> matchedGenres;
        private final BigDecimal estimatedPriceTnd;
        private final String seasonHint;

        public WorldEventInsight(String country, String city, String iataCode,
                                 String eventName, String dateWindow, String matchingReason,
                                 List<String> matchedGenres, BigDecimal estimatedPriceTnd,
                                 String seasonHint) {
            this.country = country;
            this.city = city;
            this.iataCode = iataCode;
            this.eventName = eventName;
            this.dateWindow = dateWindow;
            this.matchingReason = matchingReason;
            this.matchedGenres = Collections.unmodifiableList(matchedGenres);
            this.estimatedPriceTnd = estimatedPriceTnd;
            this.seasonHint = seasonHint;
        }

        public String getCountry() { return country; }
        public String getCity() { return city; }
        public String getIataCode() { return iataCode; }
        public String getDisplayDestination() {
            return country != null && !country.isEmpty() ? city + ", " + country : city;
        }
        public String getEventName() { return eventName; }
        public String getDateWindow() { return dateWindow; }
        public String getMatchingReason() { return matchingReason; }
        public List<String> getMatchedGenres() { return matchedGenres; }
        public BigDecimal getEstimatedPriceTnd() { return estimatedPriceTnd; }
        public String getSeasonHint() { return seasonHint; }
    }

    public static final class AgencyInsightsReport {
        private final int totalClients;
        private final int totalTrips;
        private final BigDecimal totalRevenue;
        private final BigDecimal totalOutstanding;
        private final int lateTripsCount;
        private final String executiveSummary;
        private final List<DestinationInsight> topDestinations;
        private final List<GenreInsight> topGenres;
        private final List<ClientRegionInsight> clientRegions;
        private final List<ContactOpportunity> opportunities;
        private final List<WorldEventInsight> worldEvents;
        private final long generatedAtMillis;

        public AgencyInsightsReport(int totalClients, int totalTrips, BigDecimal totalRevenue,
                                    BigDecimal totalOutstanding, int lateTripsCount, String executiveSummary,
                                    List<DestinationInsight> topDestinations, List<GenreInsight> topGenres,
                                    List<ClientRegionInsight> clientRegions, List<ContactOpportunity> opportunities) {
            this(totalClients, totalTrips, totalRevenue, totalOutstanding, lateTripsCount, executiveSummary,
                    topDestinations, topGenres, clientRegions, opportunities,
                    Collections.emptyList(), System.currentTimeMillis());
        }

        public AgencyInsightsReport(int totalClients, int totalTrips, BigDecimal totalRevenue,
                                    BigDecimal totalOutstanding, int lateTripsCount, String executiveSummary,
                                    List<DestinationInsight> topDestinations, List<GenreInsight> topGenres,
                                    List<ClientRegionInsight> clientRegions, List<ContactOpportunity> opportunities,
                                    List<WorldEventInsight> worldEvents, long generatedAtMillis) {
            this.totalClients = totalClients;
            this.totalTrips = totalTrips;
            this.totalRevenue = totalRevenue;
            this.totalOutstanding = totalOutstanding;
            this.lateTripsCount = lateTripsCount;
            this.executiveSummary = executiveSummary;
            this.topDestinations = Collections.unmodifiableList(topDestinations);
            this.topGenres = Collections.unmodifiableList(topGenres);
            this.clientRegions = Collections.unmodifiableList(clientRegions);
            this.opportunities = Collections.unmodifiableList(opportunities);
            this.worldEvents = Collections.unmodifiableList(worldEvents);
            this.generatedAtMillis = generatedAtMillis;
        }

        public int getTotalClients() { return totalClients; }
        public int getTotalTrips() { return totalTrips; }
        public BigDecimal getTotalRevenue() { return totalRevenue; }
        public BigDecimal getTotalOutstanding() { return totalOutstanding; }
        public int getLateTripsCount() { return lateTripsCount; }
        public String getExecutiveSummary() { return executiveSummary; }
        public List<DestinationInsight> getTopDestinations() { return topDestinations; }
        public List<GenreInsight> getTopGenres() { return topGenres; }
        public List<ClientRegionInsight> getClientRegions() { return clientRegions; }
        public List<ContactOpportunity> getOpportunities() { return opportunities; }
        public List<WorldEventInsight> getWorldEvents() { return worldEvents; }
        public long getGeneratedAtMillis() { return generatedAtMillis; }
    }

    private static class DestAccumulator {
        String country = "";
        String city = "";
        int count = 0;
        BigDecimal totalValue = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        final Map<String, Integer> genreCounts = new HashMap<>();
    }

    private static class GenreAccumulator {
        final String genre;
        int tripCount = 0;
        int clientCount = 0;
        BigDecimal revenue = BigDecimal.ZERO;
        final Map<String, Integer> destinationCounts = new HashMap<>();

        GenreAccumulator(String genre) {
            this.genre = genre;
        }
    }

    private static class RegionAccumulator {
        final String cityName;
        int clientCount = 0;
        int tripCount = 0;
        BigDecimal totalSpend = BigDecimal.ZERO;
        final Map<String, Integer> genreCounts = new HashMap<>();
        final Map<String, Integer> destCounts = new HashMap<>();

        RegionAccumulator(String cityName) {
            this.cityName = cityName;
        }
    }

    @NonNull
    public static AgencyInsightsReport analyze(@Nullable List<Client> clientsInput,
                                               @Nullable List<Trip> tripsInput,
                                               @Nullable Date referenceDate) {
        List<Client> clients = clientsInput != null ? clientsInput : Collections.emptyList();
        List<Trip> trips = tripsInput != null ? tripsInput : Collections.emptyList();
        Date now = referenceDate != null ? referenceDate : new Date();

        Map<String, Client> clientById = new HashMap<>();
        Map<String, List<Trip>> tripsByClient = new HashMap<>();
        Map<String, RegionAccumulator> regionMap = new LinkedHashMap<>();
        Map<String, GenreAccumulator> genreMap = new LinkedHashMap<>();

        for (Client c : clients) {
            if (c == null) continue;
            if (c.getId() != null) {
                clientById.put(c.getId(), c);
            }
            String regionKey = normalizeCityKey(c.getCity());
            String displayCity = hasText(c.getCity()) ? capitalizeWords(c.getCity().trim()) : "Unspecified city";
            RegionAccumulator reg = regionMap.computeIfAbsent(regionKey, k -> new RegionAccumulator(displayCity));
            reg.clientCount++;

            if (c.getTastes() != null) {
                for (String taste : c.getTastes()) {
                    if (!hasText(taste)) continue;
                    String g = taste.trim().toLowerCase(Locale.ROOT);
                    reg.genreCounts.merge(g, 1, Integer::sum);
                    genreMap.computeIfAbsent(g, GenreAccumulator::new).clientCount++;
                }
            }
        }

        Map<String, DestAccumulator> destMap = new LinkedHashMap<>();
        BigDecimal totalRevenue = BigDecimal.ZERO;
        BigDecimal totalOutstanding = BigDecimal.ZERO;
        int lateTripsCount = 0;
        List<ContactOpportunity> lateOpportunities = new ArrayList<>();

        for (Trip t : trips) {
            if (t == null) continue;
            BigDecimal price = t.getTotalPrice() != null ? t.getTotalPrice() : BigDecimal.ZERO;
            BigDecimal paid = t.getPaidAmount() != null ? t.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal remaining = TripCalculator.calculateRemainingBalance(price, paid);

            totalRevenue = totalRevenue.add(paid);
            totalOutstanding = totalOutstanding.add(remaining);

            String city = hasText(t.getCity()) ? capitalizeWords(t.getCity().trim()) : "Unknown";
            String country = hasText(t.getCountry()) ? capitalizeWords(t.getCountry().trim()) : "";
            String destKey = (city + "|" + country).toLowerCase(Locale.ROOT);
            String destDisplay = !country.isEmpty() ? city + ", " + country : city;

            DestAccumulator dAcc = destMap.computeIfAbsent(destKey, k -> {
                DestAccumulator d = new DestAccumulator();
                d.city = city;
                d.country = country;
                return d;
            });
            dAcc.count++;
            dAcc.totalValue = dAcc.totalValue.add(price);
            dAcc.totalPaid = dAcc.totalPaid.add(paid);

            List<String> participantIds = t.getEffectiveParticipantIds();
            BigDecimal perTravelerShare = t.getEffectiveUnitPrice();
            for (String pid : participantIds) {
                tripsByClient.computeIfAbsent(pid, k -> new ArrayList<>()).add(t);
                Client participant = clientById.get(pid);
                if (participant == null) continue;

                String regKey = normalizeCityKey(participant.getCity());
                RegionAccumulator reg = regionMap.get(regKey);
                if (reg != null) {
                    reg.tripCount++;
                    reg.totalSpend = reg.totalSpend.add(perTravelerShare);
                    reg.destCounts.merge(destDisplay, 1, Integer::sum);
                }

                if (participant.getTastes() != null) {
                    for (String taste : participant.getTastes()) {
                        if (!hasText(taste)) continue;
                        String g = taste.trim().toLowerCase(Locale.ROOT);
                        dAcc.genreCounts.merge(g, 1, Integer::sum);
                        GenreAccumulator gAcc = genreMap.computeIfAbsent(g, GenreAccumulator::new);
                        gAcc.tripCount++;
                        gAcc.revenue = gAcc.revenue.add(perTravelerShare);
                        gAcc.destinationCounts.merge(destDisplay, 1, Integer::sum);
                    }
                }
            }

            Client owner = t.getClientId() != null ? clientById.get(t.getClientId()) : null;

            if (TripCalculator.isTripLate(t.getDepartureDate(), remaining, now)) {
                lateTripsCount++;
                String ownerName = owner != null && hasText(owner.getFullName()) ? owner.getFullName().trim() : "Client";
                String ownerCity = owner != null && hasText(owner.getCity()) ? owner.getCity().trim() : "";
                String ownerPhone = owner != null && hasText(owner.getPhone()) ? owner.getPhone().trim() : "";
                String remStr = formatWholeTnd(remaining);
                String sms = "Hello " + ownerName + ", quick reminder from TravelDesk: your remaining balance for "
                        + destDisplay + " is " + remStr + " TND. Please reach out to confirm payment before departure.";
                lateOpportunities.add(new ContactOpportunity(
                        owner != null ? owner.getId() : t.getClientId(),
                        ownerName,
                        ownerCity,
                        ownerPhone,
                        OpportunityType.LATE_PAYMENT,
                        ownerName + " · " + remStr + " TND due",
                        "Overdue departure to " + destDisplay,
                        country,
                        city,
                        remaining,
                        sms
                ));
            }
        }

        List<DestinationInsight> topDestinations = buildDestinationInsights(destMap);
        List<GenreInsight> topGenres = buildGenreInsights(genreMap);
        List<ClientRegionInsight> clientRegions = buildRegionInsights(regionMap, topDestinations);

        List<ContactOpportunity> opportunities = new ArrayList<>(lateOpportunities);
        addMatchOpportunities(clients, tripsByClient, topDestinations, topGenres, opportunities);

        List<WorldEventInsight> worldEvents = buildMatchingWorldEvents(now, clients, trips);

        String executiveSummary = buildExecutiveSummary(
                clients.size(), trips.size(), totalRevenue, lateTripsCount,
                topDestinations, topGenres, clientRegions, worldEvents);

        return new AgencyInsightsReport(
                clients.size(),
                trips.size(),
                totalRevenue,
                totalOutstanding,
                lateTripsCount,
                executiveSummary,
                topDestinations,
                topGenres,
                clientRegions,
                opportunities,
                worldEvents,
                now.getTime()
        );
    }

    @NonNull
    public static String answerQuestion(@NonNull AgencyInsightsReport report, @Nullable String rawQuestion) {
        String q = rawQuestion != null ? rawQuestion.trim().toLowerCase(Locale.ROOT) : "";

        if (q.contains("world") || q.contains("event") || q.contains("season")
                || q.contains("date") || q.contains("festival") || q.contains("upcoming")
                || q.contains("spain") || q.contains("turkey") || q.contains("suggest")) {
            if (report.getWorldEvents().isEmpty()) {
                return "No current seasonal world events match your database preferences yet. Add client travel genres (like Culture, Beach, Shopping, or Adventure) to unlock date-matched world picks.";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(3, report.getWorldEvents().size()); i++) {
                WorldEventInsight ev = report.getWorldEvents().get(i);
                sb.append("• [").append(ev.getDateWindow()).append("] ")
                        .append(ev.getDisplayDestination()).append(" — ")
                        .append(ev.getEventName()).append(" (~")
                        .append(formatWholeTnd(ev.getEstimatedPriceTnd())).append(" TND). ")
                        .append(ev.getMatchingReason()).append("\n");
            }
            return sb.toString().trim();
        }

        if (q.contains("city") || q.contains("cities") || q.contains("region") || q.contains("where") || q.contains("client")) {
            if (report.getClientRegions().isEmpty()) {
                return "No client cities recorded yet. Add client home cities to see regional travel patterns.";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(3, report.getClientRegions().size()); i++) {
                ClientRegionInsight r = report.getClientRegions().get(i);
                sb.append("• ").append(r.getOriginCity()).append(" (").append(r.getClientCount())
                        .append(r.getClientCount() == 1 ? " client): " : " clients): ")
                        .append("top genre ").append(capitalizeWords(r.getTopGenre()))
                        .append(", books ").append(r.getTopDestination()).append("\n");
            }
            return sb.toString().trim();
        }

        if (q.contains("late") || q.contains("owe") || q.contains("contact") || q.contains("follow") || q.contains("alert")) {
            if (report.getOpportunities().isEmpty()) {
                return "All accounts look healthy — no urgent overdue balances right now.";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(3, report.getOpportunities().size()); i++) {
                ContactOpportunity op = report.getOpportunities().get(i);
                sb.append("• ").append(op.getHeadline()).append(" — ").append(op.getSubtitle()).append("\n");
            }
            return sb.toString().trim();
        }

        if (q.contains("best") || q.contains("top") || q.contains("place") || q.contains("genre") || q.contains("destination") || q.isEmpty()) {
            String topDest = report.getTopDestinations().isEmpty()
                    ? "No trips booked yet"
                    : report.getTopDestinations().get(0).getDisplayDestination()
                    + " (" + formatWholeTnd(report.getTopDestinations().get(0).getTotalRevenue()) + " TND total)";
            String topGenre = report.getTopGenres().isEmpty()
                    ? "Mixed preferences"
                    : capitalizeWords(report.getTopGenres().get(0).getGenre())
                    + " (" + report.getTopGenres().get(0).getClientCount() + " clients)";
            return "Best destination: " + topDest + ".\nTop travel genre: " + topGenre + ".";
        }

        return report.getExecutiveSummary();
    }

    private static List<DestinationInsight> buildDestinationInsights(Map<String, DestAccumulator> destMap) {
        List<DestinationInsight> list = new ArrayList<>();
        for (DestAccumulator d : destMap.values()) {
            BigDecimal avg = d.count > 0
                    ? d.totalValue.divide(BigDecimal.valueOf(d.count), 0, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            int collectionRate = d.totalValue.compareTo(BigDecimal.ZERO) > 0
                    ? d.totalPaid.multiply(BigDecimal.valueOf(100))
                    .divide(d.totalValue, 0, RoundingMode.HALF_UP).intValue()
                    : 0;
            List<String> parsedCities = Trip.parseCityString(d.city);
            String primaryCity = parsedCities.isEmpty() ? d.city : parsedCities.get(0);
            list.add(new DestinationInsight(
                    d.country,
                    d.city,
                    IataCodeHelper.getIataCode(primaryCity),
                    d.count,
                    d.totalValue,
                    avg,
                    Math.min(100, Math.max(0, collectionRate)),
                    topKeys(d.genreCounts, 3)
            ));
        }
        list.sort((a, b) -> {
            int cmp = b.getTotalRevenue().compareTo(a.getTotalRevenue());
            return cmp != 0 ? cmp : Integer.compare(b.getBookingCount(), a.getBookingCount());
        });
        return list;
    }

    private static List<GenreInsight> buildGenreInsights(Map<String, GenreAccumulator> genreMap) {
        List<GenreInsight> list = new ArrayList<>();
        for (GenreAccumulator g : genreMap.values()) {
            List<String> topDests = topKeys(g.destinationCounts, 1);
            String topDest = topDests.isEmpty() ? "Open opportunity" : topDests.get(0);
            list.add(new GenreInsight(
                    capitalizeWords(g.genre),
                    g.tripCount,
                    g.clientCount,
                    g.revenue,
                    topDest
            ));
        }
        list.sort((a, b) -> {
            int cmp = b.getTotalRevenue().compareTo(a.getTotalRevenue());
            if (cmp != 0) return cmp;
            cmp = Integer.compare(b.getTripCount(), a.getTripCount());
            return cmp != 0 ? cmp : Integer.compare(b.getClientCount(), a.getClientCount());
        });
        return list;
    }

    private static List<ClientRegionInsight> buildRegionInsights(Map<String, RegionAccumulator> regionMap,
                                                                   List<DestinationInsight> globalTopDests) {
        String globalFallbackDest = globalTopDests.isEmpty()
                ? "No trips yet"
                : globalTopDests.get(0).getDisplayDestination();
        List<ClientRegionInsight> list = new ArrayList<>();
        for (RegionAccumulator r : regionMap.values()) {
            List<String> topGenres = topKeys(r.genreCounts, 1);
            List<String> topDests = topKeys(r.destCounts, 1);
            BigDecimal avgSpend = r.tripCount > 0
                    ? r.totalSpend.divide(BigDecimal.valueOf(r.tripCount), 0, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            list.add(new ClientRegionInsight(
                    r.cityName,
                    r.clientCount,
                    r.tripCount,
                    topGenres.isEmpty() ? "General" : capitalizeWords(topGenres.get(0)),
                    topDests.isEmpty() ? globalFallbackDest : topDests.get(0),
                    avgSpend
            ));
        }
        list.sort((a, b) -> {
            boolean aUnspecified = "Unspecified city".equals(a.getOriginCity());
            boolean bUnspecified = "Unspecified city".equals(b.getOriginCity());
            if (aUnspecified != bUnspecified) {
                return aUnspecified ? 1 : -1;
            }
            int cmp = Integer.compare(b.getBookedTripCount(), a.getBookedTripCount());
            return cmp != 0 ? cmp : Integer.compare(b.getClientCount(), a.getClientCount());
        });
        return list;
    }

    private static void addMatchOpportunities(List<Client> clients,
                                              Map<String, List<Trip>> tripsByClient,
                                              List<DestinationInsight> topDestinations,
                                              List<GenreInsight> topGenres,
                                              List<ContactOpportunity> out) {
        String fallbackCountry = topDestinations.isEmpty() ? "Turkey" : topDestinations.get(0).getCountry();
        String fallbackCity = topDestinations.isEmpty() ? "Istanbul" : topDestinations.get(0).getCity();
        BigDecimal fallbackPrice = topDestinations.isEmpty()
                ? new BigDecimal("3000")
                : topDestinations.get(0).getAveragePrice();

        for (Client c : clients) {
            if (c == null || c.getId() == null) continue;
            List<Trip> clientTrips = tripsByClient.getOrDefault(c.getId(), Collections.emptyList());
            if (!clientTrips.isEmpty()) continue;

            DestinationInsight matchedDest = findBestDestinationForClient(c, topDestinations);
            String recCountry = matchedDest != null ? matchedDest.getCountry() : fallbackCountry;
            String recCity = matchedDest != null ? matchedDest.getCity() : fallbackCity;
            BigDecimal recPrice = matchedDest != null ? matchedDest.getAveragePrice() : fallbackPrice;

            String tasteHint = (c.getTastes() != null && !c.getTastes().isEmpty())
                    ? capitalizeWords(c.getTastes().get(0)) + " lover"
                    : (!topGenres.isEmpty() ? topGenres.get(0).getGenre() + " trend" : "New client");
            String name = hasText(c.getFullName()) ? c.getFullName().trim() : "Client";
            String city = hasText(c.getCity()) ? capitalizeWords(c.getCity().trim()) : "";
            String sms = "Hello " + name + ", we have a great " + recCity + " travel package around "
                    + formatWholeTnd(recPrice) + " TND that matches your preferences. Let us know if you'd like details!";

            out.add(new ContactOpportunity(
                    c.getId(),
                    name,
                    city,
                    c.getPhone() != null ? c.getPhone().trim() : "",
                    OpportunityType.BOOKING_MATCH,
                    name + (city.isEmpty() ? "" : " · " + city),
                    tasteHint + " · No trips yet · Suggest " + recCity,
                    recCountry,
                    recCity,
                    recPrice,
                    sms
            ));
        }
    }

    @Nullable
    private static DestinationInsight findBestDestinationForClient(Client client, List<DestinationInsight> destinations) {
        if (destinations.isEmpty()) return null;
        if (client.getTastes() == null || client.getTastes().isEmpty()) return destinations.get(0);
        for (DestinationInsight d : destinations) {
            for (String clientTaste : client.getTastes()) {
                for (String destGenre : d.getTopGenres()) {
                    if (clientTaste != null && clientTaste.trim().equalsIgnoreCase(destGenre)) {
                        return d;
                    }
                }
            }
        }
        return destinations.get(0);
    }

    private static String buildExecutiveSummary(int clientsCount, int tripsCount, BigDecimal totalRevenue,
                                                int lateCount, List<DestinationInsight> topDestinations,
                                                List<GenreInsight> topGenres, List<ClientRegionInsight> regions,
                                                List<WorldEventInsight> worldEvents) {
        if (clientsCount == 0 && tripsCount == 0) {
            return "Add your first clients and trips to unlock live destination rankings, seasonal world events matched to client tastes, and payment follow-ups.";
        }
        StringBuilder sb = new StringBuilder();
        if (!topDestinations.isEmpty()) {
            DestinationInsight top = topDestinations.get(0);
            sb.append(top.getDisplayDestination())
                    .append(" leads with ").append(formatWholeTnd(top.getTotalRevenue())).append(" TND across ")
                    .append(top.getBookingCount()).append(top.getBookingCount() == 1 ? " trip" : " trips");
            if (!top.getTopGenres().isEmpty()) {
                sb.append(" (").append(capitalizeWords(top.getTopGenres().get(0))).append(")");
            }
            sb.append(". ");
        } else if (!topGenres.isEmpty()) {
            sb.append("Top interest across clients is ").append(topGenres.get(0).getGenre()).append(". ");
        }

        if (!regions.isEmpty()) {
            ClientRegionInsight topRegion = regions.get(0);
            sb.append("Most clients are in ").append(topRegion.getOriginCity())
                    .append(" (").append(topRegion.getClientCount()).append("), favoring ")
                    .append(topRegion.getTopGenre()).append(". ");
        }

        if (!worldEvents.isEmpty()) {
            WorldEventInsight topEvent = worldEvents.get(0);
            sb.append("Seasonal fit now: ").append(topEvent.getDisplayDestination())
                    .append(" (").append(topEvent.getEventName()).append("). ");
        }

        if (lateCount > 0) {
            sb.append(lateCount).append(lateCount == 1 ? " trip needs urgent payment follow-up." : " trips need urgent payment follow-up.");
        } else {
            sb.append("Collected revenue stands at ").append(formatWholeTnd(totalRevenue)).append(" TND.");
        }
        return sb.toString().trim();
    }

    private static final class WorldEventSpec {
        final String country;
        final String city;
        final String eventName;
        final String dateWindow;
        final int startMonth;
        final int endMonth;
        final List<String> genres;
        final BigDecimal estimatedPriceTnd;
        final String seasonHint;

        WorldEventSpec(String country, String city, String eventName, String dateWindow,
                       int startMonth, int endMonth, List<String> genres,
                       int estimatedPriceTnd, String seasonHint) {
            this.country = country;
            this.city = city;
            this.eventName = eventName;
            this.dateWindow = dateWindow;
            this.startMonth = startMonth;
            this.endMonth = endMonth;
            this.genres = genres;
            this.estimatedPriceTnd = BigDecimal.valueOf(estimatedPriceTnd);
            this.seasonHint = seasonHint;
        }

        boolean matchesMonth(int monthOneBased) {
            if (startMonth <= endMonth) {
                return monthOneBased >= startMonth && monthOneBased <= endMonth;
            }
            return monthOneBased >= startMonth || monthOneBased <= endMonth;
        }
    }

    private static final List<WorldEventSpec> WORLD_EVENT_CATALOG = Arrays.asList(
            new WorldEventSpec(
                    "Spain", "Barcelona",
                    "Fira de Santa Llúcia & Winter Gaudí Season",
                    "Nov – Feb", 11, 2,
                    Arrays.asList("culture", "shopping", "city", "architecture"),
                    3400, "Festive Old Town markets, mild winters & Gaudí architecture"
            ),
            new WorldEventSpec(
                    "Spain", "Seville",
                    "Andalusia Mild Winter & Alhambra Heritage Trail",
                    "Nov – Apr", 11, 4,
                    Arrays.asList("culture", "adventure", "nature"),
                    3300, "18–21°C Sierra & Moorish landmarks without summer crowds"
            ),
            new WorldEventSpec(
                    "Spain", "Barcelona",
                    "Costa Brava & Mediterranean Beach Season",
                    "May – Oct", 5, 10,
                    Arrays.asList("beach", "culture", "shopping", "relaxation"),
                    3700, "Warm beaches paired with Sagrada Família city breaks"
            ),
            new WorldEventSpec(
                    "Turkey", "Istanbul",
                    "Winter Bosphorus & Grand Bazaar Shopping Season",
                    "Nov – Feb", 11, 2,
                    Arrays.asList("culture", "shopping", "city", "food"),
                    3100, "Seasonal bazaar sales, Hammam stays & Bosphorus cruises"
            ),
            new WorldEventSpec(
                    "Turkey", "Istanbul",
                    "Istanbul Tulip Festival",
                    "Apr – May", 4, 5,
                    Arrays.asList("culture", "nature", "shopping"),
                    3200, "Millions of blooms across Emirgan Park & Sultanahmet"
            ),
            new WorldEventSpec(
                    "Turkey", "Antalya",
                    "Turkish Riviera Coastal Season",
                    "May – Oct", 5, 10,
                    Arrays.asList("beach", "relaxation", "nature", "adventure"),
                    3200, "Sunny Mediterranean coves, family resorts & canyon hikes"
            ),
            new WorldEventSpec(
                    "UAE", "Dubai",
                    "Dubai Shopping Festival & Global Village",
                    "Nov – Mar", 11, 3,
                    Arrays.asList("shopping", "adventure", "beach", "culture"),
                    4200, "24°C desert dunes, coastal beaches & festival fireworks"
            ),
            new WorldEventSpec(
                    "Egypt", "Sharm El Sheikh",
                    "Red Sea Winter Sun & Reef Escapes",
                    "Oct – Apr", 10, 4,
                    Arrays.asList("beach", "relaxation", "adventure", "nature"),
                    2700, "Warm turquoise waters, coral reefs & desert excursions"
            ),
            new WorldEventSpec(
                    "Morocco", "Marrakech",
                    "Atlas Adventure & Medina Cultural Season",
                    "Oct – Apr", 10, 4,
                    Arrays.asList("adventure", "culture", "nature", "shopping"),
                    2500, "Crisp Atlas mountain trails, artisanal souks & riads"
            ),
            new WorldEventSpec(
                    "Italy", "Rome",
                    "Piazza Navona Markets & Winter Museum Season",
                    "Nov – Feb", 11, 2,
                    Arrays.asList("culture", "shopping", "city"),
                    2900, "Short Colosseum queues, winter sales & historic piazzas"
            ),
            new WorldEventSpec(
                    "Greece", "Athens",
                    "Aegean Islands & Santorini Summer",
                    "May – Oct", 5, 10,
                    Arrays.asList("beach", "relaxation", "nature", "culture"),
                    3300, "Mediterranean ferries, sunset cliffs & coastal stays"
            ),
            new WorldEventSpec(
                    "France", "Paris",
                    "Paris Holiday Lights & Winter Sales",
                    "Nov – Jan", 11, 1,
                    Arrays.asList("shopping", "culture", "city"),
                    3600, "Winter Galeries sales & illuminated riverside landmarks"
            )
    );

    private static List<WorldEventInsight> buildMatchingWorldEvents(Date now,
                                                                      List<Client> clients,
                                                                      List<Trip> trips) {
        if (clients.isEmpty()) {
            return Collections.emptyList();
        }

        Map<String, Integer> dbGenreFrequency = new HashMap<>();
        for (Client c : clients) {
            if (c == null || c.getTastes() == null) continue;
            for (String taste : c.getTastes()) {
                if (!hasText(taste)) continue;
                dbGenreFrequency.merge(taste.trim().toLowerCase(Locale.ROOT), 1, Integer::sum);
            }
        }
        if (dbGenreFrequency.isEmpty()) {
            return Collections.emptyList();
        }

        BigDecimal avgUnitSpend = BigDecimal.ZERO;
        int spendCount = 0;
        for (Trip t : trips) {
            if (t == null) continue;
            BigDecimal share = t.getEffectiveUnitPrice();
            if (share.compareTo(BigDecimal.ZERO) > 0) {
                avgUnitSpend = avgUnitSpend.add(share);
                spendCount++;
            }
        }
        if (spendCount > 0) {
            avgUnitSpend = avgUnitSpend.divide(BigDecimal.valueOf(spendCount), 0, RoundingMode.HALF_UP);
        }

        Calendar cal = Calendar.getInstance();
        cal.setTime(now);
        int currentMonth = cal.get(Calendar.MONTH) + 1;
        int nextMonth = currentMonth == 12 ? 1 : currentMonth + 1;

        final class ScoredEvent {
            final WorldEventInsight insight;
            final int score;

            ScoredEvent(WorldEventInsight insight, int score) {
                this.insight = insight;
                this.score = score;
            }
        }

        List<ScoredEvent> candidates = new ArrayList<>();

        for (WorldEventSpec spec : WORLD_EVENT_CATALOG) {
            boolean activeNow = spec.matchesMonth(currentMonth);
            boolean activeSoon = spec.matchesMonth(nextMonth);
            if (!activeNow && !activeSoon) continue;

            List<String> matchedGenres = new ArrayList<>();
            int genreScore = 0;
            for (String g : spec.genres) {
                Integer freq = dbGenreFrequency.get(g);
                if (freq != null && freq > 0) {
                    matchedGenres.add(capitalizeWords(g));
                    genreScore += freq * 10;
                }
            }
            if (matchedGenres.isEmpty()) {
                continue;
            }

            List<String> matchedClients = new ArrayList<>();
            for (Client c : clients) {
                if (c == null || c.getTastes() == null) continue;
                boolean overlaps = false;
                for (String taste : c.getTastes()) {
                    if (hasText(taste) && spec.genres.contains(taste.trim().toLowerCase(Locale.ROOT))) {
                        overlaps = true;
                        break;
                    }
                }
                if (overlaps && hasText(c.getFullName())) {
                    String[] nameParts = c.getFullName().trim().split("\\s+");
                    matchedClients.add(capitalizeWords(nameParts[0]));
                }
            }

            int score = genreScore + (matchedClients.size() * 12) + (activeNow ? 20 : 8);
            String budgetNote = "";
            if (avgUnitSpend.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal diff = spec.estimatedPriceTnd.subtract(avgUnitSpend).abs();
                BigDecimal ratio = diff.divide(avgUnitSpend, 2, RoundingMode.HALF_UP);
                if (ratio.compareTo(new BigDecimal("0.45")) <= 0) {
                    score += 12;
                    budgetNote = " · Fits " + formatWholeTnd(avgUnitSpend) + " TND avg budget";
                }
            }

            String clientNamesStr;
            if (matchedClients.isEmpty()) {
                clientNamesStr = "DB taste match";
            } else if (matchedClients.size() <= 2) {
                clientNamesStr = matchedClients.size() + (matchedClients.size() == 1 ? " client: " : " clients: ")
                        + String.join(", ", matchedClients);
            } else {
                clientNamesStr = matchedClients.size() + " clients: "
                        + matchedClients.get(0) + ", " + matchedClients.get(1)
                        + " +" + (matchedClients.size() - 2);
            }

            String matchingReason = "Matches " + String.join(" & ", matchedGenres.subList(0, Math.min(2, matchedGenres.size())))
                    + " (" + clientNamesStr + ")" + budgetNote;

            WorldEventInsight insight = new WorldEventInsight(
                    capitalizeWords(spec.country),
                    capitalizeWords(spec.city),
                    IataCodeHelper.getIataCode(spec.city),
                    spec.eventName,
                    spec.dateWindow,
                    matchingReason,
                    matchedGenres,
                    spec.estimatedPriceTnd,
                    spec.seasonHint
            );
            candidates.add(new ScoredEvent(insight, score));
        }

        candidates.sort((a, b) -> Integer.compare(b.score, a.score));
        List<WorldEventInsight> out = new ArrayList<>();
        Set<String> seenCountries = new HashSet<>();
        for (ScoredEvent candidate : candidates) {
            String countryKey = candidate.insight.getCountry().toLowerCase(Locale.ROOT);
            if (!seenCountries.add(countryKey)) continue;
            out.add(candidate.insight);
            if (out.size() >= 4) break;
        }
        return out;
    }

    private static List<String> topKeys(Map<String, Integer> counts, int limit) {
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(counts.entrySet());
        entries.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        List<String> result = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, entries.size()); i++) {
            result.add(entries.get(i).getKey());
        }
        return result;
    }

    private static String normalizeCityKey(@Nullable String city) {
        return hasText(city) ? city.trim().toLowerCase(Locale.ROOT) : "__unspecified__";
    }

    private static boolean hasText(@Nullable String s) {
        return s != null && !s.trim().isEmpty();
    }

    public static String capitalizeWords(@Nullable String text) {
        if (!hasText(text)) return "";
        String[] parts = text.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(" ");
            String lower = p.toLowerCase(Locale.ROOT);
            if ("uae".equals(lower) || "usa".equals(lower) || "uk".equals(lower)
                    || (p.length() <= 4 && isAllUpperLetters(p))) {
                sb.append(p.toUpperCase(Locale.ROOT));
            } else {
                sb.append(p.substring(0, 1).toUpperCase(Locale.ROOT));
                if (p.length() > 1) sb.append(lower.substring(1));
            }
        }
        return sb.toString();
    }

    private static boolean isAllUpperLetters(@NonNull String token) {
        for (int i = 0; i < token.length(); i++) {
            char ch = token.charAt(i);
            if (!Character.isLetter(ch) || !Character.isUpperCase(ch)) {
                return false;
            }
        }
        return true;
    }

    public static String formatWholeTnd(@Nullable BigDecimal amount) {
        if (amount == null) return "0";
        return String.format(Locale.US, "%,d", amount.setScale(0, RoundingMode.HALF_UP).longValue());
    }
}
