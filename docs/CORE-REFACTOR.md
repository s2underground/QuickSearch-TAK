# QuickSearch: core + thin TAK layer refactor

QuickSearch is being split the same way as the other S2 Underground
plugins: a plain-Java **core** that holds everything QuickSearch knows and
decides, and a **thin TAK layer** that only connects it to ATAK's map,
panes and buttons. The same core can then run a TAK-X (desktop) version
or other hosts without rewriting the logic.

Blast is the model. Its finished core is on the public
`s2underground/Blast-TAK` branch `core-refactor`; read its `docs/CORE.md`.

Rules for every step (from the shared plan):

1. **No visible change.** Each step looks and behaves exactly like 1.0 on
   a device, and is device-checked before it is merged.
2. **Formats other devices see never change.** QuickSearch sends no CoT of
   its own; the one thing it puts on other devices' maps is the spot marker
   made by **Drop pin** (type `b-m-p-s-m`, yellow, remarks
   `Dropped by QuickSearch from: <text>`). That stays identical.
3. **The core is plain Java 8**: no `android.*`, `androidx.*`,
   `com.atakmap.*` (other than its own package), `gov.tak.*`, `gov.takx.*`,
   `javax.swing.*`, `java.awt.*`, `org.json.*`. Locale and time zone
   explicit. Nothing newer than Android 5 (minSdk 21). A guard test
   enforces this.
4. **One Gradle module**, the core in its own package (TAK.gov's pipeline
   has only built single-module plugins).
5. **Branch `core-refactor`**, one commit per step, tests green. Test code
   must also pass Fortify.
6. **No feature work in refactor commits.** Bugs found along the way are
   fixed in separate commits.

## Step 0: inventory (from v1.0, commit a908ea4)

### Source files

| File | Lines | Android imports | ATAK/TAK imports | Role |
|---|---:|---:|---:|---|
| `core/CoordinateParser` | 353 | 0 | **3** | Core: pasted text to lat/lon (MGRS, UTM, DD, DM, DMS, map links) |
| `core/SearchScorer` | 281 | 0 | 0 | Core: query/field normalizing and scoring |
| `core/FeatureText` | 148 | 0 | 0 | Core: KML/KMZ/shapefile attributes to searchable text |
| `core/GeoMath` | 45 | 0 | 0 | Core: distance, offset box |
| `SearchPane` | 445 | 15 | 8 | UI + controller: box, status line, list, debounce, merge, actions |
| `FeatureIndex` | 513 | 3 | 26 | TAK layer: reads ATAK's feature database, builds and searches the index |
| `MapItemSearcher` | 205 | 2 | 9 | TAK layer: walks ATAK's map groups and scores items |
| `ResultAdapter` | 178 | 7 | 6 | UI: result rows, ATAK coordinate and distance formatting |
| `QuickSearchPlugin` | 137 | 1 | 10 | TAK layer: plugin entry, toolbar button, pane |
| `SearchHit` | 47 | 2 | 0 | Result type + ranking order (icon binding is Android) |
| **Main total** | **2,352** | | | core 827 lines (35%) |
| Tests (3 files, 36 tests) | 424 | 0 | 0 | `CoordinateParserTest`, `SearchScorerTest`, `FeatureTextTest` |

Resources: `layout/search_pane.xml`, `layout/search_result_row.xml`,
`values/strings.xml` (all status and row texts), the launcher icon and
four button drawables.

### ATAK APIs used, by job

- **Plugin shell** (`QuickSearchPlugin`): `IPlugin`, `IHostUIService`,
  `ToolbarItem`, `PaneBuilder`, `PluginContextProvider`, `MarshalManager`.
- **Map items** (`MapItemSearcher`): `MapView.getRootGroup`, `MapGroup`
  walk, `MapItem` title/meta (`callsign`, `remarks`, `iconsetpath`,
  `addToObjList`), `PointMapItem`/`Shape` positions,
  `MapTouchController.goTo`, `ATAKUtilities.setIcon`.
