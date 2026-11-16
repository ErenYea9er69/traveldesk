package com.traveldesk.app.ui.ai;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ItemDestinationCardBinding;
import com.traveldesk.app.domain.model.AISuggestion;
import com.traveldesk.app.ui.dashboard.IataCodeHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * RecyclerView adapter binding AI destination recommendation cards.
 * Implements Save action (AI-06) and Create trip conversion action (AI-08, T-10).
 */
public class DestinationCardsAdapter extends RecyclerView.Adapter<DestinationCardsAdapter.ViewHolder> {

    public interface OnDestinationActionListener {
        void onSaveSuggestion(@NonNull AISuggestion suggestion);
        void onCreateTripFromSuggestion(@NonNull AISuggestion suggestion);
    }

    private final List<AISuggestion> suggestions = new ArrayList<>();
    private final Set<String> savedKeys = new HashSet<>();
    private final OnDestinationActionListener listener;

    public DestinationCardsAdapter(@Nullable OnDestinationActionListener listener) {
        this.listener = listener;
    }

    public void setSuggestions(@Nullable List<AISuggestion> newSuggestions, @Nullable Set<String> newSavedKeys) {
        this.suggestions.clear();
        if (newSuggestions != null) {
            this.suggestions.addAll(newSuggestions);
        }
        this.savedKeys.clear();
        if (newSavedKeys != null) {
            this.savedKeys.addAll(newSavedKeys);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemDestinationCardBinding binding = ItemDestinationCardBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(suggestions.get(position));
    }

    @Override
    public int getItemCount() {
        return suggestions.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {

        private final ItemDestinationCardBinding binding;

        ViewHolder(@NonNull ItemDestinationCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull AISuggestion suggestion) {
            Context context = itemView.getContext();

            // Airport IATA code pill
            String airportCode = IataCodeHelper.getIataCode(suggestion.getCity());
            binding.tvAirportCode.setText(airportCode);

            // City and Country
            binding.tvDestinationCity.setText(suggestion.getCity());
            binding.tvDestinationCountry.setText(suggestion.getCountry());

            // Estimated Price
            if (suggestion.getEstimatedPrice() != null) {
                String formatted = AIAssistantUiState.formatCurrencyNumber(suggestion.getEstimatedPrice());
                binding.tvEstimatedPrice.setText(context.getString(R.string.trip_remaining_balance_display, formatted));
            } else {
                binding.tvEstimatedPrice.setText("");
            }

            // Reason
            binding.tvMatchReason.setText(suggestion.getReason());

            // Save button state
            boolean isSaved = isSuggestionSaved(suggestion);
            if (isSaved) {
                binding.btnSaveSuggestion.setText(R.string.ai_saved_badge);
                binding.btnSaveSuggestion.setIconResource(R.drawable.ic_check);
                int emerald = ContextCompat.getColor(context, R.color.badge_confirmed_text);
                binding.btnSaveSuggestion.setTextColor(emerald);
                binding.btnSaveSuggestion.setIconTint(ColorStateList.valueOf(emerald));
                binding.btnSaveSuggestion.setStrokeColor(ColorStateList.valueOf(emerald));
                binding.btnSaveSuggestion.setEnabled(false);
            } else {
                binding.btnSaveSuggestion.setText(R.string.ai_save_button);
                binding.btnSaveSuggestion.setIconResource(R.drawable.ic_spark);
                int primaryText = ContextCompat.getColor(context, R.color.text_primary);
                int mutedText = ContextCompat.getColor(context, R.color.text_secondary);
                int divider = ContextCompat.getColor(context, R.color.divider_color);
                binding.btnSaveSuggestion.setTextColor(primaryText);
                binding.btnSaveSuggestion.setIconTint(ColorStateList.valueOf(mutedText));
                binding.btnSaveSuggestion.setStrokeColor(ColorStateList.valueOf(divider));
                binding.btnSaveSuggestion.setEnabled(true);
            }

            binding.btnSaveSuggestion.setOnClickListener(v -> {
                if (listener != null && !isSaved) {
                    listener.onSaveSuggestion(suggestion);
                }
            });

            binding.btnCreateTrip.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onCreateTripFromSuggestion(suggestion);
                }
            });
        }

        private boolean isSuggestionSaved(@NonNull AISuggestion suggestion) {
            if (suggestion.getId() != null && savedKeys.contains(suggestion.getId())) {
                return true;
            }
            String key = suggestion.getCity() + "_" + suggestion.getCountry();
            return savedKeys.contains(key);
        }
    }
}
