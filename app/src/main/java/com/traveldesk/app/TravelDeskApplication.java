package com.traveldesk.app;

import android.app.Application;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.traveldesk.app.data.preferences.AppPreferences;
import com.traveldesk.app.worker.LatePaymentScheduler;

/**
 * Application class for TravelDesk.
 * Handles safe global initialization:
 * - Firebase initialization with fallback handling
 * - Cloud Firestore offline persistence settings (Section 11, T-12)
 * - WorkManager daily late payment schedule (EXT-02)
 */
public class TravelDeskApplication extends Application {

    private static final String TAG = "TravelDeskApp";

    @Override
    public void onCreate() {
        super.onCreate();
        initFirebase();
        scheduleBackgroundWorkers();
    }

    private void initFirebase() {
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this);
                Log.i(TAG, "FirebaseApp initialized successfully.");
            }

            // Configure Firestore offline persistence (Section 11)
            try {
                FirebaseFirestore db = FirebaseFirestore.getInstance();
                FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(com.google.firebase.firestore.PersistentCacheSettings.newBuilder().build())
                        .build();
                db.setFirestoreSettings(settings);
                Log.i(TAG, "Firestore offline persistence enabled.");
            } catch (Exception firestoreEx) {
                Log.w(TAG, "Firestore settings init note: " + firestoreEx.getMessage());
            }

        } catch (Exception e) {
            Log.w(TAG, "Firebase initialization warning: " + e.getMessage());
        }
    }

    private void scheduleBackgroundWorkers() {
        try {
            AppPreferences prefs = new AppPreferences(this);
            if (prefs.isLateAlertsEnabled()) {
                LatePaymentScheduler.scheduleDailyLatePaymentCheck(this);
                Log.i(TAG, "Daily LatePayment check scheduled.");
            } else {
                LatePaymentScheduler.cancelDailyLatePaymentCheck(this);
                Log.i(TAG, "Daily LatePayment check disabled in preferences.");
            }
        } catch (Exception e) {
            Log.w(TAG, "Could not configure LatePaymentScheduler: " + e.getMessage());
        }
    }
}
