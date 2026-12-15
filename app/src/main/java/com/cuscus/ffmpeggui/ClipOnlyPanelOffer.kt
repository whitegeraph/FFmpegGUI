package com.cuscus.ffmpeggui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cuscus.ffmpeggui.core.editing.ClipCandidate
import com.cuscus.ffmpeggui.core.editing.ClipOffer
import com.cuscus.ffmpeggui.core.editing.ClipOnlyTool
import com.cuscus.ffmpeggui.core.editing.clipOffer
import com.cuscus.ffmpeggui.core.timeline.Clip

/**
 * What a one-clip tool shows while the whole video is in focus: the clip it can
 * change, one tap away, or a plain sentence saying why there is nothing to offer.
 *
 * Which clip that is comes from clipOffer() in :core, where it is tested without a
 * device. This only draws the answer and hands the tap over: nothing is edited
 * here, so the controls can never write to a clip the user has not picked.
 *
 * [clips] is the list that really plays, so a clip trimmed out of the whole video
 * is never offered: the export will not contain it, and the panel that follows the
 * tap works over that same list. [numberIn] is the timeline's own list, only so the
 * number on the button matches the number on the scope chip beside it.
 */
@Composable
fun ClipOnlyPanelOffer(
    tool: ClipOnlyTool,
    @StringRes titleRes: Int,
    clips: List<Clip>,
    numberIn: List<Clip>,
    playheadClipId: String?,
    isStill: (Clip) -> Boolean,
    onPick: (String) -> Unit,
) {
    val offer = clipOffer(tool, clips.map { ClipCandidate(it.id, isStill(it)) }, playheadClipId)
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (offer) {
            is ClipOffer.Offer -> {
                val picked = clips[offer.index]
                val timelineIndex = numberIn.indexOfFirst { it.id == picked.id }
                val number = if (timelineIndex >= 0) timelineIndex + 1 else offer.index + 1
                Text(
                    text = stringResource(R.string.clip_offer_pick, stringResource(titleRes)),
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = { onPick(picked.id) }) {
                    // No maxLines: a long label wraps rather than being cut (rule 5).
                    Text(stringResource(R.string.clip_offer_switch, number))
                }
            }

            is ClipOffer.None -> Text(
                text = when (offer.reason) {
                    ClipOffer.Reason.NoClips -> stringResource(R.string.clip_offer_no_clips)
                    ClipOffer.Reason.NeedsAPicture -> stringResource(R.string.clip_offer_needs_picture)
                    ClipOffer.Reason.NeedsFollowingClip -> stringResource(R.string.clip_offer_needs_next)
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
