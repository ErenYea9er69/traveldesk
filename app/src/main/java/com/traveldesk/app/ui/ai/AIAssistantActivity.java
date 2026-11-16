package com.traveldesk.app.ui.ai;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.chip.Chip;
import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ActivityAiAssistantBinding;
import com.traveldesk.app.domain.model.AISuggestion;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.ui.client.AvatarHelper;
import com.traveldesk.app.ui.trip.TripPaymentActivity;

import java.util.List;
import java.util.Locale;

/**
 * AI Destination Assistant Screen (AI-01 to AI-10).
 * Displays client context with travel taste chips and past destination exclusion banner (AI-09, T-09),
 * allows custom budget/season/duration/traveler parameters, executes Gemini AI destination discovery
 * with 30s timeout and automatic retry (AI-07, T-08), renders 3 recommendation cards with supplier disclaimer,
 * and allows saving ideas (AI-06) or converting to a trip (AI-08, T-10).
 */
public class AIAssistantActivity extends AppCompatActivity implements DestinationCardsAdapter.OnDestinationActionListener {

    public static final String EXTRA_CLIENT_ID = "extra_client_id";

    private ActivityAiAssistantBinding binding;
    private AIAssistantViewModel viewModel;
    private DestinationCardsAdapter adapter;

    private String clientId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAiAssistantBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        clientId = getIntent().getStringExtra(EXTRA_CLIENT_ID);

        viewModel = new ViewModelProvider(this).get(AIAssistantViewModel.class);

        setupViews();
        observeUiState();

