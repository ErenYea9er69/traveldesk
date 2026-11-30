@echo off
echo ========================================================
echo  TravelDesk - Firebase Firestore Rules & Indexes Deploy
echo  Project: traveldesk-67651
echo ========================================================
echo.

echo Step 1: Checking Firebase authentication...
call npx --yes firebase-tools login

echo.
echo Step 2: Deploying firestore.rules and firestore.indexes.json...
call npx --yes firebase-tools deploy --only firestore --project traveldesk-67651

echo.
echo ========================================================
echo  Deployment complete!
echo ========================================================
pause
