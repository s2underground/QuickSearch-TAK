package gov.tak.platform.commons.util;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

/**
 * Test-only stand-in for a TAK-X class in a jar this build doesn't use;
 * TAK-X's GeoPointMetaData needs it to load. Never part of the plugin jar.
 */
public class ClearablePropertyChangeSupport extends PropertyChangeSupport {
    private static final long serialVersionUID = 1L;

    public ClearablePropertyChangeSupport(Object source) {
        super(source);
    }

    public void removeAllListeners() {
        for (PropertyChangeListener l : getPropertyChangeListeners()) {
            removePropertyChangeListener(l);
        }
    }
}
