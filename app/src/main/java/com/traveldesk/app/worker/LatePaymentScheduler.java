package com.traveldesk.app.worker;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.Calendar;
import java.util.concurrent.TimeUnit;

/**
 * Helper for scheduling the daily late payment background check with AndroidX WorkManager.
 * Configures a PeriodicWorkRequest to run every 24 hours with an initial delay targeted at 09:00 AM.
 */
public final class LatePaymentScheduler {

    public static final String UNIQUE_WORK_NAME = "late_payment_check_periodic_work";
    public static final int DEFAULT_TARGET_HOUR = 9;
    public static final int DEFAULT_TARGET_MINUTE = 0;
    public static final long REPEAT_INTERVAL_HOURS = 24L;

    private LatePaymentScheduler() {
        // Prevent instantiation
    }

    /**
     * Calculates the initial delay in milliseconds from 'now' to the next occurrence
     * of targetHour:targetMinute.
     *
     * - If now is 07:00 and target is 09:00 -> delay is 2 hours.
     * - If now is 09:00:00.000 and target is 09:00 -> delay is 0 milliseconds (immediate today).
     * - If now is 10:00 and target is 09:00 -> delay is 23 hours (tomorrow at 09:00).
     *
     * @param now reference Calendar representing current time (must not be null)
     * @param targetHour target hour of day (0-23)
     * @param targetMinute target minute (0-59)
     * @return delay in milliseconds until target time
     * @throws IllegalArgumentException if now is null or target time parameters are out of range
     */
    public static long calculateInitialDelayMillis(@NonNull Calendar now, int targetHour, int targetMinute) {
        if (now == null) {
            throw new IllegalArgumentException("Calendar 'now' cannot be null");
        }
        if (targetHour < 0 || targetHour > 23 || targetMinute < 0 || targetMinute > 59) {
            throw new IllegalArgumentException("Target hour must be 0-23 and minute must be 0-59");
        }

        Calendar target = (Calendar) now.clone();
        target.set(Calendar.HOUR_OF_DAY, targetHour);
        target.set(Calendar.MINUTE, targetMinute);
        target.set(Calendar.SECOND, 0);
        target.set(Calendar.MILLISECOND, 0);

        if (target.before(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1);
        }

        return target.getTimeInMillis() - now.getTimeInMillis();
    }

    /**
     * Builds a PeriodicWorkRequest for LatePaymentWorker with a 24-hour repeat interval
     * and the specified initial delay.
     *
     * @param initialDelayMillis initial delay before the first run
     * @return constructed PeriodicWorkRequest
     */
    public static PeriodicWorkRequest buildPeriodicWorkRequest(long initialDelayMillis) {
        return new PeriodicWorkRequest.Builder(
                LatePaymentWorker.class,
                REPEAT_INTERVAL_HOURS,
                TimeUnit.HOURS
        )
                .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
                .build();
    }

    /**
     * Enqueues the periodic late payment check with WorkManager.
     * Uses ExistingPeriodicWorkPolicy.KEEP so existing scheduled work is preserved.
     *
     * @param context Android context
     */
    public static void scheduleDailyLatePaymentCheck(@NonNull Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context cannot be null");
        }

        Calendar now = Calendar.getInstance();
        long initialDelayMillis = calculateInitialDelayMillis(now, DEFAULT_TARGET_HOUR, DEFAULT_TARGET_MINUTE);
        PeriodicWorkRequest workRequest = buildPeriodicWorkRequest(initialDelayMillis);

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
        );
    }

    /**
     * Cancels the scheduled periodic late payment check when disabled in settings.
     *
     * @param context Android context
     */
    public static void cancelDailyLatePaymentCheck(@NonNull Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context cannot be null");
        }
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME);
    }
}
