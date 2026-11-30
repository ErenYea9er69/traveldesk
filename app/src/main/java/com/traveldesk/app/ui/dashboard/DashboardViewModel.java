package com.traveldesk.app.ui.dashboard;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.repository.AuthRepository;
import com.traveldesk.app.data.repository.AuthRepositoryImpl;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.ClientRepositoryImpl;
import com.traveldesk.app.data.repository.PaymentRepository;
import com.traveldesk.app.data.repository.PaymentRepositoryImpl;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.data.repository.TripRepositoryImpl;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripWithDetails;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * ViewModel orchestrating data aggregation for DashboardActivity:
 * - Client count (DSH-01)
 * - Upcoming trips count & next 5 departures (DSH-02)
 * - Late payments alert card (DSH-03, BR-06)
 * - 6-month revenue bar chart (EXT-01)
 * - Session and agent greeting
 */
public class DashboardViewModel extends ViewModel {

    public static final String DATE_PATTERN = "EEEE d MMMM";

    private final ClientRepository clientRepository;
    private final TripRepository tripRepository;
    private final PaymentRepository paymentRepository;
    private final AuthRepository authRepository;

    private final MutableLiveData<DashboardUiState> uiState;
    private Date overrideDate;

    /**
     * Default constructor for Android runtime.
     */
    public DashboardViewModel() {
        this(new ClientRepositoryImpl(),
                new TripRepositoryImpl(),
                new PaymentRepositoryImpl(),
                new AuthRepositoryImpl());
    }

    /**
     * Dependency injection constructor for unit testing.
     */
    public DashboardViewModel(@NonNull ClientRepository clientRepository,
                              @NonNull TripRepository tripRepository,
                              @NonNull PaymentRepository paymentRepository,
                              @NonNull AuthRepository authRepository) {
        this(clientRepository, tripRepository, paymentRepository, authRepository, null);
    }

    /**
     * Full dependency injection constructor with injectable reference date.
     */
    public DashboardViewModel(@NonNull ClientRepository clientRepository,
                              @NonNull TripRepository tripRepository,
                              @NonNull PaymentRepository paymentRepository,
                              @NonNull AuthRepository authRepository,
                              @Nullable Date overrideDate) {
        this.clientRepository = Objects.requireNonNull(clientRepository, "clientRepository cannot be null");
        this.tripRepository = Objects.requireNonNull(tripRepository, "tripRepository cannot be null");
        this.paymentRepository = Objects.requireNonNull(paymentRepository, "paymentRepository cannot be null");
        this.authRepository = Objects.requireNonNull(authRepository, "authRepository cannot be null");
        this.overrideDate = overrideDate;
        this.uiState = new MutableLiveData<>(DashboardUiState.initial());
    }

    /**
     * Exposes immutable LiveData observing dashboard state.
     */
    public LiveData<DashboardUiState> getUiState() {
        return uiState;
    }

    /**
     * Sets reference date used for date calculations and formatting (useful for tests).
     */
    public void setCurrentDate(@Nullable Date date) {
        this.overrideDate = date;
    }

    /**
     * Returns current effective reference date.
     */
    @NonNull
    public Date getCurrentDate() {
        return overrideDate != null ? overrideDate : new Date();
    }

    /**
     * Formats a date matching the prototype format (e.g. "Sunday 15 November").
     */
    @NonNull
    public String formatDate(@NonNull Date date) {
        return new SimpleDateFormat(DATE_PATTERN, Locale.ENGLISH).format(date);
    }

    /**
     * Terminates the current agent session (AUTH-04).
     */
    public void logout() {
        authRepository.logout();
    }

    @Nullable
    public com.traveldesk.app.domain.model.Agent getCurrentAgent() {
        return authRepository.getCurrentAgent();
    }

