package com.traveldesk.app.ui.client;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ItemClientBinding;
import com.traveldesk.app.domain.model.Client;
import com.traveldesk.app.domain.model.ClientWithStats;

import java.util.Locale;
import java.util.Objects;

/**
 * RecyclerView adapter for displaying client directory cards (CLI-06, CLI-07, T-06).
 */
public class ClientAdapter extends ListAdapter<ClientWithStats, ClientAdapter.ClientViewHolder> {

    public interface OnClientClickListener {
        void onClientClick(@NonNull ClientWithStats clientWithStats);
    }

    private final OnClientClickListener listener;

    private static final DiffUtil.ItemCallback<ClientWithStats> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<ClientWithStats>() {
                @Override
                public boolean areItemsTheSame(@NonNull ClientWithStats oldItem, @NonNull ClientWithStats newItem) {
                    if (oldItem.getClient() == null || newItem.getClient() == null) {
                        return false;
                    }
                    String oldId = oldItem.getClient().getId();
                    String newId = newItem.getClient().getId();
                    if (oldId != null && newId != null) {
                        return oldId.equals(newId);
                    }
                    return Objects.equals(oldItem.getClient().getPhone(), newItem.getClient().getPhone());
                }

                @Override
                public boolean areContentsTheSame(@NonNull ClientWithStats oldItem, @NonNull ClientWithStats newItem) {
                    return Objects.equals(oldItem, newItem);
                }
            };

    public ClientAdapter(@Nullable OnClientClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ClientViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemClientBinding binding = ItemClientBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ClientViewHolder(binding, listener);
    }

    @Override
    public void onBindViewHolder(@NonNull ClientViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    public static class ClientViewHolder extends RecyclerView.ViewHolder {

        private final ItemClientBinding binding;
        private final OnClientClickListener listener;

        public ClientViewHolder(@NonNull ItemClientBinding binding, @Nullable OnClientClickListener listener) {
            super(binding.getRoot());
            this.binding = binding;
            this.listener = listener;
        }

        public void bind(@NonNull ClientWithStats item) {
            Client client = item.getClient();
            Context context = itemView.getContext();

            String name = (client != null && client.getFullName() != null) ? client.getFullName().trim() : "";
            binding.tvClientName.setText(name);

            // Circular Initials Avatar (e.g. "SB" for Salma Ben Ali)
            String initials = getInitials(name);
            binding.tvAvatarInitials.setText(initials);
            if (binding.tvAvatarInitials.getBackground() != null) {
                binding.tvAvatarInitials.getBackground().mutate().setTint(AvatarHelper.getBackgroundColor(name));
            }
            binding.tvAvatarInitials.setTextColor(AvatarHelper.getTextColor(name));

            // Subtitle: Phone · City (e.g. "98456123 · Tunis")
            String phone = (client != null && client.getPhone() != null) ? client.getPhone().trim() : "";
            String city = (client != null && client.getCity() != null) ? client.getCity().trim() : "";

            StringBuilder subtitle = new StringBuilder();
            if (!phone.isEmpty()) {
                subtitle.append(phone);
            }
            if (!city.isEmpty()) {
                if (subtitle.length() > 0) {
                    subtitle.append(" · ");
                }
                subtitle.append(city);
            }
            binding.tvClientSubtitle.setText(subtitle.toString());

            // Trip count badge: "1 trip" or "2 trips"
            int tripCount = item.getTripCount();
            String tripsBadge;
            if (tripCount == 1) {
                tripsBadge = context.getString(R.string.client_trips_count_single);
            } else {
                tripsBadge = context.getString(R.string.client_trips_count_multiple, tripCount);
            }
            binding.tvTripCountBadge.setText(tripsBadge);

            // Click listener
            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) {
                    listener.onClientClick(item);
                }
            });
        }

        /**
         * Computes 1-2 letter uppercase initials from a client's full name.
         */
        @NonNull
        public static String getInitials(@Nullable String fullName) {
            if (fullName == null || fullName.trim().isEmpty()) {
                return "?";
            }
            String[] parts = fullName.trim().split("\\s+");
            if (parts.length >= 2) {
                String first = parts[0].isEmpty() ? "" : parts[0].substring(0, 1);
                String second = parts[1].isEmpty() ? "" : parts[1].substring(0, 1);
                return (first + second).toUpperCase(Locale.ROOT);
            } else {
                String single = parts[0];
                return single.length() >= 2
                        ? single.substring(0, 2).toUpperCase(Locale.ROOT)
                        : single.toUpperCase(Locale.ROOT);
            }
        }
    }
}
