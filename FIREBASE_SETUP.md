# Firebase Configuration Guide for TravelDesk

To connect TravelDesk to your own Firebase project in production:

1. Go to the [Firebase Console](https://console.firebase.google.com/).
2. Create a new Firebase project (or use an existing one), e.g. `traveldesk-agency`.
3. In Project Settings, click **Add app** -> **Android**:
   - **Android package name**: `com.traveldesk.app` (must match exactly)
   - **App nickname**: `TravelDesk`
4. Download the `google-services.json` file.
5. Replace the placeholder file at:
   `app/google-services.json`
6. In the Firebase Console, enable the following services:
   - **Authentication**:
     - Go to *Build -> Authentication -> Sign-in method*.
     - Enable **Email/Password**.
   - **Cloud Firestore**:
     - Go to *Build -> Firestore Database*.
     - Create database in **Production mode**.
     - Choose a region close to Tunisia / North Africa (e.g. `europe-west1` or `europe-west3`).
7. Deploy the Security Rules & Indexes from this repository:
   - Install Firebase CLI if not already installed: `npm install -g firebase-tools`
   - Log in: `firebase login`
   - Deploy: `firebase deploy --only firestore`
   (This deploys `firestore.rules` and `firestore.indexes.json` which enforce BR-01 data isolation and required composite queries).

The app is pre-configured to automatically initialize Firebase with offline persistence and work seamlessly once your `google-services.json` is in place.
