# Design Document — Supporting Additional File Types

**Status:** Draft / proposal
**Component:** SonicBridge media resolution, rendering, and playback
**Related code:** `AudioPlayer`, `AudioItem`, `AudioNodes`, `AudioImportController`, `PlayAudioTool`

---

## 1. Motivation

SonicBridge currently binds one kind of media — audio — to nodes, draws a
cassette icon for it, and plays it on click. But the underlying idea (a node
"carries" a linked media file, discoverable and openable from the graph) is not
audio-specific. A node could just as reasonably carry an image, a video, a PDF,
a text transcript, or an arbitrary document.

This document outlines how to generalise SonicBridge from an *audio* plugin to a
*linked-media* plugin, while keeping audio as the first-class, fully-featured
case. Two audio formats already hint at this: MP3/OGG link but don't play, so
the notion of "linked but handled differently by type" already exists.

---

## 2. Goals and non-goals

**Goals**

- Support several media types linked to nodes: audio, image, video, PDF, text,
  and a generic "open externally" fallback.
- Pick behaviour by file type: play audio, preview an image, open a PDF/video in
  the system default application, show text inline.
- Draw a *type-appropriate icon* per node (cassette for audio, thumbnail or
  picture glyph for image, document glyph for PDF, etc.).
- Keep audio behaviour exactly as it is today.

**Non-goals (for this iteration)**

- In-app video playback or PDF rendering (delegate to the OS default app).
- Editing/transcoding media.
- Multiple media files per node (could be a later extension; see Open
  questions).

---

## 3. Current architecture (starting point)

The pipeline is audio-shaped end to end:

- `AudioImportController` writes a single `audio` node attribute.
- `sonicBridge` (ItemBuilder) creates an `AudioItem` for nodes with `audio`.
- `AudioItem` + `AudioNodes` render the fixed cassette icon.
- `PlayAudioTool` resolves the `audio` attribute and calls `AudioPlayer`.

The attribute name, the item type, the icon, and the click action are all
hard-wired to audio. Generalising means introducing a *media type* concept that
selects each of those.

---

## 4. Proposed design

### 4.1 A `MediaType` abstraction

Introduce an enum or small strategy interface `MediaType` with, per type:

- **detection**: which file extensions map to it
  (`.wav/.aif/.au` → AUDIO, `.png/.jpg/.gif` → IMAGE, `.mp4/.mov` → VIDEO,
  `.pdf` → PDF, `.txt/.md` → TEXT, else → GENERIC).
- **icon**: the glyph to render for that type.
- **action**: what happens on click (see 4.4).

A single `resolveType(filename)` maps a linked file to its `MediaType`. This
becomes the switch point the rest of the system reads.

### 4.2 Attribute strategy

Two options:

**(a) Keep one attribute, rename it `media`.** The single column holds any
filename; type is derived from the extension at read time. Simplest; one column;
backwards-friendly if `audio` is kept as an alias.
*Recommended* — matches how the plugin already works, just widened.

**(b) One attribute per type** (`audio`, `image`, …). More explicit, lets a node
carry several media, but multiplies columns and complicates the UI.

Recommendation: go with (a) — a `media` attribute — and treat the existing
`audio` attribute as a recognised alias so current graphs keep working. Type is
inferred from the extension via `resolveType`.

### 4.3 Item and renderer generalisation

- Rename/abstract `AudioItem` → `MediaItem`, carrying its resolved `MediaType`.
- The renderer (`AudioNodes` → `MediaNodes`) picks the icon from the item's
  type rather than always drawing the cassette. Icons ship as resources per
  type (cassette, picture, film, document, text, generic).
- Stretch: for IMAGE, render an actual thumbnail of the linked file instead of a
  generic glyph — this is essentially what the original Image Preview plugin
  does, so that code path is a known quantity.

### 4.4 Click actions by type

`PlayAudioTool` → `OpenMediaTool` (keep a friendly display name). On node click,
resolve type and dispatch:

