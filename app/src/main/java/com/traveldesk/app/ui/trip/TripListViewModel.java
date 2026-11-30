package com.traveldesk.app.ui.trip;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.android.gms.tasks.Task;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.ClientRepositoryImpl;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.data.repository.TripRepositoryImpl;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;
import com.traveldesk.app.domain.model.TripWithDetails;
import com.traveldesk.app.ui.dashboard.IataCodeHelper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * ViewModel for TripListActivity: aggregates all agent trips with client names,
 * computes status counts (All / Late / Pending / Confirmed), and filters cleanly.
 */
public class TripListViewModel extends ViewModel {

    private final TripRepository tripRepository;
    private final ClientRepository clientRepository;
    private final MutableLiveData<TripListUiState> uiState;

    private List<TripWithDetails> cachedTrips = Collections.emptyList();
    private TripListUiState.FilterType currentFilter = TripListUiState.FilterType.ALL;
    private String currentQuery = "";

    public TripListViewModel() {
        this(new TripRepositoryImpl(), new ClientRepositoryImpl());
    }

    public TripListViewModel(@NonNull TripRepository tripRepository,
                             @NonNull ClientRepository clientRepository) {
        this.tripRepository = Objects.requireNonNull(tripRepository, "tripRepository cannot be null");
        this.clientRepository = Objects.requireNonNull(clientRepository, "clientRepository cannot be null");
        this.uiState = new MutableLiveData<>(TripListUiState.loading());
    }

    @NonNull
    public LiveData<TripListUiState> getUiState() {
        return uiState;
    }

    public void loadTrips() {
        updateState(TripListUiState.loading());

        Task<List<Trip>> tripsTask = tripRepository.getAllAgentTrips();
        Task<List<Client>> clientsTask = clientRepository.getClients();

        final Object lock = new Object();
        final int[] completed = new int[]{0};
        final boolean[] failed = new boolean[]{false};
        final String[] firstError = new String[]{null};

        @SuppressWarnings("unchecked")
        final List<Trip>[] tripsHolder = new List[]{Collections.emptyList()};
        @SuppressWarnings("unchecked")
        final List<Client>[] clientsHolder = new List[]{Collections.emptyList()};

        Runnable checkAndBuild = () -> {
            synchronized (lock) {
                completed[0]++;
                if (completed[0] == 2) {
                    if (failed[0] && tripsHolder[0].isEmpty()) {
                        String msg = firstError[0] != null ? firstError[0] : "Failed to load trips.";
                        updateState(TripListUiState.error(msg));
                        return;
                    }
                    buildCachedTrips(tripsHolder[0], clientsHolder[0], new Date());
                    applyFiltersAndPublish();
                }
            }
        };

        if (tripsTask != null) {
            tripsTask.addOnSuccessListener(list -> {
                if (list != null) tripsHolder[0] = list;
                checkAndBuild.run();
            }).addOnFailureListener(e -> {
                failed[0] = true;
                if (firstError[0] == null && e != null) firstError[0] = e.getMessage();
                checkAndBuild.run();
            });
        } else {
            checkAndBuild.run();
        }

        if (clientsTask != null) {
            clientsTask.addOnSuccessListener(list -> {
                if (list != null) clientsHolder[0] = list;
                checkAndBuild.run();
            }).addOnFailureListener(e -> {
                Task<List<Client>> fallbackTask = clientRepository.getClientsUnorderedFallback();
                if (fallbackTask != null && fallbackTask != clientsTask) {
                    fallbackTask.addOnSuccessListener(fallbackList -> {
                        if (fallbackList != null) clientsHolder[0] = fallbackList;
                        checkAndBuild.run();
                    }).addOnFailureListener(err -> checkAndBuild.run());
                } else {
                    checkAndBuild.run();
                }
            });
        } else {
            checkAndBuild.run();
        }
    }

    public void setFilter(@NonNull TripListUiState.FilterType filter) {
        this.currentFilter = Objects.requireNonNull(filter);
        applyFiltersAndPublish();
    }

