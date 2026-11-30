package com.traveldesk.app.ui.dashboard;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ItemNextDepartureBinding;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;
import com.traveldesk.app.domain.model.TripWithDetails;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter binding upcoming departures into item_next_departure.xml cards (DSH-02).
 */
public class NextDeparturesAdapter extends RecyclerView.Adapter<NextDeparturesAdapter.DepartureViewHolder> {

    public interface OnDepartureClickListener {
        void onDepartureClick(@NonNull TripWithDetails departure);
    }

    private final List<TripWithDetails> departures = new ArrayList<>();
    private final OnDepartureClickListener clickListener;

    public NextDeparturesAdapter(@Nullable OnDepartureClickListener clickListener) {
        this.clickListener = clickListener;
    }

    public void submitList(@Nullable List<TripWithDetails> list) {
        departures.clear();
        if (list != null) {
            departures.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DepartureViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemNextDepartureBinding binding = ItemNextDepartureBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new DepartureViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull DepartureViewHolder holder, int position) {
        TripWithDetails item = departures.get(position);
        holder.bind(item, clickListener);
    }

    @Override
    public int getItemCount() {
        return departures.size();
    }

    public static class DepartureViewHolder extends RecyclerView.ViewHolder {

        private final ItemNextDepartureBinding binding;

        public DepartureViewHolder(@NonNull ItemNextDepartureBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(@NonNull TripWithDetails item, @Nullable OnDepartureClickListener listener) {
            Trip trip = item.getTrip();
            String city = (trip != null && trip.getCity() != null) ? trip.getCity() : "";

            // IATA airport badge
            String iata = item.getDestinationCode();
            if (iata == null || iata.trim().isEmpty()) {
                iata = IataCodeHelper.getIataCode(city);
            }
            binding.tvIataCode.setText(iata);

            // City name
            binding.tvCity.setText(city);

            // Client name & formatted departure date (e.g. "Salma Ben Ali · 22 Nov")
            String client = item.getClientName();
            if (client == null || client.trim().isEmpty()) {
                client = "Client";
            }
            String dateFormatted = "";
            if (trip != null && trip.getDepartureDate() != null) {
                dateFormatted = new SimpleDateFormat("d MMM", Locale.ENGLISH).format(trip.getDepartureDate());
            }
            String clientAndDate = dateFormatted.isEmpty() ? client : client + " · " + dateFormatted;
            binding.tvClientAndDate.setText(clientAndDate);

            // Remaining balance in TND
            binding.tvRemainingBalance.setText(formatCurrency(item.getRemainingBalance()));

            // Status badge pill
            if (trip != null && trip.getStatus() == TripStatus.COMPLETED) {
                binding.tvStatusBadge.setText("Trip Done");
                binding.tvStatusBadge.setBackgroundResource(R.drawable.badge_confirmed);
                binding.tvStatusBadge.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.badge_confirmed_text));
            } else if (item.isLate()) {
                binding.tvStatusBadge.setText(R.string.trip_late_badge);
                binding.tvStatusBadge.setBackgroundResource(R.drawable.badge_late);
                binding.tvStatusBadge.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.badge_late_text));
            } else if (trip != null && trip.getStatus() == TripStatus.CONFIRMED) {
                binding.tvStatusBadge.setText(R.string.trip_confirmed_badge);
                binding.tvStatusBadge.setBackgroundResource(R.drawable.badge_confirmed);
                binding.tvStatusBadge.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.badge_confirmed_text));
            } else {
                binding.tvStatusBadge.setText(R.string.trip_pending_badge);
                binding.tvStatusBadge.setBackgroundResource(R.drawable.badge_pending);
                binding.tvStatusBadge.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.badge_pending_text));
            }

            // Click listener
            if (listener != null) {
                itemView.setOnClickListener(v -> listener.onDepartureClick(item));
            } else {
                itemView.setOnClickListener(null);
            }
        }

        private static String formatCurrency(@Nullable BigDecimal amount) {
            if (amount == null) return "0 TND";
            DecimalFormat df;
            if (amount.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) == 0) {
                df = new DecimalFormat("#,##0", new DecimalFormatSymbols(Locale.US));
            } else {
                df = new DecimalFormat("#,##0.###", new DecimalFormatSymbols(Locale.US));
            }
            return df.format(amount) + " TND";
        }
    }
}
