package com.guicedee.wasi.browser;

import com.guicedee.health.HealthOptions;
import com.guicedee.metrics.MetricsOptions;
import com.guicedee.microprofile.jwt.ClaimLiteral;
import com.guicedee.service.registry.ServiceEntry;
import com.guicedee.service.registry.ServiceStatus;
import com.guicedee.telemetry.TelemetryOptions;
import com.guicedee.vertx.websockets.WebSocketException;
import java.util.Map;


@TelemetryOptions(serviceName = "browser", tracesEndpoint = "/observations", exportLogs = false)
@MetricsOptions(registryName = "browser", jmxEnabled = false)
@HealthOptions
public final class ServiceContracts {
    private static int count;

    static String displayClaim() { return new ClaimLiteral("preferred_username").value(); }
    static String healthRoute() { return ServiceContracts.class.getAnnotation(HealthOptions.class).readinessPath(); }

    static String observationPath(boolean consent) {
        var settings = ServiceContracts.class.getAnnotation(TelemetryOptions.class);
        return consent && settings.enabled() && !settings.exportLogs() ? settings.tracesEndpoint() : "";
    }

    static int countObservation() {
        var settings = ServiceContracts.class.getAnnotation(MetricsOptions.class);
        if (!settings.enabled() || settings.jmxEnabled()) throw new IllegalStateException("Invalid page metrics profile");
        return ++count;
    }

    static String visibleService(String name, String override) {
        if (!"inventory".equals(name)) return "";
        if (override != null && !override.equals("/catalog/alternate")) return "";
        var entry = new ServiceEntry(name, override == null ? "/catalog/inventory" : override,
                "/health/ready", ServiceStatus.UP, null, Map.of());
        return entry.isHealthy() ? entry.url() : "";
    }

    static String socketError(int closeCode) {
        return new WebSocketException("socket closed " + closeCode).getMessage();
    }
}
