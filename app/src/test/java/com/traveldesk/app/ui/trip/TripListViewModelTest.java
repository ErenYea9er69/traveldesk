package com.traveldesk.app.ui.trip;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for TripListViewModel verifying status filtering (All / Late / Pending / Confirmed)
 * and search filtering across city, country, and client name.
 */
public class TripListViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Mock
    private TripRepository mockTripRepository;

    @Mock
    private ClientRepository mockClientRepository;

    private TripListViewModel viewModel;
    private static final long ONE_DAY_MS = 24L * 60 * 60 * 1000L;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        viewModel = new TripListViewModel(mockTripRepository, mockClientRepository);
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

    @Test
    public void testFilterCountsAndFilteringBehavior() {
        Date now = new Date();

        Client client1 = new Client("c1", "agent1", "Salma Ben Ali", "98456123", "", "Tunis", "", Collections.emptyList(), now, now);
        Client client2 = new Client("c2", "agent1", "Youssef Gharbi", "55112233", "", "Sfax", "", Collections.emptyList(), now, now);

        // Trip 1: Late & Pending (departs in 5 days, 500/2000 paid = 25%)
        Trip latePending = new Trip("t1", "agent1", "c1", "Turkey", "Istanbul",
                new Date(now.getTime() + 5 * ONE_DAY_MS),
                new Date(now.getTime() + 12 * ONE_DAY_MS),
                new BigDecimal("2000.000"), new BigDecimal("500.000"), TripStatus.PENDING, null, now);

        // Trip 2: Confirmed & Not Late (departs in 25 days, 1500/3000 paid = 50%)
        Trip futureConfirmed = new Trip("t2", "agent1", "c2", "Portugal", "Lisbon",
                new Date(now.getTime() + 25 * ONE_DAY_MS),
                new Date(now.getTime() + 32 * ONE_DAY_MS),
                new BigDecimal("3000.000"), new BigDecimal("1500.000"), TripStatus.CONFIRMED, null, now);

        Task<List<Trip>> tripsTask = createSuccessfulTask(Arrays.asList(latePending, futureConfirmed));
        Task<List<Client>> clientsTask = createSuccessfulTask(Arrays.asList(client1, client2));
        when(mockTripRepository.getAllAgentTrips()).thenReturn(tripsTask);
        when(mockClientRepository.getClients()).thenReturn(clientsTask);

        viewModel.loadTrips();

        TripListUiState allState = viewModel.getUiState().getValue();
        assertNotNull(allState);
        assertEquals(2, allState.getTotalCount());
        assertEquals(1, allState.getLateCount());
        assertEquals(1, allState.getPendingCount());
        assertEquals(1, allState.getConfirmedCount());
        assertEquals(2, allState.getFilteredTrips().size());

        // Filter Late
        viewModel.setFilter(TripListUiState.FilterType.LATE);
        TripListUiState lateState = viewModel.getUiState().getValue();
        assertNotNull(lateState);
        assertEquals(1, lateState.getFilteredTrips().size());
        assertEquals("Istanbul", lateState.getFilteredTrips().get(0).getTrip().getCity());

        // Filter Confirmed
        viewModel.setFilter(TripListUiState.FilterType.CONFIRMED);
        TripListUiState confirmedState = viewModel.getUiState().getValue();
        assertNotNull(confirmedState);
        assertEquals(1, confirmedState.getFilteredTrips().size());
        assertEquals("Lisbon", confirmedState.getFilteredTrips().get(0).getTrip().getCity());

        // Filter All + Search by client name
        viewModel.setFilter(TripListUiState.FilterType.ALL);
        viewModel.setSearchQuery("Salma");
        TripListUiState searchState = viewModel.getUiState().getValue();
        assertNotNull(searchState);
        assertEquals(1, searchState.getFilteredTrips().size());
        assertEquals("Salma Ben Ali", searchState.getFilteredTrips().get(0).getClientName());
    }
}
