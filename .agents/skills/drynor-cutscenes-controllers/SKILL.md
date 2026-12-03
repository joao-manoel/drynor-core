---
name: drynor-cutscenes-controllers
description: Create and debug Drynor revision 727 cutscenes and persistent gameplay controllers, including camera tours, onboarding, relog recovery and cleanup.
---

# Cutscenes and controllers

Work in the original `drynor-world-server` checkout. Read its AGENTS.md and `drynor-code-standards` before changes. New gameplay belongs in Kotlin under `org.drynor.world`; player-facing text is English.

## Discover the actual lifecycle

- `src/main/java/com/rs/game/model/entity/player/Controller.java` defines controller hooks. `managers/ControllerManager.java` owns start/login/logout/removal. `login()` and `logout()` return **true to remove**, false to retain. Inspect `forceStop`, `removeControllerWithoutCheck` and `onRemove` before relying on cleanup.
- `src/main/java/com/rs/engine/cutscenekt/Cutscene.kt` and `CutscenePresenter.kt` provide the current Kotlin DSL. `Player.processEntity` ticks the presenter. `player.cutscene { ... }` is entity-owned; its suspending `wait` uses game ticks, not thread sleeps. `dialogue { ... }; waitForDialogue()` waits for the chatbox to close, including cancellation. Put rewards behind explicit controller progression and durable guards, never behind dialogue visibility alone.
- `src/main/kotlin/org/drynor/world/content/onboarding/DrynorOnboarding.kt` demonstrates a native controller, sequential camera chapters, dialogue DSL, transient scene handles, persistent progress and reward-save gating. Existing Java cutscene examples use a different engine; do not mix the two lifecycles accidentally.

## Persistence and registration

Persist small progress fields; mark scene handles, busy flags, callbacks and timers `@Transient`. Rebuild transient state on login and restore a safe loaded tile before replaying an interrupted chapter. Never serialize coroutine continuations or captured player closures.

Both historical controller discovery and startup method discovery scan only `com.rs`. Native `org.drynor` controllers must call `ControllerTypeRegistry.registerAdditional(MyController::class.java)` from a compiled top-level `@ServerStartupEvent` bridge **in a `com.rs` package**. See `src/main/java/com/rs/game/content/onboarding/OnboardingStartup.kt`; the controller and gameplay stay native. `ControllerAdapter` writes a type/properties envelope. Verify a real adapter round trip and hook discovery; an unregistered native type can serialize but fail to load.

## Camera and UI choreography

Use `fadeInAndWait()` to cover a shot change, then `camPos`, `camLook` and `fadeOutAndWait()` to reveal it. `lowerAspectRatio()` and `hideMinimap()` provide framing. Keep world coordinates inside the player's loaded scene; remote views require a loaded/instanced scene and explicit return coordinates. Camera height and movement parameters must be verified in the 727 client; a successful build cannot establish visual quality.

`dynamicRegion` is asynchronous and supports instance-local coordinates through `getX/getY`. Check its completion and cleanup before adding new dynamic scene logic. Prefer camera-only scenes around existing world content when no private actors are needed. NPCs created by the cutscene are tracked and removed by `stop()` unless explicitly persistent; do not spawn shared tutorial actors as global world NPCs.

The Kotlin presenter `stop()` only drops its current reference. Call the active `Cutscene.stop()` first to restore camera, minimap, aspect ratio, player lock, temporary flags and tracked objects. Then clear the presenter. Handle normal completion, logout, force-close and controller removal. Verify the actual packet dispatcher before adding buttons: ordinary interface buttons are rejected while the player is locked; dialogue continuations have their own path.

Use existing interfaces when their behavior suits the story. New cache interfaces/CS2 require `drynor-cs2-engineer` and the current Git-based cache policy; do not repack source merely to show a tutorial.

The initial native appearance wizard can reuse makeover900, hair309 and clothes729. `OnboardingAppearance.kt` intercepts confirmations before legacy `PlayerLook` handlers to advance without shop dialogues/close callbacks. Persist the stage and rebuild its interface immediately on login. Required setup prevents `Player.closeInterfaces()` from closing the current step; internal confirmations remove the interface directly. ADM appearance previews retain an appearance snapshot and restore it on completion, cancellation or logout. Native Conquest1015 has var hooks that overwrite repurposed button text; dedicated mode UI3079 removes those hooks instead of repeatedly fighting client scripts with text packets.

## Rewards and checks

Run database I/O through the bounded persistence runtime, return through the **tick queue** (`WorldTasks.delay(0, ...)`) before touching players, and ignore callbacks for finished/replaced controllers. Do not submit completions to `AsyncTaskExecutor.getWorldThreadExecutor().execute`: its single worker is occupied permanently by `WorldThread.run()`; queued completions never execute and leave players locked. Keep the player from spending or transferring rewards until the reward snapshot is successfully saved. Persist per-item delivery progress if a grant can fail partway. A durable unique claim must arbitrate simultaneous premium starter grants across processes; in-memory IP lists do not survive restart.

The 727 client uses **512 absolute units per tile**. Camera heights around 650..1700 are only about 1..3 tiles, often inside buildings. Derive heights and sightlines from `Camera.moveCamera` and `MapRegion.handleRoofDisplay` in the client. Selective roof removal for locked cameras checks the camera tile and height below 3200; an indoor banker shot needs a clear interior camera tile. For a continuous tour, retain one cutscene/presenter across chapters and interpolate camera position/look. Repeated `stop()` resets cause visible player-camera flashes. `DrynorTour.kt` demonstrates a continuous tour and a separate ADM preview controller with no account-mode or reward path. Preview commands use world coordinates and expose the current shot for calibration.

Test controller round trips, replay/relog, duplicate claims, concurrent accounts, missing identity, failed delivery and failed persistence. Use uniquely named disposable Mongo databases for integration tests. Run one Gradle build at a time with JDK 26. Then validate in the client: both account modes, interrupted scenes, camera framing, fixed/resizable UI, final player control and exactly-once rewards. Report automated and client evidence separately.
