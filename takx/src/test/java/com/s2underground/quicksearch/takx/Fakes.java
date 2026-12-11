package com.s2underground.quicksearch.takx;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Stand-ins for TAK-X's services and objects: TAK-X's own interfaces,
 * answering from a table and recording every call.
 */
final class Fakes {

    private Fakes() {
    }

    /** A recorded call: method name and arguments. */
    static final class Call {
        final String method;
        final Object[] args;

        Call(String method, Object[] args) {
            this.method = method;
            this.args = args == null ? new Object[0] : args;
        }

        @Override
        public String toString() {
            return method + java.util.Arrays.toString(args);
        }
    }

    /** Answers by method name; a Function gets the arguments. */
    static final class Fake {
        final Map<String, Object> answers = new HashMap<>();
        final List<Call> calls = new ArrayList<>();

        Fake answer(String method, Object value) {
            answers.put(method, value);
            return this;
        }

        List<Call> calls(String method) {
            List<Call> out = new ArrayList<>();
            for (Call c : calls)
                if (c.method.equals(method))
                    out.add(c);
            return out;
        }
    }

    @SuppressWarnings("unchecked")
    static <T> T of(Class<T> type, Fake f) {
        return (T) Proxy.newProxyInstance(Fakes.class.getClassLoader(),
                new Class<?>[] {
                        type
                }, (proxy, m, args) -> answer(proxy, f, m, args));
    }

    @SuppressWarnings("unchecked")
    private static Object answer(Object proxy, Fake f, Method m,
            Object[] args) {
        String n = m.getName();
        if (n.equals("equals"))
            return proxy == args[0];
        if (n.equals("hashCode"))
            return System.identityHashCode(proxy);
        if (n.equals("toString"))
            return "fake " + m.getDeclaringClass().getSimpleName();
        f.calls.add(new Call(n, args));
        if (f.answers.containsKey(n)) {
            Object a = f.answers.get(n);
            return a instanceof Function
                    ? ((Function<Object[], Object>) a).apply(args) : a;
        }
        Class<?> r = m.getReturnType();
        if (r == boolean.class)
            return false;
        if (r == int.class)
            return 0;
        if (r == long.class)
            return 0L;
        if (r == double.class)
            return 0.0;
        if (r == java.util.Optional.class)
            return java.util.Optional.empty();
        return null;
    }
}
