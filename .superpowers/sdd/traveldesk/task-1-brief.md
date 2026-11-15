# Task 1 Brief: Android Project Scaffolding & Gradle Build Configuration

## Overview
Set up the complete Java Android application scaffolding and Gradle configuration for TravelDesk in the repository root.

## Global Constraints
- Target Android Min SDK: 24, Target SDK: 34 or 35
- Language: Java (Java 17/21 compatibility)
- Android Gradle Plugin: AGP 8.8+ or compatible with Gradle 9.3.1 (or 8.10)
- ViewBinding enabled (`viewBinding = true`)
- Android SDK location: `C:/Users/hp/AppData/Local/Android/Sdk`
- Package name: `com.traveldesk.app`

## Dependencies to Include in `app/build.gradle`:
- `androidx.appcompat:appcompat:1.7.0`
- `com.google.android.material:material:1.12.0`
- `androidx.constraintlayout:constraintlayout:2.2.0`
- `androidx.lifecycle:lifecycle-viewmodel:2.8.7`
- `androidx.lifecycle:lifecycle-livedata:2.8.7`
- Firebase BoM: `com.google.firebase:firebase-bom:33.7.0`
- `com.google.firebase:firebase-auth`
- `com.google.firebase:firebase-firestore`
- Google AI / Gemini Client: `com.google.ai.client.generativeai:generativeai:0.9.0` (or Firebase Vertex AI `com.google.firebase:firebase-vertexai`)
- `androidx.work:work-runtime:2.9.1`
- `com.github.PhilJay:MPAndroidChart:v3.1.0`
- Unit Testing: `junit:junit:4.13.2`, `org.mockito:mockito-core:5.14.2`, `androidx.test:core:1.6.1`

## Files to Create:
1. `settings.gradle`:
   - pluginManagement and dependencyResolutionManagement with `google()`, `mavenCentral()`, and `maven { url 'https://jitpack.io' }` (for MPAndroidChart)
   - `rootProject.name = "TravelDesk"`
   - `include ':app'`
2. `build.gradle` (Root):
   - buildscript / plugins: `id 'com.android.application' version '8.8.2' apply false`, `id 'com.google.gms.google-services' version '4.4.2' apply false`
3. `gradle.properties`:
   - `android.useAndroidX=true`
   - `org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8`
4. `local.properties`:
   - `sdk.dir=C:\\Users\\hp\\AppData\\Local\\Android\\Sdk`
5. `app/build.gradle`:
   - plugins: `com.android.application`
   - defaultConfig: applicationId "com.traveldesk.app", minSdk 24, targetSdk 34, versionCode 1, versionName "1.0"
   - compileOptions: sourceCompatibility JavaVersion.VERSION_17, targetCompatibility JavaVersion.VERSION_17
   - buildFeatures: viewBinding true
   - dependencies listed above
6. `app/src/main/AndroidManifest.xml`:
   - `<manifest xmlns:android="http://schemas.android.com/apk/res/android">`
   - `<uses-permission android:name="android.permission.INTERNET" />`
   - `<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />`
   - `<application android:label="TravelDesk" android:theme="@style/Theme.Material3.DayNight.NoActionBar">`
   - Stub entry for MainActivity or LoginActivity
7. Gradle Wrapper (`gradlew.bat`, `gradlew`, `gradle/wrapper/gradle-wrapper.properties` referencing Gradle distribution)
8. Proguard rules (`app/proguard-rules.pro`)

## Verification Steps:
- Execute `& "C:\Users\hp\.gradle\wrapper\dists\gradle-9.3.1-all\9ot9r568e8zfvvd4mn8rbu1j0\gradle-9.3.1\bin\gradle.bat" tasks` or test compilation of the project.
- Ensure Gradle successfully parses and configures all projects and dependencies without errors.
- Commit all changes with message: `feat: scaffold android project and configure gradle build`

## Report Contract:
Write your full report to `.superpowers/sdd/traveldesk/task-1-report.md`.
End with a concise message containing:
- Status: DONE (or BLOCKED with explanation)
- Commit SHA: <hash>
- Verification: command and result
