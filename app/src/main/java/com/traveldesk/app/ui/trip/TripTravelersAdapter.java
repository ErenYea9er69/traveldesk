package com.traveldesk.app.ui.trip;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ItemTripTravelerBinding;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.ui.client.ClientAdapter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Adapter rendering enrolled travelers in a Trip along with each traveler's own
 * paid balance, payment methods (Cash/Card/Bank Transfer), and Payment Done status.
 */
public class TripTravelersAdapter extends RecyclerView.Adapter<TripTravelersAdapter.ViewHolder> {

    public static final class TravelerSummary {
        private final String clientId;
        private final String clientName;
        private final BigDecimal paid;
        private final BigDecimal totalDue;
        private final BigDecimal remaining;
        private final boolean isLate;
        private final String methodsSummary;

        public TravelerSummary(String clientId, String clientName, BigDecimal paid,
                               BigDecimal totalDue, BigDecimal remaining, boolean isLate, String methodsSummary) {
            this.clientId = clientId;
            this.clientName = clientName;
            this.paid = paid;
            this.totalDue = totalDue;
            this.remaining = remaining;
            this.isLate = isLate;
            this.methodsSummary = methodsSummary;
        }

        public String getClientId() { return clientId; }
        public String getClientName() { return clientName; }
        public BigDecimal getPaid() { return paid; }
        public BigDecimal getTotalDue() { return totalDue; }
        public BigDecimal getRemaining() { return remaining; }
        public boolean isLate() { return isLate; }
        public String getMethodsSummary() { return methodsSummary; }
        public boolean isPaymentDone() {
            return totalDue.compareTo(BigDecimal.ZERO) > 0 && remaining.compareTo(BigDecimal.ZERO) <= 0;
        }
    }

    public interface OnTravelerClickListener {
        void onTravelerClick(@NonNull TravelerSummary traveler);
    }

    private final List<TravelerSummary> items = new ArrayList<>();
    private final OnTravelerClickListener listener;

    public TripTravelersAdapter(@Nullable OnTravelerClickListener listener) {
        this.listener = listener;
    }

    public void submitList(@Nullable List<TravelerSummary> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTripTravelerBinding binding = ItemTripTravelerBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemTripTravelerBinding binding;

        ViewHolder(@NonNull ItemTripTravelerBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull TravelerSummary item, @Nullable OnTravelerClickListener listener) {
            Context ctx = itemView.getContext();
            String name = item.getClientName() != null && !item.getClientName().isEmpty()
                    ? item.getClientName() : "Traveler";
            binding.tvTravelerName.setText(name);
            binding.tvTravelerInitials.setText(ClientAdapter.ClientViewHolder.getInitials(name));

            String paidStr = TripPaymentUiState.formatCurrencyNumber(item.getPaid());
            String totalStr = TripPaymentUiState.formatCurrencyNumber(item.getTotalDue());
            String methods = item.getMethodsSummary() != null && !item.getMethodsSummary().isEmpty()
                    ? " · " + item.getMethodsSummary()
                    : "";
            if (item.isPaymentDone()) {
                binding.tvTravelerPaymentSummary.setText("Paid " + totalStr + " TND" + methods);
            } else if (item.getPaid().compareTo(BigDecimal.ZERO) == 0) {
                binding.tvTravelerPaymentSummary.setText("Owes " + totalStr + " TND · Unpaid");
            } else {
                binding.tvTravelerPaymentSummary.setText("Paid " + paidStr + " / " + totalStr + " TND" + methods);
            }

            if (item.isPaymentDone()) {
                binding.tvTravelerStatusBadge.setBackgroundResource(R.drawable.badge_confirmed);
                binding.tvTravelerStatusBadge.setTextColor(ContextCompat.getColor(ctx, R.color.badge_confirmed_text));
                binding.tvTravelerStatusBadge.setText("Payment Done");
            } else if (item.isLate()) {
                binding.tvTravelerStatusBadge.setBackgroundResource(R.drawable.badge_late);
                binding.tvTravelerStatusBadge.setTextColor(ContextCompat.getColor(ctx, R.color.badge_late_text));
                binding.tvTravelerStatusBadge.setText(
                        item.getPaid().compareTo(BigDecimal.ZERO) > 0 ? "Partial · Late" : "Not Paid · Late");
            } else if (TripCalculator.isConfirmedThresholdMet(item.getTotalDue(), item.getPaid())) {
                binding.tvTravelerStatusBadge.setBackgroundResource(R.drawable.badge_airport_brand);
                binding.tvTravelerStatusBadge.setTextColor(ContextCompat.getColor(ctx, R.color.primary));
                binding.tvTravelerStatusBadge.setText("Confirmed");
            } else if (item.getPaid().compareTo(BigDecimal.ZERO) > 0) {
                binding.tvTravelerStatusBadge.setBackgroundResource(R.drawable.badge_pending);
                binding.tvTravelerStatusBadge.setTextColor(ContextCompat.getColor(ctx, R.color.badge_pending_text));
                binding.tvTravelerStatusBadge.setText("Partial");
            } else {
                binding.tvTravelerStatusBadge.setBackgroundResource(R.drawable.badge_pending);
                binding.tvTravelerStatusBadge.setTextColor(ContextCompat.getColor(ctx, R.color.badge_pending_text));
                binding.tvTravelerStatusBadge.setText("Not Paid");
            }

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) {
                    listener.onTravelerClick(item);
                }
            });
        }
    }
}
