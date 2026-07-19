# Design Document — Multiple / Simultaneous Audio Playback

**Status:** Draft / proposal
**Component:** SonicBridge audio engine and Play Audio tool
**Related code:** `AudioPlayer`, `PlayAudioTool`, `SonicBridgeTopComponent`

---

## 1. Motivation

Today SonicBridge plays exactly one clip at a time: `AudioPlayer.play()` stops
the current clip before starting a new one, so the tool behaves like a media
player. That's the right default for "walking" a graph node by node.

But the *sonic bridge* idea invites layering: a hashtag community isn't one
sound, it's several posts sounding together. Being able to play multiple linked
files at once — a selection, a neighbourhood, a whole cluster — would let a user
hear a group as a chord rather than a sequence. This document outlines how to
add that without breaking the current single-clip behaviour.

---

## 2. Goals and non-goals

**Goals**

- Play several audio files simultaneously (a "soundboard" / mixer mode).
- Keep the current single-clip "media player" mode as the default.
- Let the user choose which mode is active.
- Play a *set* of nodes at once (e.g. the selected nodes, or a node plus its
  neighbours), not only single clicks.
- Stop-all remains simple and reliable.

**Non-goals (for this iteration)**

- Mixing/mastering controls (per-track EQ, fades, crossfades).
- Timeline sequencing or beat-syncing clips.
- Spatial/stereo positioning by node location (a separate idea).
- Compressed-format playback (still gated on a JavaSound SPI).

---

## 3. Current architecture (starting point)

`AudioPlayer` is a singleton holding a single `AtomicReference<PlaybackThread>`.
`play(file)` stops the existing thread, then starts one new daemon thread that
streams the file to a `SourceDataLine`. `stop()` clears the reference and
interrupts the thread. Volume is a single master value applied to the active
line.

The single-reference design is the exact thing that enforces "one clip at a
time." Supporting simultaneity means generalising that from *one* thread to a
*managed set* of threads.

---

## 4. Proposed design

### 4.1 Playback modes

Introduce a `PlaybackMode` enum with two values:

- `REPLACE` — current behaviour: starting a clip stops any others.
- `LAYER` — new: starting a clip leaves existing clips playing.

The mode is a field on `AudioPlayer` (default `REPLACE`), settable from the
panel via a toggle or radio pair. This keeps the default untouched: an existing
user notices no change unless they opt into layering.

### 4.2 From one thread to many

Replace the single `AtomicReference<PlaybackThread>` with a thread-safe
collection, e.g. `CopyOnWriteArrayList<PlaybackThread>` or a
`ConcurrentHashMap<UUID, PlaybackThread>` keyed by a per-clip id.

- `play(file)` in `LAYER` mode: add a new thread without stopping others.
- `play(file)` in `REPLACE` mode: `stopAll()` then add one — identical outcome
  to today.
- Each `PlaybackThread`, on completion, removes *itself* from the collection
  (the current `compareAndSet` self-cleanup generalises to `list.remove(this)`).
- `stop()` becomes `stopAll()`: iterate and request-stop every thread.
- Optionally `stop(file)` / `stop(id)` to stop a single track.

Volume application changes from "the active line" to "every active line" —
`setVolume` iterates the collection and calls `applyVolume()` on each.

### 4.3 Resource ceiling

Simultaneous playback opens two real risks that the design must bound:

- **Mixer line exhaustion.** A system mixer supports a finite number of open
  `SourceDataLine`s. Opening dozens at once may throw `LineUnavailableException`.
  *Mitigation:* cap concurrent clips (e.g. 8–16, configurable). Beyond the cap,
  either refuse politely (status message) or evict the oldest.
- **CPU / audio glitching.** Many decode+write loops compete for time.
  *Mitigation:* the cap covers most of this; keep buffers small and threads
  daemon as now.

The cap is a constant with a UI-exposed setting later; start conservative.

### 4.4 Playing a set of nodes

`PlayAudioTool` currently plays `nodes[0]` on a node click. With simultaneity:

- In `LAYER` mode, `clickNodes` can play *all* the clicked nodes (Gephi can hand
  a multi-node selection), not just the first.
- A companion "play selection" action in the panel plays every currently
  selected node's audio at once.
- A stretch option: "play node + neighbours," reading the graph to gather a
  node's direct neighbours and layering their clips — the most direct
  expression of hearing a bridge.

### 4.5 UI changes (panel)

- A **mode toggle**: "Replace" vs "Layer" (radio buttons or a checkbox
  "Layer sounds").
- The existing **Stop** becomes **Stop all** (same button, clearer label in
  layer mode).
- Optional: a small **"Now playing (N)"** count so the user knows how many
  clips are active in layer mode.
- Optional later: a list of active tracks each with its own stop button.

---

## 5. Data model impact

None required. This is purely a playback-engine and UI change; the `audio` node
attribute and directory resolution are unchanged. That keeps the feature
self-contained and low-risk.

---

## 6. Edge cases

- **Same file twice.** Clicking a node already playing (in layer mode): decide
  whether to start a second overlapping copy or ignore. Recommendation: ignore a
  duplicate that's still playing (track by resolved file path), to avoid phasing
  artefacts and wasted lines.
- **Rapid clicks.** Layer mode removes the natural debounce that replace mode
  gave; the concurrent cap and duplicate-suppression together bound this.
- **Stop during layering.** `stopAll()` must interrupt every line cleanly; the
  existing per-thread `requestStop()` already closes its line, so this
  generalises directly.
- **Volume mid-layer.** `setVolume` must apply to all active lines, including
  ones started after the slider last moved (already handled if each new thread
  calls `applyVolume()` on start, as it does now).

---

## 7. Testing considerations

- Unit-test the collection lifecycle: add N, each self-removes on completion,
  `stopAll()` empties it.
- Test the cap: adding beyond the limit refuses or evicts per policy.
- Test duplicate suppression by file path.
- Hardware-gated smoke test (as today): layer two short WAVs, assert both
  threads register, then `stopAll()` clears them. Skip on headless CI via an
  assumption.
- `REPLACE` mode regression: behaviour identical to current single-clip player.

---

## 8. Rollout

1. Generalise `AudioPlayer` to a thread collection with `REPLACE` semantics
   preserved as default — no visible change yet.
2. Add `LAYER` mode + panel toggle.
3. Add concurrent cap + duplicate suppression.
4. Add "play selection" / "play node + neighbours."
5. Optional: active-track list UI.

Steps 1–2 deliver the core feature; 3 makes it safe; 4–5 make it expressive.

---

## 9. Open questions

- Default cap value on typical hardware? Needs measurement.
- Should layer mode persist across sessions, or reset to replace on restart?
- Is "play node + neighbours" better as a tool gesture (modifier-click) or a
  panel button?
