package com.traveldesk.app.domain.model;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for domain models: TripStatus, PaymentMethod, Client, Trip, Payment, AISuggestion.
 * Zero Android/Firebase dependencies.
 */
public class DomainModelsTest {

    // =========================================================================
    // TripStatus Enum Tests
    // =========================================================================

    @Test
    public void testTripStatusEnum() {
        assertEquals("pending", TripStatus.PENDING.getValue());
        assertEquals("confirmed", TripStatus.CONFIRMED.getValue());
        assertEquals("completed", TripStatus.COMPLETED.getValue());

        assertEquals(TripStatus.PENDING, TripStatus.fromString("pending"));
        assertEquals(TripStatus.PENDING, TripStatus.fromString("PENDING"));
        assertEquals(TripStatus.CONFIRMED, TripStatus.fromString("confirmed"));
        assertEquals(TripStatus.CONFIRMED, TripStatus.fromString("CONFIRMED"));
        assertEquals(TripStatus.COMPLETED, TripStatus.fromString("completed"));
        assertEquals(TripStatus.COMPLETED, TripStatus.fromString("COMPLETED"));

        assertNull(TripStatus.fromString(null));
        assertNull(TripStatus.fromString("   "));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testTripStatusUnknownThrows() {
        TripStatus.fromString("invalid_status");
    }

    // =========================================================================
    // PaymentMethod Enum Tests
    // =========================================================================

    @Test
    public void testPaymentMethodEnum() {
        assertEquals("cash", PaymentMethod.CASH.getValue());
        assertEquals("card", PaymentMethod.CARD.getValue());
        assertEquals("transfer", PaymentMethod.TRANSFER.getValue());

        assertEquals(PaymentMethod.CASH, PaymentMethod.fromString("cash"));
        assertEquals(PaymentMethod.CASH, PaymentMethod.fromString("CASH"));
        assertEquals(PaymentMethod.CARD, PaymentMethod.fromString("card"));
        assertEquals(PaymentMethod.CARD, PaymentMethod.fromString("CARD"));
        assertEquals(PaymentMethod.TRANSFER, PaymentMethod.fromString("transfer"));
        assertEquals(PaymentMethod.TRANSFER, PaymentMethod.fromString("TRANSFER"));

        assertNull(PaymentMethod.fromString(null));
        assertNull(PaymentMethod.fromString("   "));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testPaymentMethodUnknownThrows() {
        PaymentMethod.fromString("bitcoin");
    }

    // =========================================================================
    // Client Model Tests
    // =========================================================================

    @Test
    public void testClientModel() {
        Date created = new Date(1000000L);
        Date updated = new Date(2000000L);
        List<String> tastes = Arrays.asList("Beach", "Culture");

        Client client = new Client("c1", "agent1", "Sami Ben Ali", "+21698123456",
                "sami@example.com", "Tunis", "T12345678", tastes, created, updated);

        assertEquals("c1", client.getId());
        assertEquals("agent1", client.getAgentId());
        assertEquals("Sami Ben Ali", client.getFullName());
        assertEquals("+21698123456", client.getPhone());
        assertEquals("sami@example.com", client.getEmail());
        assertEquals("Tunis", client.getCity());
        assertEquals("T12345678", client.getPassportNumber());
        assertEquals(2, client.getTastes().size());
        assertEquals(created, client.getCreatedAt());
        assertEquals(updated, client.getUpdatedAt());

        // Test equality based on id & agentId
        Client clientSame = new Client();
        clientSame.setId("c1");
        clientSame.setAgentId("agent1");
        assertEquals(client, clientSame);
        assertEquals(client.hashCode(), clientSame.hashCode());

        Client clientDifferent = new Client();
        clientDifferent.setId("c2");
        clientDifferent.setAgentId("agent1");
        assertNotEquals(client, clientDifferent);

        // Test no-arg constructor and setters
        Client emptyClient = new Client();
        assertNotNull(emptyClient.getTastes());
        emptyClient.setId("c3");
        emptyClient.setAgentId("agent2");
        emptyClient.setFullName("Leila Trabelsi");
        emptyClient.setPhone("+21698765432");
        emptyClient.setEmail("leila@example.com");
        emptyClient.setCity("Sousse");
        emptyClient.setPassportNumber("P87654321");
        emptyClient.setTastes(Collections.singletonList("Adventure"));
        emptyClient.setCreatedAt(created);
        emptyClient.setUpdatedAt(updated);

        assertEquals("c3", emptyClient.getId());
        assertEquals("Leila Trabelsi", emptyClient.getFullName());
        assertEquals(1, emptyClient.getTastes().size());
        assertTrue(emptyClient.toString().contains("c3"));
    }

    // =========================================================================
    // Trip Model Tests
    // =========================================================================

    @Test
    public void testTripModel() {
        Date departure = new Date(3000000L);
        Date returnDate = new Date(4000000L);
        Date created = new Date(1000000L);
        BigDecimal totalPrice = new BigDecimal("3500.000");
        BigDecimal paidAmount = new BigDecimal("1200.000");

        Trip trip = new Trip("t1", "agent1", "c1", "Turkey", "Istanbul",
                departure, returnDate, totalPrice, paidAmount,
                TripStatus.CONFIRMED, "sugg1", created);

        assertEquals("t1", trip.getId());
        assertEquals("agent1", trip.getAgentId());
        assertEquals("c1", trip.getClientId());
        assertEquals("Turkey", trip.getCountry());
        assertEquals("Istanbul", trip.getCity());
        assertEquals(departure, trip.getDepartureDate());
        assertEquals(returnDate, trip.getReturnDate());
        assertEquals(totalPrice, trip.getTotalPrice());
        assertEquals(paidAmount, trip.getPaidAmount());
        assertEquals(TripStatus.CONFIRMED, trip.getStatus());
        assertEquals("sugg1", trip.getSourceSuggestionId());
        assertEquals(created, trip.getCreatedAt());

        // Default constructor
        Trip defaultTrip = new Trip();
        assertEquals(TripStatus.PENDING, defaultTrip.getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(defaultTrip.getPaidAmount()));

        defaultTrip.setId("t1");
        defaultTrip.setAgentId("agent1");
        assertEquals(trip, defaultTrip);
        assertEquals(trip.hashCode(), defaultTrip.hashCode());

        defaultTrip.setCountry("Italy");
        defaultTrip.setCity("Rome");
        defaultTrip.setDepartureDate(departure);
        defaultTrip.setReturnDate(returnDate);
        defaultTrip.setTotalPrice(totalPrice);
        defaultTrip.setPaidAmount(paidAmount);
        defaultTrip.setStatus(TripStatus.PENDING);
        defaultTrip.setClientId("c1");
        defaultTrip.setSourceSuggestionId("sugg2");
        defaultTrip.setCreatedAt(created);

        assertEquals("Italy", defaultTrip.getCountry());
        assertEquals("Rome", defaultTrip.getCity());
        assertTrue(defaultTrip.toString().contains("Rome"));
    }

    // =========================================================================
    // Payment Model Tests
    // =========================================================================

    @Test
    public void testPaymentModel() {
        Date payDate = new Date(2000000L);
        Date created = new Date(1000000L);
        BigDecimal amount = new BigDecimal("500.000");

        Payment payment = new Payment("p1", "agent1", "c1", "t1", amount, payDate, PaymentMethod.CARD, created);

        assertEquals("p1", payment.getId());
        assertEquals("agent1", payment.getAgentId());
        assertEquals("c1", payment.getClientId());
        assertEquals("t1", payment.getTripId());
        assertEquals(amount, payment.getAmount());
        assertEquals(payDate, payment.getDate());
        assertEquals(PaymentMethod.CARD, payment.getMethod());
        assertEquals(created, payment.getCreatedAt());

        // Default constructor
        Payment defaultPayment = new Payment();
        assertEquals(PaymentMethod.CASH, defaultPayment.getMethod());
        assertEquals(0, BigDecimal.ZERO.compareTo(defaultPayment.getAmount()));

        defaultPayment.setId("p1");
        defaultPayment.setAgentId("agent1");
        assertEquals(payment, defaultPayment);

        defaultPayment.setClientId("c1");
        defaultPayment.setTripId("t1");
        defaultPayment.setAmount(amount);
        defaultPayment.setDate(payDate);
        defaultPayment.setMethod(PaymentMethod.TRANSFER);
        defaultPayment.setCreatedAt(created);

        assertEquals(PaymentMethod.TRANSFER, defaultPayment.getMethod());
        assertTrue(defaultPayment.toString().contains("p1"));
    }

    // =========================================================================
    // AISuggestion Model Tests
    // =========================================================================

    @Test
    public void testAISuggestionModel() {
        Date created = new Date(1000000L);
        BigDecimal budget = new BigDecimal("2500.000");
        BigDecimal estimatedPrice = new BigDecimal("2300.000");

        AISuggestion suggestion = new AISuggestion("s1", "agent1", "c1", budget, "Spring",
                7, 2, "Spain", "Barcelona", "Great cultural sights", estimatedPrice, "t1", created);

        assertEquals("s1", suggestion.getId());
        assertEquals("agent1", suggestion.getAgentId());
        assertEquals("c1", suggestion.getClientId());
        assertEquals(budget, suggestion.getBudget());
        assertEquals("Spring", suggestion.getSeason());
        assertEquals(7, suggestion.getDurationDays());
        assertEquals(2, suggestion.getTravelers());
        assertEquals("Spain", suggestion.getCountry());
        assertEquals("Barcelona", suggestion.getCity());
        assertEquals("Great cultural sights", suggestion.getReason());
        assertEquals(estimatedPrice, suggestion.getEstimatedPrice());
        assertEquals("t1", suggestion.getConvertedTripId());
        assertEquals(created, suggestion.getCreatedAt());
        assertTrue(suggestion.isConverted());

        // Unconverted
        AISuggestion unconverted = new AISuggestion();
        assertFalse(unconverted.isConverted());
        unconverted.setConvertedTripId("  ");
        assertFalse(unconverted.isConverted());

        unconverted.setId("s1");
        unconverted.setAgentId("agent1");
        assertEquals(suggestion, unconverted);

        unconverted.setClientId("c1");
        unconverted.setBudget(budget);
        unconverted.setSeason("Summer");
        unconverted.setDurationDays(10);
        unconverted.setTravelers(1);
        unconverted.setCountry("Morocco");
        unconverted.setCity("Marrakech");
        unconverted.setReason("Exotic market atmosphere");
        unconverted.setEstimatedPrice(estimatedPrice);
        unconverted.setCreatedAt(created);

        assertEquals("Marrakech", unconverted.getCity());
        assertTrue(unconverted.toString().contains("Marrakech"));
    }
}
