package org.drynor.deploy

import com.google.gson.Gson
import com.google.gson.JsonObject
import org.drynor.world.hiscores.*
import kotlin.math.floor

/** Offline planner only. Caller must commit the emitted receipts before persisting the acknowledged state. */
object QuestXpRecoveryPlan {
    private val gson = Gson()
    fun prepare(request: JsonObject): JsonObject {
        val encoded = request.getAsJsonObject("state")
        val state = gson.fromJson(encoded, ProgressCaptureState::class.java)
        val before = state.replaySnapshot()
        check(!before.hasOpenBucket && before.degradedSince == null && before.disabledSince == null)
        check(before.suspendedSkills.isEmpty())
        val experience = request.getAsJsonArray("experience").map { it.asDouble }.toDoubleArray()
        require(experience.size == 25 && experience.all { it.isFinite() && it in 0.0..200000000.0 })
        require(experience.indices.all { floor(experience[it]).toLong() <= before.currentExperience[it].toLong() })
        val now = request["now"].asLong
        require(now > before.observedAt)
        state.checkpoint(experience, before.currentMode, now, true)
        val staged = state.replaySnapshot()
        val corrections = staged.batches.filter { it.sequence >= before.nextSequence }
        check(corrections.isNotEmpty() && corrections.all { it.payload.kind == "correction" &&
            it.payload.changes.all { change -> change.gained == "0" } })
        val last = corrections.last()
        state.acknowledge(ProgressAcknowledgement(before.streamId, last.sequence, last.hash))
        val output = gson.toJsonTree(state).asJsonObject
        // A privileged offline reconciliation clears only the suspensions it just created, after proof of projection.
        output.add("suspended", encoded["suspended"].deepCopy())
        val verified = gson.fromJson(output, ProgressCaptureState::class.java).replaySnapshot()
        check(verified.batches.isEmpty() && verified.suspendedSkills.isEmpty())
        check(verified.currentExperience == experience.map { floor(it).toLong().toString() })
        return JsonObject().apply {
            add("state", output)
            add("corrections", gson.toJsonTree(corrections))
            add("snapshot", gson.toJsonTree(verified))
        }
    }
    @JvmStatic fun main(args: Array<String>) {
        if (args.singleOrNull() == "--selftest") {
            val xp = DoubleArray(25) { 100.5 }
            val state = ProgressCaptureState.begin(xp, "regular", 1000, "main")
            state.observe(15, xp[15], 50100.5, "regular", true, "accepted-reward", 2000)
            xp[15] = 50100.5
            state.checkpoint(xp, "regular", 2001, true)
            xp[15] = 100.5
            val input = JsonObject().apply { add("state", gson.toJsonTree(state)); add("experience", gson.toJsonTree(xp)); addProperty("now", 3000) }
            val plan = prepare(input)
            val restored = gson.fromJson(plan["state"], ProgressCaptureState::class.java)
            check(plan.getAsJsonArray("corrections").size() == 1)
            restored.observe(15, 100.5, 125.5, "regular", true, "accepted-reward", 4000)
            xp[15] = 125.5; restored.checkpoint(xp, "regular", 4001, true)
            val snapshot = restored.replaySnapshot()
            check(snapshot.batches.single().payload.changes.single().gained == "25")
            check(snapshot.suspendedSkills.isEmpty())
            println("PASS: zero-gain correction receipts, fractional XP preserved, old outbox acknowledged, future legitimate XP captured")
        } else println(gson.toJson(prepare(gson.fromJson(System.`in`.bufferedReader().readText(), JsonObject::class.java))))
    }
}
