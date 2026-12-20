package com.cuscus.ffmpeggui

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.cuscus.ffmpeggui.core.model.Transition
import com.cuscus.ffmpeggui.core.model.TransitionKind
import com.cuscus.ffmpeggui.core.preview.PreviewTimeline
import com.cuscus.ffmpeggui.preview.ClipLevels
import com.cuscus.ffmpeggui.preview.EditorPreviewPlayer
import com.cuscus.ffmpeggui.preview.PreviewClip
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * MEASURES the gap at the join between two clips in the live preview. It does not judge it.
 *
 * The owner reports a visible and audible gap at the join of two clips. The bar for "smooth" is
 * agreed elsewhere (66 ms of picture gap at most, zero audio underruns, one dropped frame at most,
 * over five runs) and is deliberately NOT in this file: no number here is judged against that bar.
 * The test does assert, but only on measurement faults: a run fails only when the measurement broke,
 * that is when:
 *
 *  - the run never played through the whole window (so nothing was measured there), or
 *  - not one frame was presented inside the window (so the harness, not the join, is what we would
 *    be reading), or
 *  - the join time this test predicts disagrees with the player's own PreviewSnapshot (see below), or
 *  - the incoming player's volume was not zero before the overlap opened (so the layer meant to be
 *    hidden would not be hidden), or
 *  - anything threw.
 *
 * The incoming player's position offset during the fade is reported as JOIN-GAP-POS (a log line)
 * and never fails a run: a real late start is a finding, not a broken harness.
 *
 * HOW THE JOIN TIME IS KNOWN RATHER THAN GUESSED
 * EditorPreviewPlayer keeps its timeline private ("private var timeline = PreviewTimeline(emptyList())",
 * EditorPreviewPlayer.kt:427), so the test rebuilds the same PreviewTimeline from the public
 * constructors, with the exact construction the player itself uses at EditorPreviewPlayer.kt:1283-1289:
 *
 *     private fun rebuildTimeline() {
 *         val timings = lengths.mapIndexed { index, length ->
 *             val clipLevels = levels.getOrNull(index) ?: ClipLevels()
 *             SegmentTiming(length, clipLevels.speed, clipLevels.reversed, clipLevels.curve, clipLevels.keepPitch, clipLevels.transition)
 *         }
 *         timeline = PreviewTimeline(timings, speed, reversed, keepPitch)
 *         ...
 *     }
 *
 * With no transition, the join is where the second clip starts in the output:
 * PreviewTimeline.cutOutputMs(0) (PreviewTimeline.kt:289).
 * With a transition on the first clip, the first overlap milliseconds are drawn from
 * incomingPlayer (EditorPreviewPlayer.kt:921-926: "Keeps [incomingPlayer] on the clip coming in at
 * [outputMs] ([transition], null outside one)"), so the join is where the overlap opens:
 * PreviewTimeline.transitionOutputRange(0).first (PreviewTimeline.kt:274), the same call the player
 * itself makes before it loads the clip coming in (EditorPreviewPlayer.kt:950).
 * At runtime the test cross-checks that prediction against PreviewSnapshot.transition
 * (EditorPreviewPlayer.kt:118): case B must show a transition over the predicted span and case A
 * must show none. A mismatch fails the run as a harness fault, because then the window would be a guess.
 *
 * WHAT THE NUMBERS MEAN
 * A frame counts as presented when ExoPlayer calls the video frame metadata listener for it, which is
 * the moment just before the frame is handed to the surface (the same hook ExportSmokeTest.kt:175
 * uses to count frames). Each frame's arrival time is System.nanoTime() at that callback, on the same
 * clock as the 16 ms drive loop, and is placed on the output clock by interpolating between the
 * (nanoTime, PreviewSnapshot.outputMs) samples the loop records. Warm-up, seeks and buffering all
 * show up as they are; nothing is filtered out.
 *
 * THE WINDOW (stated, not assumed): from 250 ms before the join to 250 ms after it, in output time.
 * For case B the whole transition's own span (transitionOutputRange) is reported alongside, because
 * a 500 ms fade is wider than the window: the window sees its first half and the span sees all of it.
 *
 * TWO SURFACES
 * Case B shows the clip coming in on a second player (incomingPlayer), so a second SurfaceView is
 * bound to it: without one, ExoPlayer has nowhere to render that picture and its frames would be
 * invisible to this measurement. The frames of both players are merged on the nanoTime clock before
 * the gaps are taken, so a gap means neither player presented a frame. If the second surface never
 * comes up, the run still measures the main player and says so in its line (incomingSurface=false).
 *
 * Read-only with respect to the repository: this is a test file, it changes nothing and runs nothing.
 */
class JoinGapRuntimeTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val testAssets get() = instrumentation.context.assets

    /** One presented frame: when it reached the surface, and its own presentation time. */
    private class FrameRecord(val wallNs: Long, val presentationUs: Long, val incoming: Boolean)

    /** One sample of the drive loop: the output clock and the decoder counters at that instant. */
    private class TickRecord(
        val wallNs: Long,
        val outputMs: Long,
        val itemIndex: Int,
        val dropped: Int,
        val rendered: Int,
        val incomingDropped: Int,
        val transition: TransitionKind?,
        val segment: Int,
        val incomingLoaded: Int,
        val incomingVolume: Float,
        val incomingPosition: Long,
        val incomingPlayWhenReady: Boolean,
        val incomingStepped: Boolean,
        val incomingIsPlaying: Boolean,
        val incomingSuppression: Int,
        val incomingBufferedMs: Long,
        val incomingBufferedPositionMs: Long,
        val incomingSpeed: Float,
        val mainSkipped: Int,
        val incomingRendered: Int,
        val incomingSkipped: Int,
        val mainPlaybackState: Int,
        val incomingPlaybackState: Int,
        val mainPosition: Long,
        val mainBufferedMs: Long,
        val mainBufferedPositionMs: Long,
    )

    /** One audio underrun, as AnalyticsListener reports it. */
    private class FeedGap(val wallNs: Long, val elapsedSinceLastFeedMs: Long)

    /** One item/discontinuity event from the player's own listener. */
    private class ItemEvent(val wallNs: Long, val index: Int, val reason: Int, val discontinuity: Boolean)

    /** One dropped-frames report from AnalyticsListener, kept to cross-check the decoder counters. */
    private class DroppedEvent(val wallNs: Long, val dropped: Int, val elapsedMs: Long)

    /** One position discontinuity on the incoming player, with both positions and the reason code. */
    private class IncomingSeekEvent(val wallNs: Long, val oldPositionMs: Long, val newPositionMs: Long, val reason: Int)

    /** One video decoder initialisation reported by AnalyticsListener on the main player. */
    private class DecoderInit(val wallNs: Long, val decoderName: String, val durationMs: Long)

    /** One timestamped mark for the round-50 switch report (a player callback, a surface call). */
    private class Mark(val wallNs: Long, val label: String)

    /** One row of the round-50 switch report: when it happened and what it was. */
    private class Stage(val wallNs: Long, val label: String)

    /** The widest gap a window saw, and the two frames it fell between (null when the window had none). */
    private class Gap(val ms: Double, val from: FrameRecord?, val to: FrameRecord?)

    /** The two clips of one case, and where their join falls in output time. */
    private class Plan(
        val clips: List<PreviewClip>,
        val levels: List<ClipLevels>,
        val joinMs: Long,
        val spanFrom: Long,
        val spanTo: Long,
        val timeline: PreviewTimeline,
    )

    @Test
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun measuresTheJoinGapOfTwoClipsWithoutAPassBar() {
        // Same asset and same asset-to-URI approach as ExportSmokeTest.kt:128-130:
        //     val first = File(context.cacheDir, "ci-preview-bench.mp4")
        //     testAssets.open("ci-test-video.mp4").use { src -> first.outputStream().use { src.copyTo(it) } }
        //     val url = android.net.Uri.fromFile(first)
        val source = File(context.cacheDir, "ci-join-gap.mp4")
        testAssets.open("ci-test-video.mp4").use { src -> source.outputStream().use { src.copyTo(it) } }
        val url: Uri = Uri.fromFile(source)

        // Copied from ExportSmokeTest.kt:131-134: the main handler, the surface latch and the holder.
        val main = Handler(Looper.getMainLooper())
        val ready = CountDownLatch(1)
        val incomingReady = CountDownLatch(1)
        val surfaceRef = AtomicReference<Surface?>()
        val incomingRef = AtomicReference<Surface?>()
        ActivityScenario.launch(ComponentActivity::class.java).use { activity ->
            activity.onActivity { host ->
                val view = SurfaceView(host)
                val incomingView = SurfaceView(host)
                // The same three overrides as ExportSmokeTest.kt:137-144, once per view.
                view.holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        surfaceRef.set(holder.surface)
                        ready.countDown()
                    }
                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
                    override fun surfaceDestroyed(holder: SurfaceHolder) { surfaceRef.compareAndSet(holder.surface, null) }
                })
                incomingView.holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        incomingRef.set(holder.surface)
                        incomingReady.countDown()
                    }
                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
                    override fun surfaceDestroyed(holder: SurfaceHolder) { incomingRef.compareAndSet(holder.surface, null) }
                })
                // ExportSmokeTest.kt:145 is `host.setContentView(view)`. A second surface is needed
                // here, so the first stays full screen inside a FrameLayout and the second sits on
                // top of it, small: what each one shows does not matter, only that both are live.
                val box = FrameLayout(host)
                box.addView(
                    view,
                    FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
                )
                box.addView(incomingView, FrameLayout.LayoutParams(320, 180))
                host.setContentView(box)
            }
            assertTrue("preview surface never created", ready.await(10, TimeUnit.SECONDS))
            val incoming = incomingReady.await(5, TimeUnit.SECONDS)
            val mainSurface = checkNotNull(surfaceRef.get()) { "preview surface went away before the runs started" }
            Log.i(
                TAG,
                "JOIN-GAP-HARNESS surfaces main=true incoming=$incoming " +
                    "clips=$CLIP_COUNT sourceMs=$SOURCE_MS fadeMs=$FADE_MS runs=$RUNS tickMs=$TICK_MS",
            )

            // Two cases, five runs each, as asked: A no trim and no transition, B the same two
            // clips with a transition on the first one.
            for (withTransition in listOf(false, true)) {
                val case = if (withTransition) "B" else "A"
                val casePlan = plan(url, withTransition)
                val caseLengths = casePlan.clips.map { it.expectedLengthMs }
                val caseFade = casePlan.levels.first().transition
                Log.i(
                    TAG,
                    "JOIN-GAP-HARNESS case=$case joinMs=${casePlan.joinMs} span=${casePlan.spanFrom}..${casePlan.spanTo} " +
                        "clipLengths=$caseLengths transition=$caseFade",
                )
                repeat(RUNS) { index ->
                    runOnce(
                        case = case,
                        run = index + 1,
                        surface = mainSurface,
                        incomingSurface = incomingRef.get(),
                        incomingSurfaceUp = incoming,
                        plan = casePlan,
                    )
                }
            }
        }
    }

    /**
     * The two clips of one case and the output time their join falls at.
     *
     * The clips are the map form and the levels the List form ExportSmokeTest.kt:222-227 uses:
     *     val duration = if (oneSecond) count * 1000L else 8000L
     *     val spans = (0 until count).map { i ->
     *         com.cuscus.ffmpeggui.preview.PreviewClip(url, i * duration / count, (i + 1) * duration / count, 8000L)
     *     }
     *     ...
     *     val levels = List(count) { com.cuscus.ffmpeggui.preview.ClipLevels() }
     * Two clips out of the same file: 0..4000 ms and 4000..8000 ms of the 8 s asset.
     */
    private fun plan(url: Uri, withTransition: Boolean): Plan {
        val spans = (0 until CLIP_COUNT).map { i ->
            PreviewClip(url, i * SOURCE_MS / CLIP_COUNT, (i + 1) * SOURCE_MS / CLIP_COUNT, SOURCE_MS)
        }
        // How ClipLevels carries a transition: its own field, "How the clip gives way to the next
        // one (they overlap for its length)" (EditorPreviewPlayer.kt:80-81). A Transition is
        // Transition(kind, durationMs, ...) (core/model/Transition.kt:266-279) and
        // TransitionKind.FADE is a real kind (Transition.kt:18); 500 ms is Transition.DEFAULT_MS
        // (Transition.kt:287) and survives Transition.effectiveMs for two 4000 ms clips
        // (Transition.kt:304: never more than half of either clip).
        val levels = List(CLIP_COUNT) { i ->
            ClipLevels(transition = if (withTransition && i == 0) Transition(TransitionKind.FADE, FADE_MS) else null)
        }
        val timings = spans.mapIndexed { index, clip ->
            val level = levels[index]
            PreviewTimeline.SegmentTiming(clip.expectedLengthMs, level.speed, level.reversed, level.curve, level.keepPitch, level.transition)
        }
        val timeline = PreviewTimeline(timings, 1f, false, true)
        val range = timeline.transitionOutputRange(0)
        return if (withTransition) {
            Plan(spans, levels, range.first, range.first, range.last, timeline)
        } else {
            val cut = timeline.cutOutputMs(0) ?: throw AssertionError("the two clips never meet on the timeline")
            Plan(spans, levels, cut, cut, cut, timeline)
        }
    }

    /** One run: a fresh preview, the sequence, the 16 ms drive loop, then the numbers, logged once. */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun runOnce(
        case: String,
        run: Int,
        surface: Surface,
        incomingSurface: Surface?,
        incomingSurfaceUp: Boolean,
        plan: Plan,
    ) {
        val main = Handler(Looper.getMainLooper())
        val finished = CountDownLatch(1)
        val closing = AtomicBoolean(false)
        val failure = AtomicReference<Throwable?>()
        val playerError = AtomicReference<String?>()
        val seeks = AtomicInteger()
        val frames = ConcurrentLinkedQueue<FrameRecord>()
        val ticks = ConcurrentLinkedQueue<TickRecord>()
        val feedGaps = ConcurrentLinkedQueue<FeedGap>()
        val incomingFeedGaps = ConcurrentLinkedQueue<FeedGap>()
        val events = ConcurrentLinkedQueue<ItemEvent>()
        val droppedEvents = ConcurrentLinkedQueue<DroppedEvent>()
        val incomingSeekEvents = ConcurrentLinkedQueue<IncomingSeekEvent>()
        val decoderInits = ConcurrentLinkedQueue<DecoderInit>()
        val incomingError = AtomicReference<String?>()
        val preRollDecision = AtomicReference<EditorPreviewPlayer.PreRollDecision?>(null)
        val marks = ConcurrentLinkedQueue<Mark>()
        val incomingState = AtomicInteger(Player.STATE_IDLE)
        val incomingPlayWhenReadyFirstNs = AtomicReference<Long?>()
        val windowFrom = plan.joinMs - LEAD_MS
        val windowTo = plan.joinMs + TRAIL_MS
        val stopMs = windowTo + STOP_MARGIN_MS
        val hasOverlap = plan.spanTo > plan.spanFrom
        val overlapFirst = plan.spanFrom
        val overlapLast = plan.spanTo
        val overlapStartPoint = if (hasOverlap) {
            plan.timeline.transitionAt((overlapFirst + 1).coerceAtMost(overlapLast))
        } else {
            null
        }
        val wantedIncoming = overlapStartPoint?.incoming ?: plan.clips.lastIndex
        val startOffset = overlapStartPoint?.incomingOffsetMs ?: 0L
        val rateAtOverlap = plan.timeline.rateAt(
            plan.timeline.mediaMs(PreviewTimeline.MediaPoint(wantedIncoming, startOffset)),
        )
        val linearIncoming = !plan.timeline.curved(wantedIncoming)

        main.post {
            // Everything inside the try, the player's own construction too: a throw on the way in
            // must be reported as a failed run, not lost with the Runnable (ExportSmokeTest.kt:369-372).
            try {
                // ExportSmokeTest.kt:161-166, with the default prewarm:
                //     val preview = com.cuscus.ffmpeggui.preview.EditorPreviewPlayer(context, prewarmVideo = prewarm)
                //     val attached = checkNotNull(surfaceRef.get())
                //     preview.videoPlayer.setVideoSurface(attached)
                val preview = EditorPreviewPlayer(context)
                preview.videoPlayer.setVideoSurface(surface)
                marks.add(Mark(System.nanoTime(), "surface.mainSet"))
                incomingSurface?.let { preview.incomingPlayer.setVideoSurface(it) }
                if (incomingSurface != null) marks.add(Mark(System.nanoTime(), "surface.incomingSet"))

                // The frame hooks: the same shape as ExportSmokeTest.kt:175-177, keeping
                // presentationTimeUs and the arrival time, and on the incoming player too.
                preview.videoPlayer.setVideoFrameMetadataListener { presentationTimeUs, _, _, _ ->
                    frames.add(FrameRecord(System.nanoTime(), presentationTimeUs, false))
                }
                preview.incomingPlayer.setVideoFrameMetadataListener { presentationTimeUs, _, _, _ ->
                    frames.add(FrameRecord(System.nanoTime(), presentationTimeUs, true))
                }

                // Audio underruns and dropped frames: the two overrides ExportSmokeTest.kt:208-211
                // and Media3Sink.kt:113 use, unchanged in signature.
                preview.videoPlayer.addAnalyticsListener(object : AnalyticsListener {
                    override fun onAudioUnderrun(
                        eventTime: AnalyticsListener.EventTime,
                        bufferSize: Int,
                        bufferSizeMs: Long,
                        elapsedSinceLastFeedMs: Long,
                    ) {
                        marks.add(Mark(System.nanoTime(), "main.audioUnderrun"))
                        feedGaps.add(FeedGap(System.nanoTime(), elapsedSinceLastFeedMs))
                    }

                    override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, dropped: Int, elapsedMs: Long) {
                        marks.add(Mark(System.nanoTime(), "main.dropped(n=$dropped)"))
                        droppedEvents.add(DroppedEvent(System.nanoTime(), dropped, elapsedMs))
                    }

                    override fun onVideoDecoderInitialized(
                        eventTime: AnalyticsListener.EventTime,
                        decoderName: String,
                        initializedTimestampMs: Long,
                        initializationDurationMs: Long,
                    ) {
                        marks.add(Mark(System.nanoTime(), "main.decoderInit(durMs=$initializationDurationMs)"))
                        decoderInits.add(DecoderInit(System.nanoTime(), decoderName, initializationDurationMs))
                    }

                    override fun onVideoDecoderReleased(eventTime: AnalyticsListener.EventTime, decoderName: String) {
                        marks.add(Mark(System.nanoTime(), "main.decoderReleased"))
                    }

                    override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
                        marks.add(Mark(System.nanoTime(), "main.firstFrameRendered"))
                    }

                    override fun onAudioPositionAdvancing(eventTime: AnalyticsListener.EventTime, playoutStartSystemTimeMs: Long) {
                        marks.add(Mark(System.nanoTime(), "main.audioPlaybackStarted"))
                    }
                })
                preview.incomingPlayer.addAnalyticsListener(object : AnalyticsListener {
                    override fun onAudioUnderrun(
                        eventTime: AnalyticsListener.EventTime,
                        bufferSize: Int,
                        bufferSizeMs: Long,
                        elapsedSinceLastFeedMs: Long,
                    ) {
                        marks.add(Mark(System.nanoTime(), "incoming.audioUnderrun"))
                        incomingFeedGaps.add(FeedGap(System.nanoTime(), elapsedSinceLastFeedMs))
                    }

                    override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
                        marks.add(Mark(System.nanoTime(), "incoming.firstFrameRendered"))
                    }

                    override fun onVideoDecoderReleased(eventTime: AnalyticsListener.EventTime, decoderName: String) {
                        marks.add(Mark(System.nanoTime(), "incoming.decoderReleased"))
                    }
                })

                // The player's own view of the joins: ExportSmokeTest.kt:193-200 for
                // onPositionDiscontinuity, plus onMediaItemTransition to see the item index move.
                preview.videoPlayer.addListener(object : Player.Listener {
                    override fun onPositionDiscontinuity(
                        oldPosition: Player.PositionInfo,
                        newPosition: Player.PositionInfo,
                        reason: Int,
                    ) {
                        events.add(ItemEvent(System.nanoTime(), newPosition.mediaItemIndex, reason, true))
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        marks.add(Mark(System.nanoTime(), "main.itemTransition(idx=${preview.videoPlayer.currentMediaItemIndex},reason=" + discontinuityReasonName(reason) + ")"))
                        events.add(ItemEvent(System.nanoTime(), preview.videoPlayer.currentMediaItemIndex, reason, false))
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        marks.add(Mark(System.nanoTime(), "main.state(" + stateName(playbackState) + ")"))
                    }

                    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                        marks.add(Mark(System.nanoTime(), "main.playWhenReady($playWhenReady)"))
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        playerError.set(error.errorCodeName)
                    }
                })

                // The incoming player's own view: its last state, its error even when null, and
                // every position discontinuity, how old and new positions and the reason code.
                preview.incomingPlayer.addListener(object : Player.Listener {
                    override fun onPositionDiscontinuity(
                        oldPosition: Player.PositionInfo,
                        newPosition: Player.PositionInfo,
                        reason: Int,
                    ) {
                        incomingSeekEvents.add(
                            IncomingSeekEvent(System.nanoTime(), oldPosition.positionMs, newPosition.positionMs, reason),
                        )
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        incomingError.set(error.javaClass.simpleName + ": " + error.message)
                    }

                    override fun onEvents(player: Player, playerEvents: Player.Events) {
                        incomingState.set(player.playbackState)
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        marks.add(Mark(System.nanoTime(), "incoming.state(" + stateName(playbackState) + ")"))
                    }

                    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                        marks.add(Mark(System.nanoTime(), "incoming.playWhenReady($playWhenReady)"))
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        marks.add(Mark(System.nanoTime(), "incoming.itemTransition(idx=${preview.incomingPlayer.currentMediaItemIndex})"))
                    }
                })

                // EditorPreviewPlayer.kt:1328-1330 is the only place this hook fires, so every
                // count it takes is a seek: "onPreviewCommand?.invoke("seekTo", "mediaMs=$mediaMs")".
                preview.onPreviewCommand = { kind, _ -> if (kind == "seekTo") seeks.incrementAndGet() }

                preview.setSequence(plan.clips, plan.levels)

                var startedNs = 0L
                val createdNs = System.nanoTime()

                fun finish() {
                    if (!closing.compareAndSet(false, true)) return
                    preview.lastPreRoll?.let { decision ->
                        if (preRollDecision.get() == null) preRollDecision.set(decision)
                    }
                    try {
                        incomingState.set(preview.incomingPlayer.playbackState)
                    } catch (ignored: Throwable) {
                        // The player may already be gone; the last state seen by its listener stays.
                    }
                    try {
                        preview.videoPlayer.clearVideoSurface()
                        marks.add(Mark(System.nanoTime(), "surface.mainCleared"))
                    } catch (ignored: Throwable) {
                        // The player may already be gone; the numbers are what matter.
                    }
                    try {
                        preview.incomingPlayer.clearVideoSurface()
                        marks.add(Mark(System.nanoTime(), "surface.incomingCleared"))
                    } catch (ignored: Throwable) {
                        // As above.
                    }
                    preview.onPreviewCommand = null
                    preview.release()
                    finished.countDown()
                }

                // The drive loop of ExportSmokeTest.kt:254-313, cut to what a measurement needs:
                // wait for STATE_READY, then play, tick, sample, and re-post itself every 16 ms.
                val probe = object : Runnable {
                    override fun run() {
                        try {
                            val now = System.nanoTime()
                            if (startedNs == 0L && preview.videoPlayer.playbackState == Player.STATE_READY) {
                                startedNs = now
                                preview.play()
                            }
                            val snapshot = preview.tick()
                            val afterTickNs = System.nanoTime()
                            val wantedClip = plan.clips.getOrNull(wantedIncoming)
                            val incomingOffsetNow = if (snapshot.incomingLoaded == wantedIncoming && wantedClip != null) {
                                (snapshot.incomingFileMs - wantedClip.startMs).coerceAtLeast(0L)
                            } else {
                                0L
                            }
                            val incomingRateNow = plan.timeline.rateAt(
                                plan.timeline.mediaMs(PreviewTimeline.MediaPoint(wantedIncoming, incomingOffsetNow)),
                            )
                            val incomingSteppedNow = !preview.videoPlayer.playWhenReady ||
                                incomingRateNow < 0.1f || incomingRateNow > 6f ||
                                plan.timeline.playsBackwards(wantedIncoming) ||
                                wantedClip?.isStill == true
                            if (hasOverlap && preview.incomingPlayer.playWhenReady) {
                                incomingPlayWhenReadyFirstNs.compareAndSet(null, afterTickNs)
                            }
                            ticks.add(
                                TickRecord(
                                    wallNs = now,
                                    outputMs = snapshot.outputMs,
                                    itemIndex = preview.videoPlayer.currentMediaItemIndex,
                                    dropped = preview.videoPlayer.videoDecoderCounters?.droppedBufferCount ?: 0,
                                    rendered = preview.videoPlayer.videoDecoderCounters?.renderedOutputBufferCount ?: 0,
                                    mainSkipped = preview.videoPlayer.videoDecoderCounters?.skippedOutputBufferCount ?: 0,
                                    incomingRendered = preview.incomingPlayer.videoDecoderCounters?.renderedOutputBufferCount ?: 0,
                                    incomingSkipped = preview.incomingPlayer.videoDecoderCounters?.skippedOutputBufferCount ?: 0,
                                    incomingDropped = preview.incomingPlayer.videoDecoderCounters?.droppedBufferCount ?: 0,
                                    mainPlaybackState = preview.videoPlayer.playbackState,
                                    incomingPlaybackState = preview.incomingPlayer.playbackState,
                                    mainPosition = preview.videoPlayer.currentPosition,
                                    mainBufferedMs = preview.videoPlayer.totalBufferedDuration,
                                    mainBufferedPositionMs = preview.videoPlayer.bufferedPosition,
                                    transition = snapshot.transition,
                                    segment = snapshot.segment,
                                    incomingLoaded = snapshot.incomingLoaded,
                                    incomingVolume = preview.incomingPlayer.volume,
                                    incomingPosition = preview.incomingPlayer.currentPosition,
                                    incomingPlayWhenReady = preview.incomingPlayer.playWhenReady,
                                    incomingStepped = incomingSteppedNow,
                                    incomingIsPlaying = preview.incomingPlayer.isPlaying,
                                    incomingSuppression = preview.incomingPlayer.playbackSuppressionReason,
                                    incomingBufferedMs = preview.incomingPlayer.totalBufferedDuration,
                                    incomingBufferedPositionMs = preview.incomingPlayer.bufferedPosition,
                                    incomingSpeed = preview.incomingPlayer.playbackParameters.speed,
                                ),
                            )
                            // Mia round 34 condition 3: keep the decision that has the unpause set;
                            // releaseIncoming clears lastPreRoll at the end of the run.
                            preview.lastPreRoll?.let { decision ->
                                val kept = preRollDecision.get()
                                if (kept == null || decision.unpauseOutputMs >= 0L && kept.unpauseOutputMs < 0L) {
                                    preRollDecision.set(decision)
                                }
                            }
                            val playedThrough = startedNs != 0L && snapshot.outputMs >= stopMs
                            if (playedThrough || playerError.get() != null || now - createdNs > HARD_LIMIT_NS) {
                                finish()
                            } else {
                                main.postDelayed(this, TICK_MS)
                            }
                        } catch (thrown: Throwable) {
                            failure.set(thrown)
                            finish()
                        }
                    }
                }
                main.post(probe)
            } catch (thrown: Throwable) {
                failure.set(thrown)
                if (closing.compareAndSet(false, true)) finished.countDown()
            }
        }

        assertTrue("case $case run $run never finished", finished.await(45, TimeUnit.SECONDS))

        val tickList = ticks.toList().sortedBy { it.wallNs }
        val frameList = frames.toList().sortedBy { it.wallNs }
        val underruns = feedGaps.toList()
        val incomingUnderruns = incomingFeedGaps.toList()
        val eventList = events.toList()
        val droppedList = droppedEvents.toList()
        val incomingSeekList = incomingSeekEvents.toList().sortedBy { it.wallNs }
        val decoderInitList = decoderInits.toList().sortedBy { it.wallNs }
        val incomingErrorText = incomingError.get() ?: "null"
        val preRoll = preRollDecision.get()
        val preRollShiftMs = preRoll?.shiftMs ?: 0L
        val pEffUsedMsText = preRoll?.pEffUsedMs?.toString() ?: "0"
        val preRollUnpauseOutputText = preRoll?.unpauseOutputMs?.takeIf { it >= 0L }?.toString() ?: "none"
        val preRollUnpauseRelText = preRoll?.unpauseOutputMs?.takeIf { it >= 0L }?.minus(plan.spanFrom)?.toString() ?: "none"

        // Incoming player readiness over the whole run, relative to the overlap opening (negative
        // when it became ready before the overlap), and its last state seen inside the overlap
        // (distinct from the end-of-run incomingState above).
        val overlapTicks = if (hasOverlap) tickList.filter { it.outputMs in plan.spanFrom..plan.spanTo } else emptyList()
        val incomingReadyTick = tickList.firstOrNull { it.incomingPlaybackState == Player.STATE_READY }
        val incomingReadyRelMsText = if (hasOverlap) {
            incomingReadyTick?.let { (it.outputMs - plan.spanFrom).toString() } ?: "NONE"
        } else {
            "NONE"
        }
        val incomingStateInOverlapText = overlapTicks.lastOrNull()?.let { stateName(it.incomingPlaybackState) } ?: "none"

        // Main player state on the ticks either side of the join (last before, first at or after),
        // and its position at the tick nearest the join.
        val mainTickBeforeJoin = tickList.lastOrNull { it.outputMs < plan.joinMs }
        val mainTickAfterJoin = tickList.firstOrNull { it.outputMs >= plan.joinMs }
        val mainStateBeforeText = mainTickBeforeJoin?.let { stateName(it.mainPlaybackState) } ?: "none"
        val mainStateAfterText = mainTickAfterJoin?.let { stateName(it.mainPlaybackState) } ?: "none"
        val mainTickNearestJoin = tickList.minByOrNull { kotlin.math.abs(it.outputMs - plan.joinMs) }
        val mainPosAtJoinMsText = mainTickNearestJoin?.mainPosition?.toString() ?: "none"

        // A frame's output time, interpolated between the drive loop's own samples.
        fun outputAt(wallNs: Long): Long? {
            if (tickList.size < 2) return null
            if (wallNs < tickList.first().wallNs || wallNs > tickList.last().wallNs) return null
            var low = 0
            var high = tickList.size - 1
            while (low < high) {
                val mid = (low + high) / 2
                if (tickList[mid].wallNs < wallNs) low = mid + 1 else high = mid
            }
            val after = tickList[low]
            val before = tickList[(low - 1).coerceAtLeast(0)]
            if (after.wallNs == before.wallNs) return after.outputMs
            val share = (wallNs - before.wallNs).toDouble() / (after.wallNs - before.wallNs).toDouble()
            return Math.round(before.outputMs + (after.outputMs - before.outputMs) * share)
        }

        fun insideWindow(frame: FrameRecord, from: Long, to: Long): Boolean =
            outputAt(frame.wallNs)?.let { it in from..to } == true

        // The largest gap over a window: the frames inside it, preceded by the last frame before it,
        // so an arrival that ends a stall is part of the number. The pair is kept so the line can
        // carry their presentationTimeUs, which reads on each item's own clock.
        fun maxGap(from: Long, to: Long): Gap {
            val inside = frameList.filter { insideWindow(it, from, to) }
            if (inside.isEmpty()) return Gap(-1.0, null, null)
            val first = inside.first()
            val predecessor = frameList.lastOrNull { it.wallNs < first.wallNs }
            val sequence = if (predecessor == null) inside else listOf(predecessor) + inside
            var widest = Gap(0.0, sequence.firstOrNull(), sequence.firstOrNull())
            for (index in 1 until sequence.size) {
                val gap = (sequence[index].wallNs - sequence[index - 1].wallNs) / 1_000_000.0
                if (gap > widest.ms) widest = Gap(gap, sequence[index - 1], sequence[index])
            }
            return widest
        }

        val inWindow = frameList.filter { insideWindow(it, windowFrom, windowTo) }
        val mainFrames = inWindow.count { !it.incoming }
        val incomingFrames = inWindow.count { it.incoming }
        val spanFrames = frameList.filter { insideWindow(it, plan.spanFrom, plan.spanTo) }
        val spanMainFrames = spanFrames.count { !it.incoming }
        val spanIncomingFrames = spanFrames.count { it.incoming }
        val widest = maxGap(windowFrom, windowTo)
        val spanWidest = if (plan.spanTo > plan.spanFrom) maxGap(plan.spanFrom, plan.spanTo) else Gap(-1.0, null, null)
        val widestPlayers = playerPair(widest)
        val spanWidestPlayers = playerPair(spanWidest)

        // Report-only (round 44, plan step 1): the output-clock time of a frame, from the
        // same outputAt interpolation the windows use, so a pair's two values can be read
        // on one clock. Logged on its own JOIN-GAP-X line (below), not appended to the long
        // JOIN-GAP line, so nothing already read from that line moves or can be cut off.
        fun outputOf(frame: FrameRecord?): String = frame?.wallNs?.let { outputAt(it) }?.toString() ?: "none"

        // Report-only: three frames either side of a gap's closing frame, each as wall offset
        // to that frame in ms / player / presentationTimeUs.
        fun gapContext(gap: Gap): String {
            val to = gap.to ?: return "none"
            val endNs = to.wallNs
            val idx = frameList.indexOfFirst {
                it.wallNs == endNs && it.presentationUs == to.presentationUs && it.incoming == to.incoming
            }
            if (idx < 0) return "none"
            val lo = (idx - 3).coerceAtLeast(0)
            val hi = (idx + 3).coerceAtMost(frameList.lastIndex)
            return (lo..hi).joinToString("|") { i ->
                val f = frameList[i]
                signedOneDecimal((f.wallNs - endNs) / 1_000_000.0) + "/" +
                    (if (f.incoming) "in" else "main") + "/" + f.presentationUs
            }
        }

        // Report-only (round 44, plan step 1 item c): a control window with one player only,
        // 1200..1800 ms of output, well before the incoming player is loaded (load starts
        // PRELOAD_MS 1500 before the fade opens: 2000 ms in case B, 2500 in case A).
        val controlFrom = 1_200L
        val controlTo = 1_800L
        val controlWidest = maxGap(controlFrom, controlTo)

        fun droppedAt(outputMs: Long): Int = tickList.lastOrNull { it.outputMs <= outputMs }?.dropped ?: 0
        val droppedInWindow = (droppedAt(windowTo) - droppedAt(windowFrom)).coerceAtLeast(0)
        // The incoming player's dropped frames over the window, the same way: its counter is
        // cumulative on that player too, so the window's count is its value at the end minus its
        // value at the start.
        fun incomingDroppedAt(outputMs: Long): Int = tickList.lastOrNull { it.outputMs <= outputMs }?.incomingDropped ?: 0
        val incomingDroppedInWindow = (incomingDroppedAt(windowTo) - incomingDroppedAt(windowFrom)).coerceAtLeast(0)
        // The remaining decoder counters, main beside incoming, with the same end-minus-start
        // window formula: rendered and skipped on both players.
        fun renderedAt(outputMs: Long): Int = tickList.lastOrNull { it.outputMs <= outputMs }?.rendered ?: 0
        val renderedInWindow = (renderedAt(windowTo) - renderedAt(windowFrom)).coerceAtLeast(0)
        fun mainSkippedAt(outputMs: Long): Int = tickList.lastOrNull { it.outputMs <= outputMs }?.mainSkipped ?: 0
        val mainSkippedInWindow = (mainSkippedAt(windowTo) - mainSkippedAt(windowFrom)).coerceAtLeast(0)
        fun incomingRenderedAt(outputMs: Long): Int =
            tickList.lastOrNull { it.outputMs <= outputMs }?.incomingRendered ?: 0
        val incomingRenderedInWindow = (incomingRenderedAt(windowTo) - incomingRenderedAt(windowFrom)).coerceAtLeast(0)
        fun incomingSkippedAt(outputMs: Long): Int =
            tickList.lastOrNull { it.outputMs <= outputMs }?.incomingSkipped ?: 0
        val incomingSkippedInWindow = (incomingSkippedAt(windowTo) - incomingSkippedAt(windowFrom)).coerceAtLeast(0)
        val droppedReportedInWindow = droppedList
            .filter { outputAt(it.wallNs)?.let { ms -> ms in windowFrom..windowTo } == true }
            .fold(0) { total, event -> total + event.dropped }

        val underrunsInWindow = underruns.filter { outputAt(it.wallNs)?.let { ms -> ms in windowFrom..windowTo } == true }
        val underrunFeedMs = underrunsInWindow.fold(0L) { total, gap -> total + gap.elapsedSinceLastFeedMs }
        val incomingUnderrunsInWindow = incomingUnderruns.filter { outputAt(it.wallNs)?.let { ms -> ms in windowFrom..windowTo } == true }
        val items = tickList.filter { it.outputMs in windowFrom..windowTo }.map { it.itemIndex }.distinct()
        val itemEvents = eventList.count { !it.discontinuity && outputAt(it.wallNs)?.let { ms -> ms in windowFrom..windowTo } == true }
        val discontinuities = eventList.count { it.discontinuity && outputAt(it.wallNs)?.let { ms -> ms in windowFrom..windowTo } == true }
        val transitionSeen = tickList.any { it.outputMs in plan.spanFrom..plan.spanTo && it.transition != null }

        // First incoming frame after incomingPlayer.playWhenReady first turned true inside the
        // overlap, relative to the overlap opening, in output ms. The word NONE when there was
        // none (a parked frame presented before play does not count: it precedes the first true).
        val firstTrueNs: Long = incomingPlayWhenReadyFirstNs.get() ?: -1L
        val firstIncomingRelMs = if (!hasOverlap || firstTrueNs < 0L) {
            "NONE"
        } else {
            val firstFrame = frameList.firstOrNull { candidate ->
                candidate.incoming && candidate.wallNs >= firstTrueNs &&
                    outputAt(candidate.wallNs)?.let { ms -> ms in plan.spanFrom..plan.spanTo } == true
            }
            val relMs = if (firstFrame == null) null else outputAt(firstFrame.wallNs)?.minus(plan.spanFrom)
            relMs?.toString() ?: "NONE"
        }

        // Pre-overlap proof: on ticks where snapshot.incomingLoaded already holds the incoming
        // clip, but output is still before range.first, incomingPlayer.volume must be 0 and no
        // transition may be on. The hidden layer is an inference from those two facts.
        val preOverlapTicks = tickList.filter { it.outputMs < plan.spanFrom && it.incomingLoaded == wantedIncoming }
        var preOverlapMaxVol: Float? = null
        for (tick in preOverlapTicks) {
            val current = preOverlapMaxVol
            preOverlapMaxVol = if (current == null) tick.incomingVolume else maxOf(current, tick.incomingVolume)
        }
        val incomingVolText = preOverlapMaxVol?.let { oneDecimal(it.toDouble()) } ?: "none"
        val preOverlapNonZero = preOverlapTicks.filter { it.incomingVolume != 0f }
        val preOverlapTransitionNullText = if (preOverlapTicks.isEmpty()) {
            "none"
        } else {
            preOverlapTicks.all { it.transition == null }.toString()
        }
        val hiddenByInferenceText = if (preOverlapTicks.isEmpty()) {
            "none"
        } else {
            preOverlapTicks.all { it.transition == null && it.incomingVolume == 0f }.toString()
        }

        // Expected vs actual incoming position at the first tick at or after range.first.
        val firstTickAtOverlap = if (hasOverlap) tickList.firstOrNull { it.outputMs >= plan.spanFrom } else null
        val firstPosAtOverlapOpen = firstTickAtOverlap?.let { it.incomingPosition - preRollShiftMs }
        val incomingPosDeltaText = when {
            !hasOverlap -> "none"
            firstTickAtOverlap == null -> "noTick"
            !linearIncoming -> "excluded"
            else -> {
                val expected = startOffset + (firstTickAtOverlap.outputMs - plan.spanFrom) * rateAtOverlap.toDouble()
                signedOneDecimal(firstTickAtOverlap.incomingPosition - preRollShiftMs - expected)
            }
        }

        // Position offset during the fade only: up to the first 10 ticks inside the overlap
        // (range.first..range.last), each with the same agreed delta formula
        // (expected = startOffset + (outputMs - range.first) * rateAtOverlap). Ticks after the
        // overlap ends are excluded, so post-release jumps cannot hide a late start.
        val overlapDeltaTicks = if (hasOverlap) {
            tickList.filter { it.outputMs in plan.spanFrom..plan.spanTo }.take(10)
        } else {
            emptyList()
        }
        val incomingDeltaValues: List<Double> = if (hasOverlap && linearIncoming) {
            overlapDeltaTicks.map { tick ->
                val expected = startOffset + (tick.outputMs - plan.spanFrom) * rateAtOverlap.toDouble()
                tick.incomingPosition - preRollShiftMs - expected
            }
        } else {
            emptyList()
        }
        // Per-tick incoming player trace over the pre-roll window and the first 100 ms of the fade:
        // <relMs to fade open>:<state R/B/E/I>/<position>/<playWhenReady T/F>/<playing P or ->
        // /<suppression N/F/U/?>/<buffered ms>/<buffered position ms>/<speed>.
        val preRollTraceFrom = if (hasOverlap) plan.spanFrom - 450L else 0L
        val preRollTraceTo = if (hasOverlap) plan.spanFrom + 100L else -1L
        val incomingPreRollTraceText = if (hasOverlap) {
            tickList.filter { it.outputMs in preRollTraceFrom..preRollTraceTo }.joinToString(" ") { tick ->
                val short = when (tick.incomingPlaybackState) {
                    Player.STATE_READY -> "R"
                    Player.STATE_BUFFERING -> "B"
                    Player.STATE_ENDED -> "E"
                    Player.STATE_IDLE -> "I"
                    else -> "?"
                }
                val sup = when (tick.incomingSuppression) {
                    Player.PLAYBACK_SUPPRESSION_REASON_NONE -> "N"
                    Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS -> "F"
                    Player.PLAYBACK_SUPPRESSION_REASON_UNSUITABLE_AUDIO_OUTPUT -> "U"
                    else -> "?"
                }
                "${tick.outputMs - plan.spanFrom}:$short/${tick.incomingPosition}/" +
                    "${if (tick.incomingPlayWhenReady) "T" else "F"}" +
                    "/${if (tick.incomingIsPlaying) "P" else "-"}/$sup" +
                    "/${tick.incomingBufferedMs}/${tick.incomingBufferedPositionMs}" +
                    "/${String.format(java.util.Locale.US, "%.2f", tick.incomingSpeed)}"

            }
        } else {
            "none"
        }
        val incomingDeltaTraceText = when {
            !hasOverlap -> "none"
            !linearIncoming -> "excluded"
            incomingDeltaValues.isEmpty() -> "noTick"
            else -> incomingDeltaValues.joinToString(",") { signedOneDecimal(it) }
        }

        // Incoming discontinuities by phase: load phase (before playWhenReady is first true for
        // the overlap), stepped (derived from observable inputs), during (playing, not stepped),
        // and anything else kept apart rather than folded into one of the three.
        var incomingLoadPhaseSeeks = 0
        var incomingDuringSeeks = 0
        var incomingSteppedSeeks = 0
        var incomingOtherDiscontinuities = 0
        for (seek in incomingSeekList) {
            val tickAt = tickList.lastOrNull { it.wallNs <= seek.wallNs }
            val outputMs = outputAt(seek.wallNs) ?: tickAt?.outputMs ?: 0L
            val phase = when {
                firstTrueNs < 0L || seek.wallNs < firstTrueNs -> "load"
                tickAt?.incomingStepped == true -> "stepped"
                tickAt?.incomingPlayWhenReady == true -> "during"
                else -> "other"
            }
            when (phase) {
                "load" -> incomingLoadPhaseSeeks++
                "stepped" -> incomingSteppedSeeks++
                "during" -> {
                    incomingDuringSeeks++
                    val driftText = if (linearIncoming) {
                        val base = firstPosAtOverlapOpen ?: startOffset
                        val expected = base + (outputMs - plan.spanFrom) * rateAtOverlap.toDouble()
                        " driftMs=${signedOneDecimal(seek.oldPositionMs - preRollShiftMs - expected)} expectedPosMs=${signedOneDecimal(expected)}"
                    } else {
                        " driftCurve=excluded"
                    }
                    Log.i(
                        TAG,
                        "JOIN-GAP-INCOMING-SEEK case=$case run=$run/$RUNS oldPosition=${seek.oldPositionMs}" +
                            " newPosition=${seek.newPositionMs} reason=${discontinuityReasonName(seek.reason)}" +
                            " outputMs=$outputMs$driftText",
                    )
                }
                else -> incomingOtherDiscontinuities++
            }
        }

        // Decoder inits and dropped-frame events on the main player, against the first item
        // switch (the first event naming item 1 or later).
        val itemSwitchNs = eventList.filter { it.index >= 1 }.minByOrNull { it.wallNs }?.wallNs
        val decoderInitVsSwitch = if (decoderInitList.isEmpty()) {
            "none"
        } else if (itemSwitchNs == null) {
            "noItemSwitch"
        } else {
            val switchNs = itemSwitchNs
            decoderInitList.joinToString(",") { init ->
                signedOneDecimal((init.wallNs - switchNs) / 1_000_000.0)
            }
        }
        val secondDecoderBeforeSwitch = if (itemSwitchNs == null) {
            "none"
        } else {
            val switchNs = itemSwitchNs
            (decoderInitList.getOrNull(1)?.wallNs?.let { it < switchNs } == true).toString()
        }
        val droppedEventsTotal = droppedList.fold(0) { total, event -> total + event.dropped }

        var widestSampleGap = 0.0
        for (index in 1 until tickList.size) {
            val gap = (tickList[index].wallNs - tickList[index - 1].wallNs) / 1_000_000.0
            if (gap > widestSampleGap) widestSampleGap = gap
        }

        val lastOutput = tickList.lastOrNull()?.outputMs ?: 0L
        val line = "JOIN-GAP case=$case run=$run/$RUNS joinMs=${plan.joinMs} window=$windowFrom..$windowTo" +
            " frames=${inWindow.size} framesMain=$mainFrames framesIncoming=$incomingFrames" +
            " spanFrames=${spanFrames.size} spanFramesMain=$spanMainFrames spanFramesIncoming=$spanIncomingFrames" +
            " overlapSpanMs=${plan.spanTo - plan.spanFrom} firstIncomingRelMs=$firstIncomingRelMs" +
            " incomingReadyRelMs=$incomingReadyRelMsText" +
            " maxGapMs=${oneDecimal(widest.ms)} gapFromUs=${widest.from?.presentationUs ?: -1L}" +
            " gapToUs=${widest.to?.presentationUs ?: -1L} gapPlayers=$widestPlayers" +
            " span=${plan.spanFrom}..${plan.spanTo} spanMaxGapMs=${oneDecimal(spanWidest.ms)}" +
            " droppedCounter=$droppedInWindow droppedReported=$droppedReportedInWindow" +
            " incomingDroppedWindow=$incomingDroppedInWindow" +
            " mainRenderedCounter=$renderedInWindow mainSkippedCounter=$mainSkippedInWindow" +
            " incomingRenderedCounter=$incomingRenderedInWindow incomingSkippedCounter=$incomingSkippedInWindow" +
            " incomingDroppedCounter=$incomingDroppedInWindow" +
            " underruns=${underrunsInWindow.size} underrunFeedMs=$underrunFeedMs incomingUnderruns=${incomingUnderrunsInWindow.size}" +
            " items=${if (items.isEmpty()) "none" else items.joinToString(">")} itemEvents=$itemEvents" +
            " discontinuities=$discontinuities transitionSeen=$transitionSeen" +
            " mainStateBefore=$mainStateBeforeText mainStateAfter=$mainStateAfterText mainPosAtJoinMs=$mainPosAtJoinMsText" +
            " incomingState=${stateName(incomingState.get())} incomingStateInOverlap=$incomingStateInOverlapText" +
            " incomingError=$incomingErrorText" +
            " incomingLoadPhaseSeeks=$incomingLoadPhaseSeeks incomingDuringSeeks=$incomingDuringSeeks" +
            " incomingSteppedSeeks=$incomingSteppedSeeks incomingOtherDiscontinuities=$incomingOtherDiscontinuities" +
            " incomingVol=$incomingVolText preOverlapTicks=${preOverlapTicks.size}" +
            " preOverlapTransitionNull=$preOverlapTransitionNullText hiddenByInference=$hiddenByInferenceText" +
            " firstPosAtOverlapOpen=${firstPosAtOverlapOpen ?: "none"} incomingPosDeltaMs=$incomingPosDeltaText" +
            " incomingDeltaTrace=$incomingDeltaTraceText" +
            " incomingPreRollTrace=$incomingPreRollTraceText" +
            " pEffUsedMs=$pEffUsedMsText preRollShiftMs=$preRollShiftMs" +
            " preRollUnpauseOutputMs=$preRollUnpauseOutputText preRollUnpauseRelMs=$preRollUnpauseRelText" +
            " decoderInit=${decoderInitList.size} decoderInitVsSwitchMs=$decoderInitVsSwitch" +
            " secondDecoderBeforeSwitch=$secondDecoderBeforeSwitch" +
            " droppedEvents=${droppedList.size} droppedEventDropped=$droppedEventsTotal" +
            " firstPresentationUs=${inWindow.firstOrNull()?.presentationUs ?: -1L}" +
            " lastPresentationUs=${inWindow.lastOrNull()?.presentationUs ?: -1L}" +
            " seeks=${seeks.get()} incomingSurface=$incomingSurfaceUp ticks=${tickList.size}" +
            " widestSampleGapMs=${oneDecimal(widestSampleGap)} lastOutputMs=$lastOutput" +
            " error=${playerError.get()} failure=${failure.get()?.let { it.javaClass.simpleName + ": " + it.message }}"
        Log.i(TAG, line)

        // Report-only (round 44, plan step 1): output-clock times of the widest window and
        // span gap pairs, three frames either side of each gap, and the single-player
        // control window 1200..1800. Its own line so the JOIN-GAP line above is unchanged.
        Log.i(
            TAG,
            "JOIN-GAP-X case=$case run=$run/$RUNS" +
                " gapFromOutputMs=${outputOf(widest.from)} gapToOutputMs=${outputOf(widest.to)}" +
                " gapContext=${gapContext(widest)}" +
                " spanGapFromUs=${spanWidest.from?.presentationUs ?: -1L}" +
                " spanGapToUs=${spanWidest.to?.presentationUs ?: -1L}" +
                " spanGapPlayers=$spanWidestPlayers" +
                " spanGapFromOutputMs=${outputOf(spanWidest.from)} spanGapToOutputMs=${outputOf(spanWidest.to)}" +
                " spanGapContext=${gapContext(spanWidest)}" +
                " controlWindow=$controlFrom..$controlTo controlMaxGapMs=${oneDecimal(controlWidest.ms)}" +
                " controlGapFromUs=${controlWidest.from?.presentationUs ?: -1L}" +
                " controlGapToUs=${controlWidest.to?.presentationUs ?: -1L}" +
                " controlGapPlayers=${playerPair(controlWidest)}" +
                " controlGapFromOutputMs=${outputOf(controlWidest.from)}" +
                " controlGapToOutputMs=${outputOf(controlWidest.to)}" +
                " controlFrames=${frameList.count { insideWindow(it, controlFrom, controlTo) }}",
        )

        // Report-only (round 50): the switch timeline stage by stage. Everything the players reported
        // (marks), every presented frame and every item/discontinuity event in a 250 ms window either
        // side of the cut, in wall ms relative to the cut (the wall time at which the output clock
        // reaches plan.joinMs, interpolated from the ticks) with the duration since the stage before.
        fun wallAtOutputMs(targetOutputMs: Long): Long? {
            if (tickList.size < 2) return null
            for (index in 1 until tickList.size) {
                val before = tickList[index - 1]
                val after = tickList[index]
                if (before.outputMs <= targetOutputMs && after.outputMs >= targetOutputMs) {
                    if (after.outputMs == before.outputMs) return after.wallNs
                    val share = (targetOutputMs - before.outputMs).toDouble() /
                        (after.outputMs - before.outputMs).toDouble()
                    return before.wallNs + Math.round((after.wallNs - before.wallNs) * share)
                }
            }
            return null
        }
        val cutWallNs = wallAtOutputMs(plan.joinMs) ?: tickList.getOrNull(tickList.size / 2)?.wallNs ?: 0L
        fun relMs(wallNs: Long): String = signedOneDecimal((wallNs - cutWallNs) / 1_000_000.0)
        val reportFromNs = cutWallNs - 250_000_000L
        val reportToNs = cutWallNs + 250_000_000L
        val stages = ArrayList<Stage>()
        marks.toList().forEach { m ->
            if (m.wallNs in reportFromNs..reportToNs) stages.add(Stage(m.wallNs, m.label))
        }
        frameList.filter { it.wallNs in reportFromNs..reportToNs }.forEach { f ->
            stages.add(Stage(f.wallNs, (if (f.incoming) "frame.in" else "frame.main") + "(pts=" + f.presentationUs + ")"))
        }
        eventList.forEach { e ->
            if (e.wallNs in reportFromNs..reportToNs) {
                stages.add(
                    Stage(
                        e.wallNs,
                        (if (e.discontinuity) "main.discontinuity" else "main.itemEvent") +
                            "(idx=" + e.index + ",reason=" + discontinuityReasonName(e.reason) + ")",
                    ),
                )
            }
        }
        stages.sortBy { it.wallNs }
        Log.i(TAG, "JOIN-GAP-RPT case=$case run=$run/$RUNS stage=header cutOutputMs=${plan.joinMs} columns=wallRelCutMs,durSincePrevMs,stage")
        var prevStageNs = Long.MIN_VALUE
        for (stage in stages) {
            val durText = if (prevStageNs == Long.MIN_VALUE) "--" else oneDecimal((stage.wallNs - prevStageNs) / 1_000_000.0)
            Log.i(
                TAG,
                "JOIN-GAP-RPT case=$case run=$run/$RUNS wallRelCutMs=${relMs(stage.wallNs)} durMs=$durText stage=${stage.label}",
            )
            prevStageNs = stage.wallNs
        }
        // The clock through the switch: wallRelCutMs:outputMs:mainPositionMs:mainState:mainBufferedMs per tick.
        val clockTrace = tickList.filter { it.wallNs in reportFromNs..reportToNs }.joinToString("|") { t ->
            relMs(t.wallNs) + ":" + t.outputMs + ":" + t.mainPosition + ":" +
                stateName(t.mainPlaybackState) + ":" + t.mainBufferedMs
        }
        Log.i(TAG, "JOIN-GAP-CLK case=$case run=$run/$RUNS format=wallRelCutMs:outputMs:mainPositionMs:mainState:mainBufferedMs trace=$clockTrace")
        // What the widest gap spent its time on: the stages between its two frames, and the longest
        // stretch that holds no stage at all (the time still to be accounted for).
        val gapFromNs = widest.from?.wallNs
        val gapToNs = widest.to?.wallNs
        if (gapFromNs != null && gapToNs != null) {
            val inside = stages.filter { it.wallNs in gapFromNs..gapToNs }
            var darkMs = 0.0
            var darkBetween = "none"
            var previousNs: Long = gapFromNs
            var previousLabel = "gap.from"
            for (stage in inside) {
                val span = (stage.wallNs - previousNs) / 1_000_000.0
                if (span > darkMs) {
                    darkMs = span
                    darkBetween = previousLabel + "->" + stage.label
                }
                previousNs = stage.wallNs
                previousLabel = stage.label
            }
            val tail = (gapToNs - previousNs) / 1_000_000.0
            if (tail > darkMs) {
                darkMs = tail
                darkBetween = previousLabel + "->gap.to"
            }
            Log.i(
                TAG,
                "JOIN-GAP-RPT-GAP case=$case run=$run/$RUNS gapMs=${oneDecimal(widest.ms)}" +
                    " fromRelMs=${relMs(gapFromNs)} toRelMs=${relMs(gapToNs)} stagesBetween=${inside.size}" +
                    " darkMs=${oneDecimal(darkMs)} darkBetween=$darkBetween",
            )
        }

        // The only failures here are the measurement breaking, never the numbers themselves.
        assertTrue("case $case run $run threw while measuring: ${failure.get()}", failure.get() == null)
        assertTrue(
            "case $case run $run did not play through the window: last output ${lastOutput}ms, window ends ${windowTo}ms",
            lastOutput >= windowTo,
        )
        assertTrue(
            "case $case run $run presented no frame at all between ${windowFrom}ms and ${windowTo}ms, so nothing was measured",
            inWindow.isNotEmpty(),
        )
        if (plan.spanTo > plan.spanFrom) {
            assertTrue(
                "case $case run $run predicted a transition over ${plan.spanFrom}..${plan.spanTo}ms and PreviewSnapshot.transition never showed one there",
                transitionSeen,
            )
        } else {
            assertTrue(
                "case $case run $run set no transition, but PreviewSnapshot.transition showed one over ${plan.spanFrom}..${plan.spanTo}ms",
                !transitionSeen,
            )
        }
        assertTrue(
            "case $case run $run had non-zero incomingPlayer.volume before ${plan.spanFrom}ms: " +
                "${preOverlapNonZero.firstOrNull()?.incomingVolume}",
            preOverlapNonZero.isEmpty(),
        )
        if (incomingDeltaValues.isNotEmpty()) {
            val sortedDeltas = incomingDeltaValues.sorted()
            val medianDelta = if (sortedDeltas.size % 2 == 1) {
                sortedDeltas[sortedDeltas.size / 2]
            } else {
                (sortedDeltas[sortedDeltas.size / 2 - 1] + sortedDeltas[sortedDeltas.size / 2]) / 2.0
            }
            val threeConsecutiveOutside = (0..(incomingDeltaValues.size - 3)).any { start ->
                Math.abs(incomingDeltaValues[start]) > 34.0 &&
                    Math.abs(incomingDeltaValues[start + 1]) > 34.0 &&
                    Math.abs(incomingDeltaValues[start + 2]) > 34.0
            }
            // Reported, not failed: the offset is what the instrument measures, and a real late
            // start is a finding for the reader, not a broken harness.
            if (Math.abs(medianDelta) > 34.0 || threeConsecutiveOutside) {
                Log.i(
                    TAG,
                    "JOIN-GAP-POS case=$case run=$run sustainedOffset median=${signedOneDecimal(medianDelta)}ms trace=$incomingDeltaTraceText",
                )
            }
        }
    }

    private companion object {
        /**
         * The logcat filter the emulator job pulls (verify-runtime.yml: `adb logcat -d -s CI-A11Y
         * CI-CLOCK`), so the JOIN-GAP lines land in the artifact the same way the other tests' do.
         */
        const val TAG = "CI-A11Y"

        /** Five runs per case, as asked. */
        const val RUNS = 5

        /** Two clips out of one file, as ExportSmokeTest.kt's 2-clip case builds them. */
        const val CLIP_COUNT = 2

        /** The asset's length, from ExportSmokeTest.kt:222: `val duration = ... 8000L`. */
        const val SOURCE_MS = 8_000L

        /** A plain fade, Transition.DEFAULT_MS long (core/model/Transition.kt:287). */
        const val FADE_MS = 500L

        /** The window: 250 ms before the join to 250 ms after, in output time. */
        const val LEAD_MS = 250L
        const val TRAIL_MS = 250L

        /** How far past the window the loop keeps sampling, so its last frame arrives in the window. */
        const val STOP_MARGIN_MS = 400L

        /** The drive loop's period, as ExportSmokeTest.kt:263/308 posts it. */
        const val TICK_MS = 16L

        /** A run that has not played through by now is a broken harness, not a slow join. */
        const val HARD_LIMIT_NS = 12_000_000_000L

        fun playerPair(gap: Gap): String {
            val from = gap.from
            val to = gap.to
            if (from == null || to == null) return "none"
            return (if (from.incoming) "in" else "main") + ">" + (if (to.incoming) "in" else "main")
        }

        fun oneDecimal(value: Double): String = if (value < 0.0) "none" else String.format(Locale.US, "%.1f", value)

        fun signedOneDecimal(value: Double): String = String.format(Locale.US, "%.1f", value)

        fun stateName(state: Int): String = when (state) {
            Player.STATE_IDLE -> "STATE_IDLE"
            Player.STATE_BUFFERING -> "STATE_BUFFERING"
            Player.STATE_READY -> "STATE_READY"
            Player.STATE_ENDED -> "STATE_ENDED"
            else -> "STATE_$state"
        }

        fun discontinuityReasonName(reason: Int): String = when (reason) {
            Player.DISCONTINUITY_REASON_AUTO_TRANSITION -> "AUTO_TRANSITION"
            Player.DISCONTINUITY_REASON_SEEK -> "SEEK"
            Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT -> "SEEK_ADJUSTMENT"
            Player.DISCONTINUITY_REASON_INTERNAL -> "INTERNAL"
            Player.DISCONTINUITY_REASON_REMOVE -> "REMOVE"
            Player.DISCONTINUITY_REASON_SKIP -> "SKIP"
            else -> "UNKNOWN_$reason"
        }
    }
}
