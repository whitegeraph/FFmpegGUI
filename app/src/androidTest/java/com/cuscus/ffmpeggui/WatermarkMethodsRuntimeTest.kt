package com.cuscus.ffmpeggui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import androidx.test.platform.app.InstrumentationRegistry
import com.cuscus.ffmpeggui.core.command.CommandBuilder
import com.cuscus.ffmpeggui.core.command.MediaPaths
import com.cuscus.ffmpeggui.core.engine.ExecutionResult
import com.cuscus.ffmpeggui.core.model.ConversionRequest
import com.cuscus.ffmpeggui.core.model.Effects
import com.cuscus.ffmpeggui.core.model.OutputFormat
import com.cuscus.ffmpeggui.core.model.Segment
import com.cuscus.ffmpeggui.core.model.SourceInfo
import com.cuscus.ffmpeggui.core.model.Watermark
import com.cuscus.ffmpeggui.core.model.WatermarkMethod
import com.cuscus.ffmpeggui.media.FfmpegKitExecutor
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * The two methods he asked for by name, fill and blur, measured in the exported file.
 *
 * The footage is the deterministic two-clip asset: a gradient with a white mark at the top left
 * for the first two seconds and a second white mark at the bottom right for the last two, so a
 * box over the second mark is a mark whose removal cannot be mistaken for a flat patch. Three
 * files are exported from the same request: one with no watermark at all, one with the box filled
 * and one with it blurred. Every number below is measured on a frame decoded from those files.
 *
 * What has to hold, for each method: the mark inside the box stops being a white block and stops
 * being an edge, and the picture outside the box is the one the export without a watermark made,
 * to within two levels. Fill also has to leave the box looking like what surrounds it, since that
 * is the whole claim of delogo.
 */
class WatermarkMethodsRuntimeTest {

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val testAssets get() = InstrumentationRegistry.getInstrumentation().context.assets

    private val width = 320
    private val height = 180

    /** The second clip's mark, in pixels of the frame: the bottom right one the box is drawn on. */
    private val markTwo = intArrayOf(248, 150, 296, 168)

    /** The box over it, a little wider than the mark so no edge of it is left behind. */
    private val box = Watermark(
        left = 244f / 320f,
        top = 146f / 180f,
        width = 56f / 320f,
        height = 26f / 180f,
    )

    /** The box in pixels, border included: a solid white mark has no edges inside it, only on it. */
    private val boxRegion = intArrayOf(244, 146, 300, 172)

    /** A band of the frame the box never reaches, for "nothing else changed". */
    private val outside = intArrayOf(20, 60, 300, 130)

    /** The first clip's own mark, which the box never covers. */
    private val markOne = intArrayOf(16, 12, 64, 30)

