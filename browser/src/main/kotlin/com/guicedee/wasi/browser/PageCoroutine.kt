package com.guicedee.wasi.browser

import com.guicedee.kotlin.CoroutineCall
import io.vertx.core.Promise
import kotlinx.coroutines.Job
import java.util.concurrent.CancellationException
import kotlin.coroutines.*

/** One page-owned suspended call. The browser schedules resume or cancel on its event loop. */
object PageCoroutine {
    private var pending: Continuation<Int>? = null
    private var call: CoroutineCall<Int>? = null
    private val events = mutableListOf<String>()

    @JvmStatic fun start(): String {
        check(call == null)
        events.clear()
        val job = Job()
        val result = Promise.promise<Int>()
        call = PageCoroutineCall.create(result.future(), job)
        val work: suspend () -> Int = {
            try {
                val value = suspendCoroutine<Int> { pending = it }
                events.add("resumed:$value")
                value
            } catch (failure: CancellationException) {
                events.add("cancelled")
                throw failure
            } finally {
                events.add("cleanup")
            }
        }
        work.startCoroutine(object : Continuation<Int> {
            override val context = job
            override fun resumeWith(outcome: Result<Int>) {
                outcome.fold({ value -> result.complete(value); job.complete() }, { cause -> result.fail(cause) })
            }
        })
        check(pending != null && !result.future().isComplete)
        return "suspended"
    }

    @JvmStatic fun finish(cancel: Boolean): String {
        val continuation = pending ?: return "idle"
        pending = null
        val active = checkNotNull(call)
        if (cancel) {
            active.cancel("page cancelled")
            check(continuation.context[Job]?.isCancelled == true)
            continuation.resumeWithException(CancellationException("page cancelled"))
        } else {
            continuation.resume(42)
        }
        val result = active.future
        check(result.isComplete)
        events.add(if (result.succeeded() && result.result() == 42) "complete" else if (result.failed()) "failed" else "invalid")
        call = null
        return events.joinToString(",")
    }
}
