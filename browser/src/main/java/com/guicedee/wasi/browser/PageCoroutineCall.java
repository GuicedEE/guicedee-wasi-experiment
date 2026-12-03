package com.guicedee.wasi.browser;

import com.guicedee.kotlin.CoroutineCall;
import io.vertx.core.Future;
import kotlinx.coroutines.Job;

/** The published JVM constructor is public in bytecode and internal in Kotlin. */
final class PageCoroutineCall {
    static <T> CoroutineCall<T> create(Future<T> result, Job job) {
        return new CoroutineCall<>(result, job);
    }
}