    public void setSearchQuery(@Nullable String query) {
        this.currentQuery = query != null ? query.trim() : "";
        applyFiltersAndPublish();
    }

    private void buildCachedTrips(@NonNull List<Trip> trips, @NonNull List<Client> clients, @NonNull Date now) {
        Map<String, String> clientNames = new HashMap<>();
        for (Client c : clients) {
            if (c != null && c.getId() != null && c.getFullName() != null) {
                clientNames.put(c.getId(), c.getFullName());
            }
        }

        List<TripWithDetails> built = new ArrayList<>();
        for (Trip trip : trips) {
            if (trip == null) continue;
            BigDecimal paid = trip.getPaidAmount() != null ? trip.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal remaining = BigDecimal.ZERO;
            if (trip.getTotalPrice() != null) {
                try {
                    remaining = TripCalculator.calculateRemainingBalance(trip.getTotalPrice(), paid);
                } catch (IllegalArgumentException ignored) {
                }
            }
            boolean isLate = TripCalculator.isTripLate(trip.getDepartureDate(), remaining, now);
            String clientName = clientNames.get(trip.getClientId());
            if (clientName == null || clientName.trim().isEmpty()) {
                clientName = "Client";
            }
            int extraCount = trip.getEffectiveParticipantIds().size() - 1;
            if (extraCount > 0) {
                clientName = clientName + " (+" + extraCount + ")";
            }
            String iata = IataCodeHelper.getIataCode(trip.getPrimaryCity());
            built.add(new TripWithDetails(trip, remaining, isLate, 0, clientName, iata));
        }

        Collections.sort(built, (a, b) -> {
            Date da = a.getTrip() != null ? a.getTrip().getDepartureDate() : null;
            Date db = b.getTrip() != null ? b.getTrip().getDepartureDate() : null;
            if (da == null && db == null) return 0;
            if (da == null) return 1;
            if (db == null) return -1;
            return da.compareTo(db);
        });

        this.cachedTrips = built;
    }

    private void applyFiltersAndPublish() {
        int totalCount = cachedTrips.size();
        int lateCount = 0;
        int pendingCount = 0;
        int confirmedCount = 0;

        String q = currentQuery.toLowerCase(Locale.ROOT);
        List<TripWithDetails> filtered = new ArrayList<>();

        for (TripWithDetails item : cachedTrips) {
            Trip trip = item.getTrip();
            boolean isLate = item.isLate();
            boolean isConfirmed = trip != null && trip.getStatus() == TripStatus.CONFIRMED;
            boolean isPending = !isConfirmed;

            if (isLate) lateCount++;
            if (isConfirmed) confirmedCount++;
            if (isPending) pendingCount++;

            boolean matchesFilter = false;
            switch (currentFilter) {
                case ALL:
                    matchesFilter = true;
                    break;
                case LATE:
                    matchesFilter = isLate;
                    break;
                case PENDING:
                    matchesFilter = isPending;
                    break;
                case CONFIRMED:
                    matchesFilter = isConfirmed;
                    break;
            }

            if (!matchesFilter) continue;

            if (!q.isEmpty()) {
                String city = trip != null && trip.getCity() != null ? trip.getCity().toLowerCase(Locale.ROOT) : "";
                String country = trip != null && trip.getCountry() != null ? trip.getCountry().toLowerCase(Locale.ROOT) : "";
                String client = item.getClientName() != null ? item.getClientName().toLowerCase(Locale.ROOT) : "";
                if (!city.contains(q) && !country.contains(q) && !client.contains(q)) {
                    continue;
                }
            }

            filtered.add(item);
        }

        updateState(TripListUiState.success(
                filtered, currentFilter, currentQuery,
                totalCount, lateCount, pendingCount, confirmedCount));
    }

    private void updateState(TripListUiState state) {
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                uiState.setValue(state);
            } else {
                uiState.postValue(state);
            }
        } catch (RuntimeException e) {
            uiState.setValue(state);
        }
    }
}
