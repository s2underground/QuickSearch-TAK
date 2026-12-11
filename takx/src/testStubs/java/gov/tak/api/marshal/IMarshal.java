package gov.tak.api.marshal;

/**
 * Test-only stand-in for TAK-X's marshal interface. The real one is in a
 * TAK-X jar this build doesn't compile against; TAK-X's GeoPoint registers
 * converters with it when the class loads, so the tests need something by
 * this name. Never part of the plugin jar.
 */
public interface IMarshal {
    <T, V> T marshal(V in);
}
