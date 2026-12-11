package com.atakmap.android.quicksearch.plugin.core.port;

/**
 * Host service: reading MGRS and UTM grid references.
 *
 * <p>ATAK passes its own decoder ({@code atak.AtakGrids}), so a pasted grid
 * reference lands exactly where ATAK itself puts it. Hosts without one
 * pass the core's {@code CoreGrids}.
 *
 * <p>The core has already checked the text's shape (zone 1 to 60, letters,
 * an even number of digits) before it asks. Either method may return null
 * or throw a RuntimeException when the reference can't be read; the core
 * treats both as "not a coordinate".
 */
public interface GridDecoder {

    /**
     * An MGRS reference, upper case without spaces ("17SNV1234567890"),
     * as {latitude, longitude} of its south-west corner.
     */
    double[] mgrs(String compact);

    /**
     * A UTM position as {latitude, longitude}. zone3 is the zone in two
     * digits plus the band letter ("17S"); easting and northing are the
     * digits as typed, possibly with a decimal fraction.
     */
    double[] utm(String zone3, String easting, String northing);
}
