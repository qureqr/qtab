package dev.qchat;

import java.lang.reflect.Proxy;
import java.util.function.BiFunction;

/** Small interface doubles for API boundaries; no server implementation is emulated. */
public final class TestProxy {
    private TestProxy() { }

    public static <T> T of(Class<T> type, BiFunction<String, Object[], Object> calls) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
            if (method.getName().equals("equals")) return proxy == args[0];
            if (method.getName().equals("toString")) return type.getSimpleName() + " test double";
            Object result = calls.apply(method.getName(), args);
            if (result != null || !method.getReturnType().isPrimitive()) return result;
            Class<?> value = method.getReturnType();
            if (value == boolean.class) return false;
            if (value == int.class) return 0;
            if (value == long.class) return 0L;
            if (value == float.class) return 0F;
            if (value == double.class) return 0D;
            if (value == byte.class) return (byte) 0;
            if (value == short.class) return (short) 0;
            if (value == char.class) return '\0';
            return null;
        }));
    }
}
