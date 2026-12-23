# Bhindla Zero-Notification Remote Ring (FCM + Cloud Functions)

The Android app (`RemoteRingMessagingService`) is already wired for WhatsApp-style high-priority FCM data pushes:
- **No persistent notification**
- **No background battery drain**
- **Wakes the phone and triggers the loud silent-bypass alarm even when closed**

To activate cloud push wake-ups when the app is completely closed, deploy the Cloud Function in this folder to your Firebase project (`gen-lang-client-0573655508`, Blaze plan required for Cloud Functions):

1. Install Firebase CLI and log in:
   ```bash
   npm install -g firebase-tools
   firebase login
   ```
2. Add `"functions"` to `firebase.json`:
   ```json
   "functions": [
     {
       "source": "functions",
       "codebase": "bhindla-ring"
     }
   ]
   ```
3. Install dependencies and deploy:
   ```bash
   cd functions && npm install
   cd .. && firebase deploy --only functions
   ```
4. The Android app automatically registers its FCM token in `fcmTokens/{uid_deviceId}` once signed in, and removes it on sign-out.
