# SonicBridge — User Guide

SonicBridge lets you attach an audio file to each node in a Gephi graph, draw a
cassette icon on those nodes in Preview, and play a node's audio by clicking it
in the graph. It's a way to explore the idea of a *sonic bridge* in a network —
for example, audio posts linked by shared hashtags — by listening your way
across the graph rather than only reading it.

This guide covers using the plugin. If you're building it from source, see the
short "Building" note at the end.

---

## What you'll need

- **Gephi 0.11.x** with the SonicBridge plugin installed.
- A set of **audio files**. WAV, AIFF, and AU play out of the box. MP3, OGG, and
  FLAC are recognised when linking, but won't actually *play* unless an extra
  JavaSound codec is installed (see "Audio formats" below). For first
  experiments, WAV is easiest.
- Either a **folder of audio files** or a **CSV** mapping nodes to filenames.

---

## Where things live in Gephi

SonicBridge adds three things, in three different places. Knowing where to look
saves confusion:

1. **A docked control panel** — open it from **Window → SonicBridge**. This is
   where you link audio and control playback (stop, volume).
2. **A "Play Audio" tool** — a cassette button in the **Tools strip**, the
   narrow vertical toolbar on the **left edge of the graph in the Overview
   window** (the same strip that holds Gephi's brush, Heat Map, and Shortest
   Path tools). This is what you click nodes with to play audio.
3. **Cassette icons in Preview** — drawn by a renderer you enable under the
   **Node Images** category in the Preview settings.

---

## A two-minute first run

1. Open your graph in the **Overview** workspace.
2. Open **Window → SonicBridge**. A small panel docks on the side.
3. Click **Link from folder…**, choose the folder holding your audio files. The
   status line at the bottom reports how many nodes were linked.
4. Switch to the **Preview** workspace. In the settings on the left, find the
   **Node Images** category, tick **Show audio icons**, and click **Refresh**.
   Cassette icons appear on every linked node.
5. Back in **Overview**, select the **Play Audio** tool (the cassette button in
   the left-edge Tools strip). Click a node — its audio plays. Click empty
   space to stop.

That's the whole loop: link → see the cassettes → click to listen.

---

## Linking audio to nodes

SonicBridge writes an `audio` attribute onto each node. The Preview renderer and
the Play Audio tool both read it. You populate it in one of two ways, both from
the **Window → SonicBridge** panel.

### Option A — Link from a folder

Use this when your files are named after your nodes.

Click **Link from folder…** and choose the directory. SonicBridge matches each
audio file to a node by comparing the **file's name without its extension** (the
"stem") to the node's **label** (or its **id** if it has no label). The match is
**exact and case-insensitive**.

Examples, for a node labelled `bee`:

