package com.traveldesk.app.data.preferences;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Centralized SharedPreferences wrapper for TravelDesk application settings.
 */
public class AppPreferences {

    public static final String PREFS_NAME = "traveldesk_prefs";
    public static final String KEY_LATE_ALERTS_ENABLED = "late_alerts_enabled";
    public static final String KEY_AGENCY_NAME = "agency_name";
    public static final String KEY_AGENCY_PHONE = "agency_phone";
    public static final String KEY_MASK_PASSPORTS_DEFAULT = "mask_passports_default";
    public static final String KEY_LAST_SYNC_EPOCH = "last_sync_epoch";

    public static final String DEFAULT_AGENCY_NAME = "TravelDesk";

    private final SharedPreferences prefs;

    public AppPreferences(@NonNull Context context) {
        this(context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE));
    }

    public AppPreferences(@NonNull SharedPreferences prefs) {
        this.prefs = prefs;
    }

    public boolean isLateAlertsEnabled() {
        return prefs.getBoolean(KEY_LATE_ALERTS_ENABLED, true);
    }

    public void setLateAlertsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_LATE_ALERTS_ENABLED, enabled).apply();
    }

    @NonNull
    public String getAgencyName() {
        String name = prefs.getString(KEY_AGENCY_NAME, DEFAULT_AGENCY_NAME);
        return (name == null || name.trim().isEmpty()) ? DEFAULT_AGENCY_NAME : name.trim();
    }

    public void setAgencyName(@Nullable String agencyName) {
        String sanitized = (agencyName == null || agencyName.trim().isEmpty())
                ? DEFAULT_AGENCY_NAME
                : agencyName.trim();
        prefs.edit().putString(KEY_AGENCY_NAME, sanitized).apply();
    }

    @NonNull
    public String getAgencyPhone() {
        String phone = prefs.getString(KEY_AGENCY_PHONE, "");
        return phone != null ? phone.trim() : "";
    }

    public void setAgencyPhone(@Nullable String agencyPhone) {
        prefs.edit().putString(KEY_AGENCY_PHONE, agencyPhone != null ? agencyPhone.trim() : "").apply();
    }

    public boolean isPassportMaskedByDefault() {
        return prefs.getBoolean(KEY_MASK_PASSPORTS_DEFAULT, true);
    }

    public void setPassportMaskedByDefault(boolean masked) {
        prefs.edit().putBoolean(KEY_MASK_PASSPORTS_DEFAULT, masked).apply();
    }

    public long getLastSyncTimestamp() {
        return prefs.getLong(KEY_LAST_SYNC_EPOCH, 0L);
    }

    public void setLastSyncTimestamp(long epochMillis) {
        prefs.edit().putLong(KEY_LAST_SYNC_EPOCH, epochMillis).apply();
    }
}
