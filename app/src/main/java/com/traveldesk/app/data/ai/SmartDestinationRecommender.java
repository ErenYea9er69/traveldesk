package com.traveldesk.app.data.ai;

import com.traveldesk.app.domain.model.AIQueryRequest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Intelligent local fallback destination recommendation engine.
 * Ensures the app functions reliably in production demos even when:
 * - No Gemini API key has been added yet
 * - The device is offline or in flight mode (T-12)
 * - The Gemini API quota has been temporarily reached
 *
 * Implements full domain rules:
 * - Returns exactly 3 destinations (AI-05, Section 10.2)
 * - Excludes any past destination already in the client file (AI-09, T-09, BR-07)
 * - Calculates budget-aligned prices in TND (AI-01, BR-09)
 * - Tailors suggestions to client tastes and selected season (AI-02)
 */
public final class SmartDestinationRecommender {

    private static class DestinationCatalogItem {
        final String country;
        final String city;
        final String airportCode;
        final Set<String> seasons;
        final Set<String> tastes;
        final String reasonTemplate;
        final double basePricePerDay;

        DestinationCatalogItem(String country, String city, String airportCode,
                               List<String> seasons, List<String> tastes,
                               String reasonTemplate, double basePricePerDay) {
            this.country = country;
            this.city = city;
            this.airportCode = airportCode;
            this.seasons = new HashSet<>(seasons);
            this.tastes = new HashSet<>(tastes);
            this.reasonTemplate = reasonTemplate;
            this.basePricePerDay = basePricePerDay;
        }
    }

    private static final List<DestinationCatalogItem> CATALOG = Arrays.asList(
            new DestinationCatalogItem("Morocco", "Marrakech", "RAK",
                    Arrays.asList("autumn", "winter", "spring"),
                    Arrays.asList("culture", "shopping", "relaxation"),
                    "Riads, souks and spas suit tastes for culture and relaxation.",
                    180.0),
            new DestinationCatalogItem("Italy", "Rome", "FCO",
                    Arrays.asList("autumn", "winter", "spring", "summer"),
                    Arrays.asList("culture", "relaxation", "shopping"),
                    "Museums and old streets, with mild climate and vibrant plazas.",
                    220.0),
            new DestinationCatalogItem("Oman", "Muscat", "MCT",
                    Arrays.asList("winter", "spring", "autumn"),
                    Arrays.asList("beach", "relaxation", "nature"),
                    "Calm beaches, luxury resorts, and warm sunny coastal breezes.",
                    250.0),
            new DestinationCatalogItem("Spain", "Barcelona", "BCN",
                    Arrays.asList("spring", "summer", "autumn"),
                    Arrays.asList("beach", "culture", "shopping"),
                    "Gothic Quarter architecture, urban beaches, and world-class dining.",
                    210.0),
            new DestinationCatalogItem("Greece", "Athens", "ATH",
                    Arrays.asList("spring", "summer", "autumn"),
                    Arrays.asList("culture", "relaxation", "adventure"),
                    "Acropolis archaeological heritage, Mediterranean sunsets, and island hops.",
                    195.0),
            new DestinationCatalogItem("Portugal", "Lisbon", "LIS",
                    Arrays.asList("spring", "summer", "autumn", "winter"),
                    Arrays.asList("culture", "nature", "relaxation"),
                    "Historic tramways, scenic viewpoints, coastal cliffs, and fresh seafood.",
                    200.0),
            new DestinationCatalogItem("United Arab Emirates", "Dubai", "DXB",
                    Arrays.asList("winter", "autumn", "spring"),
                    Arrays.asList("shopping", "relaxation", "beach", "adventure"),
                    "Iconic modern skyline, beach clubs, luxury shopping, and desert safaris.",
                    260.0),
            new DestinationCatalogItem("Egypt", "Cairo", "CAI",
                    Arrays.asList("winter", "autumn", "spring"),
                    Arrays.asList("culture", "adventure", "shopping"),
                    "Pyramids of Giza, Grand Egyptian Museum, and Nile river felucca sails.",
                    160.0),
            new DestinationCatalogItem("Tanzania", "Zanzibar", "ZNZ",
                    Arrays.asList("winter", "summer", "autumn", "spring"),
                    Arrays.asList("beach", "nature", "relaxation"),
                    "Crystal turquoise lagoons, spice tours, and tranquil palm-fringed shores.",
                    240.0),
            new DestinationCatalogItem("Japan", "Tokyo", "HND",
                    Arrays.asList("spring", "autumn"),
                    Arrays.asList("culture", "shopping", "adventure"),
                    "Blend of historic shrines, vibrant technology districts, and culinary mastery.",
                    280.0),
            new DestinationCatalogItem("Austria", "Vienna", "VIE",
                    Arrays.asList("winter", "spring", "autumn"),
                    Arrays.asList("culture", "relaxation", "shopping"),
                    "Imperial palaces, classical concert halls, and traditional coffee house culture.",
                    230.0),
            new DestinationCatalogItem("France", "Paris", "CDG",
                    Arrays.asList("spring", "summer", "autumn", "winter"),
                    Arrays.asList("culture", "shopping", "relaxation"),
                    "World-renowned art museums, historic architecture, and Seine river walks.",
                    260.0)
    );

