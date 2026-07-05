# Image Preview plugin — user & developer notes

A Gephi Preview renderer that draws each node as an image loaded from disk,
instead of (on top of) the usual coloured circle. Rebuilt for **Gephi 0.11.1**
from the original 2012 plugin by the Yale Computer Graphics Group.

---

# Part 1 — User notes

## What it does

For every node that has a filename in an `image` column, the plugin draws that
image at the node's position in the Preview, scaled to the node's size. Nodes
without an image value keep their normal appearance. It works for the on-screen
preview and for **PNG, SVG and PDF** exports.

## What you need before you start

1. **A Gephi 0.11.1 build with the plugin installed.** Either run it from source
   (`mvn org.gephi:gephi-maven-plugin:run` — see developer notes) or install the
   built `.nbm` into a normal Gephi via *Tools → Plugins → Downloaded → Add
   Plugins…*.
2. **A folder of image files** on your machine (JPG and PNG are both fine).
3. **A graph whose nodes carry the image filenames** in a column named exactly
   `image` (lower-case — see the note below, it matters).

## Step-by-step

1. Open or import your graph.
2. Go to the **Data Laboratory** and confirm there is a column called `image`
   on the **Nodes** table. Each node you want to show should have the image's
   **filename** in that column — just the filename (e.g. `photo1.jpg`), not a
   full path and not a URL. Nodes can be left blank; they'll render normally.
3. Switch to the **Preview** tab.
4. In the Preview settings panel on the left, scroll to the **Node Images**
   category. It has three controls:
   - **Render Nodes As Images** — the on/off switch. Off by default; tick it.
   - **Image Path** — click the `…` button and choose the folder that contains
     your image files.
   - **Opacity** — 0–100. Leave at 100 for fully opaque images.
5. Click **Refresh** at the bottom of the Preview. Your images should appear on
   the nodes.
6. Export as usual (**Export → SVG/PDF/PNG…**). The images are included.

## How filenames are resolved

The plugin joins the **Image Path** folder and the node's **`image`** value:

```
<Image Path>/<image column value>
```

So Image Path `/Users/you/pics` + column value `cat.jpg` loads
`/Users/you/pics/cat.jpg`. If the file isn't there, that node silently falls
back to a normal node (and a warning is written to the log — see below).

## Notes and current limitations

- **The column name is case-sensitive and must be `image`.** The plugin looks
  up the column by that exact id. `Image`, `imageURL`, `img` etc. will not be
  found. (If your data uses a different name, rename the column in Data
  Laboratory, or ask a developer to make the column configurable — the UI
  already has a stub "Image Property" field for this.)
- **Images are drawn as squares.** The file is drawn at its full rectangular
  shape centred on the node, scaled to the node size. It is not clipped to a
  circle. Square-ish images look best.
- **A node circle is still drawn underneath the image.** For opaque images this
  is invisible. It only shows if your image has transparency. This is deliberate
  so that nodes without images still look normal.
- **Filenames only** in the `image` column — not absolute paths or `http://`
  URLs. The value is always treated as relative to the Image Path folder.

## If images don't appear

Run Gephi from a terminal so you can see the log, then:

- **Nothing at all changes when you tick the box / refresh** — make sure a graph
  is loaded and you clicked **Refresh** in Preview.
- **Nodes stay plain circles** — most often the `image` column is named
  something other than `image`, or the values are empty. Check Data Laboratory.
- **A log line like `Image file not found: /…/photo.jpg`** — the Image Path or
  the filename is wrong; the path in the message is exactly where it looked.
- **A log line like `No ImageIO reader could decode …`** — that image file is in
  a format the JVM can't read (e.g. a CMYK JPEG). Re-save it as a standard
  RGB JPEG or PNG.

You can safely **ignore** any `NoClassDefFoundError: java/applet/Applet`
messages — those come from Gephi's own table UI on newer JDKs and have nothing
to do with this plugin.

---

# Part 2 — Developer notes

## At a glance

| | |
|---|---|
| Target platform | Gephi 0.11.1 (NetBeans Platform RELEASE290) |
| Maven coordinates | `org.gephi:imagepreview:1.1.0`, packaging `nbm` |
| Parent | `org.gephi:gephi-plugins:0.11.1` (the plugins repo root pom) |
| Java package | `org.yale.cs.graphics.gephi.imagepreview` |
| Build JDK | 21 (see the annotation-processing note) |

## Project layout

```
modules/gephi-plugin-image-preview/
├── pom.xml
├── README.md            original project readme
├── TESTING.md           test suite notes and how to run it
├── NOTES.md             this file
└── src/
    ├── main/
    │   ├── java/org/yale/cs/graphics/gephi/imagepreview/
    │   │   ├── ImageItem.java             one image, loaded + cached as BufferedImage
    │   │   ├── NodeImageItemBuilder.java  turns nodes with an "image" column into ImageItems
    │   │   └── ImageNodes.java            the Renderer: draws items to G2D / SVG / PDF
    │   ├── nbm/manifest.mf                points at the localizing bundle
    │   └── resources/…/Bundle.properties  display names + category ("Preview")
    └── test/java/…                        JUnit tests + a fixture helper
```

## How it works (the Preview pipeline)

1. **`NodeImageItemBuilder`** (`@ServiceProvider(ItemBuilder.class)`) runs during
   a preview refresh *if* some renderer says it's needed. It looks up the node
   table column `image`; for each node with a non-empty value it creates an
   **`ImageItem`** carrying the filename plus the node's x/y/z, size and colour.
