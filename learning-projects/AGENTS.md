# Learning Projects: home adjunct curriculum

Home lessons for three children, run by their father (a physician; terse, peer-level, wants honest assessments). Goal: each child working above grade level by June 2027 through short, play-based sessions in reading, writing and math. Children are referred to only by track, never by name.

| Track | Child | Curriculum | iPad app | Session |
| --- | --- | --- | --- | --- |
| First Grade(ish) | Oldest, 5, daughter, in kindergarten | `curriculum/first-grade.md` | `apps/first-grade/index.html` | 20 min |
| Kindergarten(ish) | Middle, 4 | `curriculum/kindergarten.md` | `apps/kindergarten/index.html` | 15 min |
| Three(ish) | Youngest, 2 (working at 3-year level) | `curriculum/three.md` | `apps/three/index.html` | 10–12 min |

Sessions run Monday to Thursday. Each app holds Lessons 1–10 (Nov 30 – Dec 15, 2026) and is used on an iPad, often mirrored to a projector.

## Where things are

- `curriculum/` — the v2 plan for each track (Nov 29, 2026). Month tables, checkpoints, Lessons 1–10 outline, sources. These are the source of truth for scope and sequence.
- `progress/baseline-and-decisions.md` — every result and decision so far, oldest first. Append new decisions at the bottom, dated.
- `progress/results-v2.md` and `progress/results-export/` — what the v2 apps had recorded when this workspace was made.
- `apps/` — the three lesson apps, single-file HTML. Each app's lesson content lives in a `const D = {...}` object (lessons → screens → items, switches with `auto` rules). The rendering and marking code below it is shared in style across the three.
- Google Drive folder "Elementary learning Projects" holds a Google Doc per lesson per track and the v1 printables. Superseded combined Lessons 2–10 (Nov 10–28) stay in the Claude project for reference and are not copied here.

## How the apps save (read before changing them)

The Claude database layer (`window.claude.use('db')`) has been replaced with an offline-first local save:
- **IndexedDB (`hl2-lessons-v1`, store `lessons`)** mirrored to **`localStorage` (`hl2-<kid>-L<n>`)**, keeping the exact `{track, lesson, recs, pos, sw, updatedAt}` record shape.
- **Pre-seeded** on first run (when empty) from the Dec 18 `progress/results-export/*.json` snapshot.
- **Export / Import JSON** buttons live in each app and in the unified PWA launcher (`index.html`).
- **Google Drive & Sheet Sync:** optional Apps Script webhook URL stored in `localStorage['hl2-drive-sync-url']` (`drive-sync/Code.gs`). When set, saves sync automatically to `Progress & Checkpoint Tracker` (Session Log + Gate Check rows) and write `<track>-latest.json` into `Results Backups/` in Drive, with an offline retry queue (`hl2-sync-queue`).

## Lesson design rules (always apply)

- **Kid-safe marks.** The child never sees a wrong mark. Marks are neutral "Got it / Not yet" (dots: "Saw it / Counted") in a dark strip facing the parent. No red/green. Progress dots fill gold for every answer; sorts cheer every tap and record quietly. One child dislikes being marked wrong.
- **Three blocks per session**, each: 1 minute review, 3–4 minutes new work, 1 easy win to finish. Stop while it's still fun; end early rather than push through tears.
- **Real objects first, iPad second.** The youngest gets one 30-second "big-kid" iPad turn per lesson; the rest is real toys.
- **Every lesson page has a drawing board** (the kids want to draw) and a Draw-and-tell where the parent types the child's sentence.
- **Yellow switches** pick between two versions of a block based on an earlier lesson's score. Unset = the gentler choice. A hand setting beats the automatic one.
- **Decision rules are explicit**: each scored screen states its threshold and what happens next (e.g. 8 of 10 moves up the math ladder).
- **Thursdays are check days; Mondays introduce something new.**
- Evidence base: systematic phonics with oral blending first (NRP, IES/WWC K–3 guide, UFLI sequence), IES/WWC early math guide, CDC milestones for the youngest. State evidence strength honestly; milestones are norms, not deadlines.

## Standing decisions that new lessons must respect

- Oldest: CVC gate = robot talk 7/8 on two Thursdays in a row (Lessons 4 and 8). b only after d is solid, never flashed next to d. Short i keyword "itch". Sentences via the sentence ladder; pages when ladders are 4 of 5 smooth. Heart words retire after 3 instant lessons. Math ladder: snap trains 5s/6s → 7s/8s → partners of 10 → adding stories; 8/10 moves up (4/5 for stories). The hidden-number cup game is dropped (five sessions with no progress); it returns only once she finds all ways to make 5 and 6 unaided.
- Middle: about two letters a week, shape plus sound; a letter under 5/6 stays in warm-ups but doesn't block the next letter. No tracing worksheets before strokes are there.
- Youngest: no letter drilling; position words, rhyme, counting with "how many," patterns, big strokes. Cross is the January stroke target.

## Writing style for docs and lesson text

Plain, short sentences a tired parent can read at a glance. Tables for sequences. No filler. Quote what to say to the child in quotation marks.
