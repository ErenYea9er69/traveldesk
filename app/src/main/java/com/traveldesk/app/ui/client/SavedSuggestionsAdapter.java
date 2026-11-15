package com.traveldesk.app.ui.client;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ItemSavedSuggestionBinding;
import com.traveldesk.app.domain.model.AISuggestion;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter binding saved AISuggestion into item_saved_suggestion.xml (AI-10).
 */
public class SavedSuggestionsAdapter extends RecyclerView.Adapter<SavedSuggestionsAdapter.SuggestionViewHolder> {

    public interface OnSuggestionClickListener {
        void onCreateTripClick(@NonNull AISuggestion suggestion);
    }

    private final List<AISuggestion> suggestions = new ArrayList<>();
    private final OnSuggestionClickListener clickListener;

    public SavedSuggestionsAdapter(@Nullable OnSuggestionClickListener clickListener) {
        this.clickListener = clickListener;
    }

    public void submitList(@Nullable List<AISuggestion> list) {
        suggestions.clear();
        if (list != null) {
            suggestions.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public SuggestionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSavedSuggestionBinding binding = ItemSavedSuggestionBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new SuggestionViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull SuggestionViewHolder holder, int position) {
        holder.bind(suggestions.get(position), clickListener);
    }

    @Override
    public int getItemCount() {
        return suggestions.size();
    }

    public static class SuggestionViewHolder extends RecyclerView.ViewHolder {

        private final ItemSavedSuggestionBinding binding;

        public SuggestionViewHolder(@NonNull ItemSavedSuggestionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(@NonNull AISuggestion item, @Nullable OnSuggestionClickListener listener) {
            Context context = itemView.getContext();

            // 1. Destination (City, Country)
            String city = item.getCity() != null ? item.getCity().trim() : "";
            String country = item.getCountry() != null ? item.getCountry().trim() : "";
            String destination;
            if (!city.isEmpty() && !country.isEmpty()) {
                destination = city + ", " + country;
            } else if (!city.isEmpty()) {
                destination = city;
            } else if (!country.isEmpty()) {
                destination = country;
            } else {
                destination = "Destination Idea";
            }
            binding.tvSuggestionDestination.setText(destination);

            // 2. Details (Saved Date · Price TND)
            String priceStr = formatCurrencyNumber(item.getEstimatedPrice());
            Date createdAt = item.getCreatedAt();
            if (createdAt != null) {
                String dateStr = new SimpleDateFormat("d MMM", Locale.ENGLISH).format(createdAt);
                binding.tvSuggestionDetails.setText(context.getString(R.string.client_saved_date_format, dateStr, priceStr));
            } else {
                binding.tvSuggestionDetails.setText(priceStr + " " + context.getString(R.string.currency_tnd));
            }

            // 3. Reason Description
            String reason = item.getReason() != null ? item.getReason().trim() : "";
            binding.tvSuggestionReason.setText(reason);

            // 4. Status: Converted Badge vs Create Trip Button (AI-10, AI-08)
            boolean isConverted = item.getConvertedTripId() != null && !item.getConvertedTripId().trim().isEmpty();
            if (isConverted) {
                binding.tvConvertedBadge.setVisibility(View.VISIBLE);
                binding.btnCreateTrip.setVisibility(View.GONE);
            } else {
                binding.tvConvertedBadge.setVisibility(View.GONE);
                binding.btnCreateTrip.setVisibility(View.VISIBLE);
                binding.btnCreateTrip.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onCreateTripClick(item);
                    }
                });
            }
        }

        private static String formatCurrencyNumber(@Nullable BigDecimal amount) {
            if (amount == null) return "0";
            DecimalFormat df;
            if (amount.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) == 0) {
                df = new DecimalFormat("#,##0", new DecimalFormatSymbols(Locale.US));
            } else {
                df = new DecimalFormat("#,##0.###", new DecimalFormatSymbols(Locale.US));
            }
            return df.format(amount);
        }
    }
}
