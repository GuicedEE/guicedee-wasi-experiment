package com.guicedee.wasi.browser;

import com.guicedee.microprofile.config.implementations.ConfigPropertyNamedProvider;
import com.guicedee.runtime.autoconfigure.CloudRuntimeOptions;
import java.util.Map;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import io.smallrye.config.common.MapBackedConfigSource;

@CloudRuntimeOptions(enabled = false, autoConfigureResolver = false, healthPath = "/health/ready")
final class PageConfiguration {
    @ConfigProperty(name = "browser.attempts", defaultValue = "2")
    private int attempts;

    static int attempts(String key, String value) throws NoSuchFieldException {
        var property = PageConfiguration.class.getDeclaredField("attempts").getAnnotation(ConfigProperty.class);
        String name = new ConfigPropertyNamedProvider().getNamedAnnotation(property).value();
        Map<String, String> options = value == null ? Map.of() : Map.of(key, value);
        var page = new MapBackedConfigSource("page", options, 300) {};
        String selected = page.getValue(name);
        try {
            int parsed = Integer.parseInt(selected == null ? property.defaultValue() : selected);
            return parsed >= 1 && parsed <= 5 ? parsed : -1;
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }

    static String healthPath(String override) {
        var features = PageConfiguration.class.getAnnotation(CloudRuntimeOptions.class);
        if (features.enabled() || features.autoConfigureResolver() || features.autoRegisterConsul()) {
            throw new IllegalStateException("Page profile enables server discovery");
        }
        if (override == null) return features.healthPath();
        // The page may select one of the health routes compiled into the client.
        return switch (override) {
            case "/health/live", "/health/ready" -> override;
            default -> "unsupported route";
        };
    }
}