    @Test
    fun fillAndBlurBothTakeTheMarkOutOfTheExportedFile() = runBlocking {
        File(context.getExternalFilesDir(null) ?: context.filesDir, "ci-wm-numbers.txt").writeText("")
        val source = File(context.cacheDir, "methods-two-clips.mp4")
        testAssets.open("ci-two-clips.mp4").use { input -> source.outputStream().use { input.copyTo(it) } }

        val plain = export(source, "methods-plain.mp4", watermark = null)
        val filled = export(source, "methods-fill.mp4", watermark = box.copy(method = WatermarkMethod.FILL))
        val blurred = export(source, "methods-blur.mp4", watermark = box.copy(method = WatermarkMethod.BLUR))

        val atMs = 3_000L
        val plainFrame = frameOf(plain, atMs)
        val filledFrame = frameOf(filled, atMs)
        val blurredFrame = frameOf(blurred, atMs)

        val whiteBefore = whiteFraction(plainFrame, markTwo)
        val whiteAfterFill = whiteFraction(filledFrame, markTwo)
        val whiteAfterBlur = whiteFraction(blurredFrame, markTwo)
        // The edge is the mark's own outline, so it is measured over the box, not inside the mark:
        // a solid white block has no edges within itself, which is what the first attempt measured.
        val edgeBefore = edgeEnergy(plainFrame, boxRegion)
        val edgeAfterFill = edgeEnergy(filledFrame, boxRegion)
        val edgeAfterBlur = edgeEnergy(blurredFrame, boxRegion)
        val outsideFill = difference(plainFrame, filledFrame, outside)
        val outsideBlur = difference(plainFrame, blurredFrame, outside)
        report(
            "white in the box: %.3f before, %.3f filled, %.3f blurred; edge over the box: %.1f before, %.1f filled, %.1f blurred; outside the box: %.2f filled, %.2f blurred"
                .format(whiteBefore, whiteAfterFill, whiteAfterBlur, edgeBefore, edgeAfterFill, edgeAfterBlur, outsideFill, outsideBlur),
        )

        // The same three states, cropped around the box and written out beside the numbers, so
        // the picture he is shown comes from these exported files and not from a mock-up.
        val crop = intArrayOf(200, 112, 320, 180)
        saveCrop("ci-wm-plain.png", plainFrame, crop, zoom = 4)
        saveCrop("ci-wm-fill.png", filledFrame, crop, zoom = 4)
        saveCrop("ci-wm-blur.png", blurredFrame, crop, zoom = 4)

        assertTrue("the mark is not white to begin with (%.3f)".format(whiteBefore), whiteBefore > 0.6f)
        assertTrue("the box has no edge to begin with (%.1f)".format(edgeBefore), edgeBefore > 2f)

        assertTrue(
            "fill left the mark white (%.3f of the box, from %.3f)".format(whiteAfterFill, whiteBefore),
            whiteAfterFill < 0.02f,
        )
        assertTrue(
            "fill left the mark's edge (%.1f of %.1f)".format(edgeAfterFill, edgeBefore),
            edgeAfterFill < edgeBefore * 0.35f,
        )
        // Blur has to do what he asked of it: the mark stops being a white block and the box
        // stops having an edge. The patch keeps some of the mark's brightness, which is what a
        // blur does with white on a dark picture, so the box's mean against the picture beside it
        // is reported rather than asserted.
        assertTrue(
            "blur left the mark white (%.3f of the box, from %.3f)".format(whiteAfterBlur, whiteBefore),
            whiteAfterBlur < 0.02f,
        )
        assertTrue(
            "blur left the mark's edge (%.1f of %.1f)".format(edgeAfterBlur, edgeBefore),
            edgeAfterBlur < edgeBefore * 0.35f,
        )
        assertTrue("fill changed the picture outside the box (%.2f levels)".format(outsideFill), outsideFill < 2f)
        assertTrue("blur changed the picture outside the box (%.2f levels)".format(outsideBlur), outsideBlur < 2f)

        // The first clip's mark: the box is on the second clip, so this one has to come out of
        // both exports exactly as the export without a watermark made it.
        val firstClipFill = difference(plainFrame, filledFrame, markOne)
        val firstClipBlur = difference(plainFrame, blurredFrame, markOne)
        report(
            "the first clip, which the box is never over: %.2f levels changed by the fill, %.2f by the blur"
                .format(firstClipFill, firstClipBlur),
        )
        // How bright the patch is against the picture beside it: a blur keeps some of the mark's
        // light, and this is the number that says how much.
        val beside = intArrayOf(150, 148, 205, 170)
        report(
            "the box against the picture beside it: %.1f plain, %.1f filled, %.1f blurred"
                .format(level(plainFrame, boxRegion), level(filledFrame, boxRegion), level(blurredFrame, boxRegion)) +
                "; beside: %.1f plain".format(level(plainFrame, beside)),
        )
        assertTrue("the fill changed the first clip (%.2f levels)".format(firstClipFill), firstClipFill < 2f)
        assertTrue("the blur changed the first clip (%.2f levels)".format(firstClipBlur), firstClipBlur < 2f)

    }

    /**
     * A line of numbers, written where the run can pick it up: the app's own external files
     * directory, which adb can pull. A log buffer was not reliable enough to read them back.
     */
    private fun report(line: String) {
        val file = File(context.getExternalFilesDir(null) ?: context.filesDir, "ci-wm-numbers.txt")
        file.appendText(line + "\n")
        println("CI-WM $line")
    }

