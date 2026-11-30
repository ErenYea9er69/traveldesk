package com.traveldesk.app.ui.trip;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.PaymentRepository;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.PaymentMethod;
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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ClientTripPaymentViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Mock
    private TripRepository mockTripRepository;
    @Mock
    private ClientRepository mockClientRepository;
    @Mock
    private PaymentRepository mockPaymentRepository;

    private ClientTripPaymentViewModel viewModel;
    private static final String TRIP_ID = "trip_1";
    private static final String CLIENT_1 = "client_salma";
    private static final String CLIENT_2 = "client_youssef";

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        viewModel = new ClientTripPaymentViewModel(mockTripRepository, mockClientRepository, mockPaymentRepository);
    }

    @Test
    public void load_isolatesPaymentsPerTravelerAndSummarizesMethods() {
        Date now = new Date();
        Date dep = new Date(now.getTime() + 20L * 86400000L);
        Date ret = new Date(now.getTime() + 27L * 86400000L);

        Trip trip = new Trip(TRIP_ID, "a1", CLIENT_1, "Turkey", "Istanbul", dep, ret,
                new BigDecimal("6000.000"), new BigDecimal("4000.000"), TripStatus.CONFIRMED, null, now);
        trip.setUnitPrice(new BigDecimal("3000.000"));
        trip.setMaxTravelers(4);
        trip.setParticipantIds(Arrays.asList(CLIENT_1, CLIENT_2));

        Client c2 = new Client(CLIENT_2, "a1", "Youssef", "55", "y@m.com",
                "Sfax", "P2", Collections.emptyList(), now, now);

        Payment pSalma = new Payment("p1", "a1", CLIENT_1, TRIP_ID,
                new BigDecimal("3000.000"), now, PaymentMethod.CASH, now);
        Payment pYoussef = new Payment("p2", "a1", CLIENT_2, TRIP_ID,
                new BigDecimal("1000.000"), now, PaymentMethod.TRANSFER, now);

        Task<Trip> tripTask = createSuccessTask(trip);
        Task<Client> clientTask = createSuccessTask(c2);
        Task<List<Payment>> paymentsTask = createSuccessTask(Arrays.asList(pSalma, pYoussef));

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockClientRepository.getClientById(CLIENT_2)).thenReturn(clientTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);

        viewModel.load(TRIP_ID, CLIENT_2);

        ClientTripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertFalse(state.isLoading());
        assertEquals(1, state.getClientPayments().size());
        assertEquals(0, new BigDecimal("3000.000").compareTo(state.getClientTotalDue()));
        assertEquals(0, new BigDecimal("1000.000").compareTo(state.getClientPaid()));
        assertEquals(0, new BigDecimal("2000.000").compareTo(state.getClientRemaining()));
        assertFalse(state.isPaymentDone());
        assertEquals("Bank Transfer", state.getMethodsSummary());
    }

    @Test
    public void markPaymentDone_logsExactRemainingForThatClient() {
        Date now = new Date();
        Date dep = new Date(now.getTime() + 20L * 86400000L);
        Date ret = new Date(now.getTime() + 27L * 86400000L);

        Trip trip = new Trip(TRIP_ID, "a1", CLIENT_2, "Turkey", "Istanbul", dep, ret,
                new BigDecimal("3000.000"), new BigDecimal("1000.000"), TripStatus.CONFIRMED, null, now);
        trip.setUnitPrice(new BigDecimal("3000.000"));
        Client c2 = new Client(CLIENT_2, "a1", "Youssef", "55", "y@m.com",
                "Sfax", "P2", Collections.emptyList(), now, now);
        Payment p1 = new Payment("p2", "a1", CLIENT_2, TRIP_ID,
                new BigDecimal("1000.000"), now, PaymentMethod.CARD, now);

        Task<Trip> tripTask = createSuccessTask(trip);
        Task<Client> clientTask = createSuccessTask(c2);
        Task<List<Payment>> paymentsTask = createSuccessTask(Collections.singletonList(p1));
        Task<String> payTask = createSuccessTask("p3");

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockClientRepository.getClientById(CLIENT_2)).thenReturn(clientTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);
        when(mockPaymentRepository.logPaymentTransaction(eq(TRIP_ID), eq(CLIENT_2), eq(new BigDecimal("2000.000")), eq(PaymentMethod.CASH), any()))
                .thenReturn(payTask);

        viewModel.load(TRIP_ID, CLIENT_2);
        viewModel.markPaymentDone(PaymentMethod.CASH, now);

        verify(mockPaymentRepository).logPaymentTransaction(
                eq(TRIP_ID), eq(CLIENT_2), eq(new BigDecimal("2000.000")), eq(PaymentMethod.CASH), any());
    }

    @Test
    public void logClientPayment_exceedsShare_setsError() {
        Date now = new Date();
        Date dep = new Date(now.getTime() + 20L * 86400000L);
        Date ret = new Date(now.getTime() + 27L * 86400000L);

        Trip trip = new Trip(TRIP_ID, "a1", CLIENT_2, "Turkey", "Istanbul", dep, ret,
                new BigDecimal("3000.000"), new BigDecimal("2000.000"), TripStatus.CONFIRMED, null, now);
        trip.setUnitPrice(new BigDecimal("3000.000"));
        Client c2 = new Client(CLIENT_2, "a1", "Youssef", "55", "y@m.com",
                "Sfax", "P2", Collections.emptyList(), now, now);
        Payment p1 = new Payment("p2", "a1", CLIENT_2, TRIP_ID,
                new BigDecimal("2000.000"), now, PaymentMethod.CASH, now);

        Task<Trip> tripTask = createSuccessTask(trip);
        Task<Client> clientTask = createSuccessTask(c2);
        Task<List<Payment>> paymentsTask = createSuccessTask(Collections.singletonList(p1));

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockClientRepository.getClientById(CLIENT_2)).thenReturn(clientTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);

        viewModel.load(TRIP_ID, CLIENT_2);
        viewModel.logClientPayment("1500", now, PaymentMethod.CARD);

        ClientTripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("Traveler must pay the exact trip amount of 1,000 TND.", state.getErrorMessage());
        verify(mockPaymentRepository, never()).logPaymentTransaction(any(), any(), any(), any(), any());
    }

    @Test
    public void logClientPayment_lessThanRemaining_setsExactAmountError() {
        Date now = new Date();
        Date dep = new Date(now.getTime() + 20L * 86400000L);
        Date ret = new Date(now.getTime() + 27L * 86400000L);

        Trip trip = new Trip(TRIP_ID, "a1", CLIENT_2, "Turkey", "Istanbul", dep, ret,
                new BigDecimal("3000.000"), BigDecimal.ZERO, TripStatus.PENDING, null, now);
        trip.setUnitPrice(new BigDecimal("3000.000"));
        Client c2 = new Client(CLIENT_2, "a1", "Youssef", "55", "y@m.com",
                "Sfax", "P2", Collections.emptyList(), now, now);

        Task<Trip> tripTask = createSuccessTask(trip);
        Task<Client> clientTask = createSuccessTask(c2);
        Task<List<Payment>> paymentsTask = createSuccessTask(Collections.emptyList());

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockClientRepository.getClientById(CLIENT_2)).thenReturn(clientTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);

        viewModel.load(TRIP_ID, CLIENT_2);
        viewModel.logClientPayment("1000", now, PaymentMethod.CASH);

        ClientTripPaymentUiState state = viewModel.getUiState().getValue();
        assertNotNull(state);
        assertEquals("Traveler must pay the exact trip amount of 3,000 TND.", state.getErrorMessage());
        verify(mockPaymentRepository, never()).logPaymentTransaction(any(), any(), any(), any(), any());
    }

    @Test
    public void markNotPaid_deletesClientPayments() {
        Date now = new Date();
        Date dep = new Date(now.getTime() + 20L * 86400000L);
        Date ret = new Date(now.getTime() + 27L * 86400000L);

        Trip trip = new Trip(TRIP_ID, "a1", CLIENT_2, "Turkey", "Istanbul", dep, ret,
                new BigDecimal("3000.000"), new BigDecimal("3000.000"), TripStatus.CONFIRMED, null, now);
        trip.setUnitPrice(new BigDecimal("3000.000"));
        Client c2 = new Client(CLIENT_2, "a1", "Youssef", "55", "y@m.com",
                "Sfax", "P2", Collections.emptyList(), now, now);
        Payment p1 = new Payment("pay_done_1", "a1", CLIENT_2, TRIP_ID,
                new BigDecimal("3000.000"), now, PaymentMethod.CASH, now);

        Task<Trip> tripTask = createSuccessTask(trip);
        Task<Client> clientTask = createSuccessTask(c2);
        Task<List<Payment>> paymentsTask = createSuccessTask(Collections.singletonList(p1));
        Task<Void> deleteTask = createSuccessTask(null);

        when(mockTripRepository.getTripById(TRIP_ID)).thenReturn(tripTask);
        when(mockClientRepository.getClientById(CLIENT_2)).thenReturn(clientTask);
        when(mockPaymentRepository.getPaymentsByTripId(TRIP_ID)).thenReturn(paymentsTask);
        when(mockPaymentRepository.deletePaymentTransaction(TRIP_ID, "pay_done_1")).thenReturn(deleteTask);

        viewModel.load(TRIP_ID, CLIENT_2);
        viewModel.markNotPaid();

        verify(mockPaymentRepository).deletePaymentTransaction(TRIP_ID, "pay_done_1");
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
}
