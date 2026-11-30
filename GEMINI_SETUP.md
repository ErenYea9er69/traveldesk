# Gemini AI Configuration Guide for TravelDesk

TravelDesk uses Google Gemini AI (Gemini 1.5 Flash) to generate personalized travel destinations based on:
- Client budget (in TND)
- Season (Spring, Summer, Autumn, Winter)
- Trip duration & number of travelers
- Client travel preferences (Beach, Culture, Adventure, Nature, Shopping, Relaxation)
- Automatic exclusion of already visited destinations

## How to add your Gemini API Key

1. Go to [Google AI Studio](https://aistudio.google.com/).
2. Sign in with your Google account.
3. Click **Get API key** and create a new key (free tier available).
4. Open the `local.properties` file in your project root (`c:\Users\hp\Desktop\appjave\local.properties`).
5. Add the following line:
   ```properties
   GEMINI_API_KEY=AIzaSyYourActualGeminiApiKeyHere
   ```
6. Rebuild or run the app.

> **Note**: TravelDesk includes an intelligent offline/demo recommendation fallback. If no key is set yet, or if you are offline during a demo, the assistant will automatically generate 3 realistic, tailored destinations respecting all tastes, budget, and past trip exclusions without crashing.
