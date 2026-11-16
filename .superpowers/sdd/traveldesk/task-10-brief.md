# Task 10 Brief: App Theme, Typography, Color Palette, and Reusable Material Components

## Overview
Implement the Material 3 design system, typography, color palette, dimension scales, string catalog, and reusable UI drawables according to `DESIGN.md` and the visual specifications in `TravelDesk App UI.html`.

## Global Constraints & Design Tokens (from `DESIGN.md`)
- **Mode: Operate** (Scanability, consistency, native Android Material 3 feel, touch targets `>= 48dp`).
- **Color Palette (`res/values/colors.xml`):**
  - Brand Primary: `primary` (`#3B5BFF`), `primary_variant` (`#2E47D1`), `primary_tint` (`#E8ECFF`), `primary_border` (`#C9D2FF`)
  - Dark Surfaces: `dark_surface` (`#0B1220`), `dark_surface_card` (`#141E33`), `dark_surface_subtle` (`#16213A`)
  - Backgrounds: `app_background` (`#F1F3F9`), `surface_card` (`#FFFFFF`), `divider_color` (`#E3E7F0`)
  - Typography Colors: `text_primary` (`#0B1220`), `text_secondary` (`#44506A`), `text_muted` (`#5A6478`), `text_white` (`#FFFFFF`)
  - Status Badges:
    - Confirmed: `badge_confirmed_bg` (`#DDF5EC`), `badge_confirmed_text` (`#0B6B4D`)
    - Late / Overdue: `badge_late_bg` (`#FDF0D5`), `badge_late_text` (`#A8470F`)
    - Pending: `badge_pending_bg` (`#E3E7F0`), `badge_pending_text` (`#5A6478`)
    - Error / Overpayment: `badge_error_bg` (`#FEE9E7`), `badge_error_text` (`#B42318`)
    - AI Suggestion: `badge_ai_bg` (`#F3E8FF`), `badge_ai_text` (`#6B2FB3`)
- **Dimensions (`res/values/dimens.xml`):**
  - Margins/paddings: 4dp, 8dp, 12dp, 16dp, 20dp, 24dp, 32dp
  - Touch target minimum: 48dp
  - Corner radii: 8dp, 10dp, 12dp, 16dp, 24dp, pill: 999dp
- **String Resources (`res/values/strings.xml`):**
  - All UI copy from `TravelDesk App UI.html` centralized in `strings.xml` per Section 12 Maintainability requirement.
- **Drawables (`res/drawable/`):**
  - `badge_confirmed.xml`: rounded capsule shape with `#DDF5EC` fill.
  - `badge_late.xml`: rounded capsule shape with `#FDF0D5` fill.
  - `badge_pending.xml`: rounded capsule shape with `#E3E7F0` fill.
  - `badge_airport.xml`: rounded pill with `#141E33` dark or `#E8ECFF` brand fill.
  - `card_background_white.xml`: rounded rectangle (16dp radius), white fill, subtle divider stroke.
  - `card_background_dark.xml`: rounded rectangle (16dp radius), `#0B1220` or `#141E33` fill.
  - `card_background_late_alert.xml`: warm peach background `#FDF0D5` with subtle border.
  - `progress_bar_custom.xml`: dual-layer progress bar with track and progress tint.
  - `banner_error.xml`: rounded error banner with `#FEE9E7` fill.
- **Theme (`res/values/themes.xml`):**
  - `Theme.TravelDesk` inheriting from `Theme.Material3.DayNight.NoActionBar` with configured colors and component styles (TextInput, MaterialButton, Chip, CardView).

## Testing & Verification Steps:
- Execute `.\gradlew.bat compileDebugSources compileDebugUnitTestSources testDebugUnitTest`
- Ensure all resources compile cleanly without unresolved references.
- Commit with message: `feat: implement TravelDesk Material 3 theme, colors, dimensions, and reusable drawables`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-10-report.md`.
Reply with ONLY:
- Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
- Commits created (short SHA + subject)
- One-line test summary
- Concerns, if any
- Report file path
