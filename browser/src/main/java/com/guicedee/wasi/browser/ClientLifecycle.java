package com.guicedee.wasi.browser;

import com.guicedee.client.services.IServiceEnablement;
import com.guicedee.client.services.lifecycle.IGuicePreDestroy;
import com.guicedee.client.services.lifecycle.IGuicePreStartup;
import io.vertx.core.Future;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Explicit browser registry for synchronous client lifecycle hooks. */
final class ClientLifecycle implements IGuicePreStartup<ClientLifecycle>, IGuicePreDestroy<ClientLifecycle>,
        IServiceEnablement<ClientLifecycle> {
    private final Map<String, ClientLifecycle> registry;
    private boolean running;

    ClientLifecycle(Map<String, ClientLifecycle> registry) { this.registry = registry; }

    @Override public boolean enabled() { return true; }

    @Override public List<Future<Boolean>> onStartup() {
        if (registry.putIfAbsent("fixture", this) != null) throw new IllegalStateException("duplicate service");
        running = true;
        return List.of();
    }

    @Override public void onDestroy() {
        if (running) {
            registry.remove("fixture", this);
            running = false;
        }
    }

    static String check() {
        var registry = new HashMap<String, ClientLifecycle>();
        var first = new ClientLifecycle(registry);
        var duplicate = new ClientLifecycle(registry);
        if (!first.enabled() || !first.onStartup().isEmpty() || registry.get("fixture") != first
                || registry.get("unknown") != null || !first.shutdownSortOrder().equals(first.sortOrder())) {
            return "startup failed";
        }
        try {
            duplicate.onStartup();
            return "duplicate accepted";
        } catch (IllegalStateException expected) {
            duplicate.onDestroy();
            if (registry.get("fixture") != first) return "owner lost";
        }
        first.onDestroy();
        first.onDestroy();
        return registry.isEmpty() && !first.running ? "client lifecycle ok" : "cleanup failed";
    }
}
