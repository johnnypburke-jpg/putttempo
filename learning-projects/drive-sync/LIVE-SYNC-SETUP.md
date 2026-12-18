# Live 3-Screen Classroom Setup (Phone + iPad + Google TV 4K)

Syncs your **Phone** (private controller), **Kid's iPad** (full-screen touch stage), and **Google TV Streamer 4K** (4K big board) in under 100ms using a free Firebase Realtime Database.

## 1. Create a Free Firebase Realtime Database (2 minutes, once)
1. Go to https://console.firebase.google.com → **Create a project** (e.g., `home-lessons`, disable Google Analytics).
2. In the left sidebar: **Build → Realtime Database → Create Database** (pick US region, start in **locked mode**).
3. Click the **Rules** tab and replace with a rule scoped to your private room code (swap `burke-lessons-2026` for any secret room code you choose):
   ```json
   {
     "rules": {
       "rooms": {
         "burke-lessons-2026": {
           ".read": true,
           ".write": true
         }
       }
     }
   }
   ```
   Click **Publish**. *(Everything outside that exact room path stays locked.)*
4. Copy your database URL from the **Data** tab (looks like `https://home-lessons-default-rtdb.firebaseio.com`).

## 2. Configure Once on Your Phone
1. Open `https://johnnypburke-jpg.github.io/putttempo/` on your phone.
2. Tap **Setup Live Room**, paste your Firebase RTDB URL and your secret room code, and tap **Save & Test**.
3. Tap **📱 Phone Remote** in the role bar (and **Add to Home Screen** on your phone so it opens straight into controller mode).

## 3. One-Tap Setup for iPad & Google TV 4K
From **Setup Live Room** on your phone, tap:
- **Copy Kid iPad Link** → open once in iPad Safari → **Share → Add to Home Screen** (locks into full-screen Kid mode with no parent strip; ideal with **Guided Access**).
- **Copy Google TV 4K Link** → open once in a Google TV browser (**TV Bro** or **BrowseHere** from the Google TV Play Store) and bookmark it.

## Daily Flow
1. Open the bookmark on the **Google TV 4K** (shows *"Ready for Lessons"*) and hand the **iPad** to the child.
2. Open **Lessons** on your **Phone** and start any track/lesson — both the iPad and 4K TV jump straight to the active lesson and follow every tap, dot flash, word reveal, snap cut, and drawing stroke in real time.
3. Switch tracks (`FG` / `K` / `3`) right from your phone's top bar when rotating to the next child.