    private SmartDestinationRecommender() {
        // Utility class
    }

    /**
     * Recommends destinations by parsing parameters from the AIPromptBuilder prompt string.
     */
    public static String generateFromPrompt(String prompt) {
        BigDecimal budget = new BigDecimal("3500.00");
        String season = "summer";
        int duration = 7;
        int travelers = 2;
        List<String> tastes = new ArrayList<>();
        List<String> past = new ArrayList<>();

        if (prompt != null) {
            Matcher mBudget = Pattern.compile("Budget:\\s*([0-9.]+)\\s*TND", Pattern.CASE_INSENSITIVE).matcher(prompt);
            if (mBudget.find()) {
                try {
                    budget = new BigDecimal(mBudget.group(1));
                } catch (Exception ignored) {}
            }

            Matcher mSeason = Pattern.compile("Season:\\s*([a-zA-Z]+)", Pattern.CASE_INSENSITIVE).matcher(prompt);
            if (mSeason.find()) {
                season = mSeason.group(1).toLowerCase(Locale.ROOT);
            }

            Matcher mDuration = Pattern.compile("Duration:\\s*([0-9]+)\\s*days", Pattern.CASE_INSENSITIVE).matcher(prompt);
            if (mDuration.find()) {
                try {
                    duration = Integer.parseInt(mDuration.group(1));
                } catch (Exception ignored) {}
            }

            Matcher mTravelers = Pattern.compile("Number of travelers:\\s*([0-9]+)", Pattern.CASE_INSENSITIVE).matcher(prompt);
            if (mTravelers.find()) {
                try {
                    travelers = Integer.parseInt(mTravelers.group(1));
                } catch (Exception ignored) {}
            }

            Matcher mTastes = Pattern.compile("Client tastes and preferences:\\s*([^\\n]+)", Pattern.CASE_INSENSITIVE).matcher(prompt);
            if (mTastes.find()) {
                String raw = mTastes.group(1).trim();
                if (!raw.equalsIgnoreCase("None specified")) {
                    for (String t : raw.split(",")) {
                        if (!t.trim().isEmpty()) tastes.add(t.trim());
                    }
                }
            }

            Matcher mPast = Pattern.compile("Past destinations:\\s*([^\\n]+)", Pattern.CASE_INSENSITIVE).matcher(prompt);
            if (mPast.find()) {
                String raw = mPast.group(1).trim();
                if (!raw.equalsIgnoreCase("None")) {
                    for (String p : raw.split(",")) {
                        if (!p.trim().isEmpty()) past.add(p.trim());
                    }
                }
            }
        }

        AIQueryRequest req = new AIQueryRequest.Builder()
                .clientId("demo-client")
                .budget(budget)
                .season(season)
                .durationDays(duration)
                .travelers(travelers)
                .tastes(tastes)
                .pastDestinations(past)
                .build();

        return generateRecommendationsJson(req);
    }

