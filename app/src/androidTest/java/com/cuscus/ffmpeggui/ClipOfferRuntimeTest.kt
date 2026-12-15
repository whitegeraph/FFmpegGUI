package com.cuscus.ffmpeggui

import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test

/**
 * The three one-clip tools, with the whole video in focus, on a device.
 *
 * Rule 4 of CONSTRAINTS.md says a control that does nothing with no explanation is a
 * bug. These panels used to be exactly that: a sentence that went nowhere. These
tests tap what the panel now offers and read the editor's own log line back, the
same route the watermark scope test uses to prove a tap reached the selection.
 *
 * Every failed check dumps the whole node tree to CI-A11Y before it throws, so a red
 * run reports what the screen actually showed instead of leaving the next reader to
 * guess. Run 49523252878 is why: three checks failed and the log could not say why.
 */
class ClipOfferRuntimeTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    /** Asserts, and on failure logs every node on screen first. */
    private fun expect(condition: Boolean, message: String) {
        if (!condition) {
            Ui.dump()
            Thread.sleep(500)
            throw AssertionError("$message | on screen: ${Ui.texts()}")
        }
    }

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

    /** Opens a tool from the tool row, walking the row in both directions if needed. */
    private fun openTool(label: String): Boolean {
        Ui.dump()
        var found = Ui.click(label)
        if (found) return true
        // Walk one way, then the other: the row's start and end are both possible.
        repeat(4) {
            if (!found) {
                Ui.swipeRow("1000 2175", "200 2175")
                found = Ui.click(label)
            }
        }
        repeat(8) {
            if (!found) {
                Ui.swipeRow("200 2175", "1000 2175")
                found = Ui.click(label)
            }
        }
        return found
    }

    /** Opens the editor on a one-clip video and hands the body a lambda to check in. */
    private fun withEditorOpen(name: String, body: () -> Unit) {
        val uri = installTestVideo(name)
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setDataAndType(uri, "video/mp4")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(intent).use {
            expect(Ui.waitFor("Choose a format", 30_000), "format chooser not shown")
            val picked = Ui.click("Best fit for this file") || Ui.click("MP4")
            expect(picked, "format was never picked")
            expect(Ui.waitFor("Scenes", 90_000), "editor never showed 'Scenes'")
            expect(Ui.waitFor("Clip 1 of", 60_000), "the timeline shows no clip")
            body()
        }
    }

    @Test
    fun framingOffersAClipAndTheTapLands() {
        withEditorOpen("ci-clip-offer-framing.mp4") {
            expect(openTool("Zoom"), "Zoom was never in the tool row")
            expect(
                Ui.waitFor("Whole video", 20_000),
                "the panel header does not say the whole video is in focus",
            )
            expect(
                Ui.waitFor("works on one clip", 20_000),
                "the framing panel did not offer a clip",
            )
            expect(Ui.waitFor("Switch to Clip 1", 20_000), "no 'Switch to Clip 1' button")
            Ui.clearLog()
            expect(Ui.click("Switch to Clip 1"), "could not tap the clip offer")
            val said = Ui.logText()
            expect(said.contains("selectClip("), "the tap never reached the editor's selection")
            expect(said.contains("at 0 of 1"), "the tap did not select the clip the button named")
            expect(Ui.waitFor("Clip 1", 20_000), "the scope did not change to the clip")
        }
    }

    @Test
    fun motionSaysItNeedsAPicture() {
        withEditorOpen("ci-clip-offer-motion.mp4") {
            expect(openTool("Motion"), "Motion was never in the tool row")
            expect(
                Ui.waitFor("Motion only works on a still picture", 20_000),
                "Motion did not say it needs a still picture",
            )
        }
    }

    @Test
    fun transitionSaysItNeedsAClipAfter() {
        withEditorOpen("ci-clip-offer-transition.mp4") {
            expect(openTool("Transition"), "Transition was never in the tool row")
            expect(
                Ui.waitFor("A transition needs a clip after this one", 20_000),
                "Transition did not say it needs a clip after this one",
            )
        }
    }
}