    /**
     * Aggregates dashboard data from all repositories (DSH-01 to DSH-05, EXT-01).
     */
    public void loadDashboardData() {
        Date now = getCurrentDate();
        String formattedDate = formatDate(now);
        String agentName = authRepository.getCurrentAgentName();

        updateState(DashboardUiState.loading(agentName, formattedDate));

        Task<List<Client>> clientTask = clientRepository.getClients();
        Task<List<Trip>> allTripsTask = tripRepository.getAllAgentTrips();
        Task<List<Trip>> upcomingTripsTask = tripRepository.getUpcomingTrips(0);
        Task<Map<String, BigDecimal>> revenueTask = paymentRepository.getSixMonthRevenue();

        final Object lock = new Object();
        final int TOTAL_TASKS = 4;
        final int[] completedCount = new int[]{0};
        final boolean[] anyFailed = new boolean[]{false};
        final String[] firstError = new String[]{null};

        @SuppressWarnings("unchecked")
        final List<Client>[] clientsHolder = new List[]{Collections.emptyList()};
        @SuppressWarnings("unchecked")
        final List<Trip>[] allTripsHolder = new List[]{Collections.emptyList()};
        @SuppressWarnings("unchecked")
        final List<Trip>[] upcomingTripsHolder = new List[]{Collections.emptyList()};
        @SuppressWarnings("unchecked")
        final Map<String, BigDecimal>[] revenueHolder = new Map[]{Collections.emptyMap()};

        Runnable checkAndPublish = () -> {
            synchronized (lock) {
                completedCount[0]++;
                if (completedCount[0] == TOTAL_TASKS) {
                    if (anyFailed[0] && clientsHolder[0].isEmpty() && allTripsHolder[0].isEmpty()) {
                        String errorMsg = firstError[0] != null ? firstError[0] : "Failed to load dashboard data.";
                        updateState(DashboardUiState.error(errorMsg, agentName, formattedDate));
                    } else {
                        DashboardUiState state = buildSuccessState(
                                clientsHolder[0],
                                allTripsHolder[0],
                                upcomingTripsHolder[0],
                                revenueHolder[0],
                                agentName,
                                formattedDate,
                                now);
                        updateState(state);
                    }
                }
            }
        };

        if (clientTask != null) {
            clientTask.addOnSuccessListener(clients -> {
                if (clients != null) {
                    clientsHolder[0] = clients;
                }
                checkAndPublish.run();
            }).addOnFailureListener(e -> {
                Task<List<Client>> fallbackTask = clientRepository.getClientsUnorderedFallback();
                if (fallbackTask != null && fallbackTask != clientTask) {
                    fallbackTask.addOnSuccessListener(fallbackClients -> {
                        if (fallbackClients != null) {
                            clientsHolder[0] = fallbackClients;
                        }
                        checkAndPublish.run();
                    }).addOnFailureListener(fallbackErr -> {
                        anyFailed[0] = true;
                        if (firstError[0] == null && fallbackErr != null) {
                            firstError[0] = fallbackErr.getMessage();
                        }
                        checkAndPublish.run();
                    });
                } else {
                    anyFailed[0] = true;
                    if (firstError[0] == null && e != null) firstError[0] = e.getMessage();
                    checkAndPublish.run();
                }
            });
        } else {
            checkAndPublish.run();
        }

        if (allTripsTask != null) {
            allTripsTask.addOnSuccessListener(trips -> {
                if (trips != null) {
                    allTripsHolder[0] = trips;
                }
                checkAndPublish.run();
            }).addOnFailureListener(e -> {
                anyFailed[0] = true;
                if (firstError[0] == null) firstError[0] = e.getMessage();
                checkAndPublish.run();
            });
        } else {
            checkAndPublish.run();
        }

        if (upcomingTripsTask != null) {
            upcomingTripsTask.addOnSuccessListener(upcoming -> {
                if (upcoming != null) {
                    upcomingTripsHolder[0] = upcoming;
                }
                checkAndPublish.run();
            }).addOnFailureListener(e -> {
                anyFailed[0] = true;
                if (firstError[0] == null) firstError[0] = e.getMessage();
                checkAndPublish.run();
            });
        } else {
            checkAndPublish.run();
        }

        if (revenueTask != null) {
            revenueTask.addOnSuccessListener(rev -> {
                if (rev != null) {
                    revenueHolder[0] = rev;
                }
                checkAndPublish.run();
            }).addOnFailureListener(e -> {
                anyFailed[0] = true;
                if (firstError[0] == null) firstError[0] = e.getMessage();
                checkAndPublish.run();
            });
        } else {
            checkAndPublish.run();
        }
    }

