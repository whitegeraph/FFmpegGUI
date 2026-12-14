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
 */
@Composable
fun ClipOnlyPanelOffer(
    tool: ClipOnlyTool,
    @StringRes titleRes: Int,
    clips: List<Clip>,
    playheadClipId: String?,
    isStill: (Clip) -> Boolean,
    onPick: (String) -> Unit,
) {
    val offer = clipOffer(tool, clips.map { ClipCandidate(it.id, isStill(it)) }, playheadClipId)
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (offer) {
            is ClipOffer.Offer -> {
                Text(
                    text = stringResource(R.string.clip_offer_pick, stringResource(titleRes)),
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(onClick = { onPick(clips[offer.index].id) }) {
                    Text(stringResource(R.string.clip_offer_switch, offer.index + 1), maxLines = 1)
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
