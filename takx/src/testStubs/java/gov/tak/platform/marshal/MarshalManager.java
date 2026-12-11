package gov.tak.platform.marshal;

import java.lang.reflect.Array;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import gov.tak.api.marshal.IMarshal;

/**
 * Test-only stand-in for TAK-X's converter registry (see {@link IMarshal}):
 * just enough for TAK-X's coordinate classes to load and convert.
 */
public final class MarshalManager {
    private static final Map<List<Class<?>>, IMarshal> MARSHALS = new HashMap<>();

    private MarshalManager() {
    }

    public static synchronized void registerMarshal(IMarshal m, Class<?> in, Class<?> out) {
        MARSHALS.put(List.of(in, out), m);
    }

    @SuppressWarnings("unchecked")
    public static <T, V> T marshal(V in, Class<V> inType, Class<T> outType) {
        if (in == null) {
            return null;
        }
        if (outType.isInstance(in)) {
            return (T) in;
        }
        IMarshal m;
        synchronized (MarshalManager.class) {
            m = MARSHALS.get(List.of(inType, outType));
        }
        return m == null ? null : (T) m.marshal(in);
    }

    @SuppressWarnings("unchecked")
    public static <T, V> T[] marshal(V[] in, Class<V> inType, Class<T> outType) {
        if (in == null) {
            return null;
        }
        T[] out = (T[]) Array.newInstance(outType, in.length);
        for (int i = 0; i < in.length; i++) {
            out[i] = marshal(in[i], inType, outType);
        }
        return out;
    }
}
