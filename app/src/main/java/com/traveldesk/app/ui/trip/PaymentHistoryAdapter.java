package com.traveldesk.app.ui.trip;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.traveldesk.app.R;
import com.traveldesk.app.databinding.ItemPaymentInstallmentBinding;
import com.traveldesk.app.domain.model.Payment;
import com.traveldesk.app.domain.model.PaymentMethod;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter binding payment installments into item_payment_installment.xml (PAY-06, PAY-07).
 * Displays installment amount, date, method, and delete action.
 */
public class PaymentHistoryAdapter extends RecyclerView.Adapter<PaymentHistoryAdapter.PaymentViewHolder> {

    public interface OnPaymentDeleteClickListener {
        void onDeletePaymentClick(@NonNull Payment payment);
    }

    private final List<Payment> payments = new ArrayList<>();
    private final java.util.Map<String, String> clientNames = new java.util.HashMap<>();
    private final OnPaymentDeleteClickListener deleteClickListener;

    public PaymentHistoryAdapter(@Nullable OnPaymentDeleteClickListener deleteClickListener) {
        this.deleteClickListener = deleteClickListener;
    }

    public void setClientNames(@Nullable java.util.Map<String, String> namesMap) {
        clientNames.clear();
        if (namesMap != null) {
            clientNames.putAll(namesMap);
        }
        notifyDataSetChanged();
    }

    public void submitList(@Nullable List<Payment> list) {
        payments.clear();
        if (list != null) {
            payments.addAll(list);
            // Sort reverse-chronologically (newest date first, PAY-06)
            Collections.sort(payments, (p1, p2) -> {
                Date d1 = p1.getDate() != null ? p1.getDate() : new Date(0);
                Date d2 = p2.getDate() != null ? p2.getDate() : new Date(0);
                return d2.compareTo(d1);
            });
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PaymentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemPaymentInstallmentBinding binding = ItemPaymentInstallmentBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new PaymentViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull PaymentViewHolder holder, int position) {
        Payment payment = payments.get(position);
        String clientName = payment.getClientId() != null ? clientNames.get(payment.getClientId()) : null;
        holder.bind(payment, clientName, deleteClickListener);
    }

    @Override
    public int getItemCount() {
        return payments.size();
    }

    public static class PaymentViewHolder extends RecyclerView.ViewHolder {

        private final ItemPaymentInstallmentBinding binding;

        public PaymentViewHolder(@NonNull ItemPaymentInstallmentBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(@NonNull Payment payment,
                         @Nullable String clientName,
                         @Nullable OnPaymentDeleteClickListener deleteListener) {
            Context context = itemView.getContext();

            // 1. Amount display (e.g. +3,000 TND)
            String formattedAmount = TripPaymentUiState.formatCurrencyNumber(payment.getAmount());
            String amountDisplay = "+" + formattedAmount + " TND";
            binding.tvPaymentAmount.setText(amountDisplay);

            // 2. Subtitle: [Client · ]Date · Method
            String dateStr = "—";
            if (payment.getDate() != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.US);
                dateStr = sdf.format(payment.getDate());
            }

            String methodStr = formatPaymentMethod(context, payment.getMethod());
            String subtitle = (clientName != null && !clientName.trim().isEmpty())
                    ? clientName.trim() + " · " + dateStr + " · " + methodStr
                    : dateStr + " · " + methodStr;
            binding.tvPaymentSubtitle.setText(subtitle);

            // 3. Delete button action
            binding.btnDeleteInstallment.setOnClickListener(v -> {
                if (deleteListener != null) {
                    deleteListener.onDeletePaymentClick(payment);
                }
            });
        }

        @NonNull
        private static String formatPaymentMethod(@NonNull Context context, @Nullable PaymentMethod method) {
            if (method == null) {
                return context.getString(R.string.trip_payment_method_cash);
            }
            switch (method) {
                case CARD:
                    return context.getString(R.string.trip_payment_method_card);
                case TRANSFER:
                    return context.getString(R.string.trip_payment_method_transfer);
                case CASH:
                default:
                    return context.getString(R.string.trip_payment_method_cash);
            }
        }
    }
}
