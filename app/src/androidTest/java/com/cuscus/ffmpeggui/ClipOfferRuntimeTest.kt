package com.cuscus.ffmpeggui

import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test

/**
 * The offer panel, reached the way a person reaches it, on a device.
 *
 * The row only holds Zoom, Motion and Transition while a clip is selected: with
 * nothing selected it is built from wholeItems, which has none of them. So each
test taps the clip, scrolls to the tool, opens it, and then taps the Whole video
chip. That last tap is what puts the panel back in whole-video focus, where the
offer lives.
 *
 * In row v2 the clip row keeps those tools behind its "This clip" group button,
 * which opens them sideways: the group is opened first, then the tool is tapped.
 *
 * A click returning true is not proof a panel opened: run 49533753574 clicked the
 * Transition tile, got true, and stayed on the editor. So every open now waits for
 * the panel's own chip before the test believes it, and keeps walking the row
 * (both directions) until that happens.
 *
 * Not covered here, deliberately: Motion's "needs a picture" sentence, by the
owner's call on 2026-12-15. The Motion tile only appears when the selected clip is
a still, and with a still in the video that plays the rule offers the clip instead
of refusing, so the sentence needs the only still trimmed out of the whole video.
The rule's own core tests cover both Motion outcomes without a device.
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

    /** True only when the panel actually opened: its header carries the Whole video chip. */
    private fun tapToolAndWait(label: String): Boolean {
        if (!Ui.click(label)) return false
        repeat(5) {
            Thread.sleep(700)
            if (Ui.texts().any { it == "Whole video" }) return true
        }
        return false
    }

    /** Walks the tool row in both directions until the tool's panel opens. */
    private fun openTool(label: String, swipes: Int = 18): Boolean {
        // Row v2: the clip row keeps its other tools behind its "This clip" group button.
        Ui.click("This clip") || Ui.clickScrolling("This clip")
        Thread.sleep(600)
        if (tapToolAndWait(label)) return true
        repeat(swipes) {
            Ui.swipeRow("1000 2175", "200 2175")
            if (tapToolAndWait(label)) return true
        }
        repeat(swipes) {
            Ui.swipeRow("200 2175", "1000 2175")
            if (tapToolAndWait(label)) return true
        }
        return false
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
            // Split is the first chip always visible in the whole-video row.
            expect(Ui.waitFor("Split", 90_000), "editor never showed 'Split'")
            expect(Ui.waitFor("Clip 1 of", 60_000), "the timeline shows no clip")
            body()
        }
    }

    /** Selects the only clip, which is what puts the three tools in the row. */
    private fun selectTheClip() {
        expect(Ui.click("Clip 1 of"), "could not tap the clip on the timeline")
        Thread.sleep(600)
    }

    @Test
    fun framingOffersAClipAndTheTapLands() {
        withEditorOpen("ci-clip-offer-framing.mp4") {
            selectTheClip()
            expect(openTool("Zoom"), "Zoom's panel never opened")
            expect(Ui.click("Whole video"), "could not put the whole video back in focus")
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
        }
    }

    @Test
    fun transitionSaysItNeedsAClipAfter() {
        withEditorOpen("ci-clip-offer-transition.mp4") {
            selectTheClip()
            expect(openTool("Transition"), "Transition's panel never opened")
            expect(Ui.click("Whole video"), "could not put the whole video back in focus")
            expect(
                Ui.waitFor("A transition needs a clip after this one", 20_000),
                "Transition did not say it needs a clip after this one",
            )
        }
    }
}
