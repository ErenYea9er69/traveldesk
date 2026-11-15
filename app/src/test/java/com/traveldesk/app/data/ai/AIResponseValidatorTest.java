package com.traveldesk.app.data.ai;

import com.traveldesk.app.domain.model.AIQueryRequest;
import com.traveldesk.app.domain.model.AISuggestion;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Unit tests focused specifically on AIResponseValidator and markdown stripping (Section 10.3).
 */
public class AIResponseValidatorTest {

    private static final String TEST_AGENT_ID = "agent-123";

    private static final String VALID_JSON = "[\n" +
            "  {\"country\":\"France\",\"city\":\"Nice\",\"reason\":\"Côte d'Azur sunshine\",\"estimatedPrice\":1800.00},\n" +
            "  {\"country\":\"Spain\",\"city\":\"Seville\",\"reason\":\"Flamenco and architecture\",\"estimatedPrice\":2100.50},\n" +
            "  {\"country\":\"Portugal\",\"city\":\"Porto\",\"reason\":\"Wine culture and Atlantic views\",\"estimatedPrice\":1950.00}\n" +
            "]";

    @Test
    public void testValidJsonArrayOfThree() throws Exception {
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId("c1")
                .budget(3000)
                .season("spring")
                .durationDays(7)
                .travelers(2)
                .build();

        List<AISuggestion> result = AIResponseValidator.validateAndParse(VALID_JSON, request, TEST_AGENT_ID);
        assertNotNull(result);
        assertEquals(3, result.size());
        assertEquals("Nice", result.get(0).getCity());
        assertEquals("France", result.get(0).getCountry());
        assertEquals(new BigDecimal("1800.000"), result.get(0).getEstimatedPrice());
        assertEquals(TEST_AGENT_ID, result.get(0).getAgentId());
        assertEquals("c1", result.get(0).getClientId());
    }

    @Test
    public void testStripCodeFences() throws Exception {
        String fenced = "```json\n" + VALID_JSON + "\n```";
        List<AISuggestion> result = AIResponseValidator.validateAndParse(fenced, null, TEST_AGENT_ID);
        assertEquals(3, result.size());
        assertEquals("Nice", result.get(0).getCity());
    }

    @Test
    public void testFilterOutPastDestinations() {
        AIQueryRequest request = new AIQueryRequest.Builder()
                .clientId("c1")
                .budget(3000)
                .season("spring")
                .durationDays(7)
                .travelers(2)
                .pastDestinations(Collections.singletonList("Seville"))
                .build();

        try {
            AIResponseValidator.validateAndParse(VALID_JSON, request, TEST_AGENT_ID);
            fail("Expected AIValidationException for duplicate past destination Seville");
        } catch (AIValidationException e) {
            assertTrue(e.getMessage().contains("matches client's past destination"));
        }
    }

    @Test(expected = AIValidationException.class)
    public void testInvalidArrayLengthRejectedTwoItems() throws Exception {
        String twoItems = "[\n" +
                "  {\"country\":\"France\",\"city\":\"Paris\",\"reason\":\"Art\",\"estimatedPrice\":2000},\n" +
                "  {\"country\":\"Italy\",\"city\":\"Rome\",\"reason\":\"Hist\",\"estimatedPrice\":2200}\n" +
                "]";
        AIResponseValidator.validateAndParse(twoItems, null, TEST_AGENT_ID);
    }

    @Test(expected = AIValidationException.class)
    public void testInvalidArrayLengthRejectedFourItems() throws Exception {
        String fourItems = "[\n" +
                "  {\"country\":\"A\",\"city\":\"B\",\"reason\":\"R\",\"estimatedPrice\":1000},\n" +
                "  {\"country\":\"C\",\"city\":\"D\",\"reason\":\"R\",\"estimatedPrice\":1000},\n" +
                "  {\"country\":\"E\",\"city\":\"F\",\"reason\":\"R\",\"estimatedPrice\":1000},\n" +
                "  {\"country\":\"G\",\"city\":\"H\",\"reason\":\"R\",\"estimatedPrice\":1000}\n" +
                "]";
        AIResponseValidator.validateAndParse(fourItems, null, TEST_AGENT_ID);
    }

    @Test(expected = AIValidationException.class)
    public void testNonPositivePriceRejectedZero() throws Exception {
        String zeroPrice = "[\n" +
                "  {\"country\":\"France\",\"city\":\"Nice\",\"reason\":\"Côte\",\"estimatedPrice\":0},\n" +
                "  {\"country\":\"Spain\",\"city\":\"Seville\",\"reason\":\"Flamenco\",\"estimatedPrice\":2100},\n" +
                "  {\"country\":\"Portugal\",\"city\":\"Porto\",\"reason\":\"Wine\",\"estimatedPrice\":1950}\n" +
                "]";
        AIResponseValidator.validateAndParse(zeroPrice, null, TEST_AGENT_ID);
    }

    @Test(expected = AIValidationException.class)
    public void testNonPositivePriceRejectedNegative() throws Exception {
        String negativePrice = "[\n" +
                "  {\"country\":\"France\",\"city\":\"Nice\",\"reason\":\"Côte\",\"estimatedPrice\":-50},\n" +
                "  {\"country\":\"Spain\",\"city\":\"Seville\",\"reason\":\"Flamenco\",\"estimatedPrice\":2100},\n" +
                "  {\"country\":\"Portugal\",\"city\":\"Porto\",\"reason\":\"Wine\",\"estimatedPrice\":1950}\n" +
                "]";
        AIResponseValidator.validateAndParse(negativePrice, null, TEST_AGENT_ID);
    }
}
