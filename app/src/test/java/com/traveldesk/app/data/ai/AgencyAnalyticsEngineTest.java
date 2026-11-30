package com.traveldesk.app.data.ai;

import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.AgencyInsightsReport;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.ClientRegionInsight;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.ContactOpportunity;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.DestinationInsight;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.GenreInsight;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.OpportunityType;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.WorldEventInsight;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class AgencyAnalyticsEngineTest {

    private static final long ONE_DAY_MS = 24L * 60 * 60 * 1000L;

    @Test
    public void analyze_computesTopDestinationsGenresClientRegionsAndOpportunities() {
        Date now = new Date();
        Date depSoon = new Date(now.getTime() + 2L * ONE_DAY_MS);
        Date retSoon = new Date(now.getTime() + 9L * ONE_DAY_MS);

        Client c1 = new Client("c1", "a1", "Salma Ben Ali", "98456123", "salma@mail.com",
                "Tunis", "P123", Arrays.asList("culture", "shopping"), now, now);
        Client c2 = new Client("c2", "a1", "Youssef Gharbi", "55123456", "youssef@mail.com",
                "Tunis", "P456", Arrays.asList("culture", "beach"), now, now);
        Client c3 = new Client("c3", "a1", "Amira Khelil", "22334455", "amira@mail.com",
                "Sfax", "P789", Arrays.asList("beach", "relaxation"), now, now);

        Trip t1 = new Trip("t1", "a1", "c1", "Turkey", "Istanbul", depSoon, retSoon,
                new BigDecimal("3000.000"), new BigDecimal("1000.000"), TripStatus.CONFIRMED, null, now);
        Trip t2 = new Trip("t2", "a1", "c2", "Turkey", "Istanbul", depSoon, retSoon,
                new BigDecimal("3500.000"), new BigDecimal("3500.000"), TripStatus.CONFIRMED, null, now);

        AgencyInsightsReport report = AgencyAnalyticsEngine.analyze(
                Arrays.asList(c1, c2, c3),
                Arrays.asList(t1, t2),
                now
        );

        assertEquals(3, report.getTotalClients());
        assertEquals(2, report.getTotalTrips());
        assertEquals(0, new BigDecimal("4500.000").compareTo(report.getTotalRevenue()));
        assertEquals(1, report.getLateTripsCount());

        // Top destination: Istanbul, Turkey (6,500 TND)
        List<DestinationInsight> dests = report.getTopDestinations();
        assertEquals(1, dests.size());
        assertEquals("Istanbul, Turkey", dests.get(0).getDisplayDestination());
        assertEquals("IST", dests.get(0).getIataCode());
        assertEquals(2, dests.get(0).getBookingCount());
        assertTrue(dests.get(0).getTopGenres().contains("culture"));

        // Top genres
        List<GenreInsight> genres = report.getTopGenres();
        assertFalse(genres.isEmpty());
        assertEquals("Culture", genres.get(0).getGenre());
        assertEquals("Istanbul, Turkey", genres.get(0).getTopDestination());

        // Client regions: Tunis (2 clients, Culture, Istanbul) before Sfax (1 client)
        List<ClientRegionInsight> regions = report.getClientRegions();
        assertEquals(2, regions.size());
        assertEquals("Tunis", regions.get(0).getOriginCity());
        assertEquals(2, regions.get(0).getClientCount());
        assertEquals("Culture", regions.get(0).getTopGenre());
        assertEquals("Istanbul, Turkey", regions.get(0).getTopDestination());

        // Opportunities: 1 late payment for Salma (2,000 TND due), 1 unbooked match for Amira
        List<ContactOpportunity> ops = report.getOpportunities();
        assertEquals(2, ops.size());
        assertEquals(OpportunityType.LATE_PAYMENT, ops.get(0).getType());
        assertEquals("Salma Ben Ali", ops.get(0).getClientName());
        assertTrue(ops.get(0).getSmsDraft().contains("2,000 TND"));

        assertEquals(OpportunityType.BOOKING_MATCH, ops.get(1).getType());
        assertEquals("Amira Khelil", ops.get(1).getClientName());
        assertEquals("Istanbul", ops.get(1).getRecommendedCity());
    }

    @Test
    public void analyze_emptyDatabase_returnsSafeReport() {
        AgencyInsightsReport report = AgencyAnalyticsEngine.analyze(
                Collections.emptyList(), Collections.emptyList(), new Date());
        assertEquals(0, report.getTotalClients());
        assertEquals(0, report.getTotalTrips());
        assertTrue(report.getTopDestinations().isEmpty());
        assertNotNull(report.getExecutiveSummary());

        String answer = AgencyAnalyticsEngine.answerQuestion(report, "Client cities?");
        assertTrue(answer.contains("No client cities"));
    }

    @Test
    public void answerQuestion_returnsTargetedDbFacts() {
        Date now = new Date();
        Client c1 = new Client("c1", "a1", "Salma", "99", "s@a.com",
                "Sousse", "P1", Collections.singletonList("beach"), now, now);
        Trip t1 = new Trip("t1", "a1", "c1", "Egypt", "Sharm",
                new Date(now.getTime() + 30L * ONE_DAY_MS),
                new Date(now.getTime() + 37L * ONE_DAY_MS),
                new BigDecimal("2500.000"), new BigDecimal("2500.000"), TripStatus.CONFIRMED, null, now);

        AgencyInsightsReport report = AgencyAnalyticsEngine.analyze(
                Collections.singletonList(c1), Collections.singletonList(t1), now);

        String best = AgencyAnalyticsEngine.answerQuestion(report, "What is the best place and genre?");
        assertTrue(best.contains("Sharm, Egypt"));
        assertTrue(best.contains("Beach"));

        String regions = AgencyAnalyticsEngine.answerQuestion(report, "Where are client cities?");
        assertTrue(regions.contains("Sousse"));
        assertTrue(regions.contains("Sharm, Egypt"));
    }

    @Test
    public void capitalizeWords_preservesUpperAcronyms() {
        assertEquals("UAE", AgencyAnalyticsEngine.capitalizeWords("UAE"));
        assertEquals("UAE", AgencyAnalyticsEngine.capitalizeWords("uae"));
        assertEquals("Dubai, UAE", AgencyAnalyticsEngine.capitalizeWords("dubai,") + " " + AgencyAnalyticsEngine.capitalizeWords("uae"));
        assertEquals("USA", AgencyAnalyticsEngine.capitalizeWords("usa"));
        assertEquals("Istanbul", AgencyAnalyticsEngine.capitalizeWords("istanbul"));
    }

    @Test
    public void analyze_worldEventsFilteredStrictlyByDbPreferencesAndDate() {
        Calendar decCal = Calendar.getInstance();
        decCal.set(2026, Calendar.DECEMBER, 5, 10, 0, 0);
        Date decDate = decCal.getTime();

        Client cBeachOnly = new Client("c1", "a1", "Amira Khelil", "22334455", "amira@mail.com",
                "Sfax", "P111", Arrays.asList("beach", "relaxation"), decDate, decDate);
        Trip tBeach = new Trip("t1", "a1", "c1", "Egypt", "Sharm",
                new Date(decDate.getTime() + 14L * ONE_DAY_MS),
                new Date(decDate.getTime() + 21L * ONE_DAY_MS),
                new BigDecimal("2800.000"), new BigDecimal("2800.000"), TripStatus.CONFIRMED, null, decDate);

        AgencyInsightsReport beachReport = AgencyAnalyticsEngine.analyze(
                Collections.singletonList(cBeachOnly),
                Collections.singletonList(tBeach),
                decDate
        );

        List<WorldEventInsight> beachEvents = beachReport.getWorldEvents();
        assertFalse(beachEvents.isEmpty());
        for (WorldEventInsight ev : beachEvents) {
            boolean matchesBeachOrRelax = ev.getMatchedGenres().contains("Beach")
                    || ev.getMatchedGenres().contains("Relaxation");
            assertTrue("Should only suggest events matching DB client genres, got: " + ev.getMatchedGenres(),
                    matchesBeachOrRelax);
        }

        // Now add Culture + Shopping client -> December Spain & Turkey events should appear
        Client cCulture = new Client("c2", "a1", "Youssef Gharbi", "55123456", "youssef@mail.com",
                "Tunis", "P222", Arrays.asList("culture", "shopping"), decDate, decDate);
        AgencyInsightsReport mixedReport = AgencyAnalyticsEngine.analyze(
                Arrays.asList(cCulture, cBeachOnly),
                Collections.singletonList(tBeach),
                decDate
        );

        assertFalse(mixedReport.getWorldEvents().isEmpty());
        String eventsAnswer = AgencyAnalyticsEngine.answerQuestion(
                mixedReport, "Which seasonal world events fit our client preferences?");
        assertFalse(eventsAnswer.contains("No current seasonal world events"));
        assertTrue(eventsAnswer.contains("TND"));
    }

    @Test
    public void analyze_emptyClients_producesNoUnmatchedWorldEvents() {
        AgencyInsightsReport report = AgencyAnalyticsEngine.analyze(
                Collections.emptyList(), Collections.emptyList(), new Date());
        assertTrue(report.getWorldEvents().isEmpty());
        String answer = AgencyAnalyticsEngine.answerQuestion(report, "world events");
        assertTrue(answer.contains("No current seasonal world events"));
    }
}
