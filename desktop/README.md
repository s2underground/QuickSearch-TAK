# QuickSearch Desktop (test harness)

**Not a product and not released.** This runs QuickSearch's core on a
plain desktop computer, with no ATAK, to prove the core works on its own
(step 6 of the core refactor, `../docs/CORE-REFACTOR.md`) and to test the
Swing pane that a TAK-X QuickSearch will reuse.

It is a separate build: the ATAK plugin build (`../settings.gradle`)
doesn't include this folder, and `git archive` leaves it out
(`../.gitattributes`), so the plugin's TAK.gov source zip is unchanged.

## What is in it

- QuickSearch's core, compiled straight from
  `../app/src/main/java/.../core`, unchanged.
- `src/.../swing/SwingPane`: the search pane in Swing, in the ATAK pane's
  dark style (search box, status line, result rows, **Drop pin**), with
  basic row icons. The TAK-X build uses it too (TAK-X panels are Swing).
- `src/.../host/`: pieces any non-ATAK host can use, shared with the
  TAK-X build (`../takx`): the KML/KMZ reader, the placemark-to-feature
  step (`KmlFeatures`) and MGRS / metric display (`MgrsFormats`).
- `src/.../desktop/`: a window with an offline map (a latitude/longitude
  grid, no map tiles), markers in groups, imported KML/KMZ files and your
  position, plus sample data.

## Run it

With a JDK 17 or later:

    cd desktop
    gradle run                          # sample data
    gradle run -Pfiles="a.kml b.kmz"    # your own files instead
    gradle test                         # the harness's tests

Type in the box as in the ATAK plugin. Click a result to go to it;
right-click it to go there and open its menu (a long press on a phone).
Paste a grid reference or latitude, longitude for the **Go to** row and
**Drop pin**. **File → Open KML / KMZ…** adds files to search.

A computer has no GPS: distances are from the map centre until you set a
position (**Map → My position…**, or right-click the map). Drag to pan,
wheel to zoom, double-click to zoom in, click a marker for its menu.

## Differences from ATAK (harness choices)

- Grid references are read with the core's own MGRS / UTM reader
  (`core/CoreGrids`); ATAK uses its own.
- Going to a result centres on a marker or point (zooming in to 2 m per
  pixel if further out) and fits a line or area. ATAK does its own go-to.
- Dropped pins are named "Pin 1", "Pin 2"… and go in the "Markers"
  group. Their type, colour and remarks are the core's, as on ATAK.
- The KML reader is a stand-in for ATAK's importer: placemarks, folders,
  descriptions, ExtendedData and style colours; no network links, regions,
  models or ground overlays. It refuses DTDs and reads at most 64 MB of
  KML per file.
- Positions show as MGRS and distances in metres / kilometres (ATAK uses
  your display settings).
