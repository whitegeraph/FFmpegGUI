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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * The export sheet's labels, measured on the device instead of squinted at.
 *
 * The rule it enforces (CONSTRAINTS.md, rule 5): labels never truncate. The sheet used to split
 * the resolution row into five equal shares, so the longest word was cut: "Original" was drawn as
 * "Origi…". Equal shares cannot tell a short word from a long one, so the check here is that the
 * chip is as wide as its own word rather than a fifth of the row, and that the whole chip can be
 * brought on screen.
 */
class ExportSheetLabelsTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun installTestVideo(): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "ci-export-labels.mp4")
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

    private fun openExportSheet(): ActivityScenario<MainActivity> {
        val uri = installTestVideo()
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setDataAndType(uri, "video/mp4")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        val scenario = ActivityScenario.launch<MainActivity>(intent)
        assertTrue("format chooser not shown", Ui.waitFor("Choose a format", 30_000))
        val picked = Ui.click("Best fit for this file") || Ui.click("MP4")
        assertTrue("could not pick MP4", picked)
        assertTrue("editor never showed 'Scenes'", Ui.waitFor("Scenes", 90_000))
        assertTrue("no Export control", Ui.click("Export"))
        assertTrue("the export sheet never came up", Ui.waitFor("Convert to MP4", 30_000))
        Thread.sleep(1_200)
        return scenario
    }

    private fun swipe(fromX: Int, toX: Int, y: Int) {
        val down = SystemClock.uptimeMillis()
        fun event(action: Int, x: Int) {
            val e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x.toFloat(), y.toFloat(), 0)
            instrumentation.uiAutomation.injectInputEvent(e, true)
            e.recycle()
        }
        event(MotionEvent.ACTION_DOWN, fromX)
        for (step in 1..8) {
            Thread.sleep(30)
            event(MotionEvent.ACTION_MOVE, fromX + (toX - fromX) * step / 8)
        }
        Thread.sleep(60)
        event(MotionEvent.ACTION_UP, toX)
        Thread.sleep(600)
    }

    @Test
    fun theResolutionChipsAreAsWideAsTheirOwnWords() {
        openExportSheet().use {
            try {
                val original = Ui.bounds("Original")
                val digits = Ui.bounds("1080p")
                assertNotNull("no 'Original' chip in the export sheet", original)
                assertNotNull("no '1080p' chip in the export sheet", digits)
                original!!
                digits!!
                Log.i(
                    TAG,
                    "resolution chips: '1080p' is ${digits.width()} wide at ${digits.left}, 'Original' is ${original.width()} wide at ${original.left}",
                )
                // Equal shares drew both the same width, which is how "Original" got cut. A chip
                // sized to its own word is wider than the shorter one beside it.
                assertTrue(
                    "'Original' is ${original.width()} wide and '1080p' is ${digits.width()}: the row is still splitting its width evenly, so the longest word is truncated",
                    original.width() > digits.width() + 8,
                )

                // And the whole word can be brought on screen: the row scrolls rather than cut.
                val dm = context.resources.displayMetrics
                if (original.right > dm.widthPixels - 4) {
                    swipe((dm.widthPixels * 0.85f).toInt(), (dm.widthPixels * 0.15f).toInt(), original.centerY())
                }
                val after = Ui.bounds("Original")
                assertNotNull("the 'Original' chip went away after the row was scrolled", after)
                after!!
                Log.i(TAG, "after scrolling the row: 'Original' is ${after.left}..${after.right} on a ${dm.widthPixels} wide screen")
                assertTrue(
                    "the whole 'Original' chip is not on screen (${after.left}..${after.right} of ${dm.widthPixels})",
                    after.left >= 0 && after.right <= dm.widthPixels,
                )
            } catch (e: Throwable) {
                Ui.dump()
                ShellShot.take("export-sheet-labels-failed")
                throw e
            }
        }
    }

    private companion object {
        const val TAG = "CI-LABELS"
    }
}
