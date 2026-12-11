# QuickSearch for TAK-X (test build)

**Not released.** QuickSearch's core, unchanged, as a TAK-X 5.8 app
plugin: the same search box, results, Go to row and **Drop pin** as the
ATAK plugin, in a panel docked on the right of TAK-X. Step 6b of the core
refactor (`../docs/CORE-REFACTOR.md`).

It is a separate build, like `../desktop`: the ATAK plugin build doesn't
include this folder, and `git archive` leaves it out
(`../.gitattributes`), so the plugin's TAK.gov source zip is unchanged.

## What it searches

- TAK-X's map objects (markers, contacts, shapes...), by name, callsign,
  remarks, CoT type and group, grouped by their TAK-X group. Hidden
  objects, and those TAK-X keeps out of its explorer, are left out, as on
  ATAK.
- The placemarks of KML / KMZ files imported into TAK-X. TAK-X doesn't
  hand plugins the features of a file it loaded, so QuickSearch reads the
  file itself with the shared `host/KmlReader` (the desktop harness's),
  and reads it again when the file changes.
- Pasted coordinates: MGRS, UTM, decimal degrees, DM / DMS and map links,
  read by the core's own grid reader (`core/CoreGrids`).

Clicking a result goes there on the globe and selects it; right-click
also opens its TAK-X menu. **Drop pin** drops a TAK-X CoT marker with the
same type, colour and remarks as the ATAK pin; TAK-X names it.
Distances are from your TAK-X position (e.g. a GPS dongle), else from the
centre of the globe.

## Install (for testing)

1. Copy `plugin.quicksearch-0.1.0.jar` into the `plugins` folder of your
   TAK-X install (e.g. `C:\Program Files\TAKX-CIV\plugins`). Remove
   nothing else.
2. Start TAK-X, open the Plugins panel, find **QuickSearch** and
   install / start it. The QuickSearch panel docks on the right.
3. If it doesn't appear, `takx.log` says why (search it for
   "QuickSearch").

## Build

The build needs a JDK 17 (Gradle finds it as a toolchain) and four jars
from a TAK-X 5.8 install. They are licensed: **never commit them**, and
keep them outside this repository.

    cd takx
    gradle build -PtakxInstallDir="C:/Program Files/TAKX-CIV"
    gradle build -PtakxLibs=/path/to/folder/with/the/four/jars

The four jars: `platform-5.8.0.jar`, `takkernel-shared-9.11.5.jar`,
`takkernel-engine-9.11.5.jar` and `worldwind-2.2.1-TAKX-4.jar`.
`gradle install -PtakxInstallDir=...` copies the jar into the install's
`plugins` folder.

`gradle build` also runs `checkIndex`: it indexes the jar with the class
indexer TAK-X 5.8 uses (Jandex 2.4.3) and fails if TAK-X couldn't, since
TAK-X silently skips a plugin it can't index. That is why the build
compiles with a JDK 17 compiler and not just `--release 17` (as Blast's
TAK-X build does).

## Tests

`gradle test` runs the TAK-X glue (`src/main/java/.../takx`) against
TAK-X's own classes, with stand-ins for TAK-X's services
(`src/test/.../Fakes`). A few classes TAK-X keeps in other jars of its
install have test-only stand-ins in `src/testStubs` (Android's
Parcelable, TAK-X's marshal registry...), so its coordinate classes load
outside TAK-X; they are never in the plugin jar. The tests also stand in
for the icon set manager TAK-X injects into its point dropper's builder.
