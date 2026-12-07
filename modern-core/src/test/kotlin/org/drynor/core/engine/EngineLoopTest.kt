package org.drynor.core.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.drynor.core.EnvVars
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.Test
import kotlin.test.assertTrue

class EngineLoopTest {
    private fun runUntil(loop: EngineLoop, done: () -> Boolean) = runBlocking {
        val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
        try {
            loop.start(scope)
            withTimeout(5_000) { while (!done()) delay(10) }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a slow first tick reports its concern and the loop keeps ticking`() {
        val ticks = AtomicInteger()
        val reportedAverage = AtomicLong(-1)
        lateinit var loop: EngineLoop
        val slowFirstTick = Runnable { if (ticks.getAndIncrement() == 0) Thread.sleep(EnvVars.worldCycleWarnMillis + 20) }
        loop = EngineLoop(arrayOf(slowFirstTick)) { _, _ -> reportedAverage.compareAndSet(-1, loop.averageMillis) }

        runUntil(loop) { ticks.get() >= 2 }

        assertTrue(reportedAverage.get() >= 0)
    }

    @Test
    fun `a throwing step does not stop the steps after it or the next tick`() {
        val ticks = AtomicInteger()
        val failing = Runnable { error("step failure") }
        val counting = Runnable { ticks.incrementAndGet() }

        runUntil(EngineLoop(arrayOf(failing, counting)) { _, _ -> }) { ticks.get() >= 2 }

        assertTrue(ticks.get() >= 2)
    }
}
