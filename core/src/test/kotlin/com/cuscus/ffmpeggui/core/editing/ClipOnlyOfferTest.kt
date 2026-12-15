package com.cuscus.ffmpeggui.core.editing

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Which clip each one-clip tool offers with the whole video in focus, and what it
 * says when it has nothing to offer. No device needed: the rule is pure.
 */
class ClipOnlyOfferTest {
    private val twoVideos = listOf(ClipCandidate("a"), ClipCandidate("b"))
    private val videoThenStill = listOf(ClipCandidate("a"), ClipCandidate("b", isStill = true))
    private val oneClip = listOf(ClipCandidate("a"))
    private val threeClips = listOf(ClipCandidate("a"), ClipCandidate("b"), ClipCandidate("c"))

    @Test
    fun framingOffersTheFirstClipWhenThePlayheadNamesNone() {
        assertEquals(ClipOffer.Offer(0), clipOffer(ClipOnlyTool.FRAMING, twoVideos, null))
    }

    @Test
    fun framingOffersTheClipUnderThePlayhead() {
        assertEquals(ClipOffer.Offer(1), clipOffer(ClipOnlyTool.FRAMING, twoVideos, "b"))
    }

    @Test
    fun framingIgnoresAPlayheadThatIsNotAClip() {
        assertEquals(ClipOffer.Offer(0), clipOffer(ClipOnlyTool.FRAMING, twoVideos, "gone"))
    }

    @Test
    fun motionOffersAStillUnderThePlayhead() {
        assertEquals(ClipOffer.Offer(1), clipOffer(ClipOnlyTool.MOTION, videoThenStill, "b"))
    }

    @Test
    fun motionSkipsAVideoUnderThePlayheadForTheNextStill() {
        assertEquals(ClipOffer.Offer(1), clipOffer(ClipOnlyTool.MOTION, videoThenStill, "a"))
    }

    @Test
    fun motionSaysItNeedsAPictureWhenTheVideoHasNoStill() {
        assertEquals(
            ClipOffer.None(ClipOffer.Reason.NeedsAPicture),
            clipOffer(ClipOnlyTool.MOTION, twoVideos, "a"),
        )
    }

    @Test
    fun transitionOffersAFirstClipThatHasOneAfterIt() {
        assertEquals(ClipOffer.Offer(0), clipOffer(ClipOnlyTool.TRANSITION, twoVideos, null))
    }

    @Test
    fun transitionOffersTheClipUnderThePlayheadWhenOneFollows() {
        assertEquals(ClipOffer.Offer(1), clipOffer(ClipOnlyTool.TRANSITION, threeClips, "b"))
    }

    @Test
    fun transitionNeverOffersTheLastClip() {
        assertEquals(ClipOffer.Offer(0), clipOffer(ClipOnlyTool.TRANSITION, twoVideos, "b"))
    }

    @Test
    fun transitionSaysItNeedsAClipAfterWhenThereIsOnlyOne() {
        assertEquals(
            ClipOffer.None(ClipOffer.Reason.NeedsFollowingClip),
            clipOffer(ClipOnlyTool.TRANSITION, oneClip, "a"),
        )
    }

    @Test
    fun everyToolSaysSoOnAnEmptyTimeline() {
        for (tool in ClipOnlyTool.entries) {
            assertEquals(tool.name, ClipOffer.None(ClipOffer.Reason.NoClips), clipOffer(tool, emptyList(), null))
        }
    }
}