- **Imported files** (`FeatureIndex`): `MapOverlayManager`,
  `FeatureDataStoreMapOverlay`/`FeatureDataStoreHierarchyListItem` (to find
  the databases behind File Overlays), `FeatureDataStore2` queries and
  change listener, `Feature`/`AttributeSet`/`Geometry`/`Style`,
  `FeatureHierarchyListItem` (go-to and icon, same as Overlay Manager).
- **Map control** (`SearchPane`): self marker, map centre, map
  resolution, `ATAKUtilities.scaleToFit`,
  `CameraController.Programmatic.panTo`.
- **Drop pin** (`SearchPane`): `PlacePointTool.MarkerCreator`.
- **Formatting** (`ResultAdapter`): `UnitPreferences.formatPoint` (the
  user's coordinate format) and `SpanUtilities` (the user's distance
  units).
- **Inside the core** (`CoordinateParser`): `MGRSPoint`, `UTMPoint`,
  `Ellipsoid` to decode MGRS and UTM. This is the only rule-3 violation.

### Decisions that live outside the core today

These are QuickSearch's own logic sitting in Android/ATAK classes. They
move into the core during steps 2 to 5, so a TAK-X host gets them for free.

- **What counts as a searchable map item** (`MapItemSearcher`): visible,
  not a helper (`addToObjList` false on the item, but not on groups),
  has a name; name = title, else callsign.
- **Item fields and words** (`MapItemSearcher.describeType`): the CoT
  type plus plain words for type families (friendly, hostile enemy,
  neutral, unknown, spot, route, drawing shape, waypoint, checkpoint,
  casevac medevac) and the icon file name as words; group path joined
  with ` › `; detail line `group · remarks`.
- **Feature fields and words** (`FeatureIndex`): overlay title, set type,
  geometry words (point / line / area polygon / collection), icon file
  words, folder path with ` › `, attribute values as text (whole doubles
  without `.0`), detail line with a 140-character snippet and `…`.
- **Index limits** (`FeatureIndex`): 100,000 features, 4,000,000
  description characters (beyond that, names only), visible features only.
- **Ranking and merging** (`SearchHit.BY_RANK`, `SearchPane`): score,
  then known distance before unknown, then nearest, then name ignoring
  case; map items and features merged and capped at 200.
- **Distance origin** (`SearchPane`): your position if the self marker
  has a valid fix that isn't 0,0, otherwise the map centre.
- **Status line** (`SearchPane.statusText`): hint when empty; "Coordinate
  recognized."; counts with "Distances from you/map center."; "No matches.
  Map items searched: N. Imported features searched: M."; "Too many
  matches; showing the top 200."; "Reading imported files…" /
  "Searching imported files…" while the background search runs.
- **The Go to row** (`ResultAdapter`): "Go to <point in the user's
  format>", "Read as <format name> · <lat, lon to 5 decimals>", distance,
  Drop pin button; shown first.
- **What Enter does** (`SearchPane.onEnter`): go to the coordinate if
  there is one, otherwise to the top result.
- **Coordinate jump** (`SearchPane.goToCoordinate`): if zoomed out past
  3 m per pixel, fit an 800 m box around the point; otherwise only pan.
- **The pin** (`SearchPane.dropPinAtCoordinate`): type, colour, remarks,
  no details pane, then search again.
- **Timing** (`SearchPane`): 200 ms debounce; map items searched at once,
  imported files on a background thread, stale results dropped.

### What applies from the shared plan

- **Step 1, goldens:** applies. Lock the core outputs (coordinates over a
  large input matrix, scores, feature text), plus test-side transcriptions
  of the decisions above that still live in Android code (item and feature
  fields, detail lines, status texts, ranking, Go to row, pin spec, jump
  rule). An MGRS/UTM sweep through ATAK's own decoders is recorded too, so
  step 2 can prove a core decoder lands in the same place. Run under two
  locales and time zones. Before-screenshots from the device are needed
  (see below).
