package com.cuscus.ffmpeggui.preview

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.cuscus.ffmpeggui.debug.DebugBench
import com.cuscus.ffmpeggui.shareFile
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Debug-only join-gap recorder behind the debug dashboard's "Join report" button.
 *
 * While armed it samples the preview on the tick loop ([onTick]) and listens for
 * presented video frames on both players (main and incoming). It records from
 * 450 ms before the next join until 650 ms after it (output clock), then writes a
 * plain-text report shaped like JoinGapRuntimeTest's JOIN-GAP lines so the phone's
 * numbers can be compared with CI.
 *
 * Inert in a release build ([arm] checks [DebugBench.isDebuggable]) and cheap when
 * not armed: [onTick] is one boolean check. Nothing here throws into the preview.
 * The report uses only clip indices ("Clip 1"...), never file paths or URIs.
 */
object JoinGapReport {

    /** True while a recording is armed. Main thread only. */
    var armed: Boolean by mutableStateOf(false)
        private set

    /** Short status line for the debug card. */
    var status: String by mutableStateOf("")
        private set

    /** The finished report text; null until one has been built. */
    var report: String? by mutableStateOf(null)
        private set

    private class TickSample(
        val wallNs: Long,
        val outputMs: Long,
        val segment: Int,
        val incomingLoaded: Int,
        val incomingFileMs: Long,
        val transition: String,
        val mainState: Int,
        val mainPositionMs: Long,
        val mainBufferedPositionMs: Long,
        val mainTotalBufferedMs: Long,
        val mainPlayWhenReady: Boolean,
        val dropped: Int,
        val rendered: Int,
        val skipped: Int,
        val incomingState: Int,
        val incomingPositionMs: Long,
        val incomingBufferedPositionMs: Long,
        val incomingTotalBufferedMs: Long,
        val incomingPlayWhenReady: Boolean,
        val incomingDropped: Int,
        val incomingRendered: Int,
        val incomingSkipped: Int,
    )

    private class FrameRec(val wallNs: Long, val presentationTimeUs: Long, val incoming: Boolean)

    private class JoinTarget(
        val joinMs: Long,
        val junction: String,
        val transitionLabel: String,
        val durationMs: Long,
        val fromClip: Int,
        val toClip: Int,
        val clipCount: Int,
        val speed: Float,
        val reversed: Boolean,
    )

    private class FrameGap(
        val from: FrameRec,
        val to: FrameRec,
        val gapMs: Double,
        val atOutputMs: Double?,
    )

    private class Analysis(
        val maxGapMs: Double?,
        val widest: FrameGap?,
        val largest: List<FrameGap>,
        val framesMain: Int,
        val framesIncoming: Int,
        val windowFrames: Int,
        val sortedFrames: List<FrameRec>,
    )

    private var player: EditorPreviewPlayer? = null
    private var appContext: Context? = null
    private val frames = ConcurrentLinkedQueue<FrameRec>()
    private val samples = ArrayList<TickSample>()
    private var target: JoinTarget? = null
    @Volatile
    private var captureFrames = false
    private var recording = false
    private var joinMs = -1L
    private var junction = "cut"
    private var transitionLabel = "cut"
    private var durationMsAtJoin = 0L
    private var joinFromClip = -1
    private var joinToClip = -1
    private var recordStartNs = 0L
    private var clipCount = 0
    private var speed = 1f
    private var lastOutputMs = Long.MIN_VALUE
    private var lastTickNs = 0L
    private var endTicks = 0

    // Debug probe state. The probe records each phase, switch call and incoming-picture event
    // as its own line so the report separates the cases (no single blocking call is assumed).
    @Volatile
    var probeOn: Boolean = false
        private set
    private val probeLines = ConcurrentLinkedQueue<String>()
    private val incomingLines = ConcurrentLinkedQueue<String>()
    private var probeCapHit = false
    private var incomingCapHit = false
    @Volatile
    private var lastOutputMsForEvents = -1L
    @Volatile
    private var lastIncomingClipLabel = "none"
    @Volatile
    private var incomingShownSeen = false
    @Volatile
    private var incomingFactorySeen = false
    @Volatile
    private var incomingSurfaceSeen = false
    @Volatile
    private var incomingFirstFrameCount = 0
    @Volatile
    private var incomingFrameCount = 0
    @Volatile
    private var incomingFrameLines = 0
    private var incomingAnalytics: AnalyticsListener? = null

    /** The preview attaches its player when it is made (debug builds only). */
    fun attachPlayer(p: EditorPreviewPlayer) {
        val previous = player
        player = p
        if (armed && previous != null && previous !== p) {
            detachFrameListeners(previous)
            target = null
            recording = false
            captureFrames = false
            samples.clear()
            frames.clear()
            attachFrameListeners(p)
            status = "recording…"
        }
    }

    /** The preview is leaving: detach and finish whatever was recording. */
    fun detachPlayer(p: EditorPreviewPlayer) {
        if (player !== p) return
        if (armed) finishRecording(p, noJoinReason = "preview closed", reportNoJoin = true)
        probeOn = false
        detachFrameListeners(p)
        if (player === p) player = null
    }

