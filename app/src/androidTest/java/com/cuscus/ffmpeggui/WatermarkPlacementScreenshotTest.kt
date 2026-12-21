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
 * Placing the watermark box, on the real app, the way he described it: as soon as the tool
 * opens the video has the screen to itself, a drag on it draws the box, and the tick gives
 * the screen back with the box kept and the panel's options showing.
 *
 * Two runs, because the two are different claims:
 *  - a drag places the box, and the panel that follows is the one for a box that exists;
 *  - a tap places nothing, and the panel that follows is the one that offers to put a box on.
 */
class WatermarkPlacementScreenshotTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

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

    /** A finger pressed at one point, moved across the picture, and lifted at another. */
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

    /**
     * The bar at the top of the editor is in the tree. Its own line is the file's name and
     * "Output: MP4", which nothing else on the screen says; "Scenes" is a tool button, and the
     * tool row is covered by the open panel, so it cannot stand for the bar.
     */
    private fun topBarShown(): Boolean = Ui.selected("Output:") != null

    private fun installTestVideo(): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "ci-placement-video.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/FFmpegGUI-CI")
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = context.contentResolver.insert(collection, values) ?: error("MediaStore insert failed")
        instrumentation.context.assets.open("ci-test-video.mp4").use { input ->
            context.contentResolver.openOutputStream(uri)?.use { input.copyTo(it) } ?: error("no output stream")
        }
        return uri
    }

    /** Opens the editor on the test clip and the Watermark tool, and waits for the tool's state. */
    private fun openWatermarkTool(): ActivityScenario<MainActivity> {
        val uri = installTestVideo()
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setDataAndType(uri, "video/mp4")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        val scenario = ActivityScenario.launch<MainActivity>(intent)
        try {
            assertTrue("format chooser not shown", Ui.waitFor("Choose a format", 30_000))
            val picked = Ui.click("Best fit for this file") || Ui.click("MP4")
            assertTrue("could not pick MP4", picked)
            // Split is the first chip always visible in the whole-video row.
            assertTrue("editor never showed 'Split'", Ui.waitFor("Split", 90_000))
            // In row v2 Watermark sits behind the "Whole video" group button, which opens its
            // chips sideways.
            assertTrue("whole video group button not found", Ui.clickScrolling("Whole video"))
            assertTrue("watermark tool not clickable", Ui.clickScrolling("Watermark"))
            Thread.sleep(1_800)
        } catch (e: Throwable) {
            Ui.dump()
            shot("placement-open-failed")
            scenario.close()
            throw e
        }
        return scenario
    }

    @Test
    fun aDragOnThePicturePlacesTheBox() {
        openWatermarkTool().use {
            try {
                // The tool is open with no box yet: the screen is the picture and a tick.
                val panelUp = Ui.selected("Put a box over the logo") != null
                Log.i("CI-A11Y", "placement: panel shown on opening the tool (should be false): $panelUp")
                Log.i("CI-A11Y", "placement: top bar shown on opening the tool (should be false): ${topBarShown()}")
                assertTrue("the panel was still up, so the picture did not have the screen", !panelUp)
                assertTrue("the top bar was still up over the picture", !topBarShown())
                shot("placement-screen")

                // Press, drag across the picture, lift: that rectangle is the box.
                val dm = context.resources.displayMetrics
                val fromX = (dm.widthPixels * 0.28f).toInt()
                val fromY = (dm.heightPixels * 0.26f).toInt()
                val toX = (dm.widthPixels * 0.70f).toInt()
                val toY = (dm.heightPixels * 0.42f).toInt()
                drag(fromX, fromY, toX, toY)
                Thread.sleep(1_200)
                Log.i("CI-A11Y", "placement: top bar after the drag (should still be away): ${topBarShown()}")
                assertTrue("the screen was given back mid-placement", !topBarShown())
                shot("placement-drawn")

                // The tick: the panel comes back, on the box that was just drawn.
                assertTrue("could not press the tick", Ui.click("Done"))
                Thread.sleep(1_500)
                val methods = Ui.waitFor("How it goes", 20_000)
                Log.i("CI-A11Y", "placement: 'How it goes' after the tick (should be true): $methods")
                assertTrue("no box after the drag: the panel for a box did not come up", methods)
                assertTrue("the top bar did not come back after the tick", topBarShown())
                shot("placement-panel")
            } catch (e: Throwable) {
                Ui.dump()
                shot("placement-drag-failed")
                throw e
            }
        }
    }

    @Test
    fun aTapPlacesNothingAndDoneCommitsTheBoxShown() {
        openWatermarkTool().use {
            try {
                val dm = context.resources.displayMetrics
                // Down and up in the same place: not a box, so nothing is made.
                touch(MotionEvent.ACTION_DOWN, (dm.widthPixels * 0.5f).toInt(), (dm.heightPixels * 0.33f).toInt())
                Thread.sleep(120)
                touch(MotionEvent.ACTION_UP, (dm.widthPixels * 0.5f).toInt(), (dm.heightPixels * 0.33f).toInt())
                Thread.sleep(1_000)
                assertTrue("could not press the tick", Ui.click("Done"))
                Thread.sleep(1_500)
                // A tap makes no box of its own; the tick commits the one the screen was showing.
                val button = Ui.waitFor("Put a box over the logo", 3_000)
                Log.i("CI-A11Y", "placement: the empty card after the tick (should be false): $button")
                assertTrue("the tick did not commit the box it showed", !button)
                assertTrue("the panel never showed the box", Ui.waitFor("How it goes", 20_000))
                shot("placement-tap")
            } catch (e: Throwable) {
                Ui.dump()
                shot("placement-tap-failed")
                throw e
            }
        }
    }

    @Test
    fun openingShowsTheInstructionAndWhatDoneCommits() {
        openWatermarkTool().use {
            try {
                assertTrue("the instruction never showed", Ui.waitFor("Drag the box over the watermark", 20_000))
                assertTrue("the tick never named its method", Ui.waitFor("Done: Fill", 20_000))
                shot("placement-instruction")
            } catch (e: Throwable) {
                Ui.dump()
                shot("placement-instruction-failed")
                throw e
            }
        }
    }
}