- **Step 2, wall off the core:** applies. Blast's `CoreBoundaryTest`.
  `CoordinateParser` stops calling ATAK's MGRS/UTM decoder directly: the
  decoder comes in through a small port, as Blast's ATAK host supplies
  MGRS through `MapControl`. ATAK passes its own decoder, so results on a
  device don't move; hosts without one get a core decoder built on
  Blast's `core/Mgrs`. The parser's own checks (zone 1 to 60, band
  letters, even digit count, equal-length spaced groups) stay in the core
  unchanged. See "Step 2" below.
- **Step 3, overlay model:** almost nothing to do. QuickSearch draws no
  shapes. The only map item it makes is the Drop pin marker, which becomes
  a small core description (`Pin`: type, colour, remarks) the host places.
- **Step 4, screen model:** one screen: the search box with its clear
  button, the status line, and the result list. Built from Blast's
  `core/screen` items. Result rows need an icon chosen by the host (map
  item or feature icon), a title, a detail line, a distance, an optional
  button, and both tap and long-press; that is either a new generic item
  (`ResultRow`) or an extension of `ListRow`, noted as a deviation.
- **Step 5, ports:** `MapItems` (named items as plain records with a
  reference the host can go to), `ImportedFeatures` (feature records and a
  "changed" signal), `PositionSource` (optional fix, as Blast),
  `MapControl` (centre, resolution, fit box, pan, go to a result),
  `Pins` (place the marker), `Formats` (the user's coordinate format and
  distance units; a TAK-X host can use the core's own), `Log`. Threading
  stays in the host; the core search is thread-agnostic. A core
  controller (`QuickSearchApp`) and `Outcome` as in Blast.
- **Step 6, second host:** a desktop harness running the core search over
  sample items and features, then a TAK-X QuickSearch built on TAK-X's
  object manager.

### Already in good shape

- The core package exists and three of its four classes are pure.
- Case changes use `Locale.ROOT` and number formats `Locale.US`;
  `compareToIgnoreCase` is locale-independent. No clock or time-zone
  reads in the core.
- No `org.json`, no Java 8 library APIs newer than Android 5 in the core.
- No CoT codec to lock, so rule 2 only covers the pin.

### Needed from S2

- **Before-screenshots** on the device (1.0 build), for the step 4
  comparison: the empty pane (hint), a marker search, a KMZ search, a
  pasted coordinate (Go to row), no matches, and a search with over 200
  matches if one is handy.

## Step 1: golden snapshots (tests only)

`GoldenSnapshotTest` writes what QuickSearch 1.0 does to seven files in
`app/src/test/resources/golden/` and fails on any difference:

| File | What it locks |
|---|---|
| `coordinates.txt` | `CoordinateParser` over 164 inputs: every format, separators, labels, hemisphere orders, Unicode marks, map links, near-misses and non-coordinates |
| `mgrs-utm-sweep.txt` | 1,222 points (one per UTM zone and band, plus edge cases), each as MGRS at 0 to 5 digit pairs and as UTM, made by ATAK's encoder and read back through `CoordinateParser` with ATAK's decoders, to 9 decimals. Step 2's core decoder must land in the same places |
| `scores.txt` | `SearchScorer`: normalizing, word lists, the score of 59 queries against 25 sample items, one-typo matching, word-level scores |
| `feature-text.txt` | `FeatureText`: HTML stripping, display names, searchable text, the 2,000-character cap |
| `geomath.txt` | distances and offset boxes, including poles and the antimeridian |
| `atak-layer.txt` | the decisions still in Android code, through `AtakLayerSpec` (a test-side transcription of 1.0): constants, every text in `strings.xml`, what each tap does, the screen layout, type words, item names and detail lines, feature fields, the status line in every state, the Go to row, the jump rule and the pin |
| `search-session.txt` | whole searches over a sample map (nested groups, hidden and helper items, two imported files with folders) for 27 queries measured from your position, plus samples measured from the map centre (no fix, a 0,0 fix, an invalid fix): the first status line, the final ranked rows, the status line and what Enter does; the 200-result cap; the index limits |

The whole snapshot is also produced under Turkish/Kathmandu and
Arabic/Newfoundland locale and time-zone settings and must be identical.

Regenerate on purpose, then review the diff before committing:
`./gradlew testCivDebugUnitTest -Pquicksearch.golden.update=true`

`AtakLayerSpec` describes 1.0 as it is and must not be "improved". When a
decision moves into the core, the core's output has to match these files.

### Pre-existing quirks the goldens show (for 1.0.1/1.1, not refactor commits)

- `geo:0,0?q=35.2,-80.8(Label)`, Android's share format for a labelled
  place, is read as 0,0 instead of the `q=` coordinates.
- Any `http(s)` link with a number pair in it reads as a coordinate, for
  example `https://example.com/page?id=12,34` goes to 12,34.
- The user manual promises OpenStreetMap links, but OSM's own share forms
  (`#map=15/35.2/-80.8` and `?mlat=…&mlon=…`) aren't recognized; only OSM
  links that happen to contain `lat,lon` work.
- ATAK's decoder rejects a few references its own encoder makes: at
  exactly 0°, 180°W (`01NAA…`, UTM `01N 166021 0`) and two 0-digit polar
  squares (`01CDS`, `01XDE`).
- **ATAK's MGRS decoder misreads every reference in zone 31V** (56 to
  64°N, 0 to 3°E: the North Sea between Scotland and Norway, where the
  Norway exception narrows zone 31). A pasted `31V…` reference goes to a
  spot 670 to 720 km away. UTM in 31V is read
  correctly. Found in step 2 (`core-grids.txt` lists the 1° grid points
  it misses; the sweep golden already holds one, `31VDL…` for 63.9,2.9).
  The core decoder reads them correctly, so a 1.0.1 fix can use it for
  31V (or for everything) in its own commit.