    /** Arms the recorder on the current preview player, if this is a debug build. */
    @OptIn(UnstableApi::class)
    fun arm(context: Context) {
        if (!DebugBench.isDebuggable(context)) return
        val p = player
        if (p == null) {
            status = "open the editor first"
            return
        }
        appContext = context.applicationContext
        samples.clear()
        frames.clear()
        target = null
        recording = false
        captureFrames = false
        joinMs = -1L
        junction = "cut"
        transitionLabel = "cut"
        durationMsAtJoin = 0L
        joinFromClip = -1
        joinToClip = -1
        recordStartNs = 0L
        clipCount = 0
        speed = 1f
        lastOutputMs = Long.MIN_VALUE
        lastTickNs = 0L
        endTicks = 0
        report = null
        probeLines.clear()
        incomingLines.clear()
        probeCapHit = false
        incomingCapHit = false
        lastOutputMsForEvents = -1L
        lastIncomingClipLabel = "none"
        incomingShownSeen = false
        incomingFactorySeen = false
        incomingSurfaceSeen = false
        incomingFirstFrameCount = 0
        incomingFrameCount = 0
        incomingFrameLines = 0
        probeOn = true
        armed = true
        status = "recording…"
        // The incoming picture preloads 1500 ms ahead, so it may already be loaded and shown
        // here: record its state now as the baseline the later incoming events are read against.
        appendIncoming(armBaselineLine(p))
        attachFrameListeners(p)
    }

    /** Stops the recorder (the button toggles to "Stop"). Keeps a report if one can be built. */
    fun stop() {
        if (!armed) return
        val p = player
        if (p != null) {
            finishRecording(p, noJoinReason = "stopped before a join", reportNoJoin = true)
        } else {
            armed = false
            captureFrames = false
            probeOn = false
            status = "no join seen"
        }
    }

