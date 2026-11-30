package com.traveldesk.app.data.ai;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.ai.client.generativeai.GenerativeModel;
import com.google.ai.client.generativeai.java.GenerativeModelFutures;
import com.google.ai.client.generativeai.type.Content;
import com.google.ai.client.generativeai.type.GenerateContentResponse;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.traveldesk.app.BuildConfig;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.AgencyInsightsReport;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.ClientRegionInsight;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.DestinationInsight;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.GenreInsight;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.WorldEventInsight;

import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Generates an executive AI brief and answers database analytics questions using Gemini
 * over anonymized aggregated metrics, falling back deterministically when offline or unconfigured.
 */
public class AgencyInsightsAiService {

    public static final int TIMEOUT_SECONDS = 25;

    public interface TextGenerator {
        Task<String> generateText(String prompt);
    }

    private final TextGenerator textGenerator;

    public AgencyInsightsAiService() {
        this(createDefaultGenerator());
    }

    public AgencyInsightsAiService(@NonNull TextGenerator textGenerator) {
        this.textGenerator = textGenerator;
    }

    @NonNull
    public Task<String> generateExecutiveBrief(@NonNull AgencyInsightsReport report) {
        String context = buildMetricsContext(report);
        String prompt = "You are a travel agency business advisor in Tunisia (currency TND). "
                + "Based ONLY on these live agency metrics AND current date / DB-matched world events, write a concise 2-sentence actionable insight "
                + "highlighting the best destination/genre, client origin trend, a matching current seasonal world event, and any overdue priority.\n\n"
                + context;
        return executeWithFallback(prompt, report.getExecutiveSummary());
    }

    @NonNull
    public Task<String> askQuestion(@NonNull AgencyInsightsReport report, @NonNull String question) {
        String context = buildMetricsContext(report);
        String fallback = AgencyAnalyticsEngine.answerQuestion(report, question);
        String prompt = "You are TravelDesk AI Analyst (TND currency). Answer the travel agent's question concisely "
                + "in 2-3 bullet points or sentences using ONLY these database metrics and current-date world events "
                + "(suggest external destinations/events ONLY if they align with client genres and budgets below):\n\n"
                + context + "\nQuestion: " + question.trim();
        return executeWithFallback(prompt, fallback);
    }

    private Task<String> executeWithFallback(String prompt, String fallbackText) {
        return textGenerator.generateText(prompt)
                .continueWith(Runnable::run, task -> {
                    if (task.isSuccessful()) {
                        String result = task.getResult();
                        if (result != null && !result.trim().isEmpty()) {
                            return result.trim();
                        }
                    }
                    return fallbackText;
                });
    }

    static String buildMetricsContext(@NonNull AgencyInsightsReport report) {
        StringBuilder sb = new StringBuilder();
        String todayStr = new SimpleDateFormat("dd MMM yyyy", Locale.US)
                .format(new Date(report.getGeneratedAtMillis()));
        sb.append("Date: ").append(todayStr)
                .append(", Clients: ").append(report.getTotalClients())
                .append(", Trips: ").append(report.getTotalTrips())
                .append(", Collected TND: ").append(AgencyAnalyticsEngine.formatWholeTnd(report.getTotalRevenue()))
                .append(", Late trips: ").append(report.getLateTripsCount()).append("\n");

        sb.append("Top destinations: ");
        if (report.getTopDestinations().isEmpty()) {
            sb.append("none");
        } else {
            for (DestinationInsight d : report.getTopDestinations()) {
                sb.append(d.getDisplayDestination())
                        .append(" (trips=").append(d.getBookingCount())
                        .append(", rev=").append(AgencyAnalyticsEngine.formatWholeTnd(d.getTotalRevenue()))
                        .append(" TND, genres=").append(String.join("/", d.getTopGenres())).append("); ");
            }
        }
        sb.append("\nTop genres: ");
        for (GenreInsight g : report.getTopGenres()) {
            sb.append(g.getGenre()).append(" (clients=").append(g.getClientCount())
                    .append(", trips=").append(g.getTripCount())
                    .append(", topDest=").append(g.getTopDestination()).append("); ");
        }
        sb.append("\nClient cities: ");
        for (ClientRegionInsight r : report.getClientRegions()) {
            sb.append(r.getOriginCity()).append(" (clients=").append(r.getClientCount())
                    .append(", genre=").append(r.getTopGenre())
                    .append(", books=").append(r.getTopDestination()).append("); ");
        }
        sb.append("\nDB-matched seasonal world events: ");
        if (report.getWorldEvents().isEmpty()) {
            sb.append("none matched");
        } else {
            for (WorldEventInsight ev : report.getWorldEvents()) {
                sb.append("[").append(ev.getDateWindow()).append("] ")
                        .append(ev.getDisplayDestination()).append(" - ").append(ev.getEventName())
                        .append(" (~").append(AgencyAnalyticsEngine.formatWholeTnd(ev.getEstimatedPriceTnd())).append(" TND; ")
                        .append(ev.getMatchingReason()).append("); ");
            }
        }
        return sb.toString();
    }

    private static TextGenerator createDefaultGenerator() {
        return prompt -> {
            String apiKey = resolveApiKey();
            if (apiKey == null || apiKey.trim().isEmpty() || apiKey.startsWith("AIzaSyFake")) {
                return Tasks.forException(new IllegalStateException("Using offline analytics summary"));
            }
            TaskCompletionSource<String> tcs = new TaskCompletionSource<>();
            new Thread(() -> {
                try {
                    GenerativeModel model = new GenerativeModel(GeminiAIAssistantImpl.DEFAULT_MODEL_NAME, apiKey);
                    GenerativeModelFutures futures = GenerativeModelFutures.from(model);
                    Content content = new Content.Builder().addText(prompt).build();
                    Method generateContentMethod = futures.getClass().getMethod("generateContent", Content[].class);
                    Object futureObj = generateContentMethod.invoke(futures, (Object) new Content[]{content});
                    if (futureObj instanceof Future) {
                        Object resp = ((Future<?>) futureObj).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
                        if (resp instanceof GenerateContentResponse) {
                            String text = ((GenerateContentResponse) resp).getText();
                            if (text != null && !text.trim().isEmpty()) {
                                tcs.trySetResult(text.trim());
                                return;
                            }
                        }
                    }
                    tcs.trySetException(new IllegalStateException("Empty AI response"));
                } catch (Exception e) {
                    tcs.trySetException(e);
                }
            }).start();
            return tcs.getTask();
        };
    }

    @Nullable
    private static String resolveApiKey() {
        String apiKey = BuildConfig.GEMINI_API_KEY;
        if (apiKey == null || apiKey.trim().isEmpty()) {
            apiKey = System.getProperty("GEMINI_API_KEY", System.getenv("GEMINI_API_KEY"));
        }
        return apiKey;
    }
}
