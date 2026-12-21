package com.cuscus.ffmpeggui

import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.material.icons.rounded.Check
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * The one scope control, in two different tools: the picker beside the tool's
 * title, "Whole video" then a chip per clip. Two shots, so the two headers can
 * be put side by side and seen to match rather than be described as matching.
 * A third shot shows the grouped tool row at the smallest supported width, and
 * a fourth the whole-video row at that width with its "Whole video" group open.
 */
class ScopePickerScreenshotTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    private fun shot(name: String) {
        Thread.sleep(900)
        ShellShot.take(name)
    }

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).use { pfd ->
            java.io.FileInputStream(pfd.fileDescriptor).use { it.readBytes() }
        }
    }

    private fun installTestVideo(): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "ci-test-video.mp4")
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

    @Test
    fun twoToolsCarryTheSameScopePicker() {
        val uri = installTestVideo()
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setDataAndType(uri, "video/mp4")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<MainActivity>(intent).use {
            try {
                assertTrue("format chooser not shown", Ui.waitFor("Choose a format", 30_000))
                val picked = Ui.click("Best fit for this file") || Ui.click("MP4")
                assertTrue("could not pick MP4", picked)
                Thread.sleep(1_500)
                // Split is the first chip that is always visible in the whole-video row.
                assertTrue("editor never showed 'Split'", Ui.waitFor("Split", 90_000))

                // The watermark tool: the picker sits beside its title. In row v2 the whole-video
                // row keeps Watermark behind its "Whole video" group button, which opens its chips
                // sideways. With no box yet the tool keeps the screen to be drawn on, so the header
                // comes back on the tick.
                assertTrue("whole video group button not found", Ui.clickScrolling("Whole video"))
                assertTrue("watermark tool not clickable", Ui.clickScrolling("Watermark"))
                assertTrue("no tick while placing", Ui.waitFor("Done", 20_000))
                assertTrue("could not leave placement", Ui.click("Done"))
                Thread.sleep(1_400)
                assertTrue("no picker in the watermark's header", Ui.waitFor("Whole video", 20_000))
                shot("scope-picker-watermark")

                // Close it and open another tool: the same picker, in the same place.
                Ui.back()
                Thread.sleep(1_200)
                // Trim sits in the whole-video group. The group may still be open from the
                // watermark tool (the open group survives a panel), so the button is tapped only
                // when the chip is not on screen, and tapped again if the first tap closed it.
                if (!Ui.clickScrolling("Trim")) {
                    assertTrue("whole video group button not found", Ui.clickScrolling("Whole video"))
                    var opened = Ui.clickScrolling("Trim")
                    if (!opened) {
                        Ui.clickScrolling("Whole video")
                        opened = Ui.clickScrolling("Trim")
                    }
                    assertTrue("trim tool not clickable", opened)
                }
                assertTrue("no picker in the trim tool's header", Ui.waitFor("Whole video", 20_000))
                shot("scope-picker-trim")
                // The grouped tool row at the smallest supported width (320 dp wide).
                Ui.back()
                Thread.sleep(1_200)
                try {
                    shell("wm size 320x480")
                    shell("wm density 160")
                    Thread.sleep(2_500)
                    shot("tool-row-smallest-width")
                } finally {
                    shell("wm size reset")
                    shell("wm density reset")
                }
                Thread.sleep(1_500)
                // The whole-video row at 320 dp with the "Whole video" group open. A size change
                // recreates the activity, so at this width the row starts at its left end with
                // every group closed: the group is opened here (the row sits at y=400 on the
                // 320x480 screen), its button brought into frame, and the shot shows the open
                // button with the chips after it.
                try {
                    shell("wm size 320x480")
                    shell("wm density 160")
                    Thread.sleep(2_500)
                    assertTrue("editor row missing at 320 dp", Ui.waitFor("Split", 20_000))
                    assertTrue(
                        "whole video group button not found at 320 dp",
                        Ui.clickScrolling("Whole video", 400),
                    )
                    assertTrue("could not scroll to the opened chips", Ui.revealInRow("Watermark", 400))
                    // Nudge the row until the "Whole video" pill and the first opened chip
                    // (Watermark) are both fully in frame, and assert it before the shot so a
                    // framing drift fails the test instead of leaving an unusable picture.
                    val screenW = android.content.res.Resources.getSystem().displayMetrics.widthPixels
                    var framed = false
                    for (step in 0 until 14) {
                        val pill = Ui.boundsOfExact("Whole video")
                        val mark = Ui.boundsOfExact("Watermark")
                        if (pill != null && mark != null && pill.left >= 0 && pill.right <= screenW &&
                            mark.left >= pill.right - 2 && mark.right <= screenW
                        ) {
                            framed = true
                            break
                        }
                        if (pill == null || pill.left < 0) Ui.dragRow(90, 400) else Ui.dragRow(-90, 400)
                        Thread.sleep(350)
                    }
                    val pillEnd = Ui.boundsOfExact("Whole video")
                    val markEnd = Ui.boundsOfExact("Watermark")
                    assertTrue(
                        "the open group's pill and first chip are not both in frame: pill=$pillEnd mark=$markEnd framed=$framed",
                        framed && pillEnd != null && markEnd != null,
                    )
                    Thread.sleep(800)
                    shot("tool-row-group-open")
                } finally {
                    shell("wm size reset")
                    shell("wm density reset")
                }
                Thread.sleep(800)
            } catch (e: Throwable) {
                Ui.dump()
                shot("scope-picker-timeout")
                throw e
            }
        }
    }

    /** The tool row (v2): each row kind keeps its essentials first and groups every other tool once, as agreed. */
    @Test
    fun groupedToolbarGroupsEveryRowByScope() {
        fun chip(label: Int, family: ToolFamily = ToolFamily.PICTURE) =
            ToolbarItem(label, androidx.compose.material.icons.Icons.Rounded.Check, true, family) {}

        fun assertRow(
            name: String,
            row: List<ToolbarItem>,
            expectedEssentials: List<Int>,
            expectedLabels: List<Int?>,
            expectedSizes: List<Int>,
        ): ToolRow {
            val tr = toolRow(row)
            assertTrue(
                "$name essentials were ${tr.essentials.map { it.labelRes }}, wanted $expectedEssentials",
                tr.essentials.map { it.labelRes } == expectedEssentials,
            )
            val groups = tr.groups.filter { it.items.isNotEmpty() }
            assertTrue("$name group labels were ${groups.map { it.labelRes }}, wanted $expectedLabels", groups.map { it.labelRes } == expectedLabels)
            assertTrue("$name group sizes were ${groups.map { it.items.size }}, wanted $expectedSizes", groups.map { it.items.size } == expectedSizes)
            val all = tr.essentials + groups.flatMap { it.items }
            assertTrue("$name lost or duplicated tools: ${all.size} in the row for ${row.size} in the list", all.size == row.size && all.toSet().size == row.size)
            return tr
        }

        // The video editor's whole-video row (with sound, not a GIF): 30 tools.
        // Essentials: Split, Freeze, Add sound, Text, Image, Shape, Speed, Transform, Canvas (9).
        // Behind buttons: Whole video 15, Add 1 (Effects), Sound 1 (Audio), File 4.
        val whole = listOf(
            chip(R.string.tool_watermark_rail), chip(R.string.tool_trim), chip(R.string.tool_smart_cuts),
            chip(R.string.tool_smart_scenes), chip(R.string.tool_smart_beats), chip(R.string.tool_smart_follow_crop),
            chip(R.string.tool_auto_dub), chip(R.string.image_tool_layers), chip(R.string.tool_color),
            chip(R.string.image_tool_details), chip(R.string.tool_key), chip(R.string.tool_hdr),
            chip(R.string.tool_stabilize), chip(R.string.tool_transform), chip(R.string.tool_speed),
            chip(R.string.tool_fade), chip(R.string.tool_canvas), chip(R.string.tool_subtitle),
            chip(R.string.tool_split), chip(R.string.tool_freeze),
            chip(R.string.tool_text, ToolFamily.OVERLAY), chip(R.string.tool_image, ToolFamily.OVERLAY),
            chip(R.string.tool_shape, ToolFamily.OVERLAY), chip(R.string.tool_effects_add, ToolFamily.OVERLAY),
            chip(R.string.tool_add_sound, ToolFamily.SOUND), chip(R.string.tool_audio, ToolFamily.SOUND),
            chip(R.string.tool_tags), chip(R.string.tool_extract), chip(R.string.tool_remux), chip(R.string.tool_command),
        )
        val wholeRow = assertRow(
            "whole video",
            whole,
            listOf(
                R.string.tool_split, R.string.tool_freeze, R.string.tool_add_sound,
                R.string.tool_text, R.string.tool_image, R.string.tool_shape,
                R.string.tool_speed, R.string.tool_transform, R.string.tool_canvas,
            ),
            listOf(R.string.scope_whole, R.string.toolgroup_add, R.string.toolgroup_sound, R.string.toolgroup_file),
            listOf(15, 1, 1, 4),
        )
        assertTrue(
            "the whole-video Add group should be Effects alone",
            wholeRow.groups.first { it.labelRes == R.string.toolgroup_add }.items.single().labelRes == R.string.tool_effects_add,
        )
        assertTrue(
            "the whole-video Sound group should be Audio alone",
            wholeRow.groups.first { it.labelRes == R.string.toolgroup_sound }.items.single().labelRes == R.string.tool_audio,
        )

        // The sound row opened by "Audio": 10 + 1 = 11, unchanged (no essentials).
        val videoAudio = listOf(
            chip(R.string.tool_volume, ToolFamily.SOUND), chip(R.string.tool_voice_split, ToolFamily.SOUND),
            chip(R.string.tool_equalizer, ToolFamily.SOUND), chip(R.string.tool_audio_denoise, ToolFamily.SOUND),
            chip(R.string.tool_clean, ToolFamily.SOUND), chip(R.string.tool_dynamics, ToolFamily.SOUND),
            chip(R.string.tool_space, ToolFamily.SOUND), chip(R.string.tool_effects, ToolFamily.SOUND),
            chip(R.string.tool_pitch, ToolFamily.SOUND), chip(R.string.tool_stereo, ToolFamily.SOUND),
            chip(R.string.tool_add_sound, ToolFamily.SOUND),
        )
        assertRow("video sound", videoAudio, emptyList(), listOf(R.string.toolgroup_whole_sound, R.string.toolgroup_add), listOf(10, 1))

        // A clip in the video editor: essentials Freeze, Speed, Transform (3);
        // This clip 8 (11 less the three essentials), Smart 3, Sound 10 = 24.
        val clip = listOf(
            chip(R.string.tool_trim), chip(R.string.tool_freeze), chip(R.string.tool_speed), chip(R.string.tool_transform),
            chip(R.string.tool_framing), chip(R.string.tool_color), chip(R.string.image_tool_details), chip(R.string.tool_key),
            chip(R.string.tool_watermark_rail), chip(R.string.tool_fade), chip(R.string.tool_transition),
            chip(R.string.tool_smart_cuts), chip(R.string.tool_smart_scenes), chip(R.string.tool_smart_beats),
            chip(R.string.tool_volume, ToolFamily.SOUND), chip(R.string.tool_audio_denoise, ToolFamily.SOUND),
            chip(R.string.tool_voice_split, ToolFamily.SOUND), chip(R.string.tool_equalizer, ToolFamily.SOUND),
            chip(R.string.tool_clean, ToolFamily.SOUND), chip(R.string.tool_dynamics, ToolFamily.SOUND),
            chip(R.string.tool_space, ToolFamily.SOUND), chip(R.string.tool_effects, ToolFamily.SOUND),
            chip(R.string.tool_stereo, ToolFamily.SOUND), chip(R.string.tool_pitch, ToolFamily.SOUND),
        )
        assertRow(
            "clip",
            clip,
            listOf(R.string.tool_freeze, R.string.tool_speed, R.string.tool_transform),
            listOf(R.string.toolgroup_this_clip, R.string.toolgroup_smart, R.string.toolgroup_sound),
            listOf(8, 3, 10),
        )
        // A still clip: the same essentials; This clip 9 (Motion kept), Sound 1 (Volume), Smart hidden.
        val still = listOf(
            chip(R.string.tool_trim), chip(R.string.tool_freeze), chip(R.string.tool_motion), chip(R.string.tool_speed),
            chip(R.string.tool_transform), chip(R.string.tool_framing), chip(R.string.tool_color), chip(R.string.image_tool_details),
            chip(R.string.tool_key), chip(R.string.tool_watermark_rail), chip(R.string.tool_fade), chip(R.string.tool_transition),
            chip(R.string.tool_volume, ToolFamily.SOUND),
        )
        assertRow(
            "still clip",
            still,
            listOf(R.string.tool_freeze, R.string.tool_speed, R.string.tool_transform),
            listOf(R.string.toolgroup_this_clip, R.string.toolgroup_sound),
            listOf(9, 1),
        )
        // A GIF clip: no sound tools; This clip 8, Smart 3.
        val gifClip = listOf(
            chip(R.string.tool_trim), chip(R.string.tool_freeze), chip(R.string.tool_speed), chip(R.string.tool_transform),
            chip(R.string.tool_framing), chip(R.string.tool_color), chip(R.string.image_tool_details), chip(R.string.tool_key),
            chip(R.string.tool_watermark_rail), chip(R.string.tool_fade), chip(R.string.tool_transition),
            chip(R.string.tool_smart_cuts), chip(R.string.tool_smart_scenes), chip(R.string.tool_smart_beats),
        )
        assertRow(
            "gif clip",
            gifClip,
            listOf(R.string.tool_freeze, R.string.tool_speed, R.string.tool_transform),
            listOf(R.string.toolgroup_this_clip, R.string.toolgroup_smart),
            listOf(8, 3),
        )

        // A clip in the audio editor: 3 + 10 + 2 = 15, unchanged (no essentials).
        val audioClip = listOf(
            chip(R.string.tool_trim), chip(R.string.tool_speed), chip(R.string.tool_volume, ToolFamily.SOUND),
            chip(R.string.tool_audio_denoise, ToolFamily.SOUND), chip(R.string.tool_voice_split, ToolFamily.SOUND),
            chip(R.string.tool_equalizer, ToolFamily.SOUND), chip(R.string.tool_clean, ToolFamily.SOUND),
            chip(R.string.tool_dynamics, ToolFamily.SOUND), chip(R.string.tool_space, ToolFamily.SOUND),
            chip(R.string.tool_effects, ToolFamily.SOUND), chip(R.string.tool_stereo, ToolFamily.SOUND),
            chip(R.string.tool_pitch, ToolFamily.SOUND), chip(R.string.tool_fade),
            chip(R.string.tool_smart_cuts), chip(R.string.tool_smart_beats),
        )
        assertRow("audio clip", audioClip, emptyList(), listOf(R.string.toolgroup_this_clip, R.string.toolgroup_sound, R.string.toolgroup_smart), listOf(3, 10, 2))

        // A selected sound: 8 + 5 = 13, unchanged.
        val sound = listOf(
            chip(R.string.tool_trim, ToolFamily.SOUND), chip(R.string.tool_volume, ToolFamily.SOUND),
            chip(R.string.tool_speed, ToolFamily.SOUND), chip(R.string.tool_voice, ToolFamily.SOUND),
            chip(R.string.tool_fade, ToolFamily.SOUND), chip(R.string.tool_equalizer, ToolFamily.SOUND),
            chip(R.string.tool_repeat, ToolFamily.SOUND), chip(R.string.tool_replace, ToolFamily.SOUND),
            chip(R.string.tool_clean, ToolFamily.SOUND), chip(R.string.tool_dynamics, ToolFamily.SOUND),
            chip(R.string.tool_space, ToolFamily.SOUND), chip(R.string.tool_effects, ToolFamily.SOUND),
            chip(R.string.tool_stereo, ToolFamily.SOUND),
        )
        assertRow("sound", sound, emptyList(), listOf(R.string.toolgroup_this_sound, R.string.toolgroup_effects), listOf(8, 5))

        // A text: 5 + 6 = 11, unchanged.
        val text = listOf(
            chip(R.string.tool_text_edit, ToolFamily.OVERLAY), chip(R.string.tool_style, ToolFamily.OVERLAY),
            chip(R.string.tool_border, ToolFamily.OVERLAY), chip(R.string.tool_shadow, ToolFamily.OVERLAY),
            chip(R.string.tool_text_box, ToolFamily.OVERLAY), chip(R.string.tool_position, ToolFamily.OVERLAY),
            chip(R.string.tool_rotate, ToolFamily.OVERLAY), chip(R.string.tool_blend, ToolFamily.OVERLAY),
            chip(R.string.tool_animate, ToolFamily.OVERLAY), chip(R.string.tool_fade, ToolFamily.OVERLAY),
            chip(R.string.tool_timing, ToolFamily.OVERLAY),
        )
        assertRow("text", text, emptyList(), listOf(R.string.toolgroup_this_text, R.string.toolgroup_place_motion), listOf(5, 6))

        // A still picture overlay: 6 + 4 + 3 + 1 = 14; a video with sound adds one (6 + 3 + 3 + 1 + 1).
        val picture = listOf(
            chip(R.string.tool_position, ToolFamily.OVERLAY), chip(R.string.tool_overlay_crop, ToolFamily.OVERLAY),
            chip(R.string.tool_rotate, ToolFamily.OVERLAY), chip(R.string.tool_border, ToolFamily.OVERLAY),
            chip(R.string.tool_shadow, ToolFamily.OVERLAY), chip(R.string.tool_opacity, ToolFamily.OVERLAY),
            chip(R.string.tool_adjust, ToolFamily.OVERLAY), chip(R.string.tool_blend, ToolFamily.OVERLAY),
            chip(R.string.tool_key, ToolFamily.OVERLAY), chip(R.string.tool_magic_erase, ToolFamily.OVERLAY),
            chip(R.string.tool_animate, ToolFamily.OVERLAY), chip(R.string.tool_fade, ToolFamily.OVERLAY),
            chip(R.string.tool_timing, ToolFamily.OVERLAY), chip(R.string.tool_replace, ToolFamily.OVERLAY),
        )
        assertRow("picture overlay", picture, emptyList(),
            listOf(R.string.toolgroup_this_picture, R.string.toolgroup_look, R.string.toolgroup_motion, R.string.tool_replace),
            listOf(6, 4, 3, 1))
        val videoOverlay = listOf(
            chip(R.string.tool_position, ToolFamily.OVERLAY), chip(R.string.tool_overlay_crop, ToolFamily.OVERLAY),
            chip(R.string.tool_rotate, ToolFamily.OVERLAY), chip(R.string.tool_border, ToolFamily.OVERLAY),
            chip(R.string.tool_shadow, ToolFamily.OVERLAY), chip(R.string.tool_opacity, ToolFamily.OVERLAY),
            chip(R.string.tool_adjust, ToolFamily.OVERLAY), chip(R.string.tool_blend, ToolFamily.OVERLAY),
            chip(R.string.tool_key, ToolFamily.OVERLAY),
            chip(R.string.tool_animate, ToolFamily.OVERLAY), chip(R.string.tool_fade, ToolFamily.OVERLAY),
            chip(R.string.tool_timing, ToolFamily.OVERLAY), chip(R.string.tool_volume, ToolFamily.OVERLAY),
            chip(R.string.tool_replace, ToolFamily.OVERLAY),
        )
        assertRow("video overlay", videoOverlay, emptyList(),
            listOf(R.string.toolgroup_this_picture, R.string.toolgroup_look, R.string.toolgroup_motion, R.string.toolgroup_sound, R.string.tool_replace),
            listOf(6, 3, 3, 1, 1))

        // A shape and an app effect: one group each, no heading, unchanged.
        val shape = listOf(
            chip(R.string.tool_shape, ToolFamily.OVERLAY), chip(R.string.tool_position, ToolFamily.OVERLAY),
            chip(R.string.tool_rotate, ToolFamily.OVERLAY), chip(R.string.tool_border, ToolFamily.OVERLAY),
            chip(R.string.tool_shadow, ToolFamily.OVERLAY), chip(R.string.tool_opacity, ToolFamily.OVERLAY),
            chip(R.string.tool_blend, ToolFamily.OVERLAY), chip(R.string.tool_animate, ToolFamily.OVERLAY),
            chip(R.string.tool_fade, ToolFamily.OVERLAY), chip(R.string.tool_timing, ToolFamily.OVERLAY),
        )
        assertRow("shape overlay", shape, emptyList(), listOf(null), listOf(10))
        val effect = listOf(
            chip(R.string.tool_effect, ToolFamily.OVERLAY), chip(R.string.tool_effect_look, ToolFamily.OVERLAY),
            chip(R.string.tool_fade, ToolFamily.OVERLAY), chip(R.string.tool_timing, ToolFamily.OVERLAY),
        )
        assertRow("effect overlay", effect, emptyList(), listOf(null), listOf(4))

        // An audio file: 4 + 1 + 11 + 1 + 3 = 20, unchanged.
        val audioFile = listOf(
            chip(R.string.tool_add_sound, ToolFamily.SOUND), chip(R.string.tool_split), chip(R.string.tool_trim),
            chip(R.string.tool_silence, ToolFamily.SOUND), chip(R.string.tool_audio, ToolFamily.SOUND),
            chip(R.string.tool_voice_split, ToolFamily.SOUND), chip(R.string.tool_equalizer, ToolFamily.SOUND),
            chip(R.string.tool_audio_denoise, ToolFamily.SOUND), chip(R.string.tool_clean, ToolFamily.SOUND),
            chip(R.string.tool_dynamics, ToolFamily.SOUND), chip(R.string.tool_space, ToolFamily.SOUND),
            chip(R.string.tool_effects, ToolFamily.SOUND), chip(R.string.tool_pitch, ToolFamily.SOUND),
            chip(R.string.tool_speed), chip(R.string.tool_fade), chip(R.string.tool_stereo, ToolFamily.SOUND),
            chip(R.string.tool_tags), chip(R.string.tool_cover), chip(R.string.tool_parts), chip(R.string.tool_command),
        )
        assertRow("audio file", audioFile, emptyList(),
            listOf(R.string.toolgroup_this_file, R.string.toolgroup_at_playhead, R.string.toolgroup_sound, R.string.toolgroup_add, R.string.toolgroup_file),
            listOf(4, 1, 11, 1, 3))
    }
}
