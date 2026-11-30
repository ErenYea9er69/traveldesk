package com.traveldesk.app.ui.ai;

import androidx.annotation.Nullable;

import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.AgencyInsightsReport;

/**
 * Immutable UI state for AI Agency Insights screen.
 */
public class AgencyInsightsUiState {

    private final boolean isLoading;
    private final boolean isAskingAi;
    @Nullable
    private final AgencyInsightsReport report;
    @Nullable
    private final String executiveBrief;
    @Nullable
    private final String qaAnswer;
    @Nullable
    private final String errorMessage;

    public AgencyInsightsUiState(boolean isLoading,
                                 boolean isAskingAi,
                                 @Nullable AgencyInsightsReport report,
                                 @Nullable String executiveBrief,
                                 @Nullable String qaAnswer,
                                 @Nullable String errorMessage) {
        this.isLoading = isLoading;
        this.isAskingAi = isAskingAi;
        this.report = report;
        this.executiveBrief = executiveBrief;
        this.qaAnswer = qaAnswer;
        this.errorMessage = errorMessage;
    }

    public static AgencyInsightsUiState loading() {
        return new AgencyInsightsUiState(true, false, null, null, null, null);
    }

    public boolean isLoading() {
        return isLoading;
    }

    public boolean isAskingAi() {
        return isAskingAi;
    }

    @Nullable
    public AgencyInsightsReport getReport() {
        return report;
    }

    @Nullable
    public String getExecutiveBrief() {
        return executiveBrief;
    }

    @Nullable
    public String getQaAnswer() {
        return qaAnswer;
    }

    @Nullable
    public String getErrorMessage() {
        return errorMessage;
    }
}
