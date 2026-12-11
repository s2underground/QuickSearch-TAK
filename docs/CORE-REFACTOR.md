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
golden change is the `strings.xml` listing losing `pin_remarks`. New
`PinTest` checks the marker field by field against 1.0, including text
with `%` in it. Tests: 76, all passing; release build and lint as before.

### Build notes

- Test APKs have to load in the developer ATAK on the test tablet
  (5.5.1), so they are built against 5.5.0 as the early test builds were.
  Release builds stay 5.6.0.
- Each step is a commit on `core-refactor`; nothing is merged to `main`
  until the whole refactor is device-checked.
