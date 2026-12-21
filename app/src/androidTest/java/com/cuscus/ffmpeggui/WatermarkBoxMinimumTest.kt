package com.cuscus.ffmpeggui

import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.view.MotionEvent
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * The box's minimum, from the outside: a small drag makes a small box, that box can be dragged
 * and resized without the editor falling over, and nothing is thrown away without a word.
 *
 * Why this exists: the drawing path and the dragging path used to measure the minimum
 * differently - a drag under the drawing minimum made nothing at all, and a box at that minimum
 * was already under the dragging minimum, which is what crashed the editor with "Cannot coerce
 * value to an empty range". Both now read one rule, and a drag under the minimum grows to it.
 *
 * The drags here are deliberately small: 60x50 pixels on a 1080x2400 screen, which is far under
 * the old drawing minimum and would have made nothing before this change.
 */
class WatermarkBoxMinimumTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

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
            put(MediaStore.Video.Media.DISPLAY_NAME, "ci-box-minimum.mp4")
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

    /** True when a line of the screen is exactly [text], which is how the panel names its state. */
    private fun waitForLine(text: String, timeoutMs: Long): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (Ui.texts().any { it.trim().equals(text, ignoreCase = true) }) return true
            Thread.sleep(300)
        }
        return false
    }

    @Test
    fun aSmallDragMakesASmallBoxThatCanBeDraggedAndResized() {
        openWatermarkTool().use {
            try {
                // 60x50: far under the old drawing minimum, which made nothing at all.
                val left = 300
                val top = 950
                val right = 360
                val bottom = 1000
                drag(left, top, right, bottom)
                Thread.sleep(1_200)
                // The tick leaves placement; the panel for the box is what follows.
                assertTrue("could not press the tick", Ui.click("Done"))
                val boxMade = waitForLine("How it goes", 20_000)
                Log.i(TAG, "a 60x50 drag made a box: $boxMade")
                assertTrue("a 60x50 drag made no box at all", boxMade)

                // The box's own body: pressing inside it and dragging moves it. This is the
                // gesture that used to throw when the box was smaller than the dragging minimum.
                drag((left + right) / 2, (top + bottom) / 2, (left + right) / 2 + 120, (top + bottom) / 2 + 90)
                Thread.sleep(1_000)
                Log.i(TAG, "the box is still there after being dragged: ${waitForLine("How it goes", 5_000)}")
                assertTrue("the box went away when it was dragged", waitForLine("How it goes", 10_000))

                // A corner, pulled out: the box resizes rather than throwing.
                drag(right + 120, bottom + 90, right + 320, bottom + 300)
                Thread.sleep(1_000)
                assertTrue("the box went away when a corner was dragged", waitForLine("How it goes", 10_000))

                // And the panel is still usable afterwards, which it is not after a crash.
                assertTrue("the panel stopped responding after the drags", Ui.click("Blur"))
                Thread.sleep(800)
                assertTrue("the panel lost its box after the drags", waitForLine("How it goes", 10_000))
            } catch (e: Throwable) {
                Ui.dump()
                ShellShot.take("box-minimum-failed")
                throw e
            }
        }
    }

    private companion object {
        const val TAG = "CI-BOX"
    }
}
