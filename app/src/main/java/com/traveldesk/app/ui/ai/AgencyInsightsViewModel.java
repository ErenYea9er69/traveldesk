package com.traveldesk.app.ui.ai;

import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.traveldesk.app.data.ai.AgencyAnalyticsEngine;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.AgencyInsightsReport;
import com.traveldesk.app.data.ai.AgencyInsightsAiService;
import com.traveldesk.app.data.repository.ClientRepository;
import com.traveldesk.app.data.repository.ClientRepositoryImpl;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.data.repository.TripRepositoryImpl;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.Trip;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * ViewModel aggregating live Firestore clients and trips through AgencyAnalyticsEngine
 * and enhancing insights with Gemini Q&A and executive synthesis.
 */
public class AgencyInsightsViewModel extends ViewModel {

    private final ClientRepository clientRepository;
    private final TripRepository tripRepository;
    private final AgencyInsightsAiService insightsAiService;
    private final MutableLiveData<AgencyInsightsUiState> uiState;

    public AgencyInsightsViewModel() {
        this(new ClientRepositoryImpl(), new TripRepositoryImpl(), new AgencyInsightsAiService());
    }

    public AgencyInsightsViewModel(@NonNull ClientRepository clientRepository,
                                   @NonNull TripRepository tripRepository,
                                   @NonNull AgencyInsightsAiService insightsAiService) {
        this.clientRepository = Objects.requireNonNull(clientRepository, "clientRepository cannot be null");
        this.tripRepository = Objects.requireNonNull(tripRepository, "tripRepository cannot be null");
        this.insightsAiService = Objects.requireNonNull(insightsAiService, "insightsAiService cannot be null");
        this.uiState = new MutableLiveData<>(AgencyInsightsUiState.loading());
    }

    @NonNull
    public LiveData<AgencyInsightsUiState> getUiState() {
        return uiState;
    }

    public void loadInsights() {
        updateState(AgencyInsightsUiState.loading());

        final Object lock = new Object();
        final int[] completed = new int[]{0};
        final boolean[] failed = new boolean[]{false};
        final String[] firstError = new String[]{null};
        @SuppressWarnings("unchecked")
        final List<Client>[] clientsHolder = new List[]{Collections.emptyList()};
        @SuppressWarnings("unchecked")
        final List<Trip>[] tripsHolder = new List[]{Collections.emptyList()};

        Runnable onBothLoaded = () -> {
            synchronized (lock) {
                completed[0]++;
                if (completed[0] < 2) return;
            }
            if (failed[0] && clientsHolder[0].isEmpty() && tripsHolder[0].isEmpty()) {
                String msg = firstError[0] != null ? firstError[0] : "Failed to load database insights.";
                updateState(new AgencyInsightsUiState(false, false, null, null, null, msg));
                return;
            }

            AgencyInsightsReport report = AgencyAnalyticsEngine.analyze(
                    clientsHolder[0], tripsHolder[0], new Date());
            updateState(new AgencyInsightsUiState(
                    false, false, report, report.getExecutiveSummary(), null, null));

            insightsAiService.generateExecutiveBrief(report)
                    .addOnSuccessListener(brief -> {
                        AgencyInsightsUiState latest = uiState.getValue();
                        updateState(new AgencyInsightsUiState(
                                false,
                                latest != null && latest.isAskingAi(),
                                report,
                                brief != null && !brief.trim().isEmpty() ? brief : report.getExecutiveSummary(),
                                latest != null ? latest.getQaAnswer() : null,
                                null
                        ));
                    });
        };

        clientRepository.getClientsUnorderedFallback()
                .addOnSuccessListener(clients -> {
                    clientsHolder[0] = clients != null ? clients : Collections.emptyList();
                    onBothLoaded.run();
                })
                .addOnFailureListener(e -> {
                    failed[0] = true;
                    if (firstError[0] == null && e != null) firstError[0] = e.getMessage();
                    onBothLoaded.run();
                });

        tripRepository.getAllAgentTrips()
                .addOnSuccessListener(trips -> {
                    tripsHolder[0] = trips != null ? trips : Collections.emptyList();
                    onBothLoaded.run();
                })
                .addOnFailureListener(e -> {
                    failed[0] = true;
                    if (firstError[0] == null && e != null) firstError[0] = e.getMessage();
                    onBothLoaded.run();
                });
    }

    public void askQuestion(@Nullable String question) {
        AgencyInsightsUiState current = uiState.getValue();
        if (current == null || current.getReport() == null) {
            return;
        }
        String trimmed = question != null ? question.trim() : "";
        if (trimmed.isEmpty()) {
            return;
        }

        AgencyInsightsReport report = current.getReport();
        updateState(new AgencyInsightsUiState(
                false, true, report, current.getExecutiveBrief(), current.getQaAnswer(), null));

        insightsAiService.askQuestion(report, trimmed)
                .addOnSuccessListener(answer -> updateState(new AgencyInsightsUiState(
                        false,
                        false,
                        report,
                        current.getExecutiveBrief(),
                        answer,
                        null
                )))
                .addOnFailureListener(e -> updateState(new AgencyInsightsUiState(
                        false,
                        false,
                        report,
                        current.getExecutiveBrief(),
                        AgencyAnalyticsEngine.answerQuestion(report, trimmed),
                        null
                )));
    }

    private void updateState(@NonNull AgencyInsightsUiState newState) {
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                uiState.setValue(newState);
            } else {
                uiState.postValue(newState);
            }
        } catch (RuntimeException e) {
            uiState.setValue(newState);
        }
    }
}
