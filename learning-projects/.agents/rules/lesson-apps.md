---
trigger: glob
globs: apps/**
---

# Editing the lesson apps

- Each app is one self-contained `index.html`. Keep it that way: no build step, no external scripts beyond the Google Fonts link already there. It must work opened straight from a file or a static host on an iPad (Safari, touch, landscape and portrait, projector mirroring).
- Lesson content lives in `const D = {...}` (valid JSON). Add lessons by appending to `D.lessons`; reuse existing screen `kind`s before inventing new ones. Screen ids must stay stable within a lesson, because saved marks are keyed by them.
- Keep the marking contract: `recs[screenId][itemIndex] = 1 | 0`, switches in `sw`, position in `pos`. Never show a "wrong" state to the child (see AGENTS.md).
- Switch `auto` rules: `copy` (same value as an earlier lesson), `score` (threshold on earlier screens), `ladder` (move up a level on threshold). New gates should use these rather than hand-coded logic.
- After any change, open the page in the browser, step through every screen of the edited lesson on an iPad-sized viewport, and confirm marks persist across a reload.