## Step 2: wall off the core

The core no longer touches ATAK. Before this step `CoordinateParser`
called ATAK's `MGRSPoint` and `UTMPoint` itself; now the decoder comes in
as a port:

- `core/port/GridDecoder`: `mgrs(compact)` and `utm(zone3, easting,
  northing)`, each giving lat/lon or null.
- `atak/AtakGrids` (TAK layer): exactly 1.0's ATAK calls. `SearchPane`
  passes it, so every result on a device is what 1.0 gives. The goldens
  from step 1 are unchanged, byte for byte.
- `core/CoreGrids`: the core's own reader, for hosts without one (the
  desktop, TAK-X if it has none). Built on `core/Mgrs`, copied unchanged
  from Blast (only the package differs), with Blast's `MgrsTest` and its
  GeoTrans reference values.
- `CoordinateParser.parse(text, grids)` keeps everything else: which text
  counts as MGRS or UTM, the zone/letter/digit checks, the try/catch and
  the lat/lon range check.

Why a port rather than swapping in the core decoder: the two disagree by
millimetres to centimetres almost everywhere (ATAK's map projection
series is less exact far from a zone's centre line), which would change
the goldens and could move a jump by a hair. Rule 1 says no visible
change, so ATAK keeps its own decoder.

Tests added:

- `CoreBoundaryTest` (from Blast): no Android, ATAK, TAK-X, Swing, AWT or
  org.json in `core/`; explicit locale and time zone; no clock reads;
  nothing newer than Android 5. It also compiles `core/` on its own with
  `javac --release 8`. Checked by adding an ATAK import to a core file:
  the test fails and names the line.
- `CoordinateParserTest` now runs twice, with ATAK's decoder and with the
  core's.
- `MgrsTest` (from Blast, with its random points replaced by a fixed
  spread for Fortify): `core/Mgrs` against GeoTrans 3.10 and ATAK
  reference values, round trips, bad input.
- `CoreGridsTest` → `core-grids.txt`: the two decoders over the 8,746
  references of the sweep, the coordinate inputs and hand-picked zone
  edges (Norway, Svalbard, UTM limits). Where both read a reference they
  agree within 0.5 m (largest gap 0.24 m, in the wide Svalbard zones),
  except zone 31V (above). It lists the 14 references only one of them
  reads: ATAK alone accepts five squares that don't exist (zones 32X,
  34X, 36X, and squares outside 31V/31X); the core alone reads the
  0°/180° and polar-edge references ATAK writes but can't read. Then a
  1° grid of the whole UTM area (59,040 points) written by ATAK's encoder
  to the metre: the core reads every one back into its 1 m square.

