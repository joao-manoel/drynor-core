package org.drynor.core.engine

import kotlinx.coroutines.*
import org.drynor.core.EnvVars
import org.drynor.core.Logger.logErrorToDatabase
import java.util.concurrent.TimeUnit
import kotlin.properties.Delegates

class EngineLoop(val steps: Array<Runnable>, val reportTickConcern: (Long, Map<String, Long>) -> Unit) {
    var startCycle by Delegates.notNull<Long>()
    var engineCycle by Delegates.notNull<Long>()
    val uptimeTicks get() = engineCycle - startCycle
    var totalMillis = 0L
    val averageMillis get() = if (uptimeTicks > 0) totalMillis / uptimeTicks else totalMillis
    var lowestMillis = 50000L
    var highestMillis = 0L

    fun start(scope: CoroutineScope) = scope.launch {
        startCycle = System.currentTimeMillis() / EnvVars.worldCycleMillis
        engineCycle = startCycle
        val stepTimes = mutableMapOf<String, Long>()
        while (isActive) {
            val start = System.nanoTime()
            for (step in steps) {
                val stageStart = System.nanoTime()
                runStep(step)
                stepTimes[step::class.simpleName ?: "Unknown"] = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - stageStart)
            }
            val time = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
            if (time > EnvVars.worldCycleWarnMillis)
                runStep { reportTickConcern(time, stepTimes) }
            if (time > highestMillis)
                highestMillis = time
            if (time < lowestMillis)
                lowestMillis = time
            engineCycle++
            totalMillis += time
            delay(EnvVars.worldCycleMillis - time)
        }
    }

    private fun runStep(step: Runnable) {
        try {
            step.run()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            logErrorToDatabase("Engine loop step failed", e)
        }
    }
}
