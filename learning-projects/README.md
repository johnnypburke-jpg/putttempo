# Learning Projects — iPad PWA + Google Drive Sync

Unified offline-first iPad PWA for all three tracks (**First Grade(ish)**, **Kindergarten(ish)**, and **Three(ish)**), with IndexedDB persistence, JSON backup/restore, and automatic Google Sheet + Google Drive sync.

## Structure
- `index.html` — Unified iPad PWA hub (3 track cards, Family Science card, Drive Sync & Backup dialog)
- `manifest.json`, `sw.js`, `icon.svg` — Offline PWA shell for Safari **Add to Home Screen** + iPadOS **Guided Access**
- `apps/first-grade/index.html`, `apps/kindergarten/index.html`, `apps/three/index.html` — Self-contained single-file lesson apps (pre-seeded with Dec 18 results, IndexedDB + localStorage + Drive sync, Quick Score for hands-on blocks, End early, sibling prep strip, print CSS)
- `drive-sync/Code.gs` & `drive-sync/SETUP.md` — Google Apps Script to sync results to `Progress & Checkpoint Tracker` and back up JSON to Google Drive
- `drive-sync/LIVE-SYNC-SETUP.md` — 2-minute Firebase RTDB setup for 3-screen live control (`?role=parent` on Phone, `?role=kid` on iPad, `?role=tv` on Google TV 4K)
- `curriculum/` & `progress/` — Source-of-truth v2 plans, decisions log, and exported results

## Hosting on GitHub Pages (free HTTPS for iPad PWA)
1. Push `learning-projects/` to a GitHub repo (either its own repo or as the Pages source folder).
2. In GitHub: **Settings → Pages → Deploy from a branch** (`main`, root or `/docs`).
3. Open the `https://<user>.github.io/<repo>/` URL in iPad Safari → **Share → Add to Home Screen**.
4. Follow `drive-sync/SETUP.md` (3 min) to connect live Google Sheet + Drive backup sync.

## Local testing
Serve the folder over localhost (required for Service Worker + clean origin storage):
```powershell
npx -y http-server . -p 8080
```
Then open `http://localhost:8080/index.html`.