Tests: 74 (was 44 after step 1), all passing; release build and lint as
before (no new warnings).

## Step 3: overlay model

QuickSearch draws no shapes, so Blast's `OverlayShape` and `Style` aren't
copied (they can be when a QuickSearch feature needs them). Its one map
item is the Drop pin marker, now described by the core:

- `core/overlay/Pin`: position, CoT type `b-m-p-s-m`, colour (opaque
  yellow, ARGB), remarks `Dropped by QuickSearch from: <pasted text>`, and
  "don't open the details pane". `Pin.at(coordinate, text)` builds it.
- `SearchPane` places it with ATAK's `PlacePointTool` from those fields
  (the jump before it and the search after it are unchanged; they move
  with the map ports in step 5).
- The remarks text moved from `strings.xml` (`pin_remarks`) into the core
  as a constant: other devices see it, so it is a format, not a
  translatable label.

Goldens: the pin lines in `atak-layer.txt` are now written from the core's
`Pin` and checked equal to `AtakLayerSpec`'s 1.0 transcription. The only
golden change was the `strings.xml` listing losing `pin_remarks` (undone
in step 4, where the tests read a kept copy of 1.0's `strings.xml`). New
`PinTest` checks the marker field by field against 1.0, including text
with `%` in it. Tests: 76, all passing; release build and lint as before.

## Step 4: screen model

The search pane is now described by the core and drawn by the host:

- `core/screen/SearchScreen` builds the screen from a `State` (the text,
  the coordinate, the origin, the results so far, whether imported files
  are still being read or searched, the counts): a `SearchBox` (hint,
  clear button label, clear shown), the status line (`Text`, slot
  `status`), a Go to row when the text is a coordinate, then one
  `ResultRow` per result. It also says what Enter does
  (`SearchScreen.enter`) and names every action (`go_coordinate`, `pin`,
  `go:<n>`, `menu:<n>`).
- New generic items, QuickSearch's own (Blast has nothing like them):
  `SearchBox`, and `ResultRow` (icon, title, detail line, distance,
  optional button, tap and long-press). Blast's `Screen`, `Item`, `Text`,
  `Tone` and `Button` are copied unchanged (only the package differs).
  `ListRow` isn't copied: it has no icon, second line or long-press.
- `core/Hit` (name, detail, score, distance, and the ranking order) and
  `core/Results` (merge, rank, cap at 200) move out of `SearchHit` and
  `SearchPane`. `SearchHit` now extends `Hit` and only adds ATAK's go-to
  and icon.
- `core/Texts`: every text moved out of `strings.xml`, word for word.
  `strings.xml` keeps only the app's name and description (Android reads
  those). The hint, the clear button's label and the Drop pin label are
  set in code from the core, with the same look.
- `core/port/Formats` (new port): the point in the user's coordinate
  format and distances in the user's units. `atak/AtakFormats` uses
  ATAK's `UnitPreferences` and `SpanUtilities`, as 1.0's result list did.
- `SearchPane` keeps the searching, the threads and the map moves; it
  fills a `State`, builds the screen, puts the status text and rows on
  screen, and runs the actions. `ResultAdapter` draws `ResultRow`s with
  the same row layout.

Checks that it looks and acts like 1.0:

- The tests now read a copy of 1.0's `strings.xml`
  (`src/test/resources/strings-1.0.xml`), so `AtakLayerSpec` and the
  goldens stay exactly as written in step 1 (`atak-layer.txt` is back to
  its step-1 contents).
- `CoreScreens` builds the core's screen at every moment the goldens
  record (the status line for all 85 state combinations, the Go to row
  for each sample coordinate, and the first and final screens of all
  search sessions) and checks it against `AtakLayerSpec`: status text,
  ranked order and total, Go to title, detail, distance, pin button, tap
  and long-press, each result row, and what Enter does.