| File in folder   | Stem      | Links to `bee`? |
|------------------|-----------|-----------------|
| `bee.wav`        | `bee`     | Yes             |
| `BEE.wav`        | `bee`     | Yes (case-insensitive) |
| `bee_bop.wav`    | `bee_bop` | **No** (stem isn't `bee`) |
| `bee.mp3`        | `bee`     | Yes (links, but see formats note) |

So if you have `bee_bop.wav` and want it on the `bee` node, either rename the
file to `bee.wav`, relabel the node to `bee_bop`, or use the CSV method below,
which maps them explicitly.

The folder you choose is remembered, so relative filenames resolve against it
everywhere — the cassette icons and the play tool both look there.

### Option B — Link from a CSV

Use this when filenames don't match node names, or you want full control.

Make a CSV with one column identifying the node and one holding the audio
filename:

```
node,audio
bee,bee_bop.wav
wasp,sting_loop.wav
ant,march.wav
```

Click **Link from CSV…**, choose the file, then answer three prompts:

1. **Node column index** — which column holds the node id/label, counting from
   **0**. Above that's `0`.
2. **Audio column index** — which column holds the filename. Above that's `1`.
3. **Header row?** — choose **Yes** if the first line is a header (like
   `node,audio`) so it's skipped.

The node value is matched against each node's **id** and **label**
(case-insensitive). The audio value can be a bare filename (resolved against
your chosen audio folder) or an absolute path.

If the status line says `0` linked, the usual causes are a wrong column index, a
header row you didn't skip, or node names in the CSV that don't match any id or
label in the graph.

---

## Seeing the cassette icons (Preview)

The icons are drawn by the Preview renderer, not the Overview view.

1. Go to the **Preview** workspace.
2. In the settings panel, open the **Node Images** category.
3. Tick **Show audio icons**.
4. Adjust if needed:
   - **Opacity** — fades the icons.
   - **Audio Icon Scale** — sizes the cassette relative to each node's size. If
     the cassettes come out too big or too small, this is the control to change.
5. Click **Refresh**.

Only nodes with a linked audio file get a cassette; plain nodes render normally.
You can export the Preview to SVG and the cassettes come along. (PDF export of
the cassette icons is not currently implemented — see "Known limitations".)

**Layering tip:** the audio renderer draws on top of the default node renderer
so cassettes aren't hidden behind node circles. If a cassette ever overlaps a
label you need to read, lower the Audio Icon Scale or the node's size.

---

## Playing audio (Overview)

Playback is a **tool**, because clicking is something you do in the live graph
view, not in the static Preview image.

1. In **Overview**, find the **Tools strip** on the left edge of the graph.
2. Select the **Play Audio** tool (cassette icon).
3. **Click a node** to play its linked audio. Clicking a node with no audio does
   nothing.
4. Clicking a different node stops the current clip and starts the new one — it
   behaves like a media player, not a layered soundboard. **To stop entirely,
   use the Stop button in the SonicBridge panel.**

Playback runs on a background thread, so the graph stays responsive: you can
pan, zoom, and keep clicking while audio plays.

### Stop and volume

In the **SonicBridge panel** (Window → SonicBridge):

- **Stop** halts whatever is playing.
- **Volume** sets the master playback level from 0 to 100%. You can move it
  mid-clip and it takes effect immediately. (Volume sounds roughly logarithmic,
  which matches how loudness is perceived.)

Switching away from the Play Audio tool also stops any clip.

---

## A worked example: hashtags as sonic bridges

Say each node is an audio post and edges connect posts sharing a hashtag.

1. Put your `.wav` files in one folder, named after each post's node id or label
   (e.g. `post001.wav`, `post002.wav`).
2. **Link from folder…**, point at that folder.
3. Run a layout (e.g. ForceAtlas2) so hashtag-connected clusters group together.
4. Turn on the cassettes in Preview to see which posts carry audio.
5. Back in Overview, pick the Play Audio tool and "walk" a path across a cluster,
   clicking node to node, listening for how the sound shifts as you cross a
   hashtag bridge from one community to another.

If your filenames don't match the node names, build a small CSV mapping
`node,filename` and use **Link from CSV…** instead.

---

## Audio formats

| Format        | Linking | Playback |
|---------------|---------|----------|
| WAV           | Yes     | Yes      |
| AIFF / AIF    | Yes     | Yes      |
| AU            | Yes     | Yes      |
| MP3           | Yes     | Only with an MP3 JavaSound codec installed |
| OGG           | Yes     | Only with an OGG/Vorbis JavaSound codec installed |
| FLAC          | Yes     | Only with a FLAC JavaSound codec installed |

SonicBridge will *link* MP3/OGG/FLAC files and draw their cassette icons, but
playback uses Java's built-in sound system, which only decodes uncompressed
formats by default. If you click an MP3 and hear nothing, that's why — convert
to WAV, or add the relevant JavaSound codec.

---

## Troubleshooting

**No cassette button in the Tools strip.** Confirm you're looking at the
left-edge Tools strip in the **Overview** window (not Preview, not a menu). If
it's genuinely absent, the plugin may not have registered — reinstall and check
**Tools → Plugins → Installed**.

**"No graph loaded" in the panel.** Open or import a graph first; the panel acts
on the current workspace's graph.

**Linked 0 nodes from a folder.** File stems don't exactly match node
labels/ids. Remember `bee_bop.wav` won't match a node called `bee`. Use a CSV
for explicit mapping.

**Linked 0 nodes from a CSV.** Re-check the column indexes (they start at 0),
whether you should have skipped a header, and that node values match real ids or
labels.

**No cassette icons in Preview.** Make sure you're in Preview, that **Show audio
icons** is ticked under Node Images, and that you clicked **Refresh**. Confirm
the link step reported a non-zero count.

**Cassettes too big or too small in Preview.** Adjust **Audio Icon Scale** under
Node Images.

**Clicking a node does nothing.** Confirm the **Play Audio** tool is selected
(not the default selection tool), the node has linked audio, and — if it's an
MP3/OGG — see the formats note. Check the volume isn't at 0.

**I hear nothing but no error.** Check system volume and the panel's volume
slider, and that the file plays in a normal media player. Some mixer setups
don't expose a volume control to Java; there the slider has no effect but audio
still plays at full level.

---

## Known limitations

- **PDF export** of the cassette icons is not implemented (Gephi 0.11 moved PDF
  rendering to a new engine). On-screen and SVG rendering work.
- **Folder matching is exact** — no fuzzy/partial matching. Use a CSV when names
  don't line up.
- **Compressed audio (MP3/OGG/FLAC) links but won't play** without an extra
  codec.

---

## Quick reference

| Action | Where |
|--------|-------|
| Open the panel | Window → SonicBridge |
| Link by filename | Panel → Link from folder… |
| Link by mapping | Panel → Link from CSV… |
| Stop playback | Panel → Stop |
| Set volume | Panel → Volume slider |
| Show cassette icons | Preview → Node Images → Show audio icons → Refresh |
| Resize cassette icons | Preview → Node Images → Audio Icon Scale |
| Play a node's audio | Overview → Play Audio tool → click node |
| Stop playback | SonicBridge panel → Stop button |
| Switch clips | Overview → Play Audio tool → click another node |

---

## Building from source (developer note)

If you build the plugin yourself with a recent JDK (23 or newer, including
JDK 26), enable annotation processing so the tool and panel register — add to
the module pom's `maven-compiler-plugin` configuration:

```xml
<proc>full</proc>
```

Resources (`Bundle.properties` and the `cassette*.png` icons) must sit under
`src/main/resources/uk/ac/warwick/cim/sonic/...`. Build from the repository root
with `mvn clean package`, then run Gephi with the plugin via
`mvn org.gephi:gephi-maven-plugin:run`.

Have fun walking the bridges.