2. **`ImageItem`** holds one image. `getImage(dir)` reads the file with
   `ImageIO`, normalises it to a standard ARGB `BufferedImage` (see the JPEG
   note) and caches it. `renderSVG(dir)` builds the `file://` href for SVG
   export.
3. **`ImageNodes`** (`@ServiceProvider(Renderer.class)`) is the renderer.
   `needsItemBuilder()` pulls the builder in when the plugin is enabled;
   `render()` dispatches on target type to `renderImageG2D` (Java2D on-screen /
   PNG), `renderImageSVG` (Batik) or `renderImagePDF` (PDFBox).

The two `@ServiceProvider` registrations are how Gephi discovers both classes
via `Lookup`. If either service file is missing from the built jar, that half of
the plugin silently does nothing.

## Building

This module lives inside a checkout of the **gephi-plugins** repo and is built
from the repo **root**, not standalone:

```bash
# one-time: register the module in the ROOT pom.xml <modules> block
#   <module>modules/gephi-plugin-image-preview</module>

cd <gephi-plugins-checkout>
mvn clean install -pl modules/gephi-plugin-image-preview   # build + install the module
mvn nbm:cluster                                            # assemble it into the cluster
mvn org.gephi:gephi-maven-plugin:run                       # launch Gephi with it loaded
```

Always use **`clean`** when you've changed a `@ServiceProvider` annotation, so
the service registration is regenerated.

## Things that were non-obvious during the 0.8 → 0.11 migration

These are the traps that cost time; they're documented here so they don't have
to be rediscovered.

- **The whole plugin lives on a branch of gephi-plugins and builds from the
  root.** Building the module folder on its own gives "Non-resolvable parent
  POM" — the parent (`gephi-plugins`) is found on disk via `relativePath`, not
  from Maven Central.
- **The 0.11 root pom has no `<dependencyManagement>`.** Unlike the old
  `gephi-plugin-parent`, every dependency needs an explicit `<version>`. Gephi
  modules use `${gephi.version}`; NetBeans modules use `${netbeans.version}`
  (`RELEASE290` for the NB Platform 29 that Gephi 0.11.1 rides on).
- **The module's `groupId` must be `org.gephi`.** The root pom pulls in the
  Gephi application as `${project.groupId}:gephi`, and that property re-evaluates
  in the module. A different groupId makes Maven look for a non-existent
  `<your-group>:gephi` artifact. The plugin's identity is carried by its
  `artifactId`.
- **Let the root pom drive the nbm plugin.** The module only *adds*
  `<configuration>` to `nbm-maven-plugin`; it must not redeclare
  `<extensions>true</extensions>` or executions, or the reactor's `cluster` goal
  can't find the module's output ("NetBeans binary directory structure … not
  created yet").
- **Display category comes from `Bundle.properties`.** `OpenIDE-Module-Display-
  Category` must be one of Gephi's allowed values — here it's `Preview`. The
  localizing bundle wins over the manifest, so the category lives in the bundle.
- **JDK 21 needs `-proc:full`.** On JDK 21+ the compiler no longer runs
  classpath annotation processors by default, so `@ServiceProvider` produces no
  `META-INF/services` file, the class compiles fine, and the plugin is invisible
  at runtime. Fixed with `<maven.compiler.proc>full</maven.compiler.proc>` in the
  module `<properties>`. Verify with:
  `unzip -l target/imagepreview-1.1.0.jar | grep services`.
- **The Preview API replaced Processing with Java2D.** `ProcessingTarget` →
  `G2DTarget` (`getGraphics()` returns `java.awt.Graphics2D`); the Processing
  `PImage`/`PGraphics`/`PConstants` classes are gone.
- **The PDF target moved from iText to Apache PDFBox.** `PDFTarget` now exposes
  `getContentStream()` (a PDFBox `PDPageContentStream`); the `PDDocument` is read
  from `properties.getValue(PDFTarget.PDF_DOCUMENT)`. Images are drawn via
  `LosslessFactory.createFromImage(doc, img)` → `drawImage(...)`, with opacity
  through `PDExtendedGraphicsState`. PDFBox uses a bottom-left origin, hence the
  `-y` and half-size offsets.
- **JPEGs need normalising.** `ImageIO.read` returns JPEGs in colour models
  (e.g. `TYPE_3BYTE_BGR`) that PDFBox's `LosslessFactory` handles badly, so
  `ImageItem` repaints every load into `TYPE_INT_ARGB`.
- **Renderer draw order is the `@ServiceProvider` `position`.** Renderers paint
  in ascending order. The default `NodeRenderer` is `300`; this renderer is
  `350` so images paint **on top of** the node circles (but below labels at
  400/500). At the original `200` the images rendered *underneath* the circles
  and were invisible.
- **`NoClassDefFoundError: java/applet/Applet` is not ours.** It's thrown by
  SwingX's `JXTable` in Data Laboratory on JDK 21 (where `java.applet.Applet`
  was removed). Unrelated to this plugin.

## Ideas for future work

- Make the image column name configurable via the existing (currently unused)
  "Image Property" preview property, instead of hard-coding `image`.
- Optional circular clipping of images to match round nodes.
- Optionally suppress the underlying node circle for image-bearing nodes.
- Aspect-ratio-preserving scaling (currently images are drawn square).