- `TextsTest`: each core text equals 1.0's string (counts and formats over
  a range of numbers), and `strings.xml` holds only name and description.
- `SearchScreenTest` → `screen.txt`: the whole screen in ten states
  (empty, typing while files are read, results from you and from the map
  centre, no matches, coordinate with and without an origin, coordinate
  plus results, over 200 matches). This is what a TAK-X or desktop host
  has to draw.

Known differences (not visible on an English device):

- Numbers in the status line ("No matches. Map items searched: 12…",
  "Too many matches; showing the top 200.", "5 matches.") are written
  with Western digits everywhere. 1.0 let Android format them in the
  device's language, so a tablet set to Arabic, Persian or another
  language with its own digits showed those digits inside the English
  sentence.
- Distances and the Go to point are formatted when the results are
  listed rather than when each row scrolls into view. Changing ATAK's
  units while the pane is open shows on the next search instead of on
  scroll.

Tests: 81, all passing. Release build and lint as before (the two lint
notes about the hint and the clear button's label being set in code are
marked as intended in the layout).

Device check needed for this step: the pane is now filled from the core,
so it should be compared with the before-screenshots (empty pane, marker
search, KMZ search, pasted coordinate, no matches).

## Step 5: ports and the core controller

QuickSearch's own logic is now all in the core; the ATAK side only
connects it to ATAK.

- `core/app/QuickSearchApp` is the controller. `begin(text)` reads the
  text as a coordinate, picks the distance origin (your position unless
  there is no fix or it is exactly 0,0; otherwise the map centre),
  searches the map items at once and returns a `FileSearch` for the
  host's background thread; `filesFound` merges the files' hits (stale
  searches are dropped); `screen()` describes the pane; `run(action)` and
  `enter(text)` do what taps, long-presses, Drop pin and Enter do,
  including the jump rule (zoom to an 800 m box when zoomed out past
  3 m per pixel, else pan) and "search again" after a failed go-to or a
  dropped pin.
- `core/MapItemSearch`: which map items are searchable, their words
  (type families, icon name), group paths and detail lines.
- `core/Features`: how imported features become the index (`Builder`:
  name, attribute text, words, folder path, detail with the 140-character
  snippet, icon choice, the 100,000-feature and 4,000,000-character
  limits) and how it is searched.
- `core/Hit` gains `ref`: the host's handle (an ATAK `MapItem`) or the
  core's `Features.Entry`.
- New ports: `MapItems` (walk groups and items; items are read on demand
  in 1.0's order), `MapControl` (your position, map centre, metres per
  pixel, fit, pan, go to a result, place the pin), `ImportedFeatures`
  (index being rebuilt, indexed count), `Pane` (hide the keyboard, search
  again now or soon), `Log`. With `GridDecoder` and `Formats` that makes
  seven, all small.
- ATAK side: `atak/AtakMapItems`, `atak/AtakMapControl` (with
  `FeatureRef`, the database and feature id behind an index entry),
  `FeatureIndex` (still finds ATAK's feature databases, listens for
  changes and reads the features, now handing each one to the core's
  `Builder`; it is the `ImportedFeatures` port), `SearchPane` (views,
  the 200 ms debounce, the keyboard, the background thread; it is the
  `Pane` port) and `ResultAdapter` (icons from `Hit.ref`).
  `SearchHit` and `MapItemSearcher` are gone.

What stays in the host on purpose: threads and timing (the debounce, the
keyboard delay), and everything that touches ATAK objects. A desktop host
picks its own timing.

Checks (`SpecHost` gives the core the same map, files and map view as
`AtakLayerSpec`'s model of ATAK and records what the core asks for;
`QuickSearchAppTest` compares with `AtakLayerSpec`):

- the feature index, entry by entry, at the real limits and four sets of
  small ones, including scores for 86 queries per entry;
- every map item and file search for 86 queries from four origins (you,
  you at 0,0, no self marker, an invalid fix);
- whole searches through the controller: the first and final screen of
  each, the stale-search rule, the 200 cap;
