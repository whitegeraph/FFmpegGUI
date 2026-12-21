package com.cuscus.ffmpeggui

/*
 * Rows of the tool row, by the scope each tool acts on (fix #5, option B; row v2,
 * tool-groups-2). Each row has its essentials, the chips always on screen in the
 * order the owner gave, and the groups behind a button that opens its chips sideways.
 *
 * ConfigScreen.kt builds one flat list of ToolbarItem per selection (whole video,
 * the whole video's sound row, a clip, a sound, a text or picture, an audio file)
 * and hands it to EditorToolbar(items = ...). Those lists close over ConfigScreen's
 * own state, so the row is decided here from the tools a row holds: the label
 * each chip was built with (R.string ids) and nothing else. Every row's tools are
 * listed once below; a tool no essential or group names stays in the row's first
 * group, so a new tool can never drop out of the row. Shape and effect rows are one
 * scope: they come back as a single group and get no heading.
 */

/** One group definition: its heading ([labelRes]) and the labels of the tools in it. */
private class GroupDef(val labelRes: Int, val ids: Set<Int>)

/** One tool row: the chips always shown ([essentials]), and the [groups] behind buttons. */
class ToolRow(val essentials: List<ToolbarItem>, val groups: List<ToolGroup>)

/** The whole-video row's essentials, in the owner's order. */
private val WHOLE_VIDEO_ESSENTIALS = listOf(
    R.string.tool_split,
    R.string.tool_freeze,
    R.string.tool_add_sound,
    R.string.tool_text,
    R.string.tool_image,
    R.string.tool_shape,
    R.string.tool_speed,
    R.string.tool_transform,
    R.string.tool_canvas,
)

/** The clip row's essentials (a still or GIF clip keeps the ones it has). */
private val CLIP_ESSENTIALS = listOf(
    R.string.tool_freeze,
    R.string.tool_speed,
    R.string.tool_transform,
)

private fun groupedRow(items: List<ToolbarItem>, essentialIds: List<Int>, vararg defs: GroupDef): ToolRow {
    val used = java.util.IdentityHashMap<ToolbarItem, Boolean>()
    val essentials = essentialIds.mapNotNull { id ->
        items.firstOrNull { it.labelRes == id && used.put(it, true) == null }
    }
    val groups = defs.map { def ->
        (def.labelRes as Int?) to items.filter { it.labelRes in def.ids && used.put(it, true) == null }
    }.filter { it.second.isNotEmpty() }.toMutableList()
    val rest = items.filter { used[it] == null }
    if (rest.isNotEmpty()) {
        // Nothing may be lost: a tool no essential or group names joins the first group.
        if (groups.isEmpty()) groups.add(null to rest)
        else groups[0] = groups[0].first to (groups[0].second + rest)
    }
    return ToolRow(essentials, groups.map { (label, list) -> ToolGroup(label, list) })
}

private fun plainRow(items: List<ToolbarItem>, vararg defs: GroupDef): ToolRow =
    groupedRow(items, emptyList(), *defs)

