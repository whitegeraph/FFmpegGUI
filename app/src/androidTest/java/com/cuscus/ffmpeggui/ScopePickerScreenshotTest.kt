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
 * A third shot shows the grouped tool row at the smallest supported width.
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
                assertTrue("editor never showed 'Scenes'", Ui.waitFor("Scenes", 90_000))

                // The watermark tool: the picker sits beside its title. With no box yet the
                // tool keeps the screen to be drawn on, so the header comes back on the tick.
                assertTrue("watermark tool not clickable", Ui.clickScrolling("Watermark"))
                assertTrue("no tick while placing", Ui.waitFor("Done", 20_000))
                assertTrue("could not leave placement", Ui.click("Done"))
                Thread.sleep(1_400)
                assertTrue("no picker in the watermark's header", Ui.waitFor("Whole video", 20_000))
                shot("scope-picker-watermark")

                // Close it and open another tool: the same picker, in the same place.
                Ui.back()
                Thread.sleep(1_200)
                // Trim sits near the start of the row, so it is reachable without a long scroll.
                var opened = Ui.clickScrolling("Trim")
                if (!opened) {
                    Ui.swipeRow("200 2175", "1000 2175")
                    opened = Ui.clickScrolling("Trim")
                }
                assertTrue("trim tool not clickable", opened)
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
                Thread.sleep(800)
            } catch (e: Throwable) {
                Ui.dump()
                shot("scope-picker-timeout")
                throw e
            }
        }
    }

    /** The grouped tool row: every row kind puts each of its tools in one group, with the sizes agreed in round 5. */
    @Test
    fun groupedToolbarGroupsEveryRowByScope() {
        fun chip(label: Int, family: ToolFamily = ToolFamily.PICTURE) =
            ToolbarItem(label, androidx.compose.material.icons.Icons.Rounded.Check, true, family) {}

        fun assertRow(name: String, row: List<ToolbarItem>, expectedLabels: List<Int?>, expectedSizes: List<Int>) {
            val groups = groupedToolbar(row).filter { it.items.isNotEmpty() }
            assertTrue("$name labels were ${groups.map { it.labelRes }}, wanted $expectedLabels", groups.map { it.labelRes } == expectedLabels)
            assertTrue("$name sizes were ${groups.map { it.items.size }}, wanted $expectedSizes", groups.map { it.items.size } == expectedSizes)
            val all = groups.flatMap { it.items }
            assertTrue("$name lost or duplicated tools: ${all.size} in groups for ${row.size} in the row", all.size == row.size && all.toSet().size == row.size)
        }

        // The video editor's whole-video row (with sound, not a GIF): 18 + 2 + 5 + 1 + 4 = 30.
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
        assertRow("whole video", whole,
            listOf(R.string.scope_whole, R.string.toolgroup_at_playhead, R.string.toolgroup_add, R.string.toolgroup_sound, R.string.toolgroup_file),
            listOf(18, 2, 5, 1, 4))

        // The sound row opened by "Audio": 10 + 1 = 11.
        val videoAudio = listOf(
            chip(R.string.tool_volume, ToolFamily.SOUND), chip(R.string.tool_voice_split, ToolFamily.SOUND),
            chip(R.string.tool_equalizer, ToolFamily.SOUND), chip(R.string.tool_audio_denoise, ToolFamily.SOUND),
            chip(R.string.tool_clean, ToolFamily.SOUND), chip(R.string.tool_dynamics, ToolFamily.SOUND),
            chip(R.string.tool_space, ToolFamily.SOUND), chip(R.string.tool_effects, ToolFamily.SOUND),
            chip(R.string.tool_pitch, ToolFamily.SOUND), chip(R.string.tool_stereo, ToolFamily.SOUND),
            chip(R.string.tool_add_sound, ToolFamily.SOUND),
        )
        assertRow("video sound", videoAudio, listOf(R.string.toolgroup_whole_sound, R.string.toolgroup_add), listOf(10, 1))

        // A clip in the video editor: 11 + 3 + 10 = 24; a still clip 12 + 1 = 13 (Volume stays).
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
        assertRow("clip", clip, listOf(R.string.toolgroup_this_clip, R.string.toolgroup_smart, R.string.toolgroup_sound), listOf(11, 3, 10))
        val still = listOf(
            chip(R.string.tool_trim), chip(R.string.tool_freeze), chip(R.string.tool_motion), chip(R.string.tool_speed),
            chip(R.string.tool_transform), chip(R.string.tool_framing), chip(R.string.tool_color), chip(R.string.image_tool_details),
            chip(R.string.tool_key), chip(R.string.tool_watermark_rail), chip(R.string.tool_fade), chip(R.string.tool_transition),
            chip(R.string.tool_volume, ToolFamily.SOUND),
        )
        assertRow("still clip", still, listOf(R.string.toolgroup_this_clip, R.string.toolgroup_sound), listOf(12, 1))

        // A clip in the audio editor: 3 + 10 + 2 = 15.
        val audioClip = listOf(
            chip(R.string.tool_trim), chip(R.string.tool_speed), chip(R.string.tool_volume, ToolFamily.SOUND),
            chip(R.string.tool_audio_denoise, ToolFamily.SOUND), chip(R.string.tool_voice_split, ToolFamily.SOUND),
            chip(R.string.tool_equalizer, ToolFamily.SOUND), chip(R.string.tool_clean, ToolFamily.SOUND),
            chip(R.string.tool_dynamics, ToolFamily.SOUND), chip(R.string.tool_space, ToolFamily.SOUND),
            chip(R.string.tool_effects, ToolFamily.SOUND), chip(R.string.tool_stereo, ToolFamily.SOUND),
            chip(R.string.tool_pitch, ToolFamily.SOUND), chip(R.string.tool_fade),
            chip(R.string.tool_smart_cuts), chip(R.string.tool_smart_beats),
        )
        assertRow("audio clip", audioClip, listOf(R.string.toolgroup_this_clip, R.string.toolgroup_sound, R.string.toolgroup_smart), listOf(3, 10, 2))

        // A selected sound: 8 + 5 = 13.
        val sound = listOf(
            chip(R.string.tool_trim, ToolFamily.SOUND), chip(R.string.tool_volume, ToolFamily.SOUND),
            chip(R.string.tool_speed, ToolFamily.SOUND), chip(R.string.tool_voice, ToolFamily.SOUND),
            chip(R.string.tool_fade, ToolFamily.SOUND), chip(R.string.tool_equalizer, ToolFamily.SOUND),
            chip(R.string.tool_repeat, ToolFamily.SOUND), chip(R.string.tool_replace, ToolFamily.SOUND),
            chip(R.string.tool_clean, ToolFamily.SOUND), chip(R.string.tool_dynamics, ToolFamily.SOUND),
            chip(R.string.tool_space, ToolFamily.SOUND), chip(R.string.tool_effects, ToolFamily.SOUND),
            chip(R.string.tool_stereo, ToolFamily.SOUND),
        )
        assertRow("sound", sound, listOf(R.string.toolgroup_this_sound, R.string.toolgroup_effects), listOf(8, 5))

        // A text: 5 + 6 = 11.
        val text = listOf(
            chip(R.string.tool_text_edit, ToolFamily.OVERLAY), chip(R.string.tool_style, ToolFamily.OVERLAY),
            chip(R.string.tool_border, ToolFamily.OVERLAY), chip(R.string.tool_shadow, ToolFamily.OVERLAY),
            chip(R.string.tool_text_box, ToolFamily.OVERLAY), chip(R.string.tool_position, ToolFamily.OVERLAY),
            chip(R.string.tool_rotate, ToolFamily.OVERLAY), chip(R.string.tool_blend, ToolFamily.OVERLAY),
            chip(R.string.tool_animate, ToolFamily.OVERLAY), chip(R.string.tool_fade, ToolFamily.OVERLAY),
            chip(R.string.tool_timing, ToolFamily.OVERLAY),
        )
        assertRow("text", text, listOf(R.string.toolgroup_this_text, R.string.toolgroup_place_motion), listOf(5, 6))

        // A still picture overlay: 6 + 4 + 3 + 1 = 14 (no Sound group); a video with sound adds one.
        val picture = listOf(
            chip(R.string.tool_position, ToolFamily.OVERLAY), chip(R.string.tool_overlay_crop, ToolFamily.OVERLAY),
            chip(R.string.tool_rotate, ToolFamily.OVERLAY), chip(R.string.tool_border, ToolFamily.OVERLAY),
            chip(R.string.tool_shadow, ToolFamily.OVERLAY), chip(R.string.tool_opacity, ToolFamily.OVERLAY),
            chip(R.string.tool_adjust, ToolFamily.OVERLAY), chip(R.string.tool_blend, ToolFamily.OVERLAY),
            chip(R.string.tool_key, ToolFamily.OVERLAY), chip(R.string.tool_magic_erase, ToolFamily.OVERLAY),
            chip(R.string.tool_animate, ToolFamily.OVERLAY), chip(R.string.tool_fade, ToolFamily.OVERLAY),
            chip(R.string.tool_timing, ToolFamily.OVERLAY), chip(R.string.tool_replace, ToolFamily.OVERLAY),
        )
        assertRow("picture overlay", picture,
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
        assertRow("video overlay", videoOverlay,
            listOf(R.string.toolgroup_this_picture, R.string.toolgroup_look, R.string.toolgroup_motion, R.string.toolgroup_sound, R.string.tool_replace),
            listOf(6, 3, 3, 1, 1))

        // A shape and an app effect: one group each, no heading.
        val shape = listOf(
            chip(R.string.tool_shape, ToolFamily.OVERLAY), chip(R.string.tool_position, ToolFamily.OVERLAY),
            chip(R.string.tool_rotate, ToolFamily.OVERLAY), chip(R.string.tool_border, ToolFamily.OVERLAY),
            chip(R.string.tool_shadow, ToolFamily.OVERLAY), chip(R.string.tool_opacity, ToolFamily.OVERLAY),
            chip(R.string.tool_blend, ToolFamily.OVERLAY), chip(R.string.tool_animate, ToolFamily.OVERLAY),
            chip(R.string.tool_fade, ToolFamily.OVERLAY), chip(R.string.tool_timing, ToolFamily.OVERLAY),
        )
        assertRow("shape overlay", shape, listOf(null), listOf(10))
        val effect = listOf(
            chip(R.string.tool_effect, ToolFamily.OVERLAY), chip(R.string.tool_effect_look, ToolFamily.OVERLAY),
            chip(R.string.tool_fade, ToolFamily.OVERLAY), chip(R.string.tool_timing, ToolFamily.OVERLAY),
        )
        assertRow("effect overlay", effect, listOf(null), listOf(4))

        // An audio file: 4 + 1 + 11 + 1 + 3 = 20.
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
        assertRow("audio file", audioFile,
            listOf(R.string.toolgroup_this_file, R.string.toolgroup_at_playhead, R.string.toolgroup_sound, R.string.toolgroup_add, R.string.toolgroup_file),
            listOf(4, 1, 11, 1, 3))
    }
}
