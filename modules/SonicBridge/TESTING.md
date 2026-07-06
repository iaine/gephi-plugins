# SonicBridge — Testing Notes

How to approach unit and behavioural testing for the plugin. The structure here
is driven by one constraint specific to Gephi/NetBeans plugins, explained first.

---

## The core principle: separate logic from the platform

Testing Gephi plugins is awkward because anything touching `Lookup.getDefault()`
— controllers, `NbPreferences`, `NbBundle` — needs the NetBeans runtime
initialised, which is slow and brittle in a unit test.

The strategy is therefore to push as much logic as possible into code that takes
plain arguments and returns plain values, and keep the platform glue thin enough
to test manually or with a single heavyweight integration test.

This plugin mostly does this already:

- `AudioImportController` takes a `Graph` and a `File` and returns an `int` —
  almost pure.
- `AudioPlayer`'s volume math is testable in isolation.
- The platform-coupled parts are the panel, the tool/TopComponent registration,
  and the `NbPreferences` directory lookup.

**Key fact that makes this tractable:** a real `GraphModel` can be created
standalone with `GraphModel.Factory.newInstance()` — no project, no workspace, no
NetBeans runtime. So you don't mock the graph; you build a real one in memory and
test against it.

---

## Tier 1 — Fast unit tests (the bulk of coverage)

No NetBeans runtime needed. Build a real graph in memory:

```java
GraphModel model = GraphModel.Factory.newInstance();
Graph graph = model.getGraph();
Node bee = model.factory().newNode("bee");
bee.setLabel("bee");
graph.addNode(bee);
```

Then test `AudioImportController` directly.

### `loadFromDirectory`

Point it at a `@TempDir` (JUnit 5) containing real files like `bee.wav` and
`wasp.wav` (empty files are fine — it only reads names), then assert the `audio`
attribute and the returned count. High-value cases — these map onto the things
that will surprise users:

- [ ] Exact-stem match succeeds (`bee.wav` → node `bee`).
- [ ] `bee_bop.wav` does **not** match node `bee` (documents the strict-matching
      behaviour with a test).
- [ ] Case-insensitivity works (`BEE.wav` → `bee`).
- [ ] A non-audio file (`notes.txt`) is ignored.
- [ ] A node with no matching file is left null.
- [ ] Returned count equals the number of nodes actually linked.

### `loadFromCsv`

Write a temp CSV and cover:

- [ ] Column indices respected (node col, audio col).
- [ ] Header row skipped when requested; not skipped when not.
- [ ] Node value matches against both id and label, case-insensitively.
- [ ] Quoted field containing a comma is parsed as one field.
- [ ] **Known limitation:** escaped quotes (`""`) — write a test that pins down
      current behaviour so it's a documented limitation, not a surprise.
- [ ] Malformed/short rows are skipped without throwing.

`splitCsv` is the most fragile piece, so test it hardest.

### Refactor needed before this is clean

`AudioImportController` calls `NbPreferences.forModule(...)` inside
`rememberDirectory`. That line throws or no-ops without the runtime.

**Recommended change:** extract the pure matching logic into a method that takes
a `Graph` and `File` and does *only* the linking, and keep the preference-write
in a thin wrapper. This makes the core fully unit-testable and is worth doing
regardless of tests.

---

## Tier 2 — Behavioural tests for the audio engine

`AudioPlayer` is testable without speakers if you separate decision logic from
device I/O.

### Volume curve (most behaviourally meaningful test)

The gain conversion (`20·log10(v)`, clamping, mute-at-zero) currently lives
inside the playback thread. Pull it into a static pure function:

```java
static float linearToDecibels(float v, float min, float max) { ... }
```

Then unit-test:

- [ ] `1.0` → `0 dB`.
- [ ] `0.0` → `min` (mute).
- [ ] Clamping at both ends of the control's range.
- [ ] Midpoint sanity (monotonic, within range).

This is the most meaningful behavioural test because the volume curve is
something a user feels.

### Playback smoke test

You can't assert "sound came out" in CI, but you can:

- [ ] Feed a tiny generated WAV (synthesize a few samples of silence with
      `AudioSystem.write`) and assert `play()` then `stop()` doesn't throw.
- [ ] Assert `isPlaying()` transitions correctly.
- [ ] Assert a second `play()` interrupts the first.

Guard anything that opens a real `SourceDataLine` with an assumption that audio
hardware exists (`Assume.assumeTrue(...)` / JUnit 5 `assumeTrue(...)`) so
headless CI skips rather than fails — most CI runners have no mixer.

---

## Tier 3 — Integration tests (sparingly)

The panel (`SonicBridgeTopComponent`) and the `@ServiceProvider` /
`@TopComponent` registrations genuinely need the platform.

**Lighter approach (preferred):** test the panel's *logic* by keeping it
extracted. The Swing wiring (button → `linkFromFolder()`) is thin; the real work
is in `AudioImportController`, already covered in Tier 1. Asserting button
behaviour through Swing is high-effort, low-value here.

**Heavier approach (if wanted):** `NbModuleSuite` (from
`org-netbeans-modules-nbjunit`) boots a minimal platform so `Lookup` resolves
real services. Use it for one or two end-to-end checks — e.g. "register a Tool,
confirm it's discoverable via `Lookup.getDefault().lookupAll(Tool.class)`" — but
don't build the everyday suite on it; it's slow.

**For the registration annotations specifically**, the most pragmatic check is
the build itself: `mvn package` runs the Gephi Maven plugin's validation, and
`mvn org.gephi:gephi-maven-plugin:run` lets you eyeball that the window and tool
appear — faster than automating it.

---

## Concrete setup

Add to the module pom (test scope):

```xml
<dependency>
  <groupId>org.gephi</groupId>
  <artifactId>graph-impl</artifactId>
  <scope>test</scope>
</dependency>
<dependency>
  <groupId>org.junit.jupiter</groupId>
  <artifactId>junit-jupiter</artifactId>
  <scope>test</scope>
</dependency>
```

`graph-impl` provides `GraphModel.Factory` at runtime in tests (the `graph-api`
you depend on is interfaces only). Put tests under
`src/test/java/uk/ac/warwick/cim/sonic/`.

---

## What to prioritise

If you write nothing else, write:

1. The `AudioImportController` directory + CSV tests (with `@TempDir` and a real
   `GraphModel`).
2. The `linearToDecibels` test.

These cover the logic most likely to be wrong, the parts users actually hit, and
the things hardest to verify by clicking around. The platform-coupled code is
better served by `mvn ...:run` and a manual walkthrough than by expensive
integration scaffolding.

---

## Suggested test file layout

```
src/test/java/uk/ac/warwick/cim/sonic/
├── AudioImportControllerDirectoryTest.java   # Tier 1: folder linking
├── AudioImportControllerCsvTest.java         # Tier 1: CSV linking + splitCsv
├── AudioPlayerVolumeTest.java                # Tier 2: linearToDecibels
└── AudioPlayerPlaybackTest.java              # Tier 2: smoke test (hardware-gated)
```

---

## One recommended production-code change

Split the pure linking logic in `AudioImportController` from the `NbPreferences`
write, so the core is cleanly testable without the runtime. This is the single
refactor worth doing alongside the tests — everything else can be tested as-is.
