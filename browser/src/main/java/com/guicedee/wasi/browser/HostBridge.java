package com.guicedee.wasi.browser;

import org.teavm.interop.Import;

final class HostBridge {
    static final int UNSUPPORTED = -1;
    private static int waiting;
    private static int value;

    @Import(module = "guicedHost", name = "start")
    private static native int start(int operation, int input);

    static int request(int operation, int input) {
        if (waiting != 0) {
            throw new IllegalStateException("Request pending");
        }
        waiting = start(operation, input);
        if (waiting <= 0) {
            value = waiting;
            waiting = 0;
        }
        return value;
    }

    static int complete(int handle, int result) {
        if (handle <= 0 || handle != waiting) {
            return UNSUPPORTED;
        }
        waiting = 0;
        value = result;
        return value;
    }
}