    private DashboardUiState buildSuccessState(List<Client> clients,
                                               List<Trip> allTrips,
                                               List<Trip> upcomingTrips,
                                               Map<String, BigDecimal> monthlyRevenue,
                                               String agentName,
                                               String formattedDate,
                                               Date now) {
        int clientCount = clients != null ? clients.size() : 0;

        Map<String, String> clientNamesById = new HashMap<>();
        if (clients != null) {
            for (Client c : clients) {
                if (c != null && c.getId() != null && c.getFullName() != null) {
                    clientNamesById.put(c.getId(), c.getFullName());
                }
            }
        }

        // Calculate late amount and late count across all agent trips (BR-06, DSH-03)
        BigDecimal totalLateAmount = TripCalculator.calculateTotalLateAmount(allTrips, now);
        int lateTripsCount = 0;
        if (allTrips != null) {
            for (Trip trip : allTrips) {
                if (trip != null && trip.getTotalPrice() != null) {
                    BigDecimal paid = trip.getPaidAmount() != null ? trip.getPaidAmount() : BigDecimal.ZERO;
                    try {
                        BigDecimal remaining = TripCalculator.calculateRemainingBalance(trip.getTotalPrice(), paid);
                        if (TripCalculator.isTripLate(trip.getDepartureDate(), remaining, now)) {
                            lateTripsCount++;
                        }
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
        }

        // Process upcoming trips: if upcomingTrips is empty but allTrips has trips, filter future trips
        List<Trip> effectiveUpcoming = new ArrayList<>();
        if (upcomingTrips != null && !upcomingTrips.isEmpty()) {
            effectiveUpcoming.addAll(upcomingTrips);
        } else if (allTrips != null) {
            for (Trip t : allTrips) {
                if (t != null && t.getDepartureDate() != null && t.getDepartureDate().getTime() >= now.getTime()) {
                    effectiveUpcoming.add(t);
                }
            }
        }

        int upcomingTripsCount = effectiveUpcoming.size();

        // Sort upcoming trips by departure date ascending (DSH-02)
        Collections.sort(effectiveUpcoming, (t1, t2) -> {
            if (t1.getDepartureDate() == null && t2.getDepartureDate() == null) return 0;
            if (t1.getDepartureDate() == null) return 1;
            if (t2.getDepartureDate() == null) return -1;
            return t1.getDepartureDate().compareTo(t2.getDepartureDate());
        });

        // Top 5 upcoming departures
        List<TripWithDetails> departures = new ArrayList<>();
        int limit = Math.min(5, effectiveUpcoming.size());
        for (int i = 0; i < limit; i++) {
            Trip trip = effectiveUpcoming.get(i);
            BigDecimal paid = trip.getPaidAmount() != null ? trip.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal remaining = BigDecimal.ZERO;
            try {
                remaining = TripCalculator.calculateRemainingBalance(trip.getTotalPrice(), paid);
            } catch (IllegalArgumentException ignored) {
            }

            boolean isLate = TripCalculator.isTripLate(trip.getDepartureDate(), remaining, now);
            String clientName = clientNamesById.get(trip.getClientId());
            if (clientName == null || clientName.trim().isEmpty()) {
                clientName = "Traveler";
            }
            int extraCount = trip.getEffectiveParticipantIds().size() - 1;
            if (extraCount > 0) {
                clientName = clientName + " (+" + extraCount + ")";
            }
            String iataCode = IataCodeHelper.getIataCode(trip.getPrimaryCity());

            TripWithDetails details = new TripWithDetails(trip, remaining, isLate, 0, clientName, iataCode);
            departures.add(details);
        }

        // 6-Month revenue aggregation
        BigDecimal totalRevenue = BigDecimal.ZERO;
        if (monthlyRevenue != null) {
            for (BigDecimal val : monthlyRevenue.values()) {
                if (val != null) {
                    totalRevenue = totalRevenue.add(val);
                }
            }
        }
        totalRevenue = totalRevenue.setScale(TripCalculator.SCALE, TripCalculator.ROUNDING_MODE);

        return DashboardUiState.success(
                clientCount,
                upcomingTripsCount,
                totalLateAmount,
                lateTripsCount,
                departures,
                monthlyRevenue,
                totalRevenue,
                agentName,
                formattedDate);
    }

    private void updateState(DashboardUiState state) {
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                uiState.setValue(state);
            } else {
                uiState.postValue(state);
            }
        } catch (RuntimeException e) {
            // Unmocked Android Looper in standard JVM unit tests
            uiState.setValue(state);
        }
    }
}