- the indexed count is only read when "No matches" shows it (it takes a
  lock the background thread may hold);
- the Go to row, Enter and Drop pin for eight coordinates at four zoom
  levels, with the fit working and failing: the same calls in the same
  order as 1.0, and the same pin;
- result taps, long-presses, Enter on the top result, Enter on new text,
  and a result that has gone (logged, search again).

All goldens are unchanged. Tests: 87, all passing. Release build and lint
as before. Core: about 2,800 lines (it was 830 in 1.0, before the copies
from Blast); ATAK side: about 1,230.

## Step 6: a second host

### 6a: QuickSearch Desktop, a test harness (`desktop/`)

The core runs unchanged on a plain desktop JVM, with no ATAK. See
`desktop/README.md` for running it.

- `desktop/` is its own Gradle build (`cd desktop && gradle run`,
  `gradle test`) that compiles the core straight from
  `app/src/main/java`. The ATAK build doesn't include it, and
  `.gitattributes` keeps it out of `git archive`, so the TAK.gov source
  zip is unchanged. Nothing under `app/` changed in this step.
- `swing/SwingPane` is the pane in Swing: the search box with its hint and
  clear button, the status line, result rows (icon, name, detail,
  distance, Drop pin). It is the desktop twin of `SearchPane`: rows from
  `SearchScreen`, the 200 ms debounce, a background thread
  ("QuickSearch-files") for the file search, stale results dropped by the
  core. A right-click does what a long press does. Text from map items
  and files never renders as Swing HTML. Its host interfaces are
  `FeatureSource` (the `ImportedFeatures` port plus the index) and
  `RowIcons`. This is the part a TAK-X QuickSearch reuses (TAK-X panels
  are Swing).
- The desktop host's ports: `Markers` (map items in groups, one reused
  item view as on ATAK), `DesktopMap` (`MapControl` over a Web Mercator
  `Viewport`; no position until you set one), `Imports`, `KmlReader` and
  `FeatureIndex` (imported KML/KMZ; each placemark goes through the
  core's `Features.Builder` on the pane's background thread),
  `DesktopFormats` (MGRS, m/km) and the core's `CoreGrids`. `MapPanel`
  draws an offline grid map with the markers, placemarks and your
  position; `QuickSearchDesktop` is the window; `Samples` has markers
  around a made-up fire plus the QuickSearch test KML. (In 6b
  `KmlReader`, `Placemark`, `ImportedFile` and `DesktopFormats`, now
  `MgrsFormats`, moved to a shared `host/` package and `Symbols` to
  `swing/`, for the TAK-X build.)
- `KmlReader` treats files as untrusted: DTDs refused (no entities, no
  external fetches), at most 64 MB of KML, a KMZ read in memory.
- Harness choices that are ATAK's own business on a device: how go-to
  moves the map (centre a marker or point, zoom in to 2 m per pixel if
  further out; fit a line or area), pin names ("Pin 1"...), MGRS and
  metric display.

Checks (31 tests in `desktop/`):

- `DesktopWorkflowTest`: whole workflows through the core and the desktop
  ports: the index built on the first file search then only searched;
  markers and features found together; hidden and unlisted markers left
  out (and counted out in "No matches"); go to a point and an area; Enter;
  Drop pin, then the pin found by its remarks; a coordinate when close
  only pans; a removed marker and a closed file logged and searched
  again; distances from you, from the map centre, and 0,0 as no fix.
- `SwingPaneTest`: the Swing pane without a screen: rows and status,
  click, right-click, Enter, the Drop pin button, HTML neutralised.
- `KmlReaderTest`: the sample file, geometry kinds (points, lines,
  polygons with holes, multi-geometry, gx:Track), ExtendedData and
  SchemaData, folders, style colours and style maps, DTDs refused, which
  KML inside a KMZ is read.
- `ViewportTest`: fit, pan, zoom around the pointer, screen and
  latitude/longitude round trips.

Also run under a virtual display: typing, the result list, the Go to row
and Enter work in the real window. The ATAK plugin's tests were not
rerun: nothing under `app/` changed since step 5's green run.

