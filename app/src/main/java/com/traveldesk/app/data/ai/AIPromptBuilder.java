package com.traveldesk.app.data.ai;

import com.traveldesk.app.domain.model.AIQueryRequest;

import java.util.List;

/**
 * Pure Java prompt builder implementing Section 10.1 of the TravelDesk specification.
 * Generates structured prompts for Gemini AI destination recommendation requests.
 */
public final class AIPromptBuilder {

    private AIPromptBuilder() {
        // Utility class
    }

    /**
     * Builds the prompt string according to Section 10.1 prompt template.
     *
     * @param request Validated AIQueryRequest containing client profile and constraints.
     * @return Formatted prompt string for the Gemini generative model.
     */
    public static String buildPrompt(AIQueryRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("AIQueryRequest cannot be null");
        }

        List<String> tastes = request.getTastes();
        String tastesFormatted = (tastes == null || tastes.isEmpty())
                ? "None specified"
                : String.join(", ", tastes);

        List<String> pastDestinations = request.getPastDestinations();
        String pastDestFormatted = (pastDestinations == null || pastDestinations.isEmpty())
                ? "None"
                : String.join(", ", pastDestinations);

        String budgetStr = request.getBudget() != null ? request.getBudget().toPlainString() : "0";
        String seasonStr = request.getSeason() != null ? request.getSeason().toLowerCase() : "";
        int duration = request.getDurationDays();
        int travelers = request.getTravelers();

        StringBuilder sb = new StringBuilder();
        sb.append("You are an expert travel advisor for TravelDesk.\n\n");
        sb.append("Recommend suitable travel destinations for the following client profile:\n");
        sb.append("- Budget: ").append(budgetStr).append(" TND\n");
        sb.append("- Season: ").append(seasonStr).append("\n");
        sb.append("- Duration: ").append(duration).append(" days\n");
        sb.append("- Number of travelers: ").append(travelers).append(" persons\n");
        sb.append("- Client tastes and preferences: ").append(tastesFormatted).append("\n");
        sb.append("- Past destinations: ").append(pastDestFormatted).append("\n\n");

        sb.append("Output Requirements:\n");
        sb.append("1. Provide a raw JSON array of exactly 3 destination objects.\n");
        sb.append("2. Each object in the array must contain exactly these 4 keys:\n");
        sb.append("   - \"country\": string (Country name of the destination)\n");
        sb.append("   - \"city\": string (City name of the destination)\n");
        sb.append("   - \"reason\": string (Short personalized rationale matching the client's tastes and season)\n");
        sb.append("   - \"estimatedPrice\": number (Total estimated price in TND covering all ").append(travelers).append(" travelers, must be > 0)\n");
        sb.append("3. Forbid previous destinations: DO NOT suggest any destination listed in past destinations: ").append(pastDestFormatted).append(".\n");
        sb.append("4. Output JSON only: Do not include markdown code fences (e.g. no ```json), introductory text, explanations, or concluding remarks. Return solely the raw JSON array.\n");

        return sb.toString();
    }
}
