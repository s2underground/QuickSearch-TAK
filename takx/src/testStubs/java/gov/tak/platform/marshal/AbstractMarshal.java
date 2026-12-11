package gov.tak.platform.marshal;

import gov.tak.api.marshal.IMarshal;

/** Test-only stand-in (see {@link IMarshal}). */
public abstract class AbstractMarshal implements IMarshal {
    protected AbstractMarshal(Class<?> in, Class<?> out) {
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T, V> T marshal(V in) {
        return in == null ? null : (T) marshalImpl(in);
    }

    protected abstract <T, V> T marshalImpl(V in);
}
