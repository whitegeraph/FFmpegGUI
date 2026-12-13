package com.cuscus.ffmpeggui

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.cuscus.ffmpeggui.core.command.CommandBuilder
import com.cuscus.ffmpeggui.core.command.MediaPaths
import com.cuscus.ffmpeggui.core.engine.ExecutionResult
import com.cuscus.ffmpeggui.core.model.ColorSettings
import com.cuscus.ffmpeggui.core.model.ConversionRequest
import com.cuscus.ffmpeggui.core.model.Effects
import com.cuscus.ffmpeggui.core.model.OutputFormat
import com.cuscus.ffmpeggui.core.model.Segment
import com.cuscus.ffmpeggui.core.model.SourceInfo
import com.cuscus.ffmpeggui.core.model.Transition
import com.cuscus.ffmpeggui.core.model.TransitionKind
import com.cuscus.ffmpeggui.core.time.joinedDurationMs
import com.cuscus.ffmpeggui.media.FfmpegKitExecutor
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * A transition between two clips, on the real engine: does the file the app exports actually
 * carry it?
 *
 * Two clips of two seconds, one giving way to the other with a 600 ms fade. The model says the
 * joined video is that much shorter (the clips overlap for the fade), so the fade runs from
 * 1400 ms to 2000 ms of the export. Three frames are then measured in the exported file itself:
 * before the fade, in the middle of it, and after it. A fade that lives only in the UI leaves
 * the middle frame looking like one of the two clips; a fade that reached the file leaves it
 * looking like neither, and like their mix.
 */
class TransitionRuntimeTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private val width = 320
    private val height = 180

    private val fadeMs = 600L
    private val clipMs = 2_000L

    @Test
    fun theFadeReachesTheFileAndTheJoinedVideoIsShorter() = runBlocking {
        val source = File(context.cacheDir, "transition-two-clips.mp4")
        instrumentation.context.assets.open("ci-two-clips.mp4").use { input ->
            source.outputStream().use { input.copyTo(it) }
        }
        val out = File(context.cacheDir, "transition-fade.mp4")
        out.delete()

        val request = ConversionRequest(
            format = OutputFormat.MP4,
            inputFileName = source.name,
            sources = listOf(SourceInfo(durationMs = 4_000, width = width, height = height, hasAudio = false)),
            segments = listOf(
                Segment(source = 0, startMs = 0, endMs = clipMs, effects = Effects(transition = Transition(TransitionKind.FADE, fadeMs))),
                // The second clip is made clearly darker than the first: the two halves of the
                // asset look too much alike for a fade between them to be measurable.
                Segment(
                    source = 0,
                    startMs = clipMs,
                    endMs = 4_000,
                    effects = Effects(color = ColorSettings(brightness = -0.45f)),
                ),
            ),
        )

        // What the editor promises before anything runs: the clips overlap, so the video is
        // shorter than the two of them by the length of the fade.
        val promised = requireNotNull(request.joinedDurationMs())
        println("CI-TRANSITION the editor says the joined video is ${promised}ms (two clips of $clipMs less the $fadeMs fade)")
        assertEquals("the model does not take the fade out of the length", 2 * clipMs - fadeMs, promised)

        val command = CommandBuilder { _ -> "/fonts/Regular.ttf" }
            .build(request, MediaPaths(inputs = listOf(source.absolutePath), output = out.absolutePath))
        val result = FfmpegKitExecutor().execute(command) { }
        assertEquals("the export did not finish", ExecutionResult.Success, result)
        assertTrue("the export wrote nothing", out.isFile && out.length() > 0)

        val lengthMs = durationOf(out)
        println("CI-TRANSITION the exported file is ${lengthMs}ms long")
        assertTrue(
            "the file is ${lengthMs}ms, not the ${promised}ms the editor promised: the fade did not shorten it",
            abs(lengthMs - promised) <= 150,
        )

        val fadeStart = clipMs - fadeMs
        val beforeCut = pixelsAt(out, fadeStart / 2)
        val middle = pixelsAt(out, fadeStart + fadeMs / 2)
        val afterCut = pixelsAt(out, fadeStart + fadeMs + 600)

        val clipsDiffer = difference(beforeCut, afterCut)
        val middleFromFirst = difference(middle, beforeCut)
        val middleFromSecond = difference(middle, afterCut)
        val middleFromMix = difference(middle, mix(beforeCut, afterCut))
        println(
            "CI-TRANSITION levels: the two clips differ by %.1f; the middle of the fade is %.1f from the first, %.1f from the second, and %.1f from their mix"
                .format(clipsDiffer, middleFromFirst, middleFromSecond, middleFromMix),
        )

        assertTrue(
            "the two clips look the same (%.1f), so this file cannot show a fade".format(clipsDiffer),
            clipsDiffer > 25f,
        )
        assertTrue(
            "the middle of the fade looks like the first clip (%.1f): the fade is not in the file".format(middleFromFirst),
            middleFromFirst > 8f,
        )
        assertTrue(
            "the middle of the fade looks like the second clip (%.1f): the fade is not in the file".format(middleFromSecond),
            middleFromSecond > 8f,
        )
        assertTrue(
            "the middle of the fade (%.1f from the mix) is not a mix of the two clips".format(middleFromMix),
            middleFromMix < minOf(middleFromFirst, middleFromSecond) * 0.6f,
        )

        // And it is a fade, not a jump: sampled across the fade, the picture has to become
        // less like the first clip and more like the second, step by step.
        val steps = listOf(60L, fadeMs / 2, fadeMs - 60L).map { pixelsAt(out, fadeStart + it) }
        val fromFirst = steps.map { difference(it, beforeCut) }
        val fromSecond = steps.map { difference(it, afterCut) }
        println("CI-TRANSITION across the fade, from the first clip: ${fromFirst.joinToString { "%.1f".format(it) }}; from the second: ${fromSecond.joinToString { "%.1f".format(it) }}")
        assertTrue(
            "the picture does not move away from the first clip across the fade: $fromFirst",
            fromFirst[0] < fromFirst[1] && fromFirst[1] < fromFirst[2],
        )
        assertTrue(
            "the picture does not move towards the second clip across the fade: $fromSecond",
            fromSecond[0] > fromSecond[1] && fromSecond[1] > fromSecond[2],
        )
    }

    /**
     * The same question for a kind FFmpeg does not have by name: those are drawn from the recipe
     * layer as xfade's custom expression, and they are the ones most likely to exist in the UI
     * only. A whip pans rather than mixes, so what is asserted is that the middle of the join is
     * neither clip - not that it is their average.
     */
    @Test
    fun aDrawnKindReachesTheFileToo() = runBlocking {
        val source = File(context.cacheDir, "transition-two-clips.mp4")
        if (!source.isFile) {
            instrumentation.context.assets.open("ci-two-clips.mp4").use { input ->
                source.outputStream().use { input.copyTo(it) }
            }
        }
        val out = File(context.cacheDir, "transition-whip.mp4")
        out.delete()
        val request = ConversionRequest(
            format = OutputFormat.MP4,
            inputFileName = source.name,
            sources = listOf(SourceInfo(durationMs = 4_000, width = width, height = height, hasAudio = false)),
            segments = listOf(
                Segment(source = 0, startMs = 0, endMs = clipMs, effects = Effects(transition = Transition(TransitionKind.WHIP_LEFT, fadeMs))),
                Segment(
                    source = 0,
                    startMs = clipMs,
                    endMs = 4_000,
                    effects = Effects(color = ColorSettings(brightness = -0.45f)),
                ),
            ),
        )
        val promised = requireNotNull(request.joinedDurationMs())
        val command = CommandBuilder { _ -> "/fonts/Regular.ttf" }
            .build(request, MediaPaths(inputs = listOf(source.absolutePath), output = out.absolutePath))
        assertEquals("the export did not finish", ExecutionResult.Success, FfmpegKitExecutor().execute(command) { })
        assertTrue("the export wrote nothing", out.isFile && out.length() > 0)
        val lengthMs = durationOf(out)
        println("CI-TRANSITION whip: the editor says ${promised}ms, the file is ${lengthMs}ms")
        assertTrue("the file is ${lengthMs}ms, not the ${promised}ms promised", abs(lengthMs - promised) <= 150)

        val fadeStart = clipMs - fadeMs
        val beforeCut = pixelsAt(out, fadeStart / 2)
        val middle = pixelsAt(out, fadeStart + fadeMs / 2)
        val afterCut = pixelsAt(out, fadeStart + fadeMs + 600)
        val clipsDiffer = difference(beforeCut, afterCut)
        val middleFromFirst = difference(middle, beforeCut)
        val middleFromSecond = difference(middle, afterCut)
        println(
            "CI-TRANSITION whip: the clips differ by %.1f; the middle is %.1f from the first and %.1f from the second"
                .format(clipsDiffer, middleFromFirst, middleFromSecond),
        )
        assertTrue("the two clips look the same (%.1f)".format(clipsDiffer), clipsDiffer > 25f)
        assertTrue(
            "the middle of the whip is the first clip (%.1f): the drawn kind is not in the file".format(middleFromFirst),
            middleFromFirst > 8f,
        )
        assertTrue(
            "the middle of the whip is the second clip (%.1f): the drawn kind is not in the file".format(middleFromSecond),
            middleFromSecond > 8f,
        )
    }

    private fun durationOf(file: File): Long {
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(file.absolutePath)
            return mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: -1L
        } finally {
            mmr.release()
        }
    }

    private fun pixelsAt(file: File, atMs: Long): IntArray {
        val mmr = MediaMetadataRetriever()
        val frame: Bitmap = try {
            mmr.setDataSource(file.absolutePath)
            requireNotNull(mmr.getFrameAtTime(atMs * 1_000, MediaMetadataRetriever.OPTION_CLOSEST)) {
                "no frame of ${file.name} at ${atMs}ms"
            }
        } finally {
            mmr.release()
        }
        val pixels = IntArray(frame.width * frame.height)
        frame.getPixels(pixels, 0, frame.width, 0, 0, frame.width, frame.height)
        frame.recycle()
        return pixels
    }

    private fun difference(a: IntArray, b: IntArray): Float {
        require(a.size == b.size) { "frames of different sizes" }
        var sum = 0.0
        for (i in a.indices) {
            val p = a[i]
            val q = b[i]
            sum += abs(((p shr 16) and 0xFF) - ((q shr 16) and 0xFF))
            sum += abs(((p shr 8) and 0xFF) - ((q shr 8) and 0xFF))
            sum += abs((p and 0xFF) - (q and 0xFF))
        }
        return (sum / (a.size * 3)).toFloat()
    }

    private fun mix(a: IntArray, b: IntArray): IntArray {
        require(a.size == b.size) { "frames of different sizes" }
        return IntArray(a.size) { i ->
            val p = a[i]
            val q = b[i]
            val r = (((p shr 16) and 0xFF) + ((q shr 16) and 0xFF)) / 2
            val g = (((p shr 8) and 0xFF) + ((q shr 8) and 0xFF)) / 2
            val b0 = ((p and 0xFF) + (q and 0xFF)) / 2
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b0
        }
    }

    private companion object {
        const val TAG = "CI-TRANSITION"
    }
}