### 6b: TAK-X QuickSearch (`takx/`), built, not yet tried in TAK-X

The core runs unchanged as a TAK-X 5.8 app plugin, with the 6a Swing
pane docked on the right. See `takx/README.md` for building and
installing it.

- `takx/` is its own Gradle build, like Blast's: it compiles the core
  from `app/src/main/java` and `host/` and `swing/` from
  `desktop/src/main/java`, against four jars from a TAK-X install
  (licensed: never committed; `-PtakxLibs` or `-PtakxInstallDir`).
  `.gitattributes` keeps it out of `git archive`. Nothing under `app/`
  changed in this step.
- Shared with the desktop harness, moved out of `desktop/`: `host/`
  (`KmlReader`, `Placemark`, `ImportedFile`, `KmlFeatures`: placemarks
  to core features; `MgrsFormats`: MGRS and m/km) and `swing/`
  (`BasicIcons`, `Symbols`). `FeatureSource` gained `refreshSources()`,
  called on the event thread before a file search, so a host can list
  its files where its API allows it.
- TAK-X ports (`com.s2underground.quicksearch.takx`, outside
  `com.atakmap.*`):
  - `TakxMapItems`: TAK-X's map objects as the core's map items, by
    group name, one reused item view as on ATAK. Visible = TAK-X's
    visibility; listed = shown in TAK-X's explorer and not transient.
    Imported files' own objects are not items.
  - `TakxFiles`: TAK-X's `IKmlLayerService` can only load KML, not hand
    back its features, so the KML / KMZ files imported into TAK-X are
    found as file map objects and read with `host/KmlReader`; a file is
    read again when its path, date or size changes.
  - `TakxMapControl`: your position from TAK-X's location provider
    (else the core uses the globe centre); go to = centre on a marker or
    point (fitting an 800 m box when zoomed further out) or fit a line or
    area on the globe, then select the object; right-click also opens
    its TAK-X menu. The pin goes through TAK-X's point dropper as a CoT
    marker with the core's type, and its colour and remarks are set as
    TAK-X makes it (colour as the "color" value, as on ATAK); TAK-X
    names it. No point dropper: a line under the pane says so.
  - `TakxIcons`: a map object's own TAK-X icon, else `BasicIcons`.
  - `QuickSearchTakxPlugin`: the `@AppPlugin`; TAK-X's services are
    optional (missing: that part does nothing). It searches again each
    time the panel is shown, as on ATAK.
- Build like Blast's TAK-X build: JDK 17 toolchain, and `checkIndex`
  indexes the jar as TAK-X 5.8 does (Jandex 2.4.3), since TAK-X silently
  skips a jar it can't index.

Checks (10 tests in `takx/`, plus the 31 in `desktop/`):

- `TakxGlueTest`, against TAK-X's own classes with stand-ins for its
  services: map objects walked by group (files left out); the core
  searching TAK-X objects (hidden left out and not counted); distances
  from TAK-X's position; KML files imported into TAK-X searched, and a
  changed file read again; go to selects, right-click opens the menu; a
  removed object logged and searched again; fit and pan; the pin's type,
  colour, remarks and position (set once); no point dropper reported.
- Test-only stand-ins (`takx/src/testStubs`) for classes TAK-X keeps in
  other jars of its install (Android's Parcelable, TAK-X's marshal
  registry, two small types), so its coordinate classes load outside
  TAK-X; TAK-X injects its point dropper builder's icon set manager, and
  the test does that too. JOGL and Jackson (open source, shipped by
  TAK-X) are test-only dependencies.
- Not checked until it runs in TAK-X: the panel docking, real map
  objects and imported files, icons, selection and menus, the point
  dropper.

## Build notes

- Test APKs have to load in the developer ATAK on the test tablet
  (5.5.1), so they are built against 5.5.0 as the early test builds were.
  Release builds stay 5.6.0.
- Each step is a commit on `core-refactor`; nothing is merged to `main`
  until the whole refactor is device-checked.
