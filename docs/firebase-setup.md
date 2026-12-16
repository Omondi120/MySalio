# Turning on reset codes as phone notifications (Firebase)

Until this is done, "Forgot password" still works with the **recovery code**; the phone just gets no notification.
It takes about 5 minutes and is free. You do it yourself: it needs your Google sign-in.

## 1. Make the Firebase project
1. Go to https://console.firebase.google.com and sign in with a Google account.
2. **Create a project** → name it `MySalio` → Google Analytics can be turned off → **Create project**.

## 2. Add the Android app
1. On the project page, click the **Android** icon ("Add app").
2. **Android package name**: `app.mysalio` (and add a second Android app `app.mysalio.debug` for test builds).
3. Click **Register app**. You can skip downloading `google-services.json` and the SDK steps: the app is already set up.
4. Open **Project settings** (gear icon) → **General**. Note these four values (they are not secret):
   - **App ID** of the Android app (looks like `1:123456789:android:abc123…`)
   - **Web API Key**
   - **Project ID**
   - **Project number** (the sender ID)

Send me those four values and I'll build them into the app.

## 3. Let the server send notifications (keep this private)
1. **Project settings** → **Service accounts** → **Generate new private key** → **Generate key**. A `.json` file downloads.
2. Move it **outside the project folder**, for example `C:\Users\<you>\mysalio-secrets\firebase-key.json`.
   Never put it in the project, never commit it, never send it to anyone (me included).
3. In `backend\.env` set yourself:
   ```
   PUSH_DRIVER=fcm
   FCM_CREDENTIALS=C:\Users\<you>\mysalio-secrets\firebase-key.json
   ```
4. Restart the server (`php artisan serve`).

Then: sign in on the phone, allow notifications, and try "Forgot password?" from the web app or another phone.
