package com.traveldesk.app.worker;

import android.content.Context;

import java.math.BigDecimal;

/**
 * Interface abstraction for late payment notification delivery.
 * Facilitates dependency injection and isolated unit testing.
 */
public interface NotificationHelperWrapper {

    /**
     * Displays a local system notification alerting the agent of late payments.
     * Never includes passport numbers or sensitive client data (GC-10, Section 9).
     *
     * @param context Android context
     * @param lateTripCount number of overdue trips
     * @param totalLateAmount total overdue balance in TND
     */
    void showLatePaymentNotification(Context context, int lateTripCount, BigDecimal totalLateAmount);
}
