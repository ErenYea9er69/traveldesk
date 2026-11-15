package com.traveldesk.app.ui.theme;

import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.traveldesk.app.R;

import org.junit.Test;

/**
 * Unit test validating that all Material 3 design system tokens, color palettes,
 * dimension scales, drawable resources, string keys, and theme styles
 * defined in DESIGN.md and task-10-brief.md exist and compile cleanly.
 */
public class ThemeAndResourcesTest {

    @Test
    public void testBrandAndSurfaceColorsExist() {
        assertNotEquals(0, R.color.primary);
        assertNotEquals(0, R.color.primary_variant);
        assertNotEquals(0, R.color.primary_tint);
        assertNotEquals(0, R.color.primary_border);
        assertNotEquals(0, R.color.dark_surface);
        assertNotEquals(0, R.color.dark_surface_card);
        assertNotEquals(0, R.color.dark_surface_subtle);
        assertNotEquals(0, R.color.app_background);
        assertNotEquals(0, R.color.surface_card);
        assertNotEquals(0, R.color.divider_color);
        assertNotEquals(0, R.color.text_primary);
        assertNotEquals(0, R.color.text_secondary);
        assertNotEquals(0, R.color.text_muted);
        assertNotEquals(0, R.color.text_white);
    }

    @Test
    public void testStatusBadgeColorsExist() {
        // Confirmed
        assertNotEquals(0, R.color.badge_confirmed_bg);
        assertNotEquals(0, R.color.badge_confirmed_text);
        // Late / Overdue
        assertNotEquals(0, R.color.badge_late_bg);
        assertNotEquals(0, R.color.badge_late_text);
        assertNotEquals(0, R.color.badge_late_border);
        // Pending
        assertNotEquals(0, R.color.badge_pending_bg);
        assertNotEquals(0, R.color.badge_pending_text);
        // Error / Overpayment
        assertNotEquals(0, R.color.badge_error_bg);
        assertNotEquals(0, R.color.badge_error_text);
        // AI Suggestion
        assertNotEquals(0, R.color.badge_ai_bg);
        assertNotEquals(0, R.color.badge_ai_text);
    }

    @Test
    public void testDimensionTokensExist() {
        // Spacings
        assertNotEquals(0, R.dimen.spacing_xs);
        assertNotEquals(0, R.dimen.spacing_sm);
        assertNotEquals(0, R.dimen.spacing_md);
        assertNotEquals(0, R.dimen.spacing_lg);
        assertNotEquals(0, R.dimen.spacing_xl);
        assertNotEquals(0, R.dimen.spacing_2xl);
        assertNotEquals(0, R.dimen.spacing_3xl);

        // Touch target & heights
        assertNotEquals(0, R.dimen.min_touch_target);
        assertNotEquals(0, R.dimen.button_height);

        // Radii
        assertNotEquals(0, R.dimen.radius_xs);
        assertNotEquals(0, R.dimen.radius_sm);
        assertNotEquals(0, R.dimen.radius_md);
        assertNotEquals(0, R.dimen.radius_lg);
        assertNotEquals(0, R.dimen.radius_xl);
        assertNotEquals(0, R.dimen.radius_pill);

        // Typography
        assertNotEquals(0, R.dimen.text_size_hero);
        assertNotEquals(0, R.dimen.text_size_section);
        assertNotEquals(0, R.dimen.text_size_card_heading);
        assertNotEquals(0, R.dimen.text_size_body);
        assertNotEquals(0, R.dimen.text_size_caption);
        assertNotEquals(0, R.dimen.text_size_micro);
    }