/** The tool row for the flat list ConfigScreen.kt builds for the current selection. */
fun toolRow(items: List<ToolbarItem>): ToolRow {
    fun has(id: Int) = items.any { it.labelRes == id }
    return when {
        // An audio file's own row.
        has(R.string.tool_cover) -> plainRow(
            items,
            GroupDef(R.string.toolgroup_this_file, setOf(R.string.tool_trim, R.string.tool_speed, R.string.tool_fade, R.string.tool_parts)),
            GroupDef(R.string.toolgroup_at_playhead, setOf(R.string.tool_split)),
            GroupDef(R.string.toolgroup_sound, setOf(R.string.tool_audio, R.string.tool_voice_split, R.string.tool_equalizer, R.string.tool_audio_denoise, R.string.tool_clean, R.string.tool_dynamics, R.string.tool_space, R.string.tool_effects, R.string.tool_pitch, R.string.tool_stereo, R.string.tool_silence)),
            GroupDef(R.string.toolgroup_add, setOf(R.string.tool_add_sound)),
            GroupDef(R.string.toolgroup_file, setOf(R.string.tool_tags, R.string.tool_cover, R.string.tool_command)),
        )
        // A text's own row.
        has(R.string.tool_text_edit) -> plainRow(
            items,
            GroupDef(R.string.toolgroup_this_text, setOf(R.string.tool_text_edit, R.string.tool_style, R.string.tool_border, R.string.tool_shadow, R.string.tool_text_box)),
            GroupDef(R.string.toolgroup_place_motion, setOf(R.string.tool_position, R.string.tool_rotate, R.string.tool_blend, R.string.tool_animate, R.string.tool_fade, R.string.tool_timing)),
        )
        // A sound's own row.
        has(R.string.tool_replace) && has(R.string.tool_repeat) -> plainRow(
            items,
            GroupDef(R.string.toolgroup_this_sound, setOf(R.string.tool_trim, R.string.tool_volume, R.string.tool_speed, R.string.tool_voice, R.string.tool_fade, R.string.tool_equalizer, R.string.tool_repeat, R.string.tool_replace)),
            GroupDef(R.string.toolgroup_effects, setOf(R.string.tool_clean, R.string.tool_dynamics, R.string.tool_space, R.string.tool_effects, R.string.tool_stereo)),
        )
        // A picture's or video overlay's own row (the Replace chip marks it).
        has(R.string.tool_replace) -> plainRow(
            items,
            GroupDef(R.string.toolgroup_this_picture, setOf(R.string.tool_position, R.string.tool_overlay_crop, R.string.tool_rotate, R.string.tool_border, R.string.tool_shadow, R.string.tool_opacity)),
            GroupDef(R.string.toolgroup_look, setOf(R.string.tool_adjust, R.string.tool_blend, R.string.tool_key, R.string.tool_magic_erase)),
            GroupDef(R.string.toolgroup_motion, setOf(R.string.tool_animate, R.string.tool_fade, R.string.tool_timing)),
            GroupDef(R.string.toolgroup_sound, setOf(R.string.tool_volume)),
            GroupDef(R.string.tool_replace, setOf(R.string.tool_replace)),
        )
        // A clip's own row in the video editor: the essentials stay out, the rest grouped.
        has(R.string.tool_framing) -> groupedRow(
            items,
            CLIP_ESSENTIALS,
            GroupDef(R.string.toolgroup_this_clip, setOf(R.string.tool_trim, R.string.tool_freeze, R.string.tool_motion, R.string.tool_speed, R.string.tool_transform, R.string.tool_framing, R.string.tool_color, R.string.image_tool_details, R.string.tool_key, R.string.tool_watermark_rail, R.string.tool_fade, R.string.tool_transition)),
            GroupDef(R.string.toolgroup_smart, setOf(R.string.tool_smart_cuts, R.string.tool_smart_scenes, R.string.tool_smart_beats)),
            GroupDef(R.string.toolgroup_sound, setOf(R.string.tool_volume, R.string.tool_audio_denoise, R.string.tool_voice_split, R.string.tool_equalizer, R.string.tool_clean, R.string.tool_dynamics, R.string.tool_space, R.string.tool_effects, R.string.tool_stereo, R.string.tool_pitch)),
        )
        // The video editor's whole-video row.
        has(R.string.tool_split) -> groupedRow(
            items,
            WHOLE_VIDEO_ESSENTIALS,
            GroupDef(R.string.scope_whole, setOf(R.string.tool_watermark_rail, R.string.tool_trim, R.string.tool_smart_cuts, R.string.tool_smart_scenes, R.string.tool_smart_beats, R.string.tool_smart_follow_crop, R.string.tool_auto_dub, R.string.image_tool_layers, R.string.tool_color, R.string.image_tool_details, R.string.tool_key, R.string.tool_hdr, R.string.tool_stabilize, R.string.tool_transform, R.string.tool_speed, R.string.tool_fade, R.string.tool_canvas, R.string.tool_subtitle)),
            GroupDef(R.string.toolgroup_at_playhead, setOf(R.string.tool_split, R.string.tool_freeze)),
            GroupDef(R.string.toolgroup_add, setOf(R.string.tool_text, R.string.tool_image, R.string.tool_shape, R.string.tool_effects_add, R.string.tool_add_sound)),
            GroupDef(R.string.toolgroup_sound, setOf(R.string.tool_audio)),
            GroupDef(R.string.toolgroup_file, setOf(R.string.tool_gif, R.string.tool_tags, R.string.tool_extract, R.string.tool_remux, R.string.tool_command)),
        )
        // The video editor's sound row (opened by "Audio").
        has(R.string.tool_add_sound) -> plainRow(
            items,
            GroupDef(R.string.toolgroup_whole_sound, setOf(R.string.tool_volume, R.string.tool_voice_split, R.string.tool_equalizer, R.string.tool_audio_denoise, R.string.tool_clean, R.string.tool_dynamics, R.string.tool_space, R.string.tool_effects, R.string.tool_pitch, R.string.tool_stereo)),
            GroupDef(R.string.toolgroup_add, setOf(R.string.tool_add_sound)),
        )
        // A clip's own row in the audio editor.
        has(R.string.tool_trim) && has(R.string.tool_volume) -> plainRow(
            items,
            GroupDef(R.string.toolgroup_this_clip, setOf(R.string.tool_trim, R.string.tool_speed, R.string.tool_fade)),
            GroupDef(R.string.toolgroup_sound, setOf(R.string.tool_volume, R.string.tool_audio_denoise, R.string.tool_voice_split, R.string.tool_equalizer, R.string.tool_clean, R.string.tool_dynamics, R.string.tool_space, R.string.tool_effects, R.string.tool_stereo, R.string.tool_pitch)),
            GroupDef(R.string.toolgroup_smart, setOf(R.string.tool_smart_cuts, R.string.tool_smart_beats)),
        )
        // A shape or an effect: one scope, one group, no heading.
        else -> ToolRow(emptyList(), listOf(ToolGroup(null, items)))
    }
}