- **AUDIO** → play via `AudioPlayer` (unchanged).
- **IMAGE** → show in a lightweight preview (a Swing dialog with the image), or
  open externally.
- **VIDEO / PDF / GENERIC** → open in the OS default application via
  `java.awt.Desktop.getDesktop().open(file)`, on a background thread, guarded by
  `Desktop.isDesktopSupported()`.
- **TEXT** → show inline in a small scrollable dialog, or open externally.

Delegating video/PDF to the OS keeps the plugin small and avoids bundling heavy
viewers. The only type with rich in-app behaviour remains audio.

### 4.5 Ingestion

`AudioImportController` → `MediaImportController`, with the same two modes:

- **Folder**: match by stem as today, but accept all recognised media
  extensions, not only audio.
- **CSV**: unchanged shape (node column + file column); type inferred per row.

Directory resolution and the remembered-directory preference are unchanged.

---

## 5. Icons

Each `MediaType` needs a small icon (16/24 for tool sizing, larger for preview).
Generate a consistent set in the same style as the existing cassette:

- AUDIO → cassette (existing)
- IMAGE → picture/mountains glyph (or live thumbnail)
- VIDEO → film-strip / play-triangle glyph
- PDF → document-with-fold glyph
- TEXT → lined-page glyph
- GENERIC → plain file glyph

Store under `resources/` alongside the cassette PNGs.

---

## 6. Backwards compatibility

- Keep reading the `audio` attribute as an alias for `media`, so existing graphs
  and the current data-laboratory workflow keep working with no changes.
- Audio detection, cassette icon, and click-to-play are byte-for-byte the same
  behaviour; only the surrounding dispatch is new.
- Preview property keys stay under the `AudioNodes.*`/`MediaNodes.*` namespace;
  avoid reintroducing the Image Preview plugin clash by keeping distinct names.

---

## 7. Edge cases

- **Unknown extension** → GENERIC; click opens externally if possible, else a
  status message. Never fail silently.
- **Missing file on disk** → same handling as audio today (warn, no crash).
- **`Desktop.open` unsupported** (headless/remote) → catch and report; don't
  assume it exists.
- **Type/extension mismatch** (a `.wav` that's really something else) → rely on
  extension for dispatch; document that extension drives type.
- **Security**: opening arbitrary files via the OS is powerful. Consider
  confirming before opening non-media/executable types, or restrict GENERIC
  handling to a safe allowlist.

---

## 8. Testing considerations

- Unit-test `resolveType` across the extension table, including case-insensitive
  and unknown extensions.
- Unit-test ingestion links files of mixed types from one folder/CSV.
- Renderer test: an item of each type reports the correct icon resource.
- Audio regression: AUDIO path behaves exactly as the current suite expects.
- `Desktop.open` is hard to unit-test; isolate it behind a small interface so it
  can be mocked, and gate any live test on `Desktop.isDesktopSupported()`.

---

## 9. Rollout

1. Introduce `MediaType` + `resolveType`; wire audio through it with no visible
   change (pure refactor, fully covered by existing audio behaviour).
2. Generalise the attribute to `media` with `audio` alias; widen ingestion to
   all extensions.
3. Add per-type icons in the renderer.
4. Add per-type click dispatch (image preview, external-open, text dialog).
5. Stretch: live image thumbnails.

Step 1 is a safe refactor; 2–4 add the feature incrementally; each step leaves a
working plugin.

---

## 10. Open questions

- One media file per node, or several? (a) keeps it to one; multiple would need
  a list-valued attribute and a chooser on click.
- Should IMAGE render a live thumbnail by default, or a glyph with thumbnail as
  an opt-in (performance on large graphs)?
- For GENERIC/OS-open, what's the right safety boundary — allowlist, confirm
  dialog, or trust the user?
- Does "media" want its own Preview category separate from audio, or one shared
  "Node Media" section?
