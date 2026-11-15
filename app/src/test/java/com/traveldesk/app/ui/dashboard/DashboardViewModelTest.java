package com.traveldesk.app.ui.dashboard;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.repository.AuthRepository;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.PaymentRepository;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;
import com.traveldesk.app.domain.model.TripWithDetails;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Comprehensive unit test suite for DashboardViewModel and DashboardUiState.
 * Covers:
 * - Client count aggregation (DSH-01)
 * - Upcoming trips count and next 5 departures sorting & IATA mapping (DSH-02)
 * - Late payments total and count aggregation (DSH-03, BR-06)
 * - Date formatting and agent greeting
 * - 6-Month monthly revenue map and total calculation (EXT-01)
 * - Logout action delegation (AUTH-04)
 */
public class DashboardViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Mock
    private ClientRepository mockClientRepository;

    @Mock
    private TripRepository mockTripRepository;

    @Mock
    private PaymentRepository mockPaymentRepository;

    @Mock
    private AuthRepository mockAuthRepository;

    private DashboardViewModel viewModel;
    private Date fixedReferenceDate;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);

        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ENGLISH);
        cal.set(2026, Calendar.NOVEMBER, 15, 10, 0, 0);
        cal.set(Calendar.MILLISECOND, 0);
        fixedReferenceDate = cal.getTime();

        viewModel = new DashboardViewModel(
                mockClientRepository,
                mockTripRepository,
                mockPaymentRepository,
                mockAuthRepository,
                fixedReferenceDate);
    }

    private static <T> Task<T> createSuccessfulTask(T result) {
        @SuppressWarnings("unchecked")
        Task<T> task = mock(Task.class);
        when(task.addOnSuccessListener(any())).thenAnswer(invocation -> {
            OnSuccessListener<T> listener = invocation.getArgument(0);
            listener.onSuccess(result);
            return task;
        });
        when(task.addOnFailureListener(any())).thenReturn(task);
        return task;
    }

    private static <T> Task<T> createFailedTask(Exception exception) {
        @SuppressWarnings("unchecked")
        Task<T> task = mock(Task.class);
        when(task.addOnSuccessListener(any())).thenReturn(task);
        when(task.addOnFailureListener(any())).thenAnswer(invocation -> {
            OnFailureListener listener = invocation.getArgument(0);
            listener.onFailure(exception);
            return task;
        });
        return task;
    }

    private Date addDays(Date date, int days) {
        Calendar c = Calendar.getInstance();
        c.setTime(date);
        c.add(Calendar.DAY_OF_YEAR, days);
        return c.getTime();
    }

    @Test
    public void testInitialState() {
        DashboardUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(0, state.getClientCount());
        assertEquals(0, state.getUpcomingTripsCount());
        assertEquals(BigDecimal.ZERO, state.getTotalLateAmount());
        assertEquals(0, state.getLateTripsCount());
        assertTrue(state.getUpcomingDepartures().isEmpty());
        assertTrue(state.getMonthlyRevenue().isEmpty());
        assertFalse(state.isLoading());
        assertFalse(state.hasError());
    }

    @Test
    public void testDateFormattingAndAgentGreeting() {
        assertEquals("Sunday 15 November", viewModel.formatDate(fixedReferenceDate));

        when(mockAuthRepository.getCurrentAgentName()).thenReturn("Amira");
        DashboardUiState stateWithAgent = DashboardUiState.success(
                10, 2, BigDecimal.ZERO, 0, Collections.emptyList(),
                Collections.emptyMap(), BigDecimal.ZERO, "Amira", "Sunday 15 November");
        assertEquals("Hello, Amira", stateWithAgent.getGreeting());
        assertEquals("Amira", stateWithAgent.getAgentName());

        DashboardUiState stateWithoutAgent = DashboardUiState.success(
                10, 2, BigDecimal.ZERO, 0, Collections.emptyList(),
                Collections.emptyMap(), BigDecimal.ZERO, null, "Sunday 15 November");
        assertEquals("Hello, Agent", stateWithoutAgent.getGreeting());
    }

    @Test
    public void testLoadDashboardData_aggregatesClientsUpcomingAndLateAmount() {
        when(mockAuthRepository.getCurrentAgentName()).thenReturn("Amira");

        // 3 Clients
        Client c1 = new Client("client-1", "agent-1", "Salma Ben Ali", "+21698111222", "salma@test.tn", "Tunis", "P111", null, null, null);
        Client c2 = new Client("client-2", "agent-1", "Karim Jebali", "+21698333444", "karim@test.tn", "Sousse", "P222", null, null, null);
        Client c3 = new Client("client-3", "agent-1", "Ines Gharbi", "+21698555666", "ines@test.tn", "Sfax", "P333", null, null, null);
        Task<List<Client>> clientsTask = createSuccessfulTask(Arrays.asList(c1, c2, c3));
        when(mockClientRepository.getClients()).thenReturn(clientsTask);

        // Trips:
        // Trip 1: departs in 7 days (Nov 22). Total 2500, Paid 500 => Remaining 2000. Late!
        Trip t1 = new Trip("trip-1", "agent-1", "client-1", "Turkey", "Istanbul",
                addDays(fixedReferenceDate, 7), addDays(fixedReferenceDate, 14),
                new BigDecimal("2500.000"), new BigDecimal("500.000"), TripStatus.PENDING, null, fixedReferenceDate);

        // Trip 2: departs in 13 days (Nov 28). Total 2000, Paid 550 => Remaining 1450. Late!
        Trip t2 = new Trip("trip-2", "agent-1", "client-2", "Morocco", "Marrakech",
                addDays(fixedReferenceDate, 13), addDays(fixedReferenceDate, 20),
                new BigDecimal("2000.000"), new BigDecimal("550.000"), TripStatus.PENDING, null, fixedReferenceDate);

        // Trip 3: departs in 35 days (Dec 20). Total 3000, Paid 800 => Remaining 2200. Not late (outside 15 days).
        Trip t3 = new Trip("trip-3", "agent-1", "client-1", "Portugal", "Lisbon",
                addDays(fixedReferenceDate, 35), addDays(fixedReferenceDate, 42),
                new BigDecimal("3000.000"), new BigDecimal("800.000"), TripStatus.PENDING, null, fixedReferenceDate);

        // Trip 4: departs in 60 days. Total 1500, fully paid => Remaining 0. Not late.
        Trip t4 = new Trip("trip-4", "agent-1", "client-3", "Italy", "Rome",
                addDays(fixedReferenceDate, 60), addDays(fixedReferenceDate, 67),
                new BigDecimal("1500.000"), new BigDecimal("1500.000"), TripStatus.CONFIRMED, null, fixedReferenceDate);

        List<Trip> allTrips = Arrays.asList(t1, t2, t3, t4);
        Task<List<Trip>> allTripsTask = createSuccessfulTask(allTrips);
        Task<List<Trip>> upcomingTripsTask = createSuccessfulTask(allTrips);
        when(mockTripRepository.getAllAgentTrips()).thenReturn(allTripsTask);
        when(mockTripRepository.getUpcomingTrips(anyInt())).thenReturn(upcomingTripsTask);

        // 6-Month Revenue Map
        Map<String, BigDecimal> revMap = new LinkedHashMap<>();
        revMap.put("2026-06", new BigDecimal("500.000"));
        revMap.put("2026-07", new BigDecimal("800.000"));
        revMap.put("2026-08", new BigDecimal("620.000"));
        revMap.put("2026-09", new BigDecimal("400.000"));
        revMap.put("2026-10", new BigDecimal("700.000"));
        revMap.put("2026-11", new BigDecimal("1800.000"));
        Task<Map<String, BigDecimal>> revenueTask = createSuccessfulTask(revMap);
        when(mockPaymentRepository.getSixMonthRevenue()).thenReturn(revenueTask);

        // Execute load
        viewModel.loadDashboardData();

        DashboardUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isLoading());
        assertFalse(state.hasError());

        // DSH-01: Client count
        assertEquals(3, state.getClientCount());

        // DSH-02: Upcoming trips count
        assertEquals(4, state.getUpcomingTripsCount());

        // DSH-03 & BR-06: Late amount: 2000 + 1450 = 3450 TND
        assertEquals(new BigDecimal("3450.000"), state.getTotalLateAmount());
        assertEquals(2, state.getLateTripsCount());
        assertTrue(state.hasLatePayments());

        // EXT-01: 6-Month revenue total
        assertEquals(new BigDecimal("4820.000"), state.getTotalRevenue());
        assertEquals(6, state.getMonthlyRevenue().size());

        // Departures list
        assertEquals(4, state.getUpcomingDepartures().size());
        TripWithDetails dep1 = state.getUpcomingDepartures().get(0);
        assertEquals("Istanbul", dep1.getTrip().getCity());
        assertEquals("IST", dep1.getDestinationCode());
        assertEquals("Salma Ben Ali", dep1.getClientName());
        assertEquals(new BigDecimal("2000.000"), dep1.getRemainingBalance());
        assertTrue(dep1.isLate());
    }

    @Test
    public void testNextDepartures_sortedAscendingAndLimitedToFive() {
        when(mockAuthRepository.getCurrentAgentName()).thenReturn("Amira");

        Client c = new Client("c-1", "agent-1", "Salma Ben Ali", "+21698111222", "salma@test.tn", "Tunis", "P1", null, null, null);
        Task<List<Client>> clientsTask = createSuccessfulTask(Collections.singletonList(c));
        when(mockClientRepository.getClients()).thenReturn(clientsTask);

        // Create 7 trips in unsorted order
        List<Trip> unsortedTrips = new ArrayList<>();
        unsortedTrips.add(new Trip("t-5", "agent-1", "c-1", "Oman", "Muscat", addDays(fixedReferenceDate, 50), addDays(fixedReferenceDate, 57), new BigDecimal("1000"), BigDecimal.ZERO, TripStatus.PENDING, null, null));
        unsortedTrips.add(new Trip("t-1", "agent-1", "c-1", "Turkey", "Istanbul", addDays(fixedReferenceDate, 5), addDays(fixedReferenceDate, 12), new BigDecimal("1000"), BigDecimal.ZERO, TripStatus.PENDING, null, null));
        unsortedTrips.add(new Trip("t-3", "agent-1", "c-1", "Portugal", "Lisbon", addDays(fixedReferenceDate, 20), addDays(fixedReferenceDate, 27), new BigDecimal("1000"), BigDecimal.ZERO, TripStatus.PENDING, null, null));
        unsortedTrips.add(new Trip("t-7", "agent-1", "c-1", "Egypt", "Cairo", addDays(fixedReferenceDate, 80), addDays(fixedReferenceDate, 87), new BigDecimal("1000"), BigDecimal.ZERO, TripStatus.PENDING, null, null));
        unsortedTrips.add(new Trip("t-2", "agent-1", "c-1", "Morocco", "Marrakech", addDays(fixedReferenceDate, 10), addDays(fixedReferenceDate, 17), new BigDecimal("1000"), BigDecimal.ZERO, TripStatus.PENDING, null, null));
        unsortedTrips.add(new Trip("t-6", "agent-1", "c-1", "UAE", "Dubai", addDays(fixedReferenceDate, 70), addDays(fixedReferenceDate, 77), new BigDecimal("1000"), BigDecimal.ZERO, TripStatus.PENDING, null, null));
        unsortedTrips.add(new Trip("t-4", "agent-1", "c-1", "Italy", "Rome", addDays(fixedReferenceDate, 35), addDays(fixedReferenceDate, 42), new BigDecimal("1000"), BigDecimal.ZERO, TripStatus.PENDING, null, null));

        Task<List<Trip>> allTripsTask = createSuccessfulTask(unsortedTrips);
        Task<List<Trip>> upcomingTripsTask = createSuccessfulTask(unsortedTrips);
        Task<Map<String, BigDecimal>> revenueTask = createSuccessfulTask(Collections.emptyMap());

        when(mockTripRepository.getAllAgentTrips()).thenReturn(allTripsTask);
        when(mockTripRepository.getUpcomingTrips(anyInt())).thenReturn(upcomingTripsTask);
        when(mockPaymentRepository.getSixMonthRevenue()).thenReturn(revenueTask);

        viewModel.loadDashboardData();

        DashboardUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        // Total upcoming is 7
        assertEquals(7, state.getUpcomingTripsCount());

        // But upcoming departures list is capped at top 5
        List<TripWithDetails> departures = state.getUpcomingDepartures();
        assertEquals(5, departures.size());

        // Verified sorted ascending by departure date: t-1 (Istanbul), t-2 (Marrakech), t-3 (Lisbon), t-4 (Rome), t-5 (Muscat)
        assertEquals("Istanbul", departures.get(0).getTrip().getCity());
        assertEquals("IST", departures.get(0).getDestinationCode());

        assertEquals("Marrakech", departures.get(1).getTrip().getCity());
        assertEquals("RAK", departures.get(1).getDestinationCode());

        assertEquals("Lisbon", departures.get(2).getTrip().getCity());
        assertEquals("LIS", departures.get(2).getDestinationCode());

        assertEquals("Rome", departures.get(3).getTrip().getCity());
        assertEquals("FCO", departures.get(3).getDestinationCode());

        assertEquals("Muscat", departures.get(4).getTrip().getCity());
        assertEquals("MCT", departures.get(4).getDestinationCode());
    }

    @Test
    public void testZeroLatePayments_stateReflectsZero() {
        when(mockAuthRepository.getCurrentAgentName()).thenReturn("Amira");

        Task<List<Client>> clientsTask = createSuccessfulTask(Collections.emptyList());
        Task<List<Trip>> allTripsTask = createSuccessfulTask(Collections.emptyList());
        Task<List<Trip>> upcomingTripsTask = createSuccessfulTask(Collections.emptyList());
        Task<Map<String, BigDecimal>> revenueTask = createSuccessfulTask(Collections.emptyMap());

        when(mockClientRepository.getClients()).thenReturn(clientsTask);
        when(mockTripRepository.getAllAgentTrips()).thenReturn(allTripsTask);
        when(mockTripRepository.getUpcomingTrips(anyInt())).thenReturn(upcomingTripsTask);
        when(mockPaymentRepository.getSixMonthRevenue()).thenReturn(revenueTask);

        viewModel.loadDashboardData();

        DashboardUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals(0, state.getTotalLateAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, state.getLateTripsCount());
        assertFalse(state.hasLatePayments());
        assertFalse(state.hasUpcomingDepartures());
        assertEquals(0, state.getClientCount());
        assertEquals(0, state.getUpcomingTripsCount());
    }

    @Test
    public void testLoadDashboardData_failureSetsErrorState() {
        when(mockAuthRepository.getCurrentAgentName()).thenReturn("Amira");

        Task<List<Client>> clientsTask = createFailedTask(new RuntimeException("Network timeout"));
        Task<List<Trip>> allTripsTask = createFailedTask(new RuntimeException("Network timeout"));
        Task<List<Trip>> upcomingTripsTask = createFailedTask(new RuntimeException("Network timeout"));
        Task<Map<String, BigDecimal>> revenueTask = createFailedTask(new RuntimeException("Network timeout"));

        when(mockClientRepository.getClients()).thenReturn(clientsTask);
        when(mockTripRepository.getAllAgentTrips()).thenReturn(allTripsTask);
        when(mockTripRepository.getUpcomingTrips(anyInt())).thenReturn(upcomingTripsTask);
        when(mockPaymentRepository.getSixMonthRevenue()).thenReturn(revenueTask);

        viewModel.loadDashboardData();

        DashboardUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertTrue(state.hasError());
        assertEquals("Network timeout", state.getErrorMessage());
    }

    @Test
    public void testLogout_callsAuthRepositoryLogout() {
        viewModel.logout();
        verify(mockAuthRepository).logout();
    }
}
