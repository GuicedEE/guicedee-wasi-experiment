package com.guicedee.wasi.browser;

import com.guicedee.vertx.VertxEventDefinition;
import com.guicedee.vertx.VertxEventOptions;
import io.vertx.core.Handler;

@VertxEventDefinition(value = "fixture.timer", options = @VertxEventOptions(timeoutMs = 5, localOnly = true))
final class EventCallback implements Handler<Integer> {
    private int seen;

    @Override public void handle(Integer value) { seen = value; }

    static int delay() {
        var event = EventCallback.class.getAnnotation(VertxEventDefinition.class);
        if (!event.value().equals("fixture.timer") || !event.options().localOnly()) return -1;
        return (int) event.options().timeoutMs();
    }

    static int dispatch(int value) {
        var callback = new EventCallback();
        Handler<Integer> handler = callback;
        handler.handle(value);
        return callback.seen;
    }
}
