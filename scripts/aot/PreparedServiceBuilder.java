package com.guicedee.wasi.aop;

import com.google.inject.internal.BytecodeGen.EnhancerBuilder;
import com.guicedee.wasi.experiment.GuiceProbe;
import java.lang.reflect.Method;
import java.util.BitSet;
import java.util.function.BiFunction;
import java.util.function.Function;

/** The closed-world registration for the full Guice probe. Guice selects the
 * matching interceptors and supplies each instance's invocation handlers. */
public final class PreparedServiceBuilder implements EnhancerBuilder {
    public static EnhancerBuilder forType(Class<?> type) {
        if (type != GuiceProbe.Service.class)
            throw new IllegalArgumentException("Unregistered Guice enhancer: " + type.getName());
        return new PreparedServiceBuilder();
    }

    @Override public Method[] getEnhanceableMethods() {
        try {
            return new Method[] { GuiceProbe.Service.class.getDeclaredMethod("value") };
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("Missing registered Service.value()", e);
        }
    }

    @Override public Function<String, BiFunction<Object, Object[], Object>> buildEnhancer(BitSet selection) {
        if (!selection.get(0) || selection.cardinality() != 1)
            throw new IllegalArgumentException("Unregistered Guice method selection: " + selection);
        return PreparedCalls::forSignature;
    }
}
