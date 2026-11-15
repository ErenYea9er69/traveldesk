package com.traveldesk.app.worker;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.traveldesk.app.data.repository.TripRepository;
import com.traveldesk.app.data.repository.TripRepositoryImpl;
import com.traveldesk.app.domain.engine.TripCalculator;
import com.traveldesk.app.domain.model.Trip;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * AndroidX WorkManager background Worker for daily late payment monitoring (EXT-02).
 * Runs daily at 09:00 AM, queries active trips belonging to the authenticated agent (BR-01),
 * determines overdue trips using BR-05 (departureDate <= now + 15 days && remainingBalance > 0),
 * aggregates the overdue amount in TND (BR-06), and posts a local notification without PII (GC-10).
 */
public class LatePaymentWorker extends Worker {

    private static final long TASK_TIMEOUT_SECONDS = 30L;

    private TripRepository tripRepository;
    private NotificationHelperWrapper notificationHelper;
    private Date currentDate;

    /**
     * Standard constructor required by WorkManager runtime.
     *
     * @param context Application context
     * @param params Worker parameters
     */
    public LatePaymentWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    /**
     * Test / dependency injection constructor.
     *
     * @param context Application context
     * @param params Worker parameters
     * @param tripRepository Injected TripRepository implementation or mock
     * @param notificationHelper Injected notification helper or mock
     */
    public LatePaymentWorker(@NonNull Context context,
                              @NonNull WorkerParameters params,
                              @Nullable TripRepository tripRepository,
                              @Nullable NotificationHelperWrapper notificationHelper) {
        super(context, params);
        this.tripRepository = tripRepository;
        this.notificationHelper = notificationHelper;
    }

    public void setTripRepository(@NonNull TripRepository tripRepository) {
        this.tripRepository = tripRepository;
    }

    public void setNotificationHelper(@NonNull NotificationHelperWrapper notificationHelper) {
        this.notificationHelper = notificationHelper;
    }

    public void setCurrentDate(@Nullable Date currentDate) {
        this.currentDate = currentDate;
    }

    private TripRepository getTripRepository() {
        if (tripRepository == null) {
            tripRepository = new TripRepositoryImpl();
        }
        return tripRepository;
    }

    private NotificationHelperWrapper getNotificationHelper() {
        if (notificationHelper == null) {
            notificationHelper = new NotificationHelper();
        }
        return notificationHelper;
    }

    private List<Trip> awaitTask(Task<List<Trip>> task) throws Exception {
        if (task.isComplete()) {
            if (task.isSuccessful()) {
                return task.getResult();
            } else {
                Exception e = task.getException();
                throw e != null ? e : new RuntimeException("Task failed");
            }
        }
        return Tasks.await(task, TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            Date now = (currentDate != null) ? currentDate : new Date();

            TripRepository repo = getTripRepository();
            Task<List<Trip>> task = repo.getAllAgentTrips();
            if (task == null) {
                return Result.success();
            }

            List<Trip> trips = awaitTask(task);
            if (trips == null || trips.isEmpty()) {
                return Result.success();
            }

            List<Trip> lateTrips = new ArrayList<>();
            for (Trip trip : trips) {
                if (trip == null || trip.getTotalPrice() == null) {
                    continue;
                }
                BigDecimal paid = (trip.getPaidAmount() != null) ? trip.getPaidAmount() : BigDecimal.ZERO;
                BigDecimal remaining;
                try {
                    remaining = TripCalculator.calculateRemainingBalance(trip.getTotalPrice(), paid);
                } catch (IllegalArgumentException e) {
                    continue;
                }

                if (TripCalculator.isTripLate(trip.getDepartureDate(), remaining, now)) {
                    lateTrips.add(trip);
                }
            }

            int lateCount = lateTrips.size();
            if (lateCount > 0) {
                BigDecimal totalLateAmount = TripCalculator.calculateTotalLateAmount(trips, now);
                getNotificationHelper().showLatePaymentNotification(
                        getApplicationContext(),
                        lateCount,
                        totalLateAmount
                );
            }

            return Result.success();
        } catch (Exception e) {
            return Result.retry();
        } catch (Throwable t) {
            return Result.failure();
        }
    }
}
