package com.traveldesk.app.data.ai;

import com.traveldesk.app.domain.model.AIQueryRequest;
import com.traveldesk.app.domain.model.AISuggestion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java response validator enforcing Section 10.3 and Acceptance Criteria T-07, T-08, T-09.
 * Validates Gemini output:
 * 1. Strips markdown fences if present.
 * 2. Parses JSON; malformed JSON triggers validation failure.
 * 3. Enforces root array of exactly 3 objects.
 * 4. Enforces non-empty string fields for country, city, and reason.
 * 5. Enforces estimatedPrice > 0 (scaled to 3 decimal places for TND).
 * 6. Enforces past destination deduplication (AI-09, T-09).
 */
public final class AIResponseValidator {

    private static final Pattern CODE_FENCE_PATTERN = Pattern.compile(
            "```(?:json|JSON)?\\s*([\\s\\S]*?)\\s*```"
    );

    private AIResponseValidator() {
        // Utility class
    }

    /**
     * Strips markdown code fences (e.g. ```json ... ``` or ``` ... ```) and leading/trailing whitespace.
     *
     * @param raw Raw response string from AI model.
     * @return Cleaned JSON text.
     */
    public static String stripCodeFences(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return "";
        }

        Matcher matcher = CODE_FENCE_PATTERN.matcher(text);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }

        // Handle partial or unclosed fences if any
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            if (firstNewline != -1) {
                text = text.substring(firstNewline + 1);
            } else {
                text = text.replaceFirst("^```[a-zA-Z]*", "");
            }
            if (text.endsWith("```")) {
                text = text.substring(0, text.length() - 3);
            }
            return text.trim();
        }

        return text;
    }

    /**
     * Validates and parses raw AI output into a list of 3 AISuggestion domain models.
     *
     * @param rawJson Raw text received from Gemini.
     * @param request The original query request containing client profile and past destinations.
     * @param agentId The authenticated agent ID.
     * @return List containing exactly 3 validated AISuggestion objects.
     * @throws AIValidationException If any validation check fails.
     */
    public static List<AISuggestion> validateAndParse(String rawJson, AIQueryRequest request, String agentId)
            throws AIValidationException {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            throw new AIValidationException("Raw response is empty or null.");
        }

        String cleanedJson = stripCodeFences(rawJson);
        if (cleanedJson.isEmpty()) {
            throw new AIValidationException("Response is empty after stripping markdown fences.");
        }

        Object parsed;
        try {
            parsed = PureJsonParser.parse(cleanedJson);
        } catch (Exception e) {
            throw new AIValidationException("Malformed JSON response: " + e.getMessage(), e);
        }

        if (!(parsed instanceof List)) {
            throw new AIValidationException("Root element must be a JSON array. Found: " +
                    (parsed != null ? parsed.getClass().getSimpleName() : "null"));
        }

        List<?> array = (List<?>) parsed;
        if (array.size() != 3) {
            throw new AIValidationException("Expected exactly 3 destination objects, but found: " + array.size());
        }

        List<AISuggestion> suggestions = new ArrayList<>(3);
        Date now = new Date();

        for (int i = 0; i < 3; i++) {
            Object item = array.get(i);
            if (!(item instanceof Map)) {
                throw new AIValidationException("Destination item at index " + i + " is not a JSON object.");
            }
            Map<?, ?> obj = (Map<?, ?>) item;

            // 1. country
            Object countryVal = obj.get("country");
            if (countryVal == null || !(countryVal instanceof String) || ((String) countryVal).trim().isEmpty()) {
                throw new AIValidationException("Item " + i + " must contain a non-empty string for 'country'.");
            }
            String country = ((String) countryVal).trim();

            // 2. city
            Object cityVal = obj.get("city");
            if (cityVal == null || !(cityVal instanceof String) || ((String) cityVal).trim().isEmpty()) {
                throw new AIValidationException("Item " + i + " must contain a non-empty string for 'city'.");
            }
            String city = ((String) cityVal).trim();

            // 3. reason
            Object reasonVal = obj.get("reason");
            if (reasonVal == null || !(reasonVal instanceof String) || ((String) reasonVal).trim().isEmpty()) {
                throw new AIValidationException("Item " + i + " must contain a non-empty string for 'reason'.");
            }
            String reason = ((String) reasonVal).trim();

            // 4. estimatedPrice
            Object priceVal = obj.get("estimatedPrice");
            if (priceVal == null) {
                throw new AIValidationException("Item " + i + " is missing 'estimatedPrice'.");
            }
            BigDecimal estimatedPrice;
            if (priceVal instanceof BigDecimal) {
                estimatedPrice = (BigDecimal) priceVal;
            } else if (priceVal instanceof Number) {
                estimatedPrice = new BigDecimal(priceVal.toString());
            } else if (priceVal instanceof String) {
                try {
                    estimatedPrice = new BigDecimal(((String) priceVal).trim());
                } catch (NumberFormatException e) {
                    throw new AIValidationException("Item " + i + " has non-numeric estimatedPrice: " + priceVal, e);
                }
            } else {
                throw new AIValidationException("Item " + i + " has invalid type for estimatedPrice.");
            }

            if (estimatedPrice.compareTo(BigDecimal.ZERO) <= 0) {
                throw new AIValidationException("Item " + i + " estimatedPrice must be > 0. Found: " + estimatedPrice);
            }
            estimatedPrice = estimatedPrice.setScale(3, RoundingMode.HALF_UP);

            // 5. Past destinations deduplication check (AI-09, T-09)
            if (request != null && request.getPastDestinations() != null) {
                for (String past : request.getPastDestinations()) {
                    if (isDestinationMatching(city, country, past)) {
                        throw new AIValidationException("Destination '" + city +
                                "' matches client's past destination '" + past + "' (case-insensitive).");
                    }
                }
            }

            AISuggestion suggestion = new AISuggestion();
            suggestion.setAgentId(agentId);
            if (request != null) {
                suggestion.setClientId(request.getClientId());
                suggestion.setBudget(request.getBudget());
                suggestion.setSeason(request.getSeason());
                suggestion.setDurationDays(request.getDurationDays());
                suggestion.setTravelers(request.getTravelers());
            }
            suggestion.setCountry(country);
            suggestion.setCity(city);
            suggestion.setReason(reason);
            suggestion.setEstimatedPrice(estimatedPrice);
            suggestion.setConvertedTripId(null);
            suggestion.setCreatedAt(now);

            suggestions.add(suggestion);
        }

        return suggestions;
    }

    /**
     * Case-insensitive matching helper to detect if a suggested destination city or country
     * corresponds to a past destination in the client's file (Section 10.3, AI-09, T-09).
     */
    public static boolean isDestinationMatching(String city, String country, String pastDestination) {
        if (pastDestination == null || pastDestination.trim().isEmpty()) {
            return false;
        }
        String pastTrimmed = pastDestination.trim().toLowerCase(Locale.ROOT);

        if (city != null) {
            String cityTrimmed = city.trim().toLowerCase(Locale.ROOT);
            if (!cityTrimmed.isEmpty()) {
                if (cityTrimmed.equals(pastTrimmed)) {
                    return true;
                }
                // Check if past destination is formatted as "City, Country" or "City - Country"
                String[] parts = pastTrimmed.split("[,\\-(]");
                if (parts.length > 0 && parts[0].trim().equals(cityTrimmed)) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Pure Java recursive descent JSON parser supporting RFC 8259 syntax.
     * Zero Android / external library dependencies, avoiding any mock issues in JVM unit tests.
     */
    static final class PureJsonParser {
        private final String src;
        private int pos = 0;
        private final int len;

        private PureJsonParser(String src) {
            this.src = src;
            this.len = src.length();
        }

        static Object parse(String json) {
            if (json == null) {
                throw new IllegalArgumentException("JSON string cannot be null");
            }
            PureJsonParser parser = new PureJsonParser(json);
            parser.skipWhitespace();
            if (parser.pos >= parser.len) {
                throw new IllegalArgumentException("Empty JSON input");
            }
            Object result = parser.parseValue();
            parser.skipWhitespace();
            if (parser.pos < parser.len) {
                throw new IllegalArgumentException("Unexpected trailing characters at position " + parser.pos + ": " +
                        parser.src.substring(parser.pos));
            }
            return result;
        }

        private Object parseValue() {
            skipWhitespace();
            if (pos >= len) {
                throw new IllegalArgumentException("Unexpected end of JSON input");
            }
            char c = src.charAt(pos);
            switch (c) {
                case '{':
                    return parseObject();
                case '[':
                    return parseArray();
                case '"':
                    return parseString();
                case 't':
                case 'f':
                    return parseBoolean();
                case 'n':
                    return parseNull();
                default:
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        return parseNumber();
                    }
                    throw new IllegalArgumentException("Unexpected character '" + c + "' at position " + pos);
            }
        }

        private Map<String, Object> parseObject() {
            consume('{');
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            if (pos < len && src.charAt(pos) == '}') {
                pos++;
                return map;
            }

            while (pos < len) {
                skipWhitespace();
                if (pos >= len || src.charAt(pos) != '"') {
                    throw new IllegalArgumentException("Expected string key in object at position " + pos);
                }
                String key = parseString();
                skipWhitespace();
                consume(':');
                Object value = parseValue();
                map.put(key, value);

                skipWhitespace();
                if (pos >= len) {
                    throw new IllegalArgumentException("Unterminated object at position " + pos);
                }
                char next = src.charAt(pos);
                if (next == '}') {
                    pos++;
                    return map;
                } else if (next == ',') {
                    pos++;
                } else {
                    throw new IllegalArgumentException("Expected ',' or '}' in object at position " + pos);
                }
            }
            throw new IllegalArgumentException("Unterminated object");
        }

        private List<Object> parseArray() {
            consume('[');
            List<Object> list = new ArrayList<>();
            skipWhitespace();
            if (pos < len && src.charAt(pos) == ']') {
                pos++;
                return list;
            }

            while (pos < len) {
                Object value = parseValue();
                list.add(value);

                skipWhitespace();
                if (pos >= len) {
                    throw new IllegalArgumentException("Unterminated array at position " + pos);
                }
                char next = src.charAt(pos);
                if (next == ']') {
                    pos++;
                    return list;
                } else if (next == ',') {
                    pos++;
                } else {
                    throw new IllegalArgumentException("Expected ',' or ']' in array at position " + pos);
                }
            }
            throw new IllegalArgumentException("Unterminated array");
        }

        private String parseString() {
            consume('"');
            StringBuilder sb = new StringBuilder();
            while (pos < len) {
                char c = src.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                } else if (c == '\\') {
                    if (pos >= len) {
                        throw new IllegalArgumentException("Unterminated escape sequence at position " + pos);
                    }
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case '"':
                            sb.append('"');
                            break;
                        case '\\':
                            sb.append('\\');
                            break;
                        case '/':
                            sb.append('/');
                            break;
                        case 'b':
                            sb.append('\b');
                            break;
                        case 'f':
                            sb.append('\f');
                            break;
                        case 'n':
                            sb.append('\n');
                            break;
                        case 'r':
                            sb.append('\r');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'u':
                            if (pos + 4 > len) {
                                throw new IllegalArgumentException("Incomplete unicode escape at position " + pos);
                            }
                            String hex = src.substring(pos, pos + 4);
                            pos += 4;
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException nfe) {
                                throw new IllegalArgumentException("Invalid unicode escape: " + hex, nfe);
                            }
                            break;
                        default:
                            throw new IllegalArgumentException("Invalid escape sequence: \\" + esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated string");
        }

        private BigDecimal parseNumber() {
            int start = pos;
            if (src.charAt(pos) == '-') {
                pos++;
            }
            while (pos < len && Character.isDigit(src.charAt(pos))) {
                pos++;
            }
            if (pos < len && src.charAt(pos) == '.') {
                pos++;
                while (pos < len && Character.isDigit(src.charAt(pos))) {
                    pos++;
                }
            }
            if (pos < len && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
                pos++;
                if (pos < len && (src.charAt(pos) == '+' || src.charAt(pos) == '-')) {
                    pos++;
                }
                while (pos < len && Character.isDigit(src.charAt(pos))) {
                    pos++;
                }
            }
            String numStr = src.substring(start, pos);
            try {
                return new BigDecimal(numStr);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid number format: " + numStr, e);
            }
        }

        private Boolean parseBoolean() {
            if (src.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            } else if (src.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            throw new IllegalArgumentException("Expected boolean at position " + pos);
        }

        private Object parseNull() {
            if (src.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            throw new IllegalArgumentException("Expected null at position " + pos);
        }

        private void skipWhitespace() {
            while (pos < len) {
                char c = src.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private void consume(char expected) {
            skipWhitespace();
            if (pos >= len || src.charAt(pos) != expected) {
                throw new IllegalArgumentException("Expected '" + expected + "' at position " + pos);
            }
            pos++;
        }
    }
}
