package com.traveldesk.app.worker;

import android.content.Context;

import androidx.work.ListenableWorker.Result;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutionException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pure unit tests for LatePaymentWorker, LatePaymentScheduler, and NotificationHelper.
 * Covers:
 * - BR-05 (15-day late window check)
 * - BR-06 / DSH-03 (late amount aggregation in TND)
 * - EXT-02 (09:00 AM daily background schedule)
 * - GC-10 & Section 9 (Zero passport or client PII in notifications)
 */
public class LatePaymentWorkerTest {

    @Mock
    private Context mockContext;

    @Mock
    private WorkerParameters mockParams;

    @Mock
    private TripRepository mockTripRepository;

    @Mock
    private NotificationHelperWrapper mockNotificationHelper;

    private Date referenceDate;
    private static final long ONE_DAY_MS = 24L * 60 * 60 * 1000L;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        // Fixed reference date: 2026-11-15 12:00:00 UTC
        referenceDate = new Date(1763208000000L);
    }

    // =========================================================================
    // 1. LatePaymentScheduler: calculateInitialDelayMillis Tests
    // =========================================================================

    @Test
    public void testCalculateInitialDelayMillis_beforeNineAm() {
        // Current time: 07:00:00.000 AM
        Calendar now = Calendar.getInstance();
        now.set(Calendar.HOUR_OF_DAY, 7);
        now.set(Calendar.MINUTE, 0);
        now.set(Calendar.SECOND, 0);
        now.set(Calendar.MILLISECOND, 0);

        long delayMillis = LatePaymentScheduler.calculateInitialDelayMillis(now, 9, 0);

        // Expected delay: exactly 2 hours = 7,200,000 ms
        long expectedDelay = 2L * 60 * 60 * 1000L;
        assertEquals(expectedDelay, delayMillis);
    }

    @Test
    public void testCalculateInitialDelayMillis_beforeNineAm_withMinutes() {
        // Current time: 08:30:00.000 AM
        Calendar now = Calendar.getInstance();
        now.set(Calendar.HOUR_OF_DAY, 8);
        now.set(Calendar.MINUTE, 30);
        now.set(Calendar.SECOND, 0);
        now.set(Calendar.MILLISECOND, 0);

        long delayMillis = LatePaymentScheduler.calculateInitialDelayMillis(now, 9, 0);

        // Expected delay: exactly 30 minutes = 1,800,000 ms
        long expectedDelay = 30L * 60 * 1000L;
        assertEquals(expectedDelay, delayMillis);
    }

    @Test
    public void testCalculateInitialDelayMillis_exactNineAm() {
        // Current time: exactly 09:00:00.000 AM
        Calendar now = Calendar.getInstance();
        now.set(Calendar.HOUR_OF_DAY, 9);
        now.set(Calendar.MINUTE, 0);
        now.set(Calendar.SECOND, 0);
        now.set(Calendar.MILLISECOND, 0);

        long delayMillis = LatePaymentScheduler.calculateInitialDelayMillis(now, 9, 0);

        // Expected delay: 0 ms (execute immediately today)
        assertEquals(0L, delayMillis);
    }

    @Test
    public void testCalculateInitialDelayMillis_afterNineAm() {
        // Current time: 10:00:00.000 AM
        Calendar now = Calendar.getInstance();
        now.set(Calendar.HOUR_OF_DAY, 10);
        now.set(Calendar.MINUTE, 0);
        now.set(Calendar.SECOND, 0);
        now.set(Calendar.MILLISECOND, 0);

        long delayMillis = LatePaymentScheduler.calculateInitialDelayMillis(now, 9, 0);

        // Expected delay: 23 hours to next day 09:00 AM = 82,800,000 ms
        long expectedDelay = 23L * 60 * 60 * 1000L;
        assertEquals(expectedDelay, delayMillis);
    }

    @Test
    public void testCalculateInitialDelayMillis_lateNight() {
        // Current time: 23:00:00.000 PM
        Calendar now = Calendar.getInstance();
        now.set(Calendar.HOUR_OF_DAY, 23);
        now.set(Calendar.MINUTE, 0);
        now.set(Calendar.SECOND, 0);
        now.set(Calendar.MILLISECOND, 0);

        long delayMillis = LatePaymentScheduler.calculateInitialDelayMillis(now, 9, 0);

        // Expected delay: 10 hours to next day 09:00 AM = 36,000,000 ms
        long expectedDelay = 10L * 60 * 60 * 1000L;
        assertEquals(expectedDelay, delayMillis);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testCalculateInitialDelayMillis_nullCalendarThrows() {
        LatePaymentScheduler.calculateInitialDelayMillis(null, 9, 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testCalculateInitialDelayMillis_invalidHourThrows() {
        Calendar now = Calendar.getInstance();
        LatePaymentScheduler.calculateInitialDelayMillis(now, 25, 0);
    }

    @Test
    public void testBuildPeriodicWorkRequest() {
        long delayMillis = 3600000L;
        PeriodicWorkRequest request = LatePaymentScheduler.buildPeriodicWorkRequest(delayMillis);
        assertNotNull(request);
        assertNotNull(request.getId());
    }

    // =========================================================================
    // 2. Notification Copy & GC-10 Privacy (Zero PII / Passport)
    // =========================================================================

    @Test
    public void testFormatNotificationMessage_singular() {
        BigDecimal amount = new BigDecimal("1250.000");
        String message = NotificationHelper.formatNotificationMessage(1, amount);

        assertEquals("You have 1 late payment to collect totaling 1,250.000 TND.", message);
    }

    @Test
    public void testFormatNotificationMessage_plural() {
        BigDecimal amount = new BigDecimal("3450.000");
        String message = NotificationHelper.formatNotificationMessage(2, amount);

        assertEquals("You have 2 late payments to collect totaling 3,450.000 TND.", message);
    }

    @Test
    public void testFormatNotificationMessage_nullAmountHandledSafely() {
        String message = NotificationHelper.formatNotificationMessage(3, null);

        assertEquals("You have 3 late payments to collect totaling 0.000 TND.", message);
    }

    @Test
    public void testNotificationDoesNotContainPassportOrSensitiveClientData() {
        // GC-10 & Section 9: Passport or sensitive client data must NEVER appear in notifications
        String message = NotificationHelper.formatNotificationMessage(2, new BigDecimal("3450.000"));

        assertFalse("Notification must not contain passport label", message.toLowerCase().contains("passport"));
        assertFalse("Notification must not contain sample passport number", message.contains("A12345678"));
        assertFalse("Notification must not contain client name", message.toLowerCase().contains("ahmed"));
        assertFalse("Notification must not contain client label", message.toLowerCase().contains("client"));
        assertTrue("Notification must mention late payment count", message.contains("2 late payments"));
        assertTrue("Notification must specify TND currency", message.contains("3,450.000 TND"));
    }

    @Test
    public void testShowNotification_zeroCountIgnored() {
        NotificationHelper helper = new NotificationHelper();
        // Should return early and not crash when count <= 0 or context null
        helper.showLatePaymentNotification(mockContext, 0, new BigDecimal("100.000"));
        helper.showLatePaymentNotification(null, 2, new BigDecimal("100.000"));
    }

    // =========================================================================
    // 3. LatePaymentWorker: doWork Execution & Verification
    // =========================================================================

    @Test
    public void testDoWork_whenLateTripsExist_triggersNotification() {
        // Trip 1: Departure in 5 days (<= 15 days), remaining balance = 2,000 TND -> LATE
        Trip trip1 = new Trip();
        trip1.setId("trip-1");
        trip1.setAgentId("agent-1");
        trip1.setClientId("client-1");
        trip1.setCountry("France");
        trip1.setCity("Paris");
        trip1.setDepartureDate(new Date(referenceDate.getTime() + 5 * ONE_DAY_MS));
        trip1.setReturnDate(new Date(referenceDate.getTime() + 10 * ONE_DAY_MS));
        trip1.setTotalPrice(new BigDecimal("3000.000"));
        trip1.setPaidAmount(new BigDecimal("1000.000"));
        trip1.setStatus(TripStatus.PENDING);

        // Trip 2: Departure in 12 days (<= 15 days), remaining balance = 1,450 TND -> LATE
        Trip trip2 = new Trip();
        trip2.setId("trip-2");
        trip2.setAgentId("agent-1");
        trip2.setClientId("client-2");
        trip2.setCountry("Italy");
        trip2.setCity("Rome");
        trip2.setDepartureDate(new Date(referenceDate.getTime() + 12 * ONE_DAY_MS));
        trip2.setReturnDate(new Date(referenceDate.getTime() + 18 * ONE_DAY_MS));
        trip2.setTotalPrice(new BigDecimal("2000.000"));
        trip2.setPaidAmount(new BigDecimal("550.000"));
        trip2.setStatus(TripStatus.PENDING);

        List<Trip> trips = Arrays.asList(trip1, trip2);
        when(mockTripRepository.getAllAgentTrips()).thenReturn(Tasks.forResult(trips));

        LatePaymentWorker worker = new LatePaymentWorker(
                mockContext,
                mockParams,
                mockTripRepository,
                mockNotificationHelper
        );
        worker.setCurrentDate(referenceDate);

        Result result = worker.doWork();

        assertEquals(Result.success(), result);

        // Verify notification helper was triggered with count = 2 and total = 3,450.000 TND
        ArgumentCaptor<Integer> countCaptor = ArgumentCaptor.forClass(Integer.class);
        ArgumentCaptor<BigDecimal> amountCaptor = ArgumentCaptor.forClass(BigDecimal.class);

        verify(mockNotificationHelper).showLatePaymentNotification(
                any(),
                countCaptor.capture(),
                amountCaptor.capture()
        );

        assertEquals(Integer.valueOf(2), countCaptor.getValue());
        BigDecimal expectedTotal = new BigDecimal("3450.000");
        assertEquals(0, expectedTotal.compareTo(amountCaptor.getValue()));
    }

    @Test
    public void testDoWork_whenZeroLateTripsExist_doesNotPostNotification() {
        // Trip 1: Departure in 30 days (> 15 days) -> NOT late
        Trip trip1 = new Trip();
        trip1.setId("trip-future");
        trip1.setAgentId("agent-1");
        trip1.setClientId("client-1");
        trip1.setCountry("Japan");
        trip1.setCity("Tokyo");
        trip1.setDepartureDate(new Date(referenceDate.getTime() + 30 * ONE_DAY_MS));
        trip1.setReturnDate(new Date(referenceDate.getTime() + 40 * ONE_DAY_MS));
        trip1.setTotalPrice(new BigDecimal("5000.000"));
        trip1.setPaidAmount(new BigDecimal("2000.000"));
        trip1.setStatus(TripStatus.CONFIRMED);

        // Trip 2: Fully paid (remaining balance = 0) -> NOT late
        Trip trip2 = new Trip();
        trip2.setId("trip-paid");
        trip2.setAgentId("agent-1");
        trip2.setClientId("client-2");
        trip2.setCountry("Spain");
        trip2.setCity("Madrid");
        trip2.setDepartureDate(new Date(referenceDate.getTime() + 5 * ONE_DAY_MS));
        trip2.setReturnDate(new Date(referenceDate.getTime() + 10 * ONE_DAY_MS));
        trip2.setTotalPrice(new BigDecimal("1500.000"));
        trip2.setPaidAmount(new BigDecimal("1500.000"));
        trip2.setStatus(TripStatus.CONFIRMED);

        List<Trip> trips = Arrays.asList(trip1, trip2);
        when(mockTripRepository.getAllAgentTrips()).thenReturn(Tasks.forResult(trips));

        LatePaymentWorker worker = new LatePaymentWorker(
                mockContext,
                mockParams,
                mockTripRepository,
                mockNotificationHelper
        );
        worker.setCurrentDate(referenceDate);

        Result result = worker.doWork();

        assertEquals(Result.success(), result);

        // Notification must NEVER be triggered when zero trips are late
        verify(mockNotificationHelper, never()).showLatePaymentNotification(any(), anyInt(), any());
    }

    @Test
    public void testDoWork_whenTripsListIsEmpty_doesNotPostNotification() {
        when(mockTripRepository.getAllAgentTrips()).thenReturn(Tasks.forResult(Collections.emptyList()));

        LatePaymentWorker worker = new LatePaymentWorker(
                mockContext,
                mockParams,
                mockTripRepository,
                mockNotificationHelper
        );
        worker.setCurrentDate(referenceDate);

        Result result = worker.doWork();

        assertEquals(Result.success(), result);
        verify(mockNotificationHelper, never()).showLatePaymentNotification(any(), anyInt(), any());
    }

    @Test
    public void testDoWork_whenTripsTaskIsNull_doesNotPostNotification() {
        when(mockTripRepository.getAllAgentTrips()).thenReturn(null);

        LatePaymentWorker worker = new LatePaymentWorker(
                mockContext,
                mockParams,
                mockTripRepository,
                mockNotificationHelper
        );
        worker.setCurrentDate(referenceDate);

        Result result = worker.doWork();

        assertEquals(Result.success(), result);
        verify(mockNotificationHelper, never()).showLatePaymentNotification(any(), anyInt(), any());
    }

    @Test
    public void testDoWork_mixedTrips_onlyLateTripsAggregated() {
        // Late trip 1: 5 days away, remaining = 500 TND
        Trip lateTrip = new Trip();
        lateTrip.setId("late-1");
        lateTrip.setDepartureDate(new Date(referenceDate.getTime() + 5 * ONE_DAY_MS));
        lateTrip.setTotalPrice(new BigDecimal("1000.000"));
        lateTrip.setPaidAmount(new BigDecimal("500.000"));

        // Non-late trip: fully paid
        Trip paidTrip = new Trip();
        paidTrip.setId("paid-1");
        paidTrip.setDepartureDate(new Date(referenceDate.getTime() + 3 * ONE_DAY_MS));
        paidTrip.setTotalPrice(new BigDecimal("2000.000"));
        paidTrip.setPaidAmount(new BigDecimal("2000.000"));

        // Non-late trip: far future (> 15 days)
        Trip futureTrip = new Trip();
        futureTrip.setId("future-1");
        futureTrip.setDepartureDate(new Date(referenceDate.getTime() + 25 * ONE_DAY_MS));
        futureTrip.setTotalPrice(new BigDecimal("3000.000"));
        futureTrip.setPaidAmount(new BigDecimal("1000.000"));

        when(mockTripRepository.getAllAgentTrips()).thenReturn(Tasks.forResult(Arrays.asList(lateTrip, paidTrip, futureTrip)));

        LatePaymentWorker worker = new LatePaymentWorker(
                mockContext,
                mockParams,
                mockTripRepository,
                mockNotificationHelper
        );
        worker.setCurrentDate(referenceDate);

        Result result = worker.doWork();

        assertEquals(Result.success(), result);

        ArgumentCaptor<Integer> countCaptor = ArgumentCaptor.forClass(Integer.class);
        ArgumentCaptor<BigDecimal> amountCaptor = ArgumentCaptor.forClass(BigDecimal.class);

        verify(mockNotificationHelper).showLatePaymentNotification(
                any(),
                countCaptor.capture(),
                amountCaptor.capture()
        );

        assertEquals(Integer.valueOf(1), countCaptor.getValue());
        assertEquals(0, new BigDecimal("500.000").compareTo(amountCaptor.getValue()));
    }

    @Test
    public void testDoWork_whenRepositoryThrowsException_returnsRetry() {
        when(mockTripRepository.getAllAgentTrips()).thenReturn(
                Tasks.forException(new RuntimeException("Simulated Firestore timeout"))
        );

        LatePaymentWorker worker = new LatePaymentWorker(
                mockContext,
                mockParams,
                mockTripRepository,
                mockNotificationHelper
        );

        Result result = worker.doWork();

        assertEquals(Result.retry(), result);
        verify(mockNotificationHelper, never()).showLatePaymentNotification(any(), anyInt(), any());
    }

    @Test
    public void testWorkerSetters() {
        LatePaymentWorker worker = new LatePaymentWorker(mockContext, mockParams);
        worker.setTripRepository(mockTripRepository);
        worker.setNotificationHelper(mockNotificationHelper);
        worker.setCurrentDate(referenceDate);

        when(mockTripRepository.getAllAgentTrips()).thenReturn(Tasks.forResult(Collections.emptyList()));

        Result result = worker.doWork();
        assertEquals(Result.success(), result);
    }
}
