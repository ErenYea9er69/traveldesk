package com.traveldesk.app.worker;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Helper class for managing late payment notifications and channels.
 * Formats notification copy strictly without exposing passport numbers
 * or any client PII per GC-10 and Section 9 of the specifications.
 */
public class NotificationHelper implements NotificationHelperWrapper {

    public static final String CHANNEL_ID = "late_payments_channel";
    public static final String CHANNEL_NAME = "Late Payment Alerts";
    public static final String CHANNEL_DESCRIPTION = "Alerts for trips with overdue payments";
    public static final String NOTIFICATION_TITLE = "TravelDesk: Late Payments";
    public static final int NOTIFICATION_ID = 1001;

    public NotificationHelper() {
    }

    /**
     * Initializes the notification channel on Android O (API 26) and above.
     *
     * @param context Android context
     */
    public static void createNotificationChannel(@NonNull Context context) {
        if (context == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription(CHANNEL_DESCRIPTION);
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    /**
     * Formats the notification body text according to Section 4.7 (EXT-02) and GC-10.
     * Example: "You have 2 late payments to collect totaling 3,450.000 TND."
     * Contains zero client PII, zero client names, and zero passport numbers.
     *
     * @param lateTripCount number of late trips
     * @param totalLateAmount aggregated overdue balance in TND
     * @return formatted message string
     */
    public static String formatNotificationMessage(int lateTripCount, @Nullable BigDecimal totalLateAmount) {
        BigDecimal safeAmount = (totalLateAmount != null)
                ? totalLateAmount.setScale(3, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
        String formattedAmount = String.format(Locale.US, "%,.3f", safeAmount);
        String paymentWord = (lateTripCount == 1) ? "late payment" : "late payments";
        return String.format(Locale.US, "You have %d %s to collect totaling %s TND.",
                lateTripCount, paymentWord, formattedAmount);
    }

    /**
     * Displays a system notification with the count and total late amount.
     * Respects Android 13+ POST_NOTIFICATIONS permission restrictions.
     *
     * @param context Android context
     * @param lateTripCount number of overdue trips
     * @param totalLateAmount total overdue balance in TND
     */
    @Override
    public void showLatePaymentNotification(Context context, int lateTripCount, BigDecimal totalLateAmount) {
        if (context == null || lateTripCount <= 0) {
            return;
        }

        createNotificationChannel(context);

        String message = formatNotificationMessage(lateTripCount, totalLateAmount);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle(NOTIFICATION_TITLE)
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            manager.notify(NOTIFICATION_ID, builder.build());
        } catch (SecurityException ignored) {
            // Gracefully handled when notification permission has not yet been granted
        }
    }
}
