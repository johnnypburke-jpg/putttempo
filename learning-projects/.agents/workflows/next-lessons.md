---
description: Plan and build the next block of lessons (e.g. 11–20) for one track
---

1. Ask which track (first-grade, kindergarten, three) and how many lessons, if not given.
2. Read `AGENTS.md`, the track's file in `curriculum/`, `progress/baseline-and-decisions.md` and `progress/results-v2.md`. Load the latest results for that track (exported JSON or the app's local save).
3. Summarize in a few lines where the child is against the curriculum's month table and checkpoints, and which gates or switches are pending. Flag any rule the results trigger.
4. Draft the lesson outline as a table (lesson · day · each block), following the weekly rhythm, Monday-new / Thursday-check pattern and the standing decisions. Show it and wait for approval.
5. On approval, add the lessons to `D.lessons` in `apps/<track>/index.html`, with switches and `auto` rules for every adaptive branch.
6. Add a dated entry to `progress/baseline-and-decisions.md` recording what the new block assumes and which rules it applies.
7. Test the edited lessons in the browser per `.agents/rules/lesson-apps.md`.
