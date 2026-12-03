package com.guicedee.wasi.browser;

import com.guicedee.cdi.implementations.InjectionPointProvision;
import com.guicedee.cdi.implementations.ScopeAnnotationProvision;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.NormalScope;
import jakarta.enterprise.context.spi.Contextual;
import jakarta.enterprise.context.spi.CreationalContext;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;

/** Explicit CDI registration and page-owned application context. */
final class PageBean implements Contextual<PageBean.Bean>, AutoCloseable {
    @ApplicationScoped
    static final class Bean {
        final List<String> events;
        @Inject public Bean(List<String> events) { this.events = events; events.add("created"); }
        @PostConstruct public void start() { events.add("started"); }
        @PreDestroy public void stop() { events.add("destroyed"); }
    }

    private final List<String> events = new ArrayList<>();
    private final CreationalContext<Bean> context = new CreationalContext<>() {
        public void push(Bean incomplete) { throw new UnsupportedOperationException("Circular construction"); }
        public void release() { events.add("released"); }
    };
    private Bean instance;
    private boolean closed;

    @Override public Bean create(CreationalContext<Bean> context) {
        try {
            var ctor = Bean.class.getDeclaredConstructor(List.class);
            var start = Bean.class.getDeclaredMethod("start");
            var injection = new InjectionPointProvision();
            if (injection.injectionPoint(ctor) != Inject.class || injection.injectionPoint(start) != PostConstruct.class) {
                throw new IllegalStateException("Missing CDI injection or lifecycle metadata");
            }
            var bean = ctor.newInstance(events);
            start.invoke(bean);
            return bean;
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
    }

    @Override public void destroy(Bean bean, CreationalContext<Bean> context) {
        try {
            var stop = Bean.class.getDeclaredMethod("stop");
            if (!stop.isAnnotationPresent(PreDestroy.class)) throw new IllegalStateException("Missing PreDestroy");
            stop.invoke(bean);
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
        finally { context.release(); }
    }

    Bean get() {
        if (closed) throw new IllegalStateException("Page context closed");
        if (instance == null) instance = create(context);
        return instance;
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        if (instance != null) destroy(instance, context);
        instance = null;
    }

    static String check() {
        var page = new PageBean();
        if (!new ScopeAnnotationProvision().getScopeAnnotations().contains(NormalScope.class)
                || !Bean.class.isAnnotationPresent(ApplicationScoped.class)) throw new AssertionError("CDI scope");
        try (page) {
            if (page.get() != page.get()) throw new AssertionError("CDI identity");
            page.events.add("reused");
        }
        page.close();
        try { page.get(); } catch (IllegalStateException closed) { return String.join(",", page.events); }
        throw new AssertionError("Closed page returned a bean");
    }
}