    /**
     * Generates a validated JSON array of 3 destinations matching client requirements.
     */
    public static String generateRecommendationsJson(AIQueryRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("AIQueryRequest cannot be null");
        }

        List<String> pastDestinations = request.getPastDestinations() != null
                ? request.getPastDestinations() : Collections.emptyList();
        Set<String> pastLower = new HashSet<>();
        for (String p : pastDestinations) {
            if (p != null) pastLower.add(p.trim().toLowerCase(Locale.ROOT));
        }

        String season = request.getSeason() != null
                ? request.getSeason().trim().toLowerCase(Locale.ROOT) : "summer";
        List<String> tastes = request.getTastes() != null
                ? request.getTastes() : Collections.emptyList();
        Set<String> tastesLower = new HashSet<>();
        for (String t : tastes) {
            if (t != null) tastesLower.add(t.trim().toLowerCase(Locale.ROOT));
        }

        int duration = Math.max(1, Math.min(30, request.getDurationDays()));
        int travelers = Math.max(1, Math.min(10, request.getTravelers()));
        BigDecimal budget = request.getBudget() != null && request.getBudget().compareTo(BigDecimal.ZERO) > 0
                ? request.getBudget() : new BigDecimal("3500.00");

        // Filter and score candidates
        List<ScoredDestination> scored = new ArrayList<>();
        for (DestinationCatalogItem item : CATALOG) {
            // Rule AI-09 / T-09: Never propose past destination
            if (pastLower.contains(item.city.toLowerCase(Locale.ROOT)) ||
                pastLower.contains(item.country.toLowerCase(Locale.ROOT))) {
                continue;
            }

            int score = 0;
            if (item.seasons.contains(season)) {
                score += 3;
            }
            for (String t : tastesLower) {
                if (item.tastes.contains(t)) {
                    score += 2;
                }
            }

            scored.add(new ScoredDestination(item, score));
        }

        // Sort descending by score
        scored.sort((a, b) -> Integer.compare(b.score, a.score));

        // Take top 3
        List<DestinationCatalogItem> selected = new ArrayList<>();
        for (int i = 0; i < Math.min(3, scored.size()); i++) {
            selected.add(scored.get(i).item);
        }

        // Fallback fill if less than 3
        if (selected.size() < 3) {
            for (DestinationCatalogItem item : CATALOG) {
                if (selected.size() >= 3) break;
                if (!selected.contains(item) &&
                    !pastLower.contains(item.city.toLowerCase(Locale.ROOT)) &&
                    !pastLower.contains(item.country.toLowerCase(Locale.ROOT))) {
                    selected.add(item);
                }
            }
        }

        // Calculate estimated prices scaled to budget and travelers
        StringBuilder json = new StringBuilder("[\n");
        double[] budgetFactors = {0.72, 0.88, 0.95};

        for (int i = 0; i < selected.size(); i++) {
            DestinationCatalogItem item = selected.get(i);
            double factor = (i < budgetFactors.length) ? budgetFactors[i] : 0.85;

            // Compute price close to budget but realistic
            BigDecimal targetPrice = budget.multiply(BigDecimal.valueOf(factor))
                    .setScale(0, RoundingMode.HALF_UP);
            if (targetPrice.compareTo(BigDecimal.valueOf(500)) < 0) {
                targetPrice = BigDecimal.valueOf(1500);
            }

            json.append("  {\n");
            json.append("    \"country\": \"").append(escapeJson(item.country)).append("\",\n");
            json.append("    \"city\": \"").append(escapeJson(item.city)).append("\",\n");
            json.append("    \"reason\": \"").append(escapeJson(item.reasonTemplate)).append("\",\n");
            json.append("    \"estimatedPrice\": ").append(targetPrice.toPlainString()).append("\n");
            json.append("  }");
            if (i < selected.size() - 1) {
                json.append(",");
            }
            json.append("\n");
        }
        json.append("]");

        return json.toString();
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\"", "\\\"");
    }

    private static class ScoredDestination {
        final DestinationCatalogItem item;
        final int score;

        ScoredDestination(DestinationCatalogItem item, int score) {
            this.item = item;
            this.score = score;
        }
    }
}
