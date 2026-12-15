package com.cuscus.ffmpeggui.core.editing

/**
 * The three tools that change one clip and nothing else.
 *
 * With the whole video in focus none of them has a clip to read, so instead of a
 * sentence that goes nowhere the panel offers a clip the tool can actually change.
 * Which clip that is depends on the tool, so the rule lives here and is tested
 * without a device.
 */
enum class ClipOnlyTool {
    /** Zoom and position: any clip. */
    FRAMING,

    /** A still picture slowly moving over itself: a still only. */
    MOTION,

    /** The join into the clip after this one: any clip except the last. */
    TRANSITION,
}

/** One clip as the rule sees it: its id, and whether its source is a still picture. */
data class ClipCandidate(val id: String, val isStill: Boolean = false)

/** What a clip-only tool can offer while the whole video is in focus. */
sealed interface ClipOffer {
    /** The clip to offer: [index] into the list the rule was given, in that order. */
    data class Offer(val index: Int) : ClipOffer

    /** Nothing this tool can change, and [reason] says why in the user's terms. */
    data class None(val reason: Reason) : ClipOffer

    enum class Reason {
        NoClips,
        NeedsAPicture,
        NeedsFollowingClip,
    }
}

/**
 * The clip [tool] should offer, nearest the playhead first: the clip under the
 * playhead when the tool can change it, else the first clip it can change.
 *
 * [clips] is the list that really plays, the one the panel that follows the tap also
 * works over, so a clip trimmed out of the whole video is never offered. The number
 * the button shows is looked up separately, in the timeline's own list, so it matches
 * the number on the scope chip beside it.
 *
 * [playheadId] is matched by id, never by position, because the two lists can differ
 * in membership after a trim.
 */
fun clipOffer(
    tool: ClipOnlyTool,
    clips: List<ClipCandidate>,
    playheadId: String? = null,
): ClipOffer {
    if (clips.isEmpty()) return ClipOffer.None(ClipOffer.Reason.NoClips)
    val eligible = clips.indices.filter { index ->
        when (tool) {
            ClipOnlyTool.FRAMING -> true
            ClipOnlyTool.MOTION -> clips[index].isStill
            ClipOnlyTool.TRANSITION -> index < clips.lastIndex
        }
    }
    if (eligible.isEmpty()) {
        return ClipOffer.None(
            when (tool) {
                ClipOnlyTool.MOTION -> ClipOffer.Reason.NeedsAPicture
                else -> ClipOffer.Reason.NeedsFollowingClip
            },
        )
    }
    val atPlayhead = eligible.firstOrNull { clips[it].id == playheadId }
    return ClipOffer.Offer(atPlayhead ?: eligible.first())
}
