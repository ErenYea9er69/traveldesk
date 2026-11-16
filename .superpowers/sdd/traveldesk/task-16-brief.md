# Task 16 Brief: AI Destination Assistant Screen (`AIAssistantActivity`)

## Overview
Implement the full AI Destination Assistant screen (`AIAssistantActivity`), its ViewModel (`AIAssistantViewModel`), UI State (`AIAssistantUiState`), and RecyclerView adapter for recommendations (`DestinationCardsAdapter`), matching Tab 4 ("AI assistant") of `TravelDesk App UI.html` and `DESIGN.md`.

## Global Constraints & Visual Specifications
- **Design Authority:** Tab 4 ("AI assistant") in `TravelDesk App UI.html` and `DESIGN.md`:
  - Dark slate header bar (`#0B1220`) featuring screen title (`"Destination ideas"`), back chevron button.
  - **Client Context Banner** (`card_background_white.xml`):
    - Client header: Client avatar initials, full name, phone.
    - Section hint: `"Tastes added automatically"` (`ai_tastes_added_automatically`).
    - Travel taste chips: Displaying client's configured tastes (Beach, Culture, Relaxation, etc.) styled with amethyst purple tint (`#F3E8FF` / `#6B2FB3`).
    - Past destinations exclusion hint: `"Not proposed again: [Destinations]"` (`ai_not_proposed_again`, `AI-09`, `T-09`).
  - **Query Form Card** (`card_background_white.xml`):
    - Budget input: `tilBudget`, `etBudget` (TND, positive numeric decimal).
    - Season selector: Printemps, Été, Automne, Hiver (Single-select ChipGroup).
    - Duration input: Duration in days (1 to 30) (number input).
    - Number of travelers: (1 to 10).
    - Primary CTA button: `"Get 3 ideas"` (`Widget.TravelDesk.Button`, touch target >= 48dp).
  - **Loading & Timeout State**:
    - Animated progress spinner tinted `@color/primary`.
    - Status copy: `"Finding 3 destinations..."`.
    - 30-second timeout handler with Retry and Cancel options (`AI-07`, `T-08`).
  - **Results Section (3 Destination Cards)**:
    - Section header: `"Proposed destinations"`.
    - Exactly 3 destination recommendation cards (`item_destination_card.xml`):
      - Destination: City, Country (e.g. `"Rome, Italy"`).
      - Match explanation: Contextual reason explaining why it matches client's tastes and season.
      - Estimated price: e.g. `"2,400 TND"`.
      - Disclaimer caption: `"Estimated price, check with suppliers"`.
      - Action buttons row:
        - "Save" action: Calls `aiAssistantService.saveSuggestion(suggestion)`. Upon success, switches to "Saved" checkmark state (`AI-06`).
        - "Create trip" primary button: Launches `TripPaymentActivity` prefilling client ID, destination country, city, estimated price, and suggestion ID (`AI-08`, `T-10`).
- **Touch Targets:**
  - All interactive elements must strictly observe touch target constraint $\ge 48\,\text{dp}$.
- **Architecture & Quality:**
  - ViewBinding enabled across all layout files.
  - Pure Java 17, MVVM with `LiveData<AIAssistantUiState>`.
  - Zero Android SDK / Firebase dependencies in domain logic.

## Required Deliverables
1. `app/src/main/res/layout/activity_ai_assistant.xml`: Screen layout with Client context card, Query form card, Loading state container, and Results container.
2. `app/src/main/res/layout/item_destination_card.xml`: Card item for destination recommendation with Save and Create trip actions.
3. `app/src/main/java/com/traveldesk/app/ui/ai/AIAssistantUiState.java`: Immutable UI state.
4. `app/src/main/java/com/traveldesk/app/ui/ai/AIAssistantViewModel.java`: ViewModel managing client context, AI query dispatch, 30s timeout, saving suggestions, and trip conversion prep.
5. `app/src/main/java/com/traveldesk/app/ui/ai/DestinationCardsAdapter.java`: RecyclerView adapter binding suggestions.
6. `app/src/main/java/com/traveldesk/app/ui/ai/AIAssistantActivity.java`: Activity wiring form inputs, season chips, observation of UI state, and navigation to TripPaymentActivity.
7. `app/src/test/java/com/traveldesk/app/ui/ai/AIAssistantViewModelTest.java`: Comprehensive unit test suite.