        if (savedInstanceState == null) {
            viewModel.loadClientContext(clientId);
        }
    }

    private void setupViews() {
        // Back navigation
        binding.btnBack.setOnClickListener(v -> finish());

        // Steppers
        binding.btnDaysMinus.setOnClickListener(v -> viewModel.decrementDays());
        binding.btnDaysPlus.setOnClickListener(v -> viewModel.incrementDays());
        binding.btnTravelersMinus.setOnClickListener(v -> viewModel.decrementTravelers());
        binding.btnTravelersPlus.setOnClickListener(v -> viewModel.incrementTravelers());

        // Season Selector
        binding.chipGroupSeason.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int checkedId = checkedIds.get(0);
            if (checkedId == R.id.chipSpring) {
                viewModel.setSeason("spring");
            } else if (checkedId == R.id.chipSummer) {
                viewModel.setSeason("summer");
            } else if (checkedId == R.id.chipAutumn) {
                viewModel.setSeason("autumn");
            } else if (checkedId == R.id.chipWinter) {
                viewModel.setSeason("winter");
            }
        });

        // Primary Action: Get 3 ideas
        binding.btnGetIdeas.setOnClickListener(v -> {
            if (binding.etBudget.getText() != null) {
                viewModel.setBudget(binding.etBudget.getText().toString());
            }
            viewModel.generateDestinations();
        });

        // Cancel Query Action
        binding.btnCancelQuery.setOnClickListener(v -> viewModel.cancelAiQuery());

        // New Search / Retry Button from Results
        binding.btnNewSearch.setOnClickListener(v -> {
            binding.layoutResults.setVisibility(View.GONE);
            binding.layoutQueryForm.setVisibility(View.VISIBLE);
            binding.tvScreenTitle.setText(R.string.ai_destination_ideas_title);
        });

        // RecyclerView Setup
        adapter = new DestinationCardsAdapter(this);
        binding.rvDestinations.setLayoutManager(new LinearLayoutManager(this));
        binding.rvDestinations.setAdapter(adapter);
    }

    private void observeUiState() {
        viewModel.getUiState().observe(this, this::renderUiState);
    }

    private void renderUiState(@NonNull AIAssistantUiState state) {
        // 1. Error Banner
        if (state.getErrorMessage() != null) {
            binding.layoutError.setVisibility(View.VISIBLE);
            binding.tvErrorMessage.setText(state.getErrorMessage());
        } else {
            binding.layoutError.setVisibility(View.GONE);
        }

        // 2. Success Toast
        if (state.getSuccessMessage() != null) {
            Toast.makeText(this, state.getSuccessMessage(), Toast.LENGTH_SHORT).show();
        }

        // 3. Stepper Values
        binding.tvDaysValue.setText(String.valueOf(state.getDurationDays()));
        binding.tvTravelersValue.setText(String.valueOf(state.getTravelers()));

        // 4. Client Context Card
        Client client = state.getClient();
        if (client != null) {
            binding.tvClientName.setText(client.getFullName());
            binding.tvClientInitials.setText(AvatarHelper.getInitials(client.getFullName()));

            // Travel Taste Chips
            binding.chipGroupTastes.removeAllViews();
            List<String> tastes = client.getTastes();
            if (tastes != null && !tastes.isEmpty()) {
                int purpleBg = ContextCompat.getColor(this, R.color.badge_ai_bg);
                int purpleText = ContextCompat.getColor(this, R.color.badge_ai_text);

                for (String taste : tastes) {
                    Chip chip = new Chip(this);
                    chip.setText(taste);
                    chip.setChipBackgroundColor(ColorStateList.valueOf(purpleBg));
                    chip.setTextColor(purpleText);
                    chip.setTextSize(12f);
                    chip.setClickable(false);
                    chip.setCheckable(false);
                    binding.chipGroupTastes.addView(chip);
                }
                binding.chipGroupTastes.setVisibility(View.VISIBLE);
            } else {
                binding.chipGroupTastes.setVisibility(View.GONE);
            }

            // Past Destinations Exclusion Banner (AI-09, T-09)
            List<String> pastDestinations = state.getPastDestinations();
            if (pastDestinations != null && !pastDestinations.isEmpty()) {
                binding.tvPastDestinations.setVisibility(View.VISIBLE);
                String joined = String.join(", ", pastDestinations);
                binding.tvPastDestinations.setText(getString(R.string.ai_not_proposed_again, joined));
            } else {
                binding.tvPastDestinations.setVisibility(View.GONE);
            }

            binding.tvLoadingSubtitle.setText(getString(R.string.ai_finding_destinations_subtitle, client.getFullName()));
        }

        // 5. Container Visibility Management
        if (state.isQueryingAi()) {
            binding.layoutQueryForm.setVisibility(View.GONE);
            binding.layoutLoading.setVisibility(View.VISIBLE);
            binding.layoutResults.setVisibility(View.GONE);
            binding.tvScreenTitle.setText(R.string.ai_destination_ideas_title);
        } else if (!state.getSuggestions().isEmpty()) {
            binding.layoutQueryForm.setVisibility(View.GONE);
            binding.layoutLoading.setVisibility(View.GONE);
            binding.layoutResults.setVisibility(View.VISIBLE);

            String clientName = client != null ? client.getFullName() : "";
            binding.tvScreenTitle.setText(getString(R.string.ai_three_ideas_for_client, clientName));

            // Summary Badges
            binding.tvSummarySeason.setText(capitalize(state.getSeason()));
            binding.tvSummaryDays.setText(getString(R.string.ai_summary_days, state.getDurationDays()));
            binding.tvSummaryTravelers.setText(state.getTravelers() == 1
                    ? getString(R.string.ai_summary_travelers_single)
                    : getString(R.string.ai_summary_travelers_multiple, state.getTravelers()));
            binding.tvSummaryBudget.setText(getString(R.string.ai_summary_budget, state.getBudget()));

            // Update RecyclerView with Suggestions and Saved status
            adapter.setSuggestions(state.getSuggestions(), state.getSavedSuggestionKeys());
        } else {
            binding.layoutQueryForm.setVisibility(View.VISIBLE);
            binding.layoutLoading.setVisibility(View.GONE);
            binding.layoutResults.setVisibility(View.GONE);
            binding.tvScreenTitle.setText(R.string.ai_destination_ideas_title);
        }
    }

    @Override
    public void onSaveSuggestion(@NonNull AISuggestion suggestion) {
        viewModel.saveSuggestion(suggestion);
    }

    @Override
    public void onCreateTripFromSuggestion(@NonNull AISuggestion suggestion) {
        Intent intent = new Intent(this, TripPaymentActivity.class);
        intent.putExtra(TripPaymentActivity.EXTRA_CLIENT_ID, clientId);
        intent.putExtra(TripPaymentActivity.EXTRA_PREFILL_COUNTRY, suggestion.getCountry());
        intent.putExtra(TripPaymentActivity.EXTRA_PREFILL_CITY, suggestion.getCity());
        if (suggestion.getEstimatedPrice() != null) {
            intent.putExtra(TripPaymentActivity.EXTRA_PREFILL_PRICE, suggestion.getEstimatedPrice().toPlainString());
        }
        if (suggestion.getId() != null) {
            intent.putExtra(TripPaymentActivity.EXTRA_SUGGESTION_ID, suggestion.getId());
        }
        startActivity(intent);
    }

    private String capitalize(String text) {
        if (text == null || text.isEmpty()) return "";
        return text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }
}
