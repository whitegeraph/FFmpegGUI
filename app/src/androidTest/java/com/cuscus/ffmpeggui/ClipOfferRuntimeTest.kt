package com.cuscus.ffmpeggui

import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three one-clip tools, with the whole video in focus, on a device.
 *
 * Rule 4 of CONSTRAINTS.md says a control that does nothing with no explanation is a
 * bug. These panels used to be exactly that: a sentence that went nowhere. These
tests tap what the panel now offers and read the editor's own log line back, the
same route the watermark scope test uses to prove a tap reached the selection.
 *
 * One test per panel, each launching the editor fresh, so nothing one panel does can
 * leave the next one in the wrong scope. The two explanatory sentences are asserted
 * by their opening words, because their tails say which clips they mean and may be
 * reworded without the behaviour changing.
 *
 * What they do not cover: Motion with a real still picture, and Transition with a
 * clip that follows. Both need a project with a still or two clips, and the test
 * assets hold one video, so those choices are covered by the rule's own core tests.
 */
class ClipOfferRuntimeTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun installTestVideo(name: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/FFmpegGUI-CI")
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = context.contentResolver.insert(collection, values) ?: error("MediaStore insert failed")
        instrumentation.context.assets.open("ci-test-video.mp4").use { input ->
            context.contentResolver.openOutputStream(uri)?.use { input.copyTo(it) }
                ?: error("no output stream")
        }
        return uri
    }

    /** Opens a tool from the tool row, walking the row in one direction if needed. */
    private fun openTool(label: String): Boolean {
        var found = Ui.click(label)
        repeat(6) {
            if (!found) {
                Ui.swipeRow("1000 2175", "200 2175")
                found = Ui.click(label)
            }
        }
        return found
    }

    /** Opens the editor on a one-clip video and hands the body a lambda to assert in. */
    private fun withEditorOpen(name: String, body: () -> Unit) {
        val uri = installTestVideo(name)
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setDataAndType(uri, "video/mp4")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(intent).use {
            assertTrue("format chooser not shown", Ui.waitFor("Choose a format", 30_000))
            val picked = Ui.click("Best fit for this file") || Ui.click("MP4")
            assertTrue("format was never picked", picked)
            assertTrue("editor never showed 'Scenes'", Ui.waitFor("Scenes", 90_000))
            assertTrue("the timeline shows no clip", Ui.waitFor("Clip 1 of", 60_000))
            body()
        }
    }

    @Test
    fun framingOffersAClipAndTheTapLands() {
        withEditorOpen("ci-clip-offer-framing.mp4") {
            assertTrue("Zoom was never in the tool row", openTool("Zoom"))
            // The scope chip lives in the panel header, so it is checked with the panel open.
            assertTrue(
                "the panel header does not say the whole video is in focus",
                Ui.waitFor("Whole video", 20_000),
            )
            assertTrue(
                "the framing panel did not offer a clip",
                Ui.waitFor("Zoom works on one clip. Pick the one to change:", 20_000),
            )
            assertTrue("no 'Switch to Clip 1' button", Ui.waitFor("Switch to Clip 1", 20_000))
            Ui.clearLog()
            assertTrue("could not tap the clip offer", Ui.click("Switch to Clip 1"))
            val said = Ui.logText()
            assertTrue("the tap never reached the editor's selection", said.contains("selectClip("))
            assertTrue("the tap did not select the clip the button named", said.contains("at 0 of 1"))
            assertTrue("the scope did not change to the clip", Ui.waitFor("Clip 1", 20_000))
        }
    }

    @Test
    fun motionSaysItNeedsAPicture() {
        withEditorOpen("ci-clip-offer-motion.mp4") {
            assertTrue("Motion was never in the tool row", openTool("Motion"))
            assertTrue(
                "Motion did not say it needs a still picture",
                Ui.waitFor("Motion only works on a still picture", 20_000),
            )
        }
    }

    @Test
    fun transitionSaysItNeedsAClipAfter() {
        withEditorOpen("ci-clip-offer-transition.mp4") {
            assertTrue("Transition was never in the tool row", openTool("Transition"))
            assertTrue(
                "Transition did not say it needs a clip after this one",
                Ui.waitFor("A transition needs a clip after this one", 20_000),
            )
        }
    }
}
