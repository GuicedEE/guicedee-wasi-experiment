package com.guicedee.wasi.browser;

import org.teavm.jso.JSExport;

@com.guicedee.faulttolerance.FaultToleranceOptions(retryMaxRetries = 2, timeoutValue = 1000)
public final class BrowserFixture {
    private BrowserFixture() {
    }

    public static void main(String[] args) {
        System.out.println("GUICED_BROWSER_READY");
    }

    @JSExport
    public static int requestHost(int operation, int value) {
        return HostBridge.request(operation, value);
    }

    @JSExport
    public static int completeHost(int handle, int value) {
        return HostBridge.complete(handle, value);
    }

    @JSExport
    public static String checkMetadata(String className) throws Exception {
        try {
            return MetadataFixture.check(className);
        } catch (ClassNotFoundException absent) {
            return "class unavailable";
        }
    }

    @JSExport
    public static String clientLifecycle() { return ClientLifecycle.check(); }

    @JSExport
    public static int timerDelay() { return EventCallback.delay(); }

    @JSExport
    public static int timerCallback(int value) { return EventCallback.dispatch(value); }

    @JSExport
    public static int serialBaudRate(String input) {
        try {
            return com.guicedee.cerial.enumerations.BaudRate.from(input).toInt();
        } catch (IllegalArgumentException invalid) {
            return -1;
        }
    }

    @JSExport
    public static int configuredAttempts(String key, String override) throws NoSuchFieldException {
        return PageConfiguration.attempts(key, override);
    }

    @JSExport
    public static String healthPath(String override) {
        return PageConfiguration.healthPath(override);
    }

    @JSExport
    public static String cdiLifecycle() throws ReflectiveOperationException { return PageBean.check(); }

    @JSExport
    public static String jsonRoundTrip(String json, boolean list) { return PageJsonCodec.roundTrip(json, list); }

    @JSExport
    public static String startCoroutine() { return PageCoroutine.start(); }

    @JSExport
    public static String finishCoroutine(boolean cancel) { return PageCoroutine.finish(cancel); }

    @JSExport
    public static String xmlRoundTrip(String xml) { return PageXml.roundTrip(xml); }

    @JSExport
    public static int fetchDeadline() {
        return (int) BrowserFixture.class.getAnnotation(com.guicedee.faulttolerance.FaultToleranceOptions.class).timeoutValue();
    }

    @JSExport
    public static boolean retryStatus(int status, int attempts) {
        var options = BrowserFixture.class.getAnnotation(com.guicedee.faulttolerance.FaultToleranceOptions.class);
        return options.enabled() && status == 503 && attempts <= options.retryMaxRetries();
    }

    @JSExport
    public static String itemEndpoint() {
        return com.guicedee.wasi.contracts.ItemResource.class.getAnnotation(com.guicedee.rest.client.annotations.Endpoint.class).url();
    }

    @JSExport
    public static String itemMethod() {
        return com.guicedee.wasi.contracts.ItemResource.class.getAnnotation(com.guicedee.rest.client.annotations.Endpoint.class).method();
    }

    @JSExport
    public static String httpFailure(int code) {
        var error = new com.guicedee.rest.client.RestClientException(code, "fixture", "");
        return error.isClientError() ? "client error" : error.isServerError() ? "server error" : "transport error";
    }

    @JSExport public static String displayClaim() { return ServiceContracts.displayClaim(); }
    @JSExport public static String healthRoute() { return ServiceContracts.healthRoute(); }
    @JSExport public static String observationPath(boolean consent) { return ServiceContracts.observationPath(consent); }
    @JSExport public static int countObservation() { return ServiceContracts.countObservation(); }
    @JSExport public static String visibleService(String name, String override) { return ServiceContracts.visibleService(name, override); }
    @JSExport public static String socketError(int code) { return ServiceContracts.socketError(code); }

    @JSExport public static String renderBadge(String label, boolean bootstrap5) {
        return com.guicedee.wasi.render.BadgeRenderer.fragment(label, bootstrap5);
    }

    @JSExport
    public static int twice(int value) {
        return Math.multiplyExact(value, 2);
    }
}
