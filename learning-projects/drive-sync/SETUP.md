# Google Drive & Sheet Sync Setup (3 minutes)

This wires the iPad PWA directly to your **Home Adjunct Curriculum — Progress & Checkpoint Tracker** Google Sheet and saves live JSON backups inside your **Home Adjunct Curriculum/Results Backups/** Drive folder.

## 1. Deploy the Apps Script (once)
1. Open **Home Adjunct Curriculum — Progress & Checkpoint Tracker** in Google Sheets.
2. Click **Extensions → Apps Script**.
3. Delete any placeholder code in `Code.gs` and paste the contents of `drive-sync/Code.gs`.
4. Click **Save**, then **Deploy → New deployment**.
5. Click the gear icon → **Web app**:
   - **Description:** `iPad Lesson Sync`
   - **Execute as:** `Me`
   - **Who has access:** `Anyone` *(required so iPad Safari can POST without Google OAuth popups; the URL itself acts as a private token)*
6. Click **Deploy**, authorize permissions once, and copy the **Web app URL** (`https://script.google.com/macros/s/.../exec`).

## 2. Connect the iPad PWA (once)
1. Open the hosted PWA on your iPad (`https://<your-github-username>.github.io/<repo>/`).
2. Tap **Share → Add to Home Screen** in Safari for full-screen offline mode.
3. Tap **Connect Drive Sync** in the top right, paste the Web App URL, and tap **Save & Test**.
4. Tap **Sync All to Drive** once to push the pre-loaded Dec 18 results into your Sheet and Drive backup folder.

## What happens automatically after that
- Every mark you tap saves immediately to **IndexedDB + localStorage** on the iPad (works 100% offline).
- After a 1.2s pause, it syncs in the background to your Sheet's **Session Log** tab, updates matching **Gate Check** rows on tab 1, and updates `Results Backups/<track>-latest.json` in Google Drive.
- If the iPad is offline, syncs queue automatically and flush when Wi-Fi returns.
