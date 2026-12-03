package com.guicedee.wasi.browser;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ServiceLoader;

public final class MetadataFixture {
    @Retention(RetentionPolicy.RUNTIME)
    public @interface Marker { }

    public interface Service { int value(); }

    public static final class Provider implements Service {
        public int value() { return 17; }
    }

    public static final class Endpoint {
        @Marker
        public static int answer() { return 42; }
        public static int hidden() { return 3; }
    }

    static String check(String className) throws Exception {
        if (!Endpoint.class.getName().equals(className)) {
            Class.forName(className);
            return "unexpected class";
        }
        Class<?> type = Endpoint.class;
        Method registered = type.getDeclaredMethod("answer");
        if (!registered.isAnnotationPresent(Marker.class) || !Integer.valueOf(42).equals(registered.invoke(null))) {
            return "registered metadata failed";
        }
        try {
            type.getDeclaredMethod("hidden");
            return "unregistered method visible";
        } catch (NoSuchMethodException expected) {
            // Endpoint.hidden exists in the Java input, outside the retained subset.
        }
        int count = 0;
        for (Service service : ServiceLoader.load(Service.class)) {
            if (service.value() != 17) return "wrong provider";
            count++;
        }
        if (count != 1) return "provider count " + count;
        try (var stream = type.getResourceAsStream("/browser-fixture.txt")) {
            if (stream == null || !new String(stream.readAllBytes(), StandardCharsets.UTF_8).trim().equals("retained resource")) {
                return "registered resource missing";
            }
        }
        return type.getResourceAsStream("/missing.txt") == null ? "metadata ok" : "missing resource visible";
    }
}