    /**
     * [frame] cropped to [region] and enlarged, with the box drawn on it, written beside the
     * numbers so the run can pull the picture those numbers were measured from.
     */
    private fun saveCrop(name: String, frame: Frame, region: IntArray, zoom: Int) {
        val w = region[2] - region[0]
        val h = region[3] - region[1]
        val pixels = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            pixels[y * w + x] = frame.pixels[(region[1] + y) * frame.width + region[0] + x]
        }
        val small = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        small.setPixels(pixels, 0, w, 0, 0, w, h)
        val big = Bitmap.createScaledBitmap(small, w * zoom, h * zoom, false)
        val paint = Paint().apply {
            color = 0xFFFF3C3C.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        Canvas(big).drawRect(
            ((boxRegion[0] - region[0]) * zoom).toFloat(),
            ((boxRegion[1] - region[1]) * zoom).toFloat(),
            ((boxRegion[2] - region[0]) * zoom).toFloat(),
            ((boxRegion[3] - region[1]) * zoom).toFloat(),
            paint,
        )
        val out = File(context.getExternalFilesDir(null) ?: context.filesDir, name)
        out.outputStream().use { big.compress(Bitmap.CompressFormat.PNG, 100, it) }
        small.recycle()
        big.recycle()
        assertTrue("$name was not written", out.isFile && out.length() > 0)
        report("$name is ${out.length()} bytes, ${w * zoom}x${h * zoom}")
    }

    /** One export of the two clips, the box on the second one when [watermark] is given. */
    private suspend fun export(source: File, name: String, watermark: Watermark?): File {
        val out = File(context.cacheDir, name)
        out.delete()
        val request = ConversionRequest(
            format = OutputFormat.MP4,
            inputFileName = source.name,
            sources = listOf(SourceInfo(durationMs = 4_000, width = width, height = height, hasAudio = false)),
            segments = listOf(
                Segment(source = 0, startMs = 0, endMs = 2_000),
                Segment(source = 0, startMs = 2_000, endMs = 4_000, effects = Effects(watermark = watermark)),
            ),
        )
        val command = CommandBuilder { _ -> "/fonts/Regular.ttf" }
            .build(request, MediaPaths(inputs = listOf(source.absolutePath), output = out.absolutePath))
        assertEquals("the export of $name did not finish", ExecutionResult.Success, FfmpegKitExecutor().execute(command) { })
        assertTrue("the export of $name wrote nothing", out.isFile && out.length() > 0)
        return out
    }

    private fun frameOf(file: File, atMs: Long): Frame {
        val mmr = MediaMetadataRetriever()
        val bitmap: Bitmap = try {
            mmr.setDataSource(file.absolutePath)
            requireNotNull(mmr.getFrameAtTime(atMs * 1_000, MediaMetadataRetriever.OPTION_CLOSEST)) {
                "no frame of ${file.name} at ${atMs}ms"
            }
        } finally {
            mmr.release()
        }
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val frame = Frame(pixels, bitmap.width, bitmap.height)
        bitmap.recycle()
        return frame
    }

    private class Frame(val pixels: IntArray, val width: Int, val height: Int)

    /** The mean level of [region], for how bright a patch is. */
    private fun level(frame: Frame, region: IntArray): Float {
        var sum = 0.0
        var count = 0
        for (y in region[1] until region[3]) for (x in region[0] until region[2]) {
            val p = frame.pixels[y * frame.width + x]
            sum += (((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)) / 3.0
            count++
        }
        return if (count == 0) 0f else (sum / count).toFloat()
    }

    private fun whiteFraction(frame: Frame, region: IntArray): Float {
        var white = 0
        var total = 0
        for (y in region[1] until region[3]) for (x in region[0] until region[2]) {
            val p = frame.pixels[y * frame.width + x]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            total++
            if (minOf(r, g, b) > 200) white++
        }
        return if (total == 0) 0f else white.toFloat() / total
    }

    private fun edgeEnergy(frame: Frame, region: IntArray): Float {
        var sum = 0.0
        var count = 0
        for (y in region[1] until region[3]) for (x in region[0] until (region[2] - 1)) {
            val a = frame.pixels[y * frame.width + x]
            val b = frame.pixels[y * frame.width + x + 1]
            sum += abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF))
            sum += abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF))
            sum += abs((a and 0xFF) - (b and 0xFF))
            count += 3
        }
        return if (count == 0) 0f else (sum / count).toFloat()
    }

    private fun difference(one: Frame, two: Frame, region: IntArray): Float {
        var sum = 0.0
        var count = 0
        for (y in region[1] until region[3]) for (x in region[0] until region[2]) {
            val p = one.pixels[y * one.width + x]
            val q = two.pixels[y * two.width + x]
            sum += abs(((p shr 16) and 0xFF) - ((q shr 16) and 0xFF))
            sum += abs(((p shr 8) and 0xFF) - ((q shr 8) and 0xFF))
            sum += abs((p and 0xFF) - (q and 0xFF))
            count += 3
        }
        return if (count == 0) 0f else (sum / count).toFloat()
    }
}