    /** Called from the preview's tick loop after [EditorPreviewPlayer.tick]. One check when idle. */
    @OptIn(UnstableApi::class)
    fun onTick(p: EditorPreviewPlayer, snapshot: PreviewSnapshot) {
        if (!armed) return
        if (p !== player) return
        try {
            step(p, snapshot)
        } catch (t: Throwable) {
            try {
                finishWithError(p, t)
            } catch (_: Throwable) {
                armed = false
                probeOn = false
                captureFrames = false
                recording = false
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun attachFrameListeners(p: EditorPreviewPlayer) {
        try {
            // Four-argument lambda (presentationTimeUs, releaseTimeNs, format, decoder) as in the CI test.
            p.videoPlayer.setVideoFrameMetadataListener { presentationTimeUs, _, _, _ ->
                onFrame(presentationTimeUs, incoming = false)
            }
            p.incomingPlayer.setVideoFrameMetadataListener { presentationTimeUs, _, _, _ ->
                onFrame(presentationTimeUs, incoming = true)
            }
        } catch (_: Throwable) {
            // A frame hook that refuses must not stop the recording.
        }
        attachIncomingAnalytics(p)
    }

    /** Records the incoming player's first rendered frame while armed; removed on detach. */
    @OptIn(UnstableApi::class)
    private fun attachIncomingAnalytics(p: EditorPreviewPlayer) {
        if (incomingAnalytics != null) return
        val listener = object : AnalyticsListener {
            override fun onRenderedFirstFrame(
                eventTime: AnalyticsListener.EventTime,
                outputBuffer: Any,
                renderTimeMs: Long,
            ) {
                if (!probeOn) return
                incomingFirstFrameCount++
                recordIncoming("firstFrame")
            }
        }
        try {
            p.incomingPlayer.addAnalyticsListener(listener)
            incomingAnalytics = listener
        } catch (_: Throwable) {
            // A listener that refuses must not stop the recording.
        }
    }

    @OptIn(UnstableApi::class)
    private fun detachFrameListeners(p: EditorPreviewPlayer) {
        incomingAnalytics?.let { listener ->
            try {
                p.incomingPlayer.removeAnalyticsListener(listener)
            } catch (_: Throwable) {
            }
        }
        incomingAnalytics = null
        // The API takes a non-null listener: replace ours with a no-op that does nothing.
        try {
            p.videoPlayer.setVideoFrameMetadataListener { _, _, _, _ -> }
        } catch (_: Throwable) {
        }
        try {
            p.incomingPlayer.setVideoFrameMetadataListener { _, _, _, _ -> }
        } catch (_: Throwable) {
        }
    }

    private fun onFrame(presentationTimeUs: Long, incoming: Boolean) {
        if (incoming && probeOn) onIncomingFrame(presentationTimeUs)
        if (!captureFrames) return
        try {
            if (frames.size >= MAX_FRAMES) return
            frames.add(FrameRec(System.nanoTime(), presentationTimeUs, incoming))
        } catch (_: Throwable) {
        }
    }

    /** Records a tick-loop phase or tick sub-phase over [BLOCK_MS] ms. No-op when not armed. */
    fun block(kind: String, elapsedNs: Long, outputMs: Long = Long.MIN_VALUE) {
        if (!probeOn) return
        try {
            val ms = elapsedNs / 1_000_000.0
            if (ms <= BLOCK_MS) return
            if (probeLines.size >= MAX_BLOCK_CALL_LINES) {
                probeCapHit = true
                return
            }
            val out = if (outputMs != Long.MIN_VALUE) outputMs else lastOutputMsForEvents
            probeLines.add("JOIN-GAP-BLOCK outputMs=${oneDecimal(out.toDouble())} kind=$kind ms=${oneDecimal(ms)}")
        } catch (_: Throwable) {
        }
    }

    /** Records a player/sink switch call over [CALL_MS] ms as a JOIN-GAP-CALL line. No-op when not armed. */
    fun call(name: String, elapsedNs: Long) {
        if (!probeOn) return
        try {
            val ms = elapsedNs / 1_000_000.0
            if (ms <= CALL_MS) return
            if (probeLines.size >= MAX_BLOCK_CALL_LINES) {
                probeCapHit = true
                return
            }
            probeLines.add("JOIN-GAP-CALL name=$name ms=${oneDecimal(ms)} atOutputMs=${oneDecimal(lastOutputMsForEvents.toDouble())}")
        } catch (_: Throwable) {
        }
    }

    /** Records when the incoming picture turns non-null, with the transition's clock and alpha. */
    fun incomingShown(clipLabel: String, outputMs: Long, progress: Float, fade: Float) {
        if (!probeOn) return
        try {
            incomingShownSeen = true
            appendIncoming(
                "JOIN-GAP-INCOMING event=shown clip=$clipLabel outputMs=${oneDecimal(outputMs.toDouble())}" +
                    " progress=${twoDecimal(progress)} fade=${twoDecimal(fade)}",
            )
        } catch (_: Throwable) {
        }
    }

    /** Records the incoming picture's factory and surface events from the composable. */
    fun incomingSurfaceOrFactory(event: String, clipLabel: String) {
        if (!probeOn) return
        try {
            when (event) {
                "factory" -> incomingFactorySeen = true
                "surface" -> incomingSurfaceSeen = true
            }
            appendIncoming(
                "JOIN-GAP-INCOMING event=$event clip=$clipLabel outputMs=${oneDecimal(lastOutputMsForEvents.toDouble())}",
            )
        } catch (_: Throwable) {
        }
    }

    private fun onIncomingFrame(presentationTimeUs: Long) {
        incomingFrameCount++
        recordIncoming("frame", " presentationUs=$presentationTimeUs", isFrame = true)
    }

    private fun recordIncoming(event: String, extra: String = "", isFrame: Boolean = false) {
        try {
            val sb = StringBuilder("JOIN-GAP-INCOMING event=").append(event)
                .append(" clip=").append(lastIncomingClipLabel)
                .append(" outputMs=").append(oneDecimal(lastOutputMsForEvents.toDouble()))
            if (extra.isNotEmpty()) sb.append(extra)
            appendIncoming(sb.toString(), isFrame)
        } catch (_: Throwable) {
        }
    }

    /**
     * Frame lines get their own small cap and no longer count against the event lines, so a burst
     * of incoming frames cannot push the shown/factory/surface/firstFrame/armBaseline lines out.
     */
    private fun appendIncoming(line: String, isFrame: Boolean = false) {
        if (isFrame) {
            if (incomingFrameLines >= MAX_FRAME_LINES) return
            incomingFrameLines++
        } else if (incomingLines.size - incomingFrameLines >= MAX_INCOMING_LINES) {
            incomingCapHit = true
            return
        }
        incomingLines.add(line)
    }

    private fun incomingSummaryLine(): String =
        "JOIN-GAP-INCOMING event=summary afterArm=1" +
            " shown=${if (incomingShownSeen) 1 else 0}" +
            " factory=${if (incomingFactorySeen) 1 else 0}" +
            " surface=${if (incomingSurfaceSeen) 1 else 0}" +
            " firstFrame=$incomingFirstFrameCount" +
            " frameListener=$incomingFrameCount"

    /**
     * The incoming player's state at arm time, from its public API. outputMs is none: the probe's
     * clock has no tick yet at arm. Counter fields are n/a while no decoder counters exist.
     */
    @OptIn(UnstableApi::class)
    private fun armBaselineLine(p: EditorPreviewPlayer): String {
        val inc = p.incomingPlayer
        val counters = try { inc.videoDecoderCounters } catch (_: Throwable) { null }
        val state = try { stateName(inc.playbackState) } catch (_: Throwable) { "n/a" }
        val playWhenReady = try { inc.playWhenReady.toString() } catch (_: Throwable) { "n/a" }
        val positionMs = try { inc.currentPosition.toString() } catch (_: Throwable) { "n/a" }
        return "JOIN-GAP-INCOMING event=armBaseline outputMs=none" +
            " incomingState=$state" +
            " playWhenReady=$playWhenReady" +
            " positionMs=$positionMs" +
            " rendered=${counters?.renderedOutputBufferCount ?: "n/a"}" +
            " skipped=${counters?.skippedOutputBufferCount ?: "n/a"}" +
            " dropped=${counters?.droppedBufferCount ?: "n/a"}"
    }

    private fun step(p: EditorPreviewPlayer, snapshot: PreviewSnapshot) {
        val now = System.nanoTime()
        val out = snapshot.outputMs
        lastOutputMsForEvents = out
        lastIncomingClipLabel = if (snapshot.incomingLoaded >= 0) "Clip_${snapshot.incomingLoaded + 1}" else "none"
        val duration = snapshot.outputDurationMs
        val rev = try { p.debugTimelineForReport.reversed } catch (_: Throwable) { false }
        if (!recording) {
            val elapsedMs = if (lastTickNs == 0L) 0L else (now - lastTickNs) / 1_000_000L
            val current = target
            val jumped = lastOutputMs != Long.MIN_VALUE && (
                if (rev) {
                    out > lastOutputMs + SEEK_BACK_MS || out < lastOutputMs - elapsedMs - SEEK_FORWARD_MS
                } else {
                    out < lastOutputMs - SEEK_BACK_MS || out > lastOutputMs + elapsedMs + SEEK_FORWARD_MS
                }
                )
            val passedTarget = current != null && (
                if (rev) out < current.joinMs - END_AFTER_MS else out > current.joinMs + END_AFTER_MS
                )
            if (current == null || jumped || passedTarget) {
                target = nextJoin(p, out)
            }
            val t = target
            val inWindow = t != null && (
                if (rev) {
                    out <= t.joinMs + LEAD_MS && out >= t.joinMs - LEAD_MS
                } else {
                    out >= t.joinMs - LEAD_MS && out <= t.joinMs + LEAD_MS
                }
                )
            if (t != null && inWindow) {
                recording = true
                samples.clear()
                frames.clear()
                samples.add(sample(p, snapshot, now))
                joinMs = t.joinMs
                junction = t.junction
                transitionLabel = t.transitionLabel
                durationMsAtJoin = t.durationMs
                joinFromClip = t.fromClip
                joinToClip = t.toClip
                clipCount = t.clipCount
                speed = t.speed
                recordStartNs = now
                endTicks = 0
                captureFrames = true
                status = "recording…"
            } else {
                val atEnd = duration > 0L && (if (rev) out <= END_MARGIN_MS else out >= duration - END_MARGIN_MS)
                if (atEnd) endTicks++ else endTicks = 0
                if (endTicks >= END_TICKS) {
                    finishRecording(p, noJoinReason = "playback ended before a join", reportNoJoin = true)
                    return
                }
            }
            lastOutputMs = out
            lastTickNs = now
            return
        }
        // Recording: from 450 ms before the join to 650 ms after it, in playback direction.
        val abortBack = if (rev) {
            out > joinMs + LEAD_MS + ABORT_BACK_MS
        } else {
            out < joinMs - LEAD_MS - ABORT_BACK_MS
        }
        if (abortBack) {
            // A seek back before the window: drop this pass and wait for the next join.
            recording = false
            captureFrames = false
            samples.clear()
            frames.clear()
            target = nextJoin(p, out)
            lastOutputMs = out
            lastTickNs = now
            status = "recording…"
            return
        }
        samples.add(sample(p, snapshot, now))
        val passedEnd = if (rev) out < joinMs - END_AFTER_MS else out > joinMs + END_AFTER_MS
        if (passedEnd || samples.size >= MAX_SAMPLES) {
            finishRecording(p, noJoinReason = null, reportNoJoin = false)
            return
        }
        lastOutputMs = out
        lastTickNs = now
    }

    private fun nextJoin(p: EditorPreviewPlayer, outMs: Long): JoinTarget? {
        return try {
            val timeline = p.debugTimelineForReport
            val n = timeline.segmentCount
            if (n < 2) return null
            val joins = ArrayList<JoinTarget>(n - 1)
            for (gap in 0 until n - 1) {
                val tr = try { p.debugTransitionForReport(gap) } catch (_: Throwable) { null }
                val range = timeline.transitionOutputRange(gap)
                if (!range.isEmpty()) {
                    val dur = (range.last - range.first).coerceAtLeast(0L)
                    joins.add(
                        JoinTarget(
                            joinMs = range.first,
                            junction = "fade",
                            transitionLabel = tr?.kind?.name ?: "TRANSITION",
                            durationMs = dur,
                            fromClip = gap,
                            toClip = gap + 1,
                            clipCount = n,
                            speed = timeline.speed,
                            reversed = timeline.reversed,
                        ),
                    )
                } else {
                    val cut = timeline.cutOutputMs(gap) ?: continue
                    val label = if (tr != null && tr.isEffect) "cut(effect:${tr.effect})" else "cut"
                    joins.add(
                        JoinTarget(
                            joinMs = cut,
                            junction = "plain",
                            transitionLabel = label,
                            durationMs = 0L,
                            fromClip = gap,
                            toClip = gap + 1,
                            clipCount = n,
                            speed = timeline.speed,
                            reversed = timeline.reversed,
                        ),
                    )
                }
            }
            if (joins.isEmpty()) {
                null
            } else if (timeline.reversed) {
                joins.sortedBy { it.joinMs }.lastOrNull { it.joinMs <= outMs }
            } else {
                joins.sortedBy { it.joinMs }.firstOrNull { it.joinMs >= outMs }
            }
        } catch (_: Throwable) {
            null
        }
    }

    @OptIn(UnstableApi::class)
    private fun sample(p: EditorPreviewPlayer, s: PreviewSnapshot, nowNs: Long): TickSample {
        val main = p.videoPlayer
        val inc = p.incomingPlayer
        val mainCounters = try { main.videoDecoderCounters } catch (_: Throwable) { null }
        val incCounters = try { inc.videoDecoderCounters } catch (_: Throwable) { null }
        return TickSample(
            wallNs = nowNs,
            outputMs = s.outputMs,
            segment = s.segment,
            incomingLoaded = s.incomingLoaded,
            incomingFileMs = s.incomingFileMs,
            transition = s.transition?.name ?: "-",
            mainState = main.playbackState,
            mainPositionMs = main.currentPosition,
            mainBufferedPositionMs = main.bufferedPosition,
            mainTotalBufferedMs = main.totalBufferedDuration,
            mainPlayWhenReady = main.playWhenReady,
            dropped = mainCounters?.droppedBufferCount ?: -1,
            rendered = mainCounters?.renderedOutputBufferCount ?: -1,
            skipped = mainCounters?.skippedOutputBufferCount ?: -1,
            incomingState = inc.playbackState,
            incomingPositionMs = inc.currentPosition,
            incomingBufferedPositionMs = inc.bufferedPosition,
            incomingTotalBufferedMs = inc.totalBufferedDuration,
            incomingPlayWhenReady = inc.playWhenReady,
            incomingDropped = incCounters?.droppedBufferCount ?: -1,
            incomingRendered = incCounters?.renderedOutputBufferCount ?: -1,
            incomingSkipped = incCounters?.skippedOutputBufferCount ?: -1,
        )
    }

    @OptIn(UnstableApi::class)
    private fun finishRecording(p: EditorPreviewPlayer, noJoinReason: String?, reportNoJoin: Boolean) {
        captureFrames = false
        val wasRecording = recording
        recording = false
        detachFrameListeners(p)
        armed = false
        probeOn = false
        val endNs = System.nanoTime()
        val hadJoin = wasRecording && joinMs >= 0L && samples.isNotEmpty()
        val sampleList = if (hadJoin) ArrayList(samples) else emptyList()
        val frameList = if (hadJoin) frames.toList().filter { it.wallNs in recordStartNs..endNs } else emptyList()
        val probeOut = probeLines.toList()
        val incomingOut = incomingLines.toList()
        val incomingSummary = incomingSummaryLine()
        val probeTruncated = probeCapHit
        val incomingTruncated = incomingCapHit
        val text = try {
            buildReportText(
                context = appContext,
                clipCount = if (hadJoin) clipCount else safeClipCount(p),
                speed = if (hadJoin) speed else safeSpeed(p),
                joinFromClip = joinFromClip,
                joinToClip = joinToClip,
                joinMs = if (hadJoin) joinMs else -1L,
                junction = if (hadJoin) junction else "cut",
                transitionLabel = if (hadJoin) transitionLabel else "cut",
                durationMs = if (hadJoin) durationMsAtJoin else 0L,
                samples = sampleList,
                frames = frameList,
                noJoinReason = if (hadJoin) null else (if (reportNoJoin) noJoinReason else null) ?: "no join crossed",
                probeLines = probeOut,
                incomingLines = incomingOut,
                incomingSummary = incomingSummary,
                probeTruncated = probeTruncated,
                incomingTruncated = incomingTruncated,
            )
        } catch (t: Throwable) {
            "JOIN-GAP-REPORT status=error message=${t.javaClass.simpleName}: ${t.message}".replace('\n', ' ')
        }
        report = text
        status = if (hadJoin) {
            val gap = try { analyze(sampleList, frameList, joinMs).maxGapMs } catch (_: Throwable) { null }
            if (gap != null) "report ready: ${oneDecimal(gap)} ms gap" else "report ready: no frames"
        } else {
            "no join seen"
        }
        samples.clear()
        frames.clear()
        probeLines.clear()
        incomingLines.clear()
        probeCapHit = false
        incomingCapHit = false
        lastOutputMsForEvents = -1L
        lastIncomingClipLabel = "none"
        target = null
        lastOutputMs = Long.MIN_VALUE
        lastTickNs = 0L
        endTicks = 0
    }

    @OptIn(UnstableApi::class)
    private fun finishWithError(p: EditorPreviewPlayer, t: Throwable) {
        captureFrames = false
        recording = false
        detachFrameListeners(p)
        armed = false
        probeOn = false
        val probeOut = probeLines.toList()
        val incomingOut = incomingLines.toList()
        val incomingSummary = incomingSummaryLine()
        val probeTruncated = probeCapHit
        val incomingTruncated = incomingCapHit
        val text = try {
            buildReportText(
                context = appContext,
                clipCount = safeClipCount(p),
                speed = safeSpeed(p),
                joinFromClip = joinFromClip,
                joinToClip = joinToClip,
                joinMs = -1L,
                junction = "cut",
                transitionLabel = "cut",
                durationMs = 0L,
                samples = emptyList(),
                frames = emptyList(),
                noJoinReason = "recorder error: ${t.javaClass.simpleName}: ${t.message}",
                probeLines = probeOut,
                incomingLines = incomingOut,
                incomingSummary = incomingSummary,
                probeTruncated = probeTruncated,
                incomingTruncated = incomingTruncated,
            )
        } catch (_: Throwable) {
            "JOIN-GAP-REPORT status=error message=${t.javaClass.simpleName}"
        }
        report = text
        status = "no join seen"
        samples.clear()
        frames.clear()
        probeLines.clear()
        incomingLines.clear()
        probeCapHit = false
        incomingCapHit = false
        lastOutputMsForEvents = -1L
        lastIncomingClipLabel = "none"
        target = null
        lastOutputMs = Long.MIN_VALUE
        endTicks = 0
    }

    private fun safeClipCount(p: EditorPreviewPlayer): Int = try {
        p.debugTimelineForReport.segmentCount
    } catch (_: Throwable) {
        0
    }

    private fun safeSpeed(p: EditorPreviewPlayer): Float = try {
        p.debugTimelineForReport.speed
    } catch (_: Throwable) {
        1f
    }

    /** Writes [report] to a cache file and opens the share sheet for it. */
    fun shareReport(context: Context) {
        val text = report ?: return
        try {
            val file = File(context.cacheDir, FILE_NAME)
            file.writeText(text)
            shareFile(context, file, "Share join-gap report")
        } catch (t: Throwable) {
            status = "share failed: ${t.javaClass.simpleName}"
        }
    }

    /** Copies [report] to the clipboard. */
    fun copyReport(context: Context) {
        val text = report ?: return
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Join-gap report", text))
        } catch (_: Throwable) {
        }
    }

    /**
     * Builds the plain-text report. Same shape as the CI test's lines:
     * a header, one JOIN-GAP summary, JOIN-GAP-RPT tick rows, JOIN-GAP-RPT-GAP gap rows
     * and the frame arrivals around the join. Never throws; thin data is said as such.
     */
    private fun buildReportText(
        context: Context?,
        clipCount: Int,
        speed: Float,
        joinFromClip: Int,
        joinToClip: Int,
        joinMs: Long,
        junction: String,
        transitionLabel: String,
        durationMs: Long,
        samples: List<TickSample>,
        frames: List<FrameRec>,
        noJoinReason: String?,
        probeLines: List<String> = emptyList(),
        incomingLines: List<String> = emptyList(),
        incomingSummary: String? = null,
        probeTruncated: Boolean = false,
        incomingTruncated: Boolean = false,
    ): String {
        val sb = StringBuilder()
        val hasJoin = joinMs >= 0L
        val time = try {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.ROOT).format(Date())
        } catch (_: Throwable) {
            "unknown"
        }
        val model = (Build.MODEL ?: "unknown").replace(' ', '_').ifEmpty { "unknown" }
        val version = try {
            @Suppress("DEPRECATION")
            context?.packageManager?.getPackageInfo(context.packageName, 0)?.versionName
        } catch (_: Throwable) {
            null
        } ?: "unknown"
        val joinLabel = if (hasJoin && joinFromClip >= 0 && joinToClip >= 0) {
            "Clip_${joinFromClip + 1}->Clip_${joinToClip + 1}"
        } else {
            "none"
        }
        sb.append("JOIN-GAP-REPORT")
            .append(" time=").append(time)
            .append(" device=").append(model)
            .append(" api=").append(Build.VERSION.SDK_INT)
            .append(" appVersion=").append(version)
            .append(" clips=").append(clipCount)
            .append(" speed=").append("%.2fx".format(Locale.ROOT, speed))
            .append(" join=").append(joinLabel)
            .append(" joinMs=").append(if (hasJoin) joinMs else -1L)
            .append(" junction=").append(if (hasJoin) junction else "cut")
            .append(" transition=").append(if (hasJoin) transitionLabel else "cut")
            .append(" durationMs=").append(if (hasJoin) durationMs else 0L)
            .append('\n')
        if (!hasJoin) {
            sb.append("JOIN-GAP maxGapMs=-1 junction=cut windowMs=$WINDOW_MS joinMs=-1 frames=0 framesMain=0 framesIncoming=0 note=no-join-crossed\n")
            sb.append("JOIN-GAP-RPT-NOTE ")
                .append((noJoinReason ?: "no join crossed").replace('\n', ' '))
                .append('\n')
            appendProbeSection(sb, probeLines, incomingLines, incomingSummary, probeTruncated, incomingTruncated)
            return sb.toString()
        }
        val analysis = analyze(samples, frames, joinMs)
        sb.append("JOIN-GAP maxGapMs=")
            .append(analysis.maxGapMs?.let { oneDecimal(it) } ?: "-1")
            .append(" junction=").append(junction)
            .append(" windowMs=").append(WINDOW_MS)
            .append(" joinMs=").append(joinMs)
            .append(" frames=").append(frames.size)
            .append(" framesMain=").append(analysis.framesMain)
            .append(" framesIncoming=").append(analysis.framesIncoming)
            .append(" windowFrames=").append(analysis.windowFrames)
            .append(" ticks=").append(samples.size)
            .append('\n')
        if (frames.isEmpty()) {
            sb.append("JOIN-GAP-RPT-NOTE no frames captured by VideoFrameMetadataListener\n")
        } else if (analysis.maxGapMs == null) {
            sb.append("JOIN-GAP-RPT-NOTE fewer than 2 frames in the ${WINDOW_MS}ms window\n")
        }
        sb.append("JOIN-GAP-RPT-NOTE preRoll=n/a (PreRollDecision is not on this branch)\n")
        sb.append("JOIN-GAP-RPT header columns=outputMs,relJoinMs,segment,incomingLoaded,incomingFileMs,transition,state,positionMs,bufferedPositionMs,totalBufferedMs,playWhenReady,dropped,rendered,skipped,incomingState,incomingPosMs,incomingBufferedPositionMs,incomingTotalBufferedMs,incomingPlayWhenReady,incomingDropped,incomingRendered,incomingSkipped\n")
        for (s in samples) {
            sb.append("JOIN-GAP-RPT")
                .append(" outputMs=").append(s.outputMs)
                .append(" relJoinMs=").append(s.outputMs - joinMs)
                .append(" segment=").append(s.segment)
                .append(" incomingLoaded=").append(s.incomingLoaded)
                .append(" incomingFileMs=").append(s.incomingFileMs)
                .append(" transition=").append(s.transition)
                .append(" state=").append(stateName(s.mainState))
                .append(" positionMs=").append(s.mainPositionMs)
                .append(" bufferedPositionMs=").append(s.mainBufferedPositionMs)
                .append(" totalBufferedMs=").append(s.mainTotalBufferedMs)
                .append(" playWhenReady=").append(s.mainPlayWhenReady)
                .append(" dropped=").append(s.dropped)
                .append(" rendered=").append(s.rendered)
                .append(" skipped=").append(s.skipped)
                .append(" incomingState=").append(stateName(s.incomingState))
                .append(" incomingPosMs=").append(s.incomingPositionMs)
                .append(" incomingBufferedPositionMs=").append(s.incomingBufferedPositionMs)
                .append(" incomingTotalBufferedMs=").append(s.incomingTotalBufferedMs)
                .append(" incomingPlayWhenReady=").append(s.incomingPlayWhenReady)
                .append(" incomingDropped=").append(s.incomingDropped)
                .append(" incomingRendered=").append(s.incomingRendered)
                .append(" incomingSkipped=").append(s.incomingSkipped)
                .append('\n')
        }
        for (g in analysis.largest) {
            sb.append("JOIN-GAP-RPT-GAP")
                .append(" fromUs=").append(g.from.presentationTimeUs)
                .append("->toUs=").append(g.to.presentationTimeUs)
                .append(" gapMs=").append(oneDecimal(g.gapMs))
                .append(" atOutputMs=").append(g.atOutputMs?.let { oneDecimal(it) } ?: "none")
                .append(" fromPlayer=").append(if (g.from.incoming) "incoming" else "main")
                .append(" toPlayer=").append(if (g.to.incoming) "incoming" else "main")
                .append('\n')
        }
        sb.append("JOIN-GAP-FRAMES header columns=relJoinMs,outputMs,presentationUs,player\n")
        val sortedSamples = samples.sortedBy { it.wallNs }
        var written = 0
        for (f in analysis.sortedFrames) {
            if (written >= MAX_FRAME_ROWS) break
            val outAt = outputAt(sortedSamples, f.wallNs)
            sb.append("JOIN-GAP-FRAME")
                .append(" relJoinMs=").append(outAt?.let { oneDecimal(it - joinMs) } ?: "none")
                .append(" outputMs=").append(outAt?.let { oneDecimal(it) } ?: "none")
                .append(" presentationUs=").append(f.presentationTimeUs)
                .append(" player=").append(if (f.incoming) "incoming" else "main")
                .append('\n')
            written++
        }
        if (analysis.sortedFrames.size > written) {
            sb.append("JOIN-GAP-RPT-NOTE frames truncated at $written of ${analysis.sortedFrames.size}\n")
        }
        appendProbeSection(sb, probeLines, incomingLines, incomingSummary, probeTruncated, incomingTruncated)
        return sb.toString()
    }

    private fun appendProbeSection(
        sb: StringBuilder,
        probeLines: List<String>,
        incomingLines: List<String>,
        incomingSummary: String?,
        probeTruncated: Boolean,
        incomingTruncated: Boolean,
    ) {
        sb.append("JOIN-GAP-PROBE header blockMsGt=").append(BLOCK_MS)
            .append(" callMsGt=").append(CALL_MS)
            .append(" maxBlockCallLines=").append(MAX_BLOCK_CALL_LINES)
            .append(" maxIncomingLines=").append(MAX_INCOMING_LINES)
            .append(" maxFrameLines=").append(MAX_FRAME_LINES)
            .append(" blockCallTruncated=").append(if (probeTruncated) 1 else 0)
            .append(" incomingTruncated=").append(if (incomingTruncated) 1 else 0)
            .append('\n')
        for (line in probeLines) sb.append(line).append('\n')
        for (line in incomingLines) sb.append(line).append('\n')
        if (incomingSummary != null) sb.append(incomingSummary).append('\n')
    }

    private fun analyze(samples: List<TickSample>, frames: List<FrameRec>, joinMs: Long): Analysis {
        val sortedFrames = frames.sortedBy { it.wallNs }
        val framesMain = sortedFrames.count { !it.incoming }
        val framesIncoming = sortedFrames.count { it.incoming }
        val sortedSamples = samples.sortedBy { it.wallNs }
        val windowFrom = joinMs - WINDOW_MS
        val windowTo = joinMs + WINDOW_MS
        var windowFrames = 0
        var maxGap: Double? = null
        var widest: FrameGap? = null
        val gaps = ArrayList<FrameGap>()
        for (i in sortedFrames.indices) {
            val out = outputAt(sortedSamples, sortedFrames[i].wallNs)
            if (out != null && out >= windowFrom && out <= windowTo) windowFrames++
            if (i == 0) continue
            val from = sortedFrames[i - 1]
            val to = sortedFrames[i]
            val gapMs = (to.wallNs - from.wallNs) / 1_000_000.0
            if (gapMs < 0.0) continue
            val toOut = outputAt(sortedSamples, to.wallNs)
            val fromOut = outputAt(sortedSamples, from.wallNs)
            val inWindow = toOut != null && fromOut != null &&
                maxOf(toOut, fromOut) >= windowFrom && minOf(toOut, fromOut) <= windowTo
            if (inWindow) {
                val g = FrameGap(from, to, gapMs, toOut)
                gaps.add(g)
                if (maxGap == null || gapMs > maxGap) {
                    maxGap = gapMs
                    widest = g
                }
            }
        }
        return Analysis(
            maxGapMs = maxGap,
            widest = widest,
            largest = gaps.sortedByDescending { it.gapMs }.take(MAX_GAP_LINES),
            framesMain = framesMain,
            framesIncoming = framesIncoming,
            windowFrames = windowFrames,
            sortedFrames = sortedFrames,
        )
    }

    private fun outputAt(sortedSamples: List<TickSample>, wallNs: Long): Double? {
        if (sortedSamples.isEmpty()) return null
        if (wallNs <= sortedSamples.first().wallNs) return sortedSamples.first().outputMs.toDouble()
        if (wallNs >= sortedSamples.last().wallNs) return sortedSamples.last().outputMs.toDouble()
        var lo = 0
        var hi = sortedSamples.size - 1
        while (hi - lo > 1) {
            val mid = (lo + hi) / 2
            if (sortedSamples[mid].wallNs <= wallNs) lo = mid else hi = mid
        }
        val a = sortedSamples[lo]
        val b = sortedSamples[hi]
        val span = (b.wallNs - a.wallNs).toDouble()
        if (span <= 0.0) return a.outputMs.toDouble()
        val f = (wallNs - a.wallNs) / span
        return a.outputMs + (b.outputMs - a.outputMs) * f
    }

    private fun stateName(state: Int): String = when (state) {
        Player.STATE_IDLE -> "IDLE"
        Player.STATE_BUFFERING -> "BUFFERING"
        Player.STATE_READY -> "READY"
        Player.STATE_ENDED -> "ENDED"
        else -> "STATE_$state"
    }

    private fun oneDecimal(v: Double): String = String.format(Locale.ROOT, "%.1f", v)

    private fun twoDecimal(v: Float): String = String.format(Locale.ROOT, "%.2f", v)

    private const val LEAD_MS = 450L
    private const val WINDOW_MS = 250L
    private const val POST_MS = 400L
    private const val END_AFTER_MS = WINDOW_MS + POST_MS
    private const val ABORT_BACK_MS = 250L
    private const val SEEK_BACK_MS = 150L
    private const val SEEK_FORWARD_MS = 400L
    private const val END_MARGIN_MS = 40L
    private const val END_TICKS = 15
    private const val MAX_SAMPLES = 4_000
    private const val MAX_FRAMES = 2_000
    private const val MAX_GAP_LINES = 8
    private const val MAX_FRAME_ROWS = 400
    private const val BLOCK_MS = 40.0
    private const val CALL_MS = 8.0
    private const val MAX_BLOCK_CALL_LINES = 200
    private const val MAX_INCOMING_LINES = 100
    private const val MAX_FRAME_LINES = 20
    private const val FILE_NAME = "join-gap-report.txt"
}
