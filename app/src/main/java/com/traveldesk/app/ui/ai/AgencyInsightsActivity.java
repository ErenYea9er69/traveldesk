package com.traveldesk.app.ui.ai;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.traveldesk.app.R;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.AgencyInsightsReport;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.ClientRegionInsight;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.ContactOpportunity;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.DestinationInsight;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.GenreInsight;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.OpportunityType;
import com.traveldesk.app.data.ai.AgencyAnalyticsEngine.WorldEventInsight;
import com.traveldesk.app.databinding.ActivityAgencyInsightsBinding;
import com.traveldesk.app.ui.client.ClientDetailsActivity;
import com.traveldesk.app.ui.trip.TripPaymentActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * AI Agency Insights screen combining live DB analytics (best destinations, genres,
 * client cities, payment follow-ups) with current-date seasonal world events matched
 * strictly against client preferences.
 */
public class AgencyInsightsActivity extends AppCompatActivity {

    private ActivityAgencyInsightsBinding binding;
    private AgencyInsightsViewModel viewModel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAgencyInsightsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(AgencyInsightsViewModel.class);

        initViews();
        observeUiState();
        viewModel.loadInsights();
    }

    private void initViews() {
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnRefreshInsights.setOnClickListener(v -> viewModel.loadInsights());
        binding.btnRetryError.setOnClickListener(v -> viewModel.loadInsights());

        binding.chipAskEvents.setOnClickListener(
                v -> submitQuestion("Which seasonal world events fit our client preferences right now?"));
        binding.chipAskBest.setOnClickListener(
                v -> submitQuestion("What is our best destination and travel genre?"));
        binding.chipAskRegions.setOnClickListener(
                v -> submitQuestion("Where do our clients come from and what do they book?"));
        binding.chipAskContact.setOnClickListener(
                v -> submitQuestion("Who should we contact next?"));

        binding.btnAskAi.setOnClickListener(v -> {
            String q = binding.etAskQuestion.getText() != null
                    ? binding.etAskQuestion.getText().toString().trim() : "";
            submitQuestion(q);
        });

        binding.etAskQuestion.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                binding.btnAskAi.performClick();
                return true;
            }
            return false;
        });
    }

    private void submitQuestion(@NonNull String question) {
        if (question.trim().isEmpty()) {
            Toast.makeText(this, "Enter a question about your DB or seasonal events.", Toast.LENGTH_SHORT).show();
            return;
        }
        binding.etAskQuestion.setText(question);
        viewModel.askQuestion(question);
    }

    private void observeUiState() {
        viewModel.getUiState().observe(this, state -> {
            if (state == null) return;

            binding.layoutLoading.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
            binding.scrollContent.setVisibility(state.isLoading() ? View.GONE : View.VISIBLE);

            if (state.getErrorMessage() != null && !state.getErrorMessage().trim().isEmpty()) {
                binding.layoutError.setVisibility(View.VISIBLE);
                binding.tvErrorMessage.setText(state.getErrorMessage());
            } else {
                binding.layoutError.setVisibility(View.GONE);
            }

            binding.btnAskAi.setEnabled(!state.isAskingAi());
            binding.btnAskAi.setText(state.isAskingAi() ? "..." : "Ask");

            if (state.getExecutiveBrief() != null) {
                binding.tvExecutiveBrief.setText(state.getExecutiveBrief());
            }

            if (state.getQaAnswer() != null && !state.getQaAnswer().trim().isEmpty()) {
                binding.layoutQaAnswer.setVisibility(View.VISIBLE);
                binding.tvQaAnswer.setText(state.getQaAnswer());
            } else {
                binding.layoutQaAnswer.setVisibility(View.GONE);
            }

            AgencyInsightsReport report = state.getReport();
            if (report != null) {
                bindReport(report);
            }
        });
    }

    private void bindReport(@NonNull AgencyInsightsReport report) {
        String monthBadge = new SimpleDateFormat("MMM yyyy", Locale.US)
                .format(new Date(report.getGeneratedAtMillis()));
        binding.tvSeasonDateBadge.setText("Live DB · " + monthBadge + " seasonal radar");

        binding.tvKpiClients.setText(String.valueOf(report.getTotalClients()));
        binding.tvKpiTripsSub.setText(report.getTotalTrips() + (report.getTotalTrips() == 1 ? " trip" : " trips"));
        binding.tvKpiCollected.setText(AgencyAnalyticsEngine.formatWholeTnd(report.getTotalRevenue()));
        binding.tvKpiLate.setText(String.valueOf(report.getLateTripsCount()));
        binding.tvKpiLate.setTextColor(ContextCompat.getColor(this,
                report.getLateTripsCount() > 0 ? R.color.badge_late_text : R.color.badge_confirmed_text));

        bindWorldEvents(report.getWorldEvents());
        bindDestinations(report.getTopDestinations());
        bindGenres(report.getTopGenres());
        bindClientRegions(report.getClientRegions());
        bindOpportunities(report.getOpportunities());
    }

    private void bindWorldEvents(@NonNull List<WorldEventInsight> events) {
        binding.llWorldEventsList.removeAllViews();
        if (events.isEmpty()) {
            MaterialCardView emptyCard = createStyledCard(R.color.surface_card, R.color.divider_color, dp(14));
            LinearLayout inner = new LinearLayout(this);
            inner.setPadding(dp(16), dp(14), dp(16), dp(14));
            inner.addView(buildEmptyRow("Add travel tastes on your clients to unlock world events matched to their preferences."));
            emptyCard.addView(inner);
            binding.llWorldEventsList.addView(emptyCard);
            return;
        }

        for (int i = 0; i < events.size(); i++) {
            WorldEventInsight ev = events.get(i);
            MaterialCardView card = createStyledCard(R.color.surface_card, R.color.primary_border, dp(14));
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i < events.size() - 1) {
                cardLp.bottomMargin = dp(10);
            }
            card.setLayoutParams(cardLp);

            LinearLayout container = new LinearLayout(this);
            container.setOrientation(LinearLayout.VERTICAL);
            container.setPadding(dp(16), dp(14), dp(16), dp(14));

            // Top badge row: seasonal window pill + estimated TND price
            LinearLayout badgeRow = new LinearLayout(this);
            badgeRow.setOrientation(LinearLayout.HORIZONTAL);
            badgeRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView pillWindow = createPill(
                    ev.getDateWindow() + " · World Event",
                    R.color.primary_tint,
                    R.color.primary_variant
            );
            badgeRow.addView(pillWindow);

            View spacer = new View(this);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
            badgeRow.addView(spacer);

            TextView tvPrice = new TextView(this);
            tvPrice.setText("~" + AgencyAnalyticsEngine.formatWholeTnd(ev.getEstimatedPriceTnd()) + " TND");
            tvPrice.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvPrice.setTextSize(13f);
            tvPrice.setTypeface(null, Typeface.BOLD);
            badgeRow.addView(tvPrice);
            container.addView(badgeRow);

            // Middle content row: IATA + Title/Event + Book CTA
            LinearLayout mainRow = new LinearLayout(this);
            mainRow.setOrientation(LinearLayout.HORIZONTAL);
            mainRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams mainLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            mainLp.topMargin = dp(10);
            mainRow.setLayoutParams(mainLp);

            mainRow.addView(createIataBadge(ev.getIataCode()));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            colLp.setMarginEnd(dp(10));
            col.setLayoutParams(colLp);

            TextView tvPlace = new TextView(this);
            tvPlace.setText(ev.getDisplayDestination());
            tvPlace.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvPlace.setTextSize(15f);
            tvPlace.setTypeface(null, Typeface.BOLD);
            col.addView(tvPlace);

            TextView tvEventName = new TextView(this);
            tvEventName.setText(ev.getEventName());
            tvEventName.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            tvEventName.setTextSize(13f);
            tvEventName.setTypeface(null, Typeface.BOLD);
            col.addView(tvEventName);

            TextView tvHint = new TextView(this);
            tvHint.setText(ev.getSeasonHint());
            tvHint.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            tvHint.setTextSize(12f);
            LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            hintLp.topMargin = dp(2);
            tvHint.setLayoutParams(hintLp);
            col.addView(tvHint);

            mainRow.addView(col);
            mainRow.addView(createCompactBookButton(
                    ev.getCountry(),
                    ev.getCity(),
                    ev.getEstimatedPriceTnd().toPlainString()
            ));
            container.addView(mainRow);

            // Bottom DB preference match reason pill
            TextView tvMatch = createPill(
                    ev.getMatchingReason(),
                    R.color.badge_confirmed_bg,
                    R.color.badge_confirmed_text
            );
            LinearLayout.LayoutParams matchLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            matchLp.topMargin = dp(10);
            tvMatch.setLayoutParams(matchLp);
            container.addView(tvMatch);

            card.addView(container);
            binding.llWorldEventsList.addView(card);
        }
    }

    private void bindDestinations(@NonNull List<DestinationInsight> destinations) {
        binding.llDestinationsList.removeAllViews();
        if (destinations.isEmpty()) {
            binding.llDestinationsList.addView(buildEmptyRow("No booked destinations yet."));
            return;
        }
        int max = Math.min(5, destinations.size());
        for (int i = 0; i < max; i++) {
            DestinationInsight d = destinations.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));

            row.addView(createIataBadge(d.getIataCode()));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            colLp.setMarginEnd(dp(10));
            col.setLayoutParams(colLp);

            LinearLayout titleLine = new LinearLayout(this);
            titleLine.setOrientation(LinearLayout.HORIZONTAL);
            titleLine.setGravity(Gravity.CENTER_VERTICAL);

            TextView title = new TextView(this);
            title.setText("#" + (i + 1) + " " + d.getDisplayDestination());
            title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            title.setTextSize(14f);
            title.setTypeface(null, Typeface.BOLD);
            titleLine.addView(title);

            TextView paidPill = createPill(
                    d.getCollectionRatePercent() + "% paid",
                    d.getCollectionRatePercent() >= 90 ? R.color.badge_confirmed_bg : R.color.badge_pending_bg,
                    d.getCollectionRatePercent() >= 90 ? R.color.badge_confirmed_text : R.color.badge_pending_text
            );
            LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            pillLp.setMarginStart(dp(8));
            paidPill.setLayoutParams(pillLp);
            titleLine.addView(paidPill);
            col.addView(titleLine);

            String genresText = d.getTopGenres().isEmpty()
                    ? "General"
                    : TextUtils.join(", ", capitalizeList(d.getTopGenres()));
            TextView sub = new TextView(this);
            sub.setText(d.getBookingCount() + (d.getBookingCount() == 1 ? " trip · " : " trips · ")
                    + AgencyAnalyticsEngine.formatWholeTnd(d.getTotalRevenue()) + " TND");
            sub.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            sub.setTextSize(12f);
            col.addView(sub);

            TextView genreMeta = new TextView(this);
            genreMeta.setText(genresText);
            genreMeta.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            genreMeta.setTextSize(11f);
            col.addView(genreMeta);

            row.addView(col);
            row.addView(createCompactBookButton(
                    d.getCountry(),
                    d.getCity(),
                    d.getAveragePrice().toPlainString()
            ));

            binding.llDestinationsList.addView(row);
            if (i < max - 1) {
                binding.llDestinationsList.addView(createDivider());
            }
        }
    }

    private void bindGenres(@NonNull List<GenreInsight> genres) {
        binding.llGenresList.removeAllViews();
        if (genres.isEmpty()) {
            binding.llGenresList.addView(buildEmptyRow("Add client travel tastes to rank genres."));
            return;
        }
        int max = Math.min(5, genres.size());
        for (int i = 0; i < max; i++) {
            GenreInsight g = genres.get(i);

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.HORIZONTAL);
            box.setGravity(Gravity.CENTER_VERTICAL);
            box.setPadding(dp(12), dp(10), dp(12), dp(10));
            box.setBackground(createRoundedRect(R.color.surface_subtle, 0, dp(10)));
            LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i < max - 1) {
                boxLp.bottomMargin = dp(8);
            }
            box.setLayoutParams(boxLp);

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvTitle = new TextView(this);
            tvTitle.setText("#" + (i + 1) + "  " + g.getGenre());
            tvTitle.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvTitle.setTextSize(14f);
            tvTitle.setTypeface(null, Typeface.BOLD);
            left.addView(tvTitle);

            TextView tvCounts = new TextView(this);
            tvCounts.setText(g.getClientCount() + (g.getClientCount() == 1 ? " client · " : " clients · ")
                    + g.getTripCount() + (g.getTripCount() == 1 ? " trip" : " trips"));
            tvCounts.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            tvCounts.setTextSize(12f);
            left.addView(tvCounts);
            box.addView(left);

            TextView tvPlace = createPill(
                    g.getTopDestination(),
                    R.color.primary_tint,
                    R.color.primary_variant
            );
            box.addView(tvPlace);

            binding.llGenresList.addView(box);
        }
    }

    private void bindClientRegions(@NonNull List<ClientRegionInsight> regions) {
        binding.llRegionsList.removeAllViews();
        if (regions.isEmpty()) {
            binding.llRegionsList.addView(buildEmptyRow("No client origin cities recorded yet."));
            return;
        }
        int max = Math.min(6, regions.size());
        for (int i = 0; i < max; i++) {
            ClientRegionInsight r = regions.get(i);
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(0, dp(8), 0, dp(8));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView title = new TextView(this);
            title.setText(r.getOriginCity() + " · " + r.getClientCount()
                    + (r.getClientCount() == 1 ? " client" : " clients"));
            title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            title.setTextSize(14f);
            title.setTypeface(null, Typeface.BOLD);
            col.addView(title);

            TextView sub = new TextView(this);
            String avgStr = r.getBookedTripCount() > 0
                    ? " · Avg " + AgencyAnalyticsEngine.formatWholeTnd(r.getAverageSpend()) + " TND"
                    : " · No bookings yet";
            sub.setText("Books " + r.getTopDestination() + avgStr);
            sub.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            sub.setTextSize(12f);
            col.addView(sub);
            item.addView(col);

            item.addView(createPill(r.getTopGenre(), R.color.badge_pending_bg, R.color.badge_pending_text));

            binding.llRegionsList.addView(item);
            if (i < max - 1) {
                binding.llRegionsList.addView(createDivider());
            }
        }
    }

    private void bindOpportunities(@NonNull List<ContactOpportunity> opportunities) {
        binding.llOpportunitiesList.removeAllViews();
        if (opportunities.isEmpty()) {
            binding.llOpportunitiesList.addView(buildEmptyRow("All clients are booked and up to date on payments."));
            return;
        }
        int max = Math.min(8, opportunities.size());
        for (int i = 0; i < max; i++) {
            ContactOpportunity op = opportunities.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            colLp.setMarginEnd(dp(10));
            col.setLayoutParams(colLp);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView typePill = createPill(
                    op.getType() == OpportunityType.LATE_PAYMENT ? "Due" : "Match",
                    op.getType() == OpportunityType.LATE_PAYMENT ? R.color.badge_late_bg : R.color.primary_tint,
                    op.getType() == OpportunityType.LATE_PAYMENT ? R.color.badge_late_text : R.color.primary_variant
            );
            LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            pillLp.setMarginEnd(dp(8));
            typePill.setLayoutParams(pillLp);
            top.addView(typePill);

            TextView title = new TextView(this);
            title.setText(op.getHeadline());
            title.setTextColor(ContextCompat.getColor(this,
                    op.getType() == OpportunityType.LATE_PAYMENT ? R.color.badge_late_text : R.color.text_primary));
            title.setTextSize(14f);
            title.setTypeface(null, Typeface.BOLD);
            top.addView(title);
            col.addView(top);

            TextView sub = new TextView(this);
            sub.setText(op.getSubtitle());
            sub.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            sub.setTextSize(12f);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(2);
            sub.setLayoutParams(subLp);
            col.addView(sub);
            row.addView(col);

            MaterialButton btnAction = new MaterialButton(
                    this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnAction.setText("Draft SMS");
            btnAction.setTextSize(12f);
            btnAction.setMinHeight(dp(48));
            btnAction.setOnClickListener(v -> showOpportunityDialog(op));
            row.addView(btnAction);

            binding.llOpportunitiesList.addView(row);
            if (i < max - 1) {
                binding.llOpportunitiesList.addView(createDivider());
            }
        }
    }

    private TextView createIataBadge(@NonNull String iataCode) {
        TextView badge = new TextView(this);
        badge.setText(iataCode);
        badge.setBackgroundResource(R.drawable.badge_airport_brand);
        badge.setTextColor(ContextCompat.getColor(this, R.color.primary));
        badge.setTextSize(11f);
        badge.setTypeface(null, Typeface.BOLD);
        badge.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(dp(44), dp(36));
        badgeLp.setMarginEnd(dp(12));
        badge.setLayoutParams(badgeLp);
        return badge;
    }

    private MaterialButton createCompactBookButton(@NonNull String country,
                                                   @NonNull String city,
                                                   @NonNull String pricePlain) {
        MaterialButton btnBook = new MaterialButton(
                this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btnBook.setText("Book");
        btnBook.setTextSize(12f);
        btnBook.setMinHeight(dp(48));
        btnBook.setMinimumWidth(dp(64));
        btnBook.setOnClickListener(v -> {
            Intent intent = new Intent(this, TripPaymentActivity.class);
            intent.putExtra(TripPaymentActivity.EXTRA_PREFILL_COUNTRY, country);
            intent.putExtra(TripPaymentActivity.EXTRA_PREFILL_CITY, city);
            intent.putExtra(TripPaymentActivity.EXTRA_PREFILL_PRICE, pricePlain);
            startActivity(intent);
        });
        return btnBook;
    }

    private TextView createPill(@NonNull String label, @ColorRes int bgRes, @ColorRes int textRes) {
        TextView pill = new TextView(this);
        pill.setText(label);
        pill.setTextColor(ContextCompat.getColor(this, textRes));
        pill.setTextSize(11f);
        pill.setTypeface(null, Typeface.BOLD);
        pill.setPadding(dp(10), dp(4), dp(10), dp(4));
        pill.setBackground(createRoundedRect(bgRes, 0, dp(999)));
        return pill;
    }

    private MaterialCardView createStyledCard(@ColorRes int bgRes, @ColorRes int strokeRes, int radiusPx) {
        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(ContextCompat.getColor(this, bgRes));
        card.setStrokeColor(ContextCompat.getColor(this, strokeRes));
        card.setStrokeWidth(dp(1));
        card.setRadius(radiusPx);
        card.setCardElevation(dp(1));
        return card;
    }

    private GradientDrawable createRoundedRect(@ColorRes int fillRes, @ColorRes int strokeRes, int radiusPx) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(ContextCompat.getColor(this, fillRes));
        drawable.setCornerRadius(radiusPx);
        if (strokeRes != 0) {
            drawable.setStroke(dp(1), ContextCompat.getColor(this, strokeRes));
        }
        return drawable;
    }

    private View createDivider() {
        View divider = new View(this);
        divider.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        divider.setBackgroundColor(ContextCompat.getColor(this, R.color.divider_color));
        return divider;
    }

    private void showOpportunityDialog(@NonNull ContactOpportunity op) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(op.getClientName())
                .setMessage(op.getSmsDraft())
                .setPositiveButton("Copy message", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("TravelDesk Message", op.getSmsDraft()));
                        Toast.makeText(this, "Message copied.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton(op.getType() == OpportunityType.LATE_PAYMENT ? "View client" : "Book trip", (d, w) -> {
                    if (op.getType() == OpportunityType.BOOKING_MATCH) {
                        Intent intent = new Intent(this, TripPaymentActivity.class);
                        intent.putExtra(TripPaymentActivity.EXTRA_CLIENT_ID, op.getClientId());
                        intent.putExtra(TripPaymentActivity.EXTRA_PREFILL_COUNTRY, op.getRecommendedCountry());
                        intent.putExtra(TripPaymentActivity.EXTRA_PREFILL_CITY, op.getRecommendedCity());
                        intent.putExtra(TripPaymentActivity.EXTRA_PREFILL_PRICE, op.getRecommendedPrice().toPlainString());
                        startActivity(intent);
                    } else if (op.getClientId() != null) {
                        Intent intent = new Intent(this, ClientDetailsActivity.class);
                        intent.putExtra(ClientDetailsActivity.EXTRA_CLIENT_ID, op.getClientId());
                        startActivity(intent);
                    }
                })
                .setNegativeButton("Open SMS", (d, w) -> {
                    Intent smsIntent = new Intent(Intent.ACTION_SENDTO,
                            Uri.parse("smsto:" + (op.getClientPhone() != null ? op.getClientPhone() : "")));
                    smsIntent.putExtra("sms_body", op.getSmsDraft());
                    try {
                        startActivity(smsIntent);
                    } catch (Exception e) {
                        Toast.makeText(this, "No SMS app available.", Toast.LENGTH_SHORT).show();
                    }
                });
        builder.show();
    }

    private TextView buildEmptyRow(@NonNull String message) {
        TextView tv = new TextView(this);
        tv.setText(message);
        tv.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
        tv.setTextSize(13f);
        tv.setPadding(0, dp(4), 0, dp(4));
        return tv;
    }

    private List<String> capitalizeList(List<String> raw) {
        java.util.List<String> out = new java.util.ArrayList<>(raw.size());
        for (String item : raw) {
            out.add(AgencyAnalyticsEngine.capitalizeWords(item));
        }
        return out;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
