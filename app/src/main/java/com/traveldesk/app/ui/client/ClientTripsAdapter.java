package com.traveldesk.app.ui.client;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ItemClientTripBinding;
import com.traveldesk.app.domain.model.Trip;
import com.traveldesk.app.domain.model.TripStatus;
import com.traveldesk.app.domain.model.TripWithDetails;
import com.traveldesk.app.ui.dashboard.IataCodeHelper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter binding TripWithDetails into item_client_trip.xml (CLI-08).
 */
public class ClientTripsAdapter extends RecyclerView.Adapter<ClientTripsAdapter.TripViewHolder> {

    public interface OnTripClickListener {
        void onTripClick(@NonNull TripWithDetails tripWithDetails);
    }

    private final List<TripWithDetails> trips = new ArrayList<>();
    private final OnTripClickListener clickListener;

    public ClientTripsAdapter(@Nullable OnTripClickListener clickListener) {
        this.clickListener = clickListener;
    }

    public void submitList(@Nullable List<TripWithDetails> list) {
        trips.clear();
        if (list != null) {
            trips.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TripViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemClientTripBinding binding = ItemClientTripBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new TripViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull TripViewHolder holder, int position) {
        holder.bind(trips.get(position), clickListener);
    }

    @Override
    public int getItemCount() {
        return trips.size();
    }

    public static class TripViewHolder extends RecyclerView.ViewHolder {

        private final ItemClientTripBinding binding;

        public TripViewHolder(@NonNull ItemClientTripBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(@NonNull TripWithDetails item, @Nullable OnTripClickListener listener) {
            Trip trip = item.getTrip();
            Context context = itemView.getContext();

            // 1. 3-letter IATA Badge
            String city = (trip != null && trip.getCity() != null) ? trip.getCity() : "";
            String iata = item.getDestinationCode();
            if (iata == null || iata.trim().isEmpty()) {
                iata = IataCodeHelper.getIataCode(city);
            }
            binding.tvAirportCode.setText(iata);

            // 2. Destination City & Country
            String country = (trip != null && trip.getCountry() != null) ? trip.getCountry() : "";
            String destination;
            if (!city.isEmpty() && !country.isEmpty()) {
                destination = city + ", " + country;
            } else if (!city.isEmpty()) {
                destination = city;
            } else if (!country.isEmpty()) {
                destination = country;
            } else {
                destination = "Trip Destination";
            }
            binding.tvDestination.setText(destination);

            // 3. Travel Dates Range (e.g. "22 to 29 Nov 2026")
            Date departure = (trip != null) ? trip.getDepartureDate() : null;
            Date returnDate = (trip != null) ? trip.getReturnDate() : null;
            binding.tvTripDates.setText(formatTripDates(departure, returnDate));

            // 4. Status Badge Pill
            TripStatus status = (trip != null && trip.getStatus() != null) ? trip.getStatus() : TripStatus.PENDING;
            if (status == TripStatus.CONFIRMED) {
                binding.tvTripStatus.setText(R.string.trip_confirmed_badge);
                binding.tvTripStatus.setBackgroundResource(R.drawable.badge_confirmed);
                binding.tvTripStatus.setTextColor(ContextCompat.getColor(context, R.color.badge_confirmed_text));
            } else if (status == TripStatus.COMPLETED) {
                binding.tvTripStatus.setText("Trip Done");
                binding.tvTripStatus.setBackgroundResource(R.drawable.badge_confirmed);
                binding.tvTripStatus.setTextColor(ContextCompat.getColor(context, R.color.badge_confirmed_text));
            } else {
                binding.tvTripStatus.setText(R.string.trip_pending_badge);
                binding.tvTripStatus.setBackgroundResource(R.drawable.badge_pending);
                binding.tvTripStatus.setTextColor(ContextCompat.getColor(context, R.color.badge_pending_text));
            }

            // 5. Payment Progress Bar (handles single and multi-traveler trips)
            BigDecimal remaining = item.getRemainingBalance() != null
                    ? item.getRemainingBalance() : BigDecimal.ZERO;
            BigDecimal totalPrice = BigDecimal.ZERO;
            if (trip != null) {
                totalPrice = trip.getEffectiveParticipantIds().size() > 1
                        ? trip.getEffectiveUnitPrice()
                        : (trip.getTotalPrice() != null ? trip.getTotalPrice() : BigDecimal.ZERO);
            }
            BigDecimal paidAmount = totalPrice.subtract(remaining).max(BigDecimal.ZERO);

            int progressPercent = 0;
            if (totalPrice.compareTo(BigDecimal.ZERO) > 0) {
                progressPercent = paidAmount.multiply(new BigDecimal(100))
                        .divide(totalPrice, RoundingMode.HALF_UP)
                        .intValue();
            }
            binding.progressBarTrip.setProgress(Math.min(100, Math.max(0, progressPercent)));

            // 6. Paid Amount Label: e.g. "Paid 1,000 of 3,000 TND"
            String paidStr = formatCurrencyNumber(paidAmount);
            String totalStr = formatCurrencyNumber(totalPrice);
            binding.tvPaidAmount.setText(context.getString(R.string.trip_paid_of_total_format, paidStr, totalStr));

            // 7. Remaining Balance & Late Tag: e.g. "2,000 left · Late"
            String remainingStr = formatCurrencyNumber(remaining);

            if (item.isLate()) {
                binding.tvRemainingStatus.setText(context.getString(R.string.trip_left_late_format, remainingStr));
                binding.tvRemainingStatus.setTextColor(ContextCompat.getColor(context, R.color.badge_late_text));
            } else {
                binding.tvRemainingStatus.setText(context.getString(R.string.trip_left_format, remainingStr));
                binding.tvRemainingStatus.setTextColor(ContextCompat.getColor(context, R.color.text_muted));
            }

            // 8. Click listener
            if (listener != null) {
                itemView.setOnClickListener(v -> listener.onTripClick(item));
            } else {
                itemView.setOnClickListener(null);
            }
        }

        @NonNull
        public static String formatTripDates(@Nullable Date departure, @Nullable Date returnDate) {
            if (departure == null && returnDate == null) {
                return "";
            }
            if (departure != null && returnDate == null) {
                return new SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(departure);
            }
            if (departure == null) {
                return new SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(returnDate);
            }

            SimpleDateFormat monthYearFormat = new SimpleDateFormat("MMM yyyy", Locale.ENGLISH);
            String depMY = monthYearFormat.format(departure);
            String retMY = monthYearFormat.format(returnDate);

            if (depMY.equals(retMY)) {
                SimpleDateFormat dayFormat = new SimpleDateFormat("d", Locale.ENGLISH);
                SimpleDateFormat fullFormat = new SimpleDateFormat("d MMM yyyy", Locale.ENGLISH);
                return dayFormat.format(departure) + " to " + fullFormat.format(returnDate);
            } else {
                SimpleDateFormat shortFormat = new SimpleDateFormat("d MMM", Locale.ENGLISH);
                SimpleDateFormat fullFormat = new SimpleDateFormat("d MMM yyyy", Locale.ENGLISH);
                return shortFormat.format(departure) + " to " + fullFormat.format(returnDate);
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