    @Test
    public void testReusableDrawablesExist() {
        assertNotEquals(0, R.drawable.badge_confirmed);
        assertNotEquals(0, R.drawable.badge_late);
        assertNotEquals(0, R.drawable.badge_pending);
        assertNotEquals(0, R.drawable.badge_error);
        assertNotEquals(0, R.drawable.badge_ai);
        assertNotEquals(0, R.drawable.badge_airport);
        assertNotEquals(0, R.drawable.badge_airport_brand);
        assertNotEquals(0, R.drawable.card_background_white);
        assertNotEquals(0, R.drawable.card_background_dark);
        assertNotEquals(0, R.drawable.card_background_late_alert);
        assertNotEquals(0, R.drawable.banner_error);
        assertNotEquals(0, R.drawable.progress_bar_custom);
        assertNotEquals(0, R.drawable.avatar_background);
        assertNotEquals(0, R.drawable.avatar_background_dark);
        assertNotEquals(0, R.drawable.chip_taste_background);
    }

    @Test
    public void testRequiredStringsExist() {
        assertNotEquals(0, R.string.app_name);
        assertNotEquals(0, R.string.app_tagline);
        assertNotEquals(0, R.string.currency_tnd);

        // Auth
        assertNotEquals(0, R.string.auth_welcome_back);
        assertNotEquals(0, R.string.auth_sign_in_subtitle);
        assertNotEquals(0, R.string.auth_wrong_password);
        assertNotEquals(0, R.string.auth_create_account);
        assertNotEquals(0, R.string.auth_one_account_subtitle);

        // Dashboard
        assertNotEquals(0, R.string.dashboard_late_payments_title);
        assertNotEquals(0, R.string.dashboard_late_trips_subtitle);
        assertNotEquals(0, R.string.dashboard_all_clients);
        assertNotEquals(0, R.string.dashboard_next_departures);

        // Client
        assertNotEquals(0, R.string.client_file_title);
        assertNotEquals(0, R.string.client_edit_title);
        assertNotEquals(0, R.string.client_passport_masked_placeholder);
        assertNotEquals(0, R.string.client_saved_ideas_section);

        // Trip & Payment
        assertNotEquals(0, R.string.trip_payment_title);
        assertNotEquals(0, R.string.trip_confirmed_badge);
        assertNotEquals(0, R.string.trip_late_badge);
        assertNotEquals(0, R.string.trip_pending_badge);
        assertNotEquals(0, R.string.trip_white_mark_hint);

        // AI
        assertNotEquals(0, R.string.ai_destination_ideas_title);
        assertNotEquals(0, R.string.ai_finding_destinations_title);
        assertNotEquals(0, R.string.ai_price_disclaimer);

        // Account
        assertNotEquals(0, R.string.account_late_alert_title);
        assertNotEquals(0, R.string.account_offline_data_title);
        assertNotEquals(0, R.string.account_pdf_export_title);
    }

    @Test
    public void testThemesAndStylesExist() {
        assertNotEquals(0, R.style.Theme_TravelDesk);
        assertNotEquals(0, R.style.Widget_TravelDesk_Button);
        assertNotEquals(0, R.style.Widget_TravelDesk_Button_Dark);
        assertNotEquals(0, R.style.Widget_TravelDesk_Button_Outlined);
        assertNotEquals(0, R.style.Widget_TravelDesk_TextInputLayout);
        assertNotEquals(0, R.style.Widget_TravelDesk_CardView);
        assertNotEquals(0, R.style.Widget_TravelDesk_CardView_Dark);
        assertNotEquals(0, R.style.Widget_TravelDesk_CardView_LateAlert);
        assertNotEquals(0, R.style.Widget_TravelDesk_Chip);
        assertNotEquals(0, R.style.TextAppearance_TravelDesk_Hero);
        assertNotEquals(0, R.style.TextAppearance_TravelDesk_SectionTitle);
        assertNotEquals(0, R.style.TextAppearance_TravelDesk_CardHeading);
        assertNotEquals(0, R.style.TextAppearance_TravelDesk_Body);
        assertNotEquals(0, R.style.TextAppearance_TravelDesk_Caption);
        assertNotEquals(0, R.style.TextAppearance_TravelDesk_MicroBadge);
    }
}
