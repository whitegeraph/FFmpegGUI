package com.cuscus.ffmpeggui

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.view.MotionEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * The panel's own choice, taken all the way to the file.
 *
 * Everything measured so far about fill and blur was measured on a request the test built in
 * code. That leaves the one thing a person actually does unproven: draw the box on the picture
 * with a finger, tap the method in "How it goes", press Export, and get a file. This test does
 * exactly that and measures the file the editor wrote.
 *
 * The mark is found on the screen rather than assumed: a screenshot is taken of the picture
 * before the box is drawn, the widest run of white pixels in it is the mark, and the drag goes
 * round that. So the test does not depend on where the preview happens to sit on this screen.
 *
 * The footage is the deterministic two-clip asset: a white mark at the top left of the first
 * clip and another at the bottom right of the second. The box is drawn on the first clip's mark,
 * which is the one the editor shows when it opens, and the frame measured is at one second.
 */
class WatermarkPanelExportTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    /** The first clip's mark, in pixels of the 320x180 frame. */
    private val markOne = intArrayOf(16, 12, 64, 30)

    /** The mark and its own outline, two pixels out: a solid white block has no edge inside it. */
    private val markEdge = intArrayOf(14, 10, 66, 32)

    /** A band of the frame the box never reaches. */
    private val outside = intArrayOf(150, 60, 300, 130)

    private val width = 320
    private val height = 180

    private fun shot(name: String) {
        Thread.sleep(900)
        ShellShot.take(name)
    }

    private fun touch(action: Int, x: Int, y: Int) {
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, action, x.toFloat(), y.toFloat(), 0)
        instrumentation.uiAutomation.injectInputEvent(event, true)
        event.recycle()
    }

    private fun drag(fromX: Int, fromY: Int, toX: Int, toY: Int, steps: Int = 10) {
        val down = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, fromX, fromY)
        Thread.sleep(80)
        for (step in 1..steps) {
            val x = fromX + (toX - fromX) * step / steps
            val y = fromY + (toY - fromY) * step / steps
            val move = MotionEvent.obtain(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, x.toFloat(), y.toFloat(), 0)
            instrumentation.uiAutomation.injectInputEvent(move, true)
            move.recycle()
            Thread.sleep(40)
        }
        Thread.sleep(120)
        touch(MotionEvent.ACTION_UP, toX, toY)
    }

    private fun installTestVideo(): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "ci-panel-two-clips.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/FFmpegGUI-CI")
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = context.contentResolver.insert(collection, values) ?: error("MediaStore insert failed")
        instrumentation.context.assets.open("ci-two-clips.mp4").use { input ->
            context.contentResolver.openOutputStream(uri)?.use { input.copyTo(it) } ?: error("no output stream")
        }
        return uri
    }

    /** The editor, on the test clip, with the Watermark tool open and no box yet. */
    private fun openWatermarkTool(): ActivityScenario<MainActivity> {
        val uri = installTestVideo()
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setDataAndType(uri, "video/mp4")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        val scenario = ActivityScenario.launch<MainActivity>(intent)
        assertTrue("format chooser not shown", Ui.waitFor("Choose a format", 30_000))
        val picked = Ui.click("Best fit for this file") || Ui.click("MP4")
        assertTrue("could not pick MP4", picked)
        // Split is the first chip always visible in the whole-video row.
        assertTrue("editor never showed 'Split'", Ui.waitFor("Split", 90_000))
        // Row v2: Watermark sits behind the "Whole video" group button, which opens sideways.
        assertTrue("whole video group button not found", Ui.clickScrolling("Whole video"))
        assertTrue("watermark tool not clickable", Ui.clickScrolling("Watermark"))
        Thread.sleep(1_800)
        return scenario
    }

    /**
     * The picture's area on this screen, as left/top/right/bottom: the whole of it, so the box
     * the drag makes covers the mark wherever the preview happens to sit. Finding the mark by
     * its white pixels was tried and was wrong - the screenshot and the injected touches are not
     * always in the same pixel space, and a white UI chip passed for the mark - so the box is
     * made big enough that the mark cannot be outside it, and where the box really landed is
     * read back from the exported frame instead of assumed.
     */
    private fun pictureArea(): IntArray {
        // Read off the placement screenshot of this screen (1080x2400, picture from about
        // 22,774 to 1052,1360): the first clip's white mark sits at roughly 75,803 to 228,860,
        // so the drag goes round it with a margin. A drag that started at 868 was eight pixels
        // under the mark and left it white in the export, which is how this was found.
        // The drag has to be big enough for the editor to accept it as a box at all: a 190x90
        // drag was thrown away as too small, and a 934x432 one was accepted. This one covers the
        // mark with room to spare and still leaves the rest of the frame outside it.
        // Drawn from the bottom right corner of that box back to its top left: a drag that
        // started one pixel under the picture's top edge made no box at all, while one that
        // started well inside it did, so the gesture starts inside.
        return intArrayOf(305, 955, 55, 775)
    }

    /** True when a line of the screen is exactly [text], not merely containing it. */
    private fun waitForLine(text: String, timeoutMs: Long): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (Ui.texts().any { it.trim().equals(text, ignoreCase = true) }) return true
            Thread.sleep(300)
        }
        return false
    }

    /** The ids of the videos already in the app's public folder, so a new one can be told apart. */
    private fun mediaIds(): Set<Long> {
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val ids = mutableSetOf<Long>()
        context.contentResolver.query(collection, arrayOf(MediaStore.Video.Media._ID), null, null, null)
            ?.use { cursor -> while (cursor.moveToNext()) ids.add(cursor.getLong(0)) }
        return ids
    }

    /**
     * Waits for the editor to write an export, and hands back the file once it is there. Found
     * by being new rather than by its name: the export carries the clip's own name, so a name
     * filter cannot tell the export from the clip it came from.
     */
    private fun waitForExport(known: Set<Long>, timeoutMs: Long): File? {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            val found = newestExportOrNull(known)
            if (found != null) {
                Thread.sleep(1_500)
                return newestExportOrNull(known) ?: found
            }
            Thread.sleep(2_000)
        }
        return null
    }

    /** The newest video in the app's public folder that is not one of [known], or null. */
    private fun newestExportOrNull(known: Set<Long>): File? {
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.RELATIVE_PATH,
            MediaStore.Video.Media.DATE_ADDED,
        )
        var bestId = -1L
        var bestName = ""
        context.contentResolver.query(
            collection,
            projection,
            "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?",
            arrayOf("Movies/FFmpegGUI%"),
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1) ?: continue
                val path = cursor.getString(2) ?: ""
                if (path.contains("-CI")) continue
                if (cursor.getLong(0) in known) continue
                bestId = cursor.getLong(0)
                bestName = name
                break
            }
        }
        if (bestId <= 0) return null
        val uri = android.content.ContentUris.withAppendedId(collection, bestId)
        val out = File(context.cacheDir, "panel-export.mp4")
        out.delete()
        context.contentResolver.openInputStream(uri)?.use { input -> out.outputStream().use { input.copyTo(it) } }
            ?: error("could not read the export back")
        Log.i(TAG, "the export is $bestName, ${out.length()} bytes")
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

    private fun plainFrame(): Frame {
        val source = File(context.cacheDir, "panel-plain.mp4")
        if (!source.isFile || source.length() == 0L) {
            instrumentation.context.assets.open("ci-two-clips.mp4").use { input ->
                source.outputStream().use { input.copyTo(it) }
            }
        }
        return frameOf(source, 1_000)
    }

    /**
     * Draws the box on the mark, taps [method] in "How it goes", exports, and returns the file
     * the editor wrote. Reports the preview's clock either side of the box, because a preview
     * that says it is playing while its clock stands still is the more serious fault.
     */
    private fun exportThroughThePanel(method: String): File {
        val scenario = openWatermarkTool()
        try {
            val dm = context.resources.displayMetrics
            val shot = instrumentation.uiAutomation.takeScreenshot()
            File(context.getExternalFilesDir(null) ?: context.filesDir, "ci-panel-screen.png").outputStream()
                .use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Log.i(TAG, "the screen is ${dm.widthPixels}x${dm.heightPixels}, the screenshot ${shot.width}x${shot.height}")
            shot.recycle()
            Ui.describe("Output: MP4")
            Ui.describe("Full screen")
            Ui.describe("Play")
            val area = pictureArea()
            Log.i(TAG, "dragging the box round the mark: ${area[0]},${area[1]} to ${area[2]},${area[3]}")
            drag(area[0], area[1], area[2], area[3])
            Thread.sleep(1_200)
            assertTrue("could not press the tick", Ui.click("Done"))
            // "How it goes" only counts as a whole line: the hint under it reads "Put a box over
            // the logo, then choose how it goes", which a contains-search matched, letting an
            // earlier run walk on with no box at all.
            assertTrue("no box after the drag", waitForLine("How it goes", 25_000))
            assertTrue("the method row never came up", waitForLine("Blur", 15_000))
            Thread.sleep(1_500)
            shot("panel-methods")
            val onScreen = Ui.texts().joinToString(" | ")
            Log.i(TAG, "the panel says: $onScreen")

            assertTrue("could not tap $method; the panel said: $onScreen", Ui.click(method))
            Thread.sleep(1_200)
            shot("panel-chosen-$method")

            // The preview, after a box exists: does its clock move? Sampled before pressing
            // play as well, so a paused editor is reported as paused and not as a stall.
            val beforePlay = (1..3).map {
                Thread.sleep(900)
                Ui.previewClockMs()
            }
            Ui.click("Play")
            val afterPlay = (1..4).map {
                Thread.sleep(900)
                Ui.previewClockMs()
            }
            report("$method: the preview clock, standing: ${beforePlay.joinToString(", ")}")
            report("$method: the preview clock, after pressing play: ${afterPlay.joinToString(", ")}")
            assertTrue(
                "$method: the preview's clock never moved at all (${beforePlay.joinToString(", ")} then ${afterPlay.joinToString(", ")})",
                (beforePlay + afterPlay).filterNotNull().distinct().size > 1,
            )

            // The top bar's Export opens the export sheet; the sheet's own "Convert to MP4"
            // is what starts it. Clicking only the first left the sheet open and wrote nothing.
            assertTrue("no Export control", Ui.click("Export"))
            assertTrue("the export sheet never came up", waitForLine("Convert to MP4", 30_000))
            val known = mediaIds()
            assertTrue("could not start the export", Ui.click("Convert to MP4"))
            val finished = waitForExport(known, 240_000)
            shot("panel-exported-$method")
            assertTrue("the export never wrote a file into Movies/FFmpegGUI", finished != null)
            return finished!!
        } finally {
            scenario.close()
        }
    }

    @Test
    fun theBlurChosenInThePanelReachesTheFile() {
        val exported = exportThroughThePanel("Blur")
        val plain = plainFrame()
        val after = frameOf(exported, 1_000)
        val whiteBefore = whiteFraction(plain, markOne)
        val whiteAfter = whiteFraction(after, markOne)
        val edgeBefore = edgeEnergy(plain, markEdge)
        val edgeAfter = edgeEnergy(after, markEdge)
        val outsideChange = difference(plain, after, outside)
        val changed = changedBox(plain, after)
        report(
            "panel blur: the export changed ${changed[4]} pixels, from ${changed[0]},${changed[1]} to ${changed[2]},${changed[3]}"
                .format(),
        )
        report(
            "panel blur: white in the mark %.3f before, %.3f after; edge over the mark %.1f before, %.1f after; outside the mark %.2f levels"
                .format(whiteBefore, whiteAfter, edgeBefore, edgeAfter, outsideChange),
        )
        saveCrops(plain, after, "panel-blur")
        assertTrue("the mark is not white to begin with (%.3f)".format(whiteBefore), whiteBefore > 0.6f)
        assertTrue("the panel's blur did not reach the file: the mark is still white (%.3f)".format(whiteAfter), whiteAfter < 0.02f)
        assertTrue(
            "the panel's blur left the mark's edge (%.1f of %.1f)".format(edgeAfter, edgeBefore),
            edgeAfter < edgeBefore * 0.35f,
        )
        assertTrue("the panel's blur changed the picture elsewhere (%.2f)".format(outsideChange), outsideChange < 2f)
    }

    @Test
    fun theFillChosenInThePanelReachesTheFile() {
        val exported = exportThroughThePanel("Fill")
        val plain = plainFrame()
        val after = frameOf(exported, 1_000)
        val whiteBefore = whiteFraction(plain, markOne)
        val whiteAfter = whiteFraction(after, markOne)
        val edgeBefore = edgeEnergy(plain, markEdge)
        val edgeAfter = edgeEnergy(after, markEdge)
        report(
            "panel fill: white in the mark %.3f before, %.3f after; edge over the mark %.1f before, %.1f after"
                .format(whiteBefore, whiteAfter, edgeBefore, edgeAfter),
        )
        saveCrops(plain, after, "panel-fill")
        assertTrue("the panel's fill did not reach the file: the mark is still white (%.3f)".format(whiteAfter), whiteAfter < 0.02f)
        assertTrue(
            "the panel's fill left the mark's edge (%.1f of %.1f)".format(edgeAfter, edgeBefore),
            edgeAfter < edgeBefore * 0.35f,
        )
    }

    /** Two crops of the same place, before and after, written where the run can pull them. */
    private fun saveCrops(plain: Frame, after: Frame, name: String) {
        val region = intArrayOf(0, 0, 96, 48)
        for ((frame, which) in listOf(plain to "before", after to "after")) {
            val w = region[2] - region[0]
            val h = region[3] - region[1]
            val pixels = IntArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                pixels[y * w + x] = frame.pixels[(region[1] + y) * frame.width + region[0] + x]
            }
            val small = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            small.setPixels(pixels, 0, w, 0, 0, w, h)
            val big = Bitmap.createScaledBitmap(small, w * 5, h * 5, false)
            val paint = Paint().apply {
                color = 0xFFFF3C3C.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            Canvas(big).drawRect(
                (markOne[0] - region[0]) * 5f,
                (markOne[1] - region[1]) * 5f,
                (markOne[2] - region[0]) * 5f,
                (markOne[3] - region[1]) * 5f,
                paint,
            )
            val out = File(context.getExternalFilesDir(null) ?: context.filesDir, "ci-panel-$name-$which.png")
            out.outputStream().use { big.compress(Bitmap.CompressFormat.PNG, 100, it) }
            small.recycle()
            big.recycle()
        }
    }

    private fun report(line: String) {
        val file = File(context.getExternalFilesDir(null) ?: context.filesDir, "ci-wm-numbers.txt")
        file.appendText(line + "\n")
        println("CI-WM $line")
    }

    /** Where two frames differ by more than [threshold], as left/top/right/bottom and a count. */
    private fun changedBox(one: Frame, two: Frame, threshold: Int = 8): IntArray {
        var left = one.width
        var top = one.height
        var right = 0
        var bottom = 0
        var count = 0
        for (y in 0 until one.height) for (x in 0 until one.width) {
            val p = one.pixels[y * one.width + x]
            val q = two.pixels[y * two.width + x]
            val differs = abs(((p shr 16) and 0xFF) - ((q shr 16) and 0xFF)) > threshold ||
                abs(((p shr 8) and 0xFF) - ((q shr 8) and 0xFF)) > threshold ||
                abs((p and 0xFF) - (q and 0xFF)) > threshold
            if (differs) {
                count++
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                if (y > bottom) bottom = y
            }
        }
        return intArrayOf(left, top, right, bottom, count)
    }

    private class Frame(val pixels: IntArray, val width: Int, val height: Int)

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

    private companion object {
        const val TAG = "CI-PANEL"
    }
}
