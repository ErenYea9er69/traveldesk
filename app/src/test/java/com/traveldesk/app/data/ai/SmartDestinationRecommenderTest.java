package com.traveldesk.app.data.ai;

import com.traveldesk.app.domain.model.AIQueryRequest;
import com.traveldesk.app.domain.model.AISuggestion;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for SmartDestinationRecommender.
 */
public class SmartDestinationRecommenderTest {

    @Test
    public void testRecommenderReturnsThreeValidDestinations() throws Exception {
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId("client-test-123")
                .budget(new BigDecimal("4000.00"))
                .season("winter")
                .durationDays(7)
                .travelers(2)
                .tastes(Arrays.asList("beach", "culture", "relaxation"))
                .pastDestinations(Arrays.asList("Istanbul", "Lisbon"))
                .build();

        String rawJson = SmartDestinationRecommender.generateRecommendationsJson(request);
        assertNotNull(rawJson);

        List<AISuggestion> suggestions = AIResponseValidator.validateAndParse(rawJson, request, "agent-001");
        assertNotNull(suggestions);
        assertEquals(3, suggestions.size());

        for (AISuggestion s : suggestions) {
            assertNotNull(s.getCountry());
            assertNotNull(s.getCity());
            assertNotNull(s.getReason());
            assertTrue(s.getEstimatedPrice().compareTo(BigDecimal.ZERO) > 0);
            // Verify past destinations exclusion
            assertFalse(s.getCity().equalsIgnoreCase("Istanbul"));
            assertFalse(s.getCity().equalsIgnoreCase("Lisbon"));
        }
    }

    @Test
    public void testRecommenderParsesFromPromptString() throws Exception {
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId("client-test-456")
                .budget(new BigDecimal("2800.00"))
                .season("spring")
                .durationDays(5)
                .travelers(1)
                .tastes(Collections.singletonList("culture"))
                .pastDestinations(Collections.singletonList("Rome"))
                .build();

        String prompt = AIPromptBuilder.buildPrompt(request);
        String generatedJson = SmartDestinationRecommender.generateFromPrompt(prompt);
        assertNotNull(generatedJson);

        List<AISuggestion> suggestions = AIResponseValidator.validateAndParse(generatedJson, request, "agent-002");
        assertEquals(3, suggestions.size());
        for (AISuggestion s : suggestions) {
            assertFalse(s.getCity().equalsIgnoreCase("Rome"));
        }
    }
}
