package com.traveldesk.app.ui.trip;

import android.os.Bundle;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

/**
 * Activity stub for Trip and Payment management (TRP-01 to TRP-05, PAY-01 to PAY-07).
 * Full implementation provided in Task 15.
 */
public class TripPaymentActivity extends AppCompatActivity {

    public static final String EXTRA_CLIENT_ID = "extra_client_id";
    public static final String EXTRA_TRIP_ID = "extra_trip_id";
    public static final String EXTRA_PREFILL_COUNTRY = "extra_prefill_country";
    public static final String EXTRA_PREFILL_CITY = "extra_prefill_city";
    public static final String EXTRA_PREFILL_PRICE = "extra_prefill_price";
    public static final String EXTRA_SUGGESTION_ID = "extra_suggestion_id";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }
}
