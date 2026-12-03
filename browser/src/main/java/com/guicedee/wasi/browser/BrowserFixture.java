package com.guicedee.wasi.browser;

import org.teavm.jso.JSExport;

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
    public static int twice(int value) {
        return Math.multiplyExact(value, 2);
    }
}
