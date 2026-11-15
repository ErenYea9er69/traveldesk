package com.traveldesk.app.ui.dashboard;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Utility helper resolving 3-letter IATA airport codes for destination cities
 * matching TravelDesk UI prototype specifications.
 */
public final class IataCodeHelper {

    private static final Map<String, String> CITY_TO_IATA = new HashMap<>();

    static {
        // Prototype destinations
        CITY_TO_IATA.put("ISTANBUL", "IST");
        CITY_TO_IATA.put("MARRAKECH", "RAK");
        CITY_TO_IATA.put("LISBON", "LIS");
        CITY_TO_IATA.put("LISBONNE", "LIS");
        CITY_TO_IATA.put("ROME", "FCO");
        CITY_TO_IATA.put("MUSCAT", "MCT");
        CITY_TO_IATA.put("MASCATE", "MCT");

        // Common Mediterranean and global destinations
        CITY_TO_IATA.put("PARIS", "CDG");
        CITY_TO_IATA.put("LONDON", "LHR");
        CITY_TO_IATA.put("LONDRES", "LHR");
        CITY_TO_IATA.put("DUBAI", "DXB");
        CITY_TO_IATA.put("MADRID", "MAD");
        CITY_TO_IATA.put("BARCELONA", "BCN");
        CITY_TO_IATA.put("BARCELONE", "BCN");
        CITY_TO_IATA.put("TUNIS", "TUN");
        CITY_TO_IATA.put("DJERBA", "DJE");
        CITY_TO_IATA.put("MONASTIR", "MIR");
        CITY_TO_IATA.put("CAIRO", "CAI");
        CITY_TO_IATA.put("LE CAIRE", "CAI");
        CITY_TO_IATA.put("MILAN", "MXP");
        CITY_TO_IATA.put("NICE", "NCE");
        CITY_TO_IATA.put("AMSTERDAM", "AMS");
        CITY_TO_IATA.put("BERLIN", "BER");
        CITY_TO_IATA.put("VIENNA", "VIE");
        CITY_TO_IATA.put("VIENNE", "VIE");
        CITY_TO_IATA.put("TOKYO", "HND");
        CITY_TO_IATA.put("NEW YORK", "JFK");
    }

    private IataCodeHelper() {
        // Prevent instantiation
    }

    /**
     * Resolves the 3-letter IATA code for a given city name.
     * Falls back to the first 3 characters uppercase if not in dictionary.
     *
     * @param city Destination city name.
     * @return 3-letter uppercase airport/city code.
     */
    @NonNull
    public static String getIataCode(@Nullable String city) {
        if (city == null || city.trim().isEmpty()) {
            return "TRP";
        }
        String normalized = city.trim().toUpperCase(Locale.ENGLISH);
        String code = CITY_TO_IATA.get(normalized);
        if (code != null) {
            return code;
        }
        if (normalized.length() >= 3) {
            return normalized.substring(0, 3);
        }
        return normalized;
    }
}
