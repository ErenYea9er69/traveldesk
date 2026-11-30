package com.traveldesk.app.ui.ai;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.ai.AgencyInsightsAiService;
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
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class AgencyInsightsViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Mock
    private ClientRepository mockClientRepository;

    @Mock
    private TripRepository mockTripRepository;

    @Mock
    private AgencyInsightsAiService mockAiService;

    private AgencyInsightsViewModel viewModel;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        viewModel = new AgencyInsightsViewModel(mockClientRepository, mockTripRepository, mockAiService);
    }

    @Test
    public void loadInsights_populatesReportAndAiBrief_andAnswersQuestions() {
        Date now = new Date();
        Client c1 = new Client("c1", "a1", "Salma", "98", "s@a.com",
                "Tunis", "P1", Collections.singletonList("culture"), now, now);
        Trip t1 = new Trip("t1", "a1", "c1", "Turkey", "Istanbul",
                new Date(now.getTime() + 10L * 86400000L),
                new Date(now.getTime() + 17L * 86400000L),
                new BigDecimal("3000.000"), new BigDecimal("1000.000"), TripStatus.CONFIRMED, null, now);

        Task<List<Client>> clientsTask = createSuccessTask(Collections.singletonList(c1));
        Task<List<Trip>> tripsTask = createSuccessTask(Collections.singletonList(t1));
        Task<String> briefTask = createSuccessTask("Istanbul leads agency sales with 3,000 TND.");
        Task<String> qaTask = createSuccessTask("• Tunis clients love Istanbul (Culture).");

        when(mockClientRepository.getClientsUnorderedFallback()).thenReturn(clientsTask);
        when(mockTripRepository.getAllAgentTrips()).thenReturn(tripsTask);
        when(mockAiService.generateExecutiveBrief(any())).thenReturn(briefTask);
        when(mockAiService.askQuestion(any(), any())).thenReturn(qaTask);

        viewModel.loadInsights();

        AgencyInsightsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isLoading());
        assertNotNull(state.getReport());
        assertEquals(1, state.getReport().getTotalClients());
        assertEquals("Istanbul leads agency sales with 3,000 TND.", state.getExecutiveBrief());

        viewModel.askQuestion("Client cities");
        AgencyInsightsUiState afterQa = viewModel.getUiState().getValue();
        assertNotNull(afterQa);
        assertFalse(afterQa.isAskingAi());
        assertTrue(afterQa.getQaAnswer().contains("Istanbul"));
    }

    @Test
    public void loadInsights_whenRepositoriesFail_setsErrorMessage() {
        Task<List<Client>> failClients = createFailureTask(new RuntimeException("Network error"));
        Task<List<Trip>> failTrips = createFailureTask(new RuntimeException("Network error"));
        when(mockClientRepository.getClientsUnorderedFallback()).thenReturn(failClients);
        when(mockTripRepository.getAllAgentTrips()).thenReturn(failTrips);

        viewModel.loadInsights();

        AgencyInsightsUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isLoading());
        assertEquals("Network error", state.getErrorMessage());
    }

    @SuppressWarnings("unchecked")
    private static <T> Task<T> createSuccessTask(T result) {
        Task<T> task = mock(Task.class);
        when(task.addOnSuccessListener(any())).thenAnswer(inv -> {
            OnSuccessListener<T> listener = inv.getArgument(0);
            listener.onSuccess(result);
            return task;
        });
        when(task.addOnFailureListener(any())).thenReturn(task);
        return task;
    }

    @SuppressWarnings("unchecked")
    private static <T> Task<T> createFailureTask(Exception exception) {
        Task<T> task = mock(Task.class);
        when(task.addOnSuccessListener(any())).thenReturn(task);
        when(task.addOnFailureListener(any())).thenAnswer(inv -> {
            OnFailureListener listener = inv.getArgument(0);
            listener.onFailure(exception);
            return task;
        });
        return task;
    }
}
