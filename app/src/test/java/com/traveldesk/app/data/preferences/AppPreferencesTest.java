package com.traveldesk.app.data.preferences;

import android.content.SharedPreferences;

import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pure unit tests for AppPreferences configuration store.
 */
public class AppPreferencesTest {

    @Mock
    private SharedPreferences mockPrefs;

    @Mock
    private SharedPreferences.Editor mockEditor;

    private AppPreferences appPreferences;

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(mockPrefs.edit()).thenReturn(mockEditor);
        when(mockEditor.putBoolean(anyString(), anyBoolean())).thenReturn(mockEditor);
        when(mockEditor.putString(anyString(), anyString())).thenReturn(mockEditor);
        when(mockEditor.putLong(anyString(), anyLong())).thenReturn(mockEditor);

        appPreferences = new AppPreferences(mockPrefs);
    }

    @Test
    public void testDefaults() {
        when(mockPrefs.getBoolean(AppPreferences.KEY_LATE_ALERTS_ENABLED, true)).thenReturn(true);
        when(mockPrefs.getString(AppPreferences.KEY_AGENCY_NAME, AppPreferences.DEFAULT_AGENCY_NAME))
                .thenReturn(AppPreferences.DEFAULT_AGENCY_NAME);
        when(mockPrefs.getBoolean(AppPreferences.KEY_MASK_PASSPORTS_DEFAULT, true)).thenReturn(true);

        assertTrue(appPreferences.isLateAlertsEnabled());
        assertEquals("TravelDesk", appPreferences.getAgencyName());
        assertTrue(appPreferences.isPassportMaskedByDefault());
    }

    @Test
    public void testAgencyNameFallbackWhenBlank() {
        appPreferences.setAgencyName("   ");
        verify(mockEditor).putString(AppPreferences.KEY_AGENCY_NAME, AppPreferences.DEFAULT_AGENCY_NAME);

        when(mockPrefs.getString(AppPreferences.KEY_AGENCY_NAME, AppPreferences.DEFAULT_AGENCY_NAME))
                .thenReturn("  ");
        assertEquals("TravelDesk", appPreferences.getAgencyName());
    }

    @Test
    public void testSetLateAlertsAndMaskPassports() {
        appPreferences.setLateAlertsEnabled(false);
        verify(mockEditor).putBoolean(AppPreferences.KEY_LATE_ALERTS_ENABLED, false);

        appPreferences.setPassportMaskedByDefault(false);
        verify(mockEditor).putBoolean(AppPreferences.KEY_MASK_PASSPORTS_DEFAULT, false);
        verify(mockEditor, org.mockito.Mockito.times(2)).apply();
    }

    @Test
    public void testSetAgencyNameAndPhoneTrimmed() {
        appPreferences.setAgencyName("  Carthage Voyages  ");
        verify(mockEditor).putString(AppPreferences.KEY_AGENCY_NAME, "Carthage Voyages");

        appPreferences.setAgencyPhone("  +216 71 000 000 ");
        verify(mockEditor).putString(AppPreferences.KEY_AGENCY_PHONE, "+216 71 000 000");
    }

    @Test
    public void testLastSyncTimestamp() {
        appPreferences.setLastSyncTimestamp(1763208000000L);
        verify(mockEditor).putLong(AppPreferences.KEY_LAST_SYNC_EPOCH, 1763208000000L);

        when(mockPrefs.getLong(AppPreferences.KEY_LAST_SYNC_EPOCH, 0L)).thenReturn(1763208000000L);
        assertEquals(1763208000000L, appPreferences.getLastSyncTimestamp());
        assertFalse(appPreferences.getLastSyncTimestamp() == 0L);
    }
}
