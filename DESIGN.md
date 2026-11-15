# TravelDesk — Design System & Visual Specification

*Authority: Extracted directly from `TravelDesk App UI.html` incumbent prototype.*

## Mode: Operate
Precision, scanability, and clarity outrank expressive ornamentation. Every screen operates within a clear Android Material 3 app shell featuring strong typographic contrast, crisp card elevations, contextual status pills, and deliberate touch targets ($\ge 48\,\text{dp}$).

---

## 1. Color Palette & Semantic Tokens

### Primary & Dark Neutral Tones
- **Dark Surface / Top App Bar:** `#0B1220` (Dark slate/navy)
- **Card Background (Dark Variant):** `#141E33` / `#16213A`
- **Dark Text Primary:** `#0B1220`
- **Dark Text Secondary:** `#44506A`
- **Dark Text Muted:** `#5A6478` / `#A3AEC5`

### Primary Brand Blue
- **Primary Brand:** `#3B5BFF` (Vibrant cobalt blue)
- **Primary Active / Hover:** `#2E47D1`
- **Brand Tint / Subtle Container:** `#E8ECFF`
- **Brand Border / Focus Ring:** `#C9D2FF`

### Backgrounds & Surfaces (Light)
- **App Background:** `#F1F3F9` (Soft cool gray)
- **Card Surface (White):** `#FFFFFF`
- **Subtle Surface / Divider:** `#E3E7F0` / `#DCE1EC`

### Status Badges & Semantic Accents
- **Confirmed / Success:**
  - Text / Icon: `#0B6B4D` (Deep forest emerald)
  - Badge Background: `#DDF5EC` (Pale mint)
- **Late / Overdue Warning:**
  - Text / Icon: `#A8470F` / `#8A5A00` (Warm amber/orange)
  - Badge Background: `#FDF0D5` / `#FDEBDD` (Soft warm peach)
- **Pending / Neutral Status:**
  - Text: `#5A6478` (Slate gray)
  - Badge Background: `#E3E7F0` (Light gray pill)
- **Danger / Error / Overpayment:**
  - Text: `#B42318` / `#D92D20` (Crimson red)
  - Badge / Banner Background: `#FEE9E7`
- **AI Accent / Discovery:**
  - Text: `#6B2FB3` (Amethyst purple)
  - Badge Background: `#F3E8FF` (Lavender mist)

---

## 2. Typography
- **Primary Font:** `Plus Jakarta Sans` / Roboto
- **Header Large (Hero / Screen Title):** 24sp, SemiBold / Bold, tracking -0.02em
- **Header Medium (Section Title):** 18sp, SemiBold
- **Header Small (Card Heading):** 15sp, Medium
- **Body Regular:** 14sp, Regular
- **Body Small / Captions:** 12sp, Medium
- **Micro Badge / Stat Label:** 11sp, Bold, uppercase

---

## 3. Elevation, Radii & Spacing
- **Border Radius:**
  - Cards & Containers: `16dp` / `12dp`
  - Input Fields & Buttons: `10dp` / `8dp`
  - Status Pills & Badges: `999dp` (Full pill capsule)
- **Card Shadows / Elevation:** Subtle diffuse shadow (2dp - 4dp) without harsh neobrutalist borders.
- **Rhythm & Grid:** 8dp grid (`8dp`, `12dp`, `16dp`, `20dp`, `24dp`).

---

## 4. Key UI Components
- **Airport Code Pill:** 3-letter IATA code badge (e.g. `IST`, `RAK`, `LIS`) in circular or rounded rectangular pill container.
- **Payment Progress Bar:** Custom segmented or dual-tone bar highlighting cumulative payment progress with an explicit visual mark at the 30% confirmation threshold.
- **Masked Sensitive Text:** Passport view displaying masked bullets with a single-tap toggle to reveal.
- **Travel Taste Filter Chips:** Multi-select rounded chips with active state tinting (`#3B5BFF` or `#E8ECFF`).
- **Destination Recommendation Cards:** 3 cards displaying destination hero, reason description, estimated price in TND, and explicit disclaimer: *"Estimated price, check with suppliers"*.
