package com.jeizi.youprem.player.pip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PipEligibilityTest {

    private fun baseInput(
        isHostPipSupported: Boolean = true,
        isPipEnabledByUser: Boolean = true,
        isOnWatchScreen: Boolean = true,
        hasActiveMedia: Boolean = true,
        isPlaying: Boolean = true,
        hasVideoFrame: Boolean = true,
        isAudioOnly: Boolean = false,
        hasError: Boolean = false,
        isEnded: Boolean = false,
        isInPipMode: Boolean = false,
        isOnboarding: Boolean = false
    ) = PipEligibilityInput(
        isHostPipSupported = isHostPipSupported,
        isPipEnabledByUser = isPipEnabledByUser,
        isOnWatchScreen = isOnWatchScreen,
        hasActiveMedia = hasActiveMedia,
        isPlaying = isPlaying,
        hasVideoFrame = hasVideoFrame,
        isAudioOnly = isAudioOnly,
        hasError = hasError,
        isEnded = isEnded,
        isInPipMode = isInPipMode,
        isOnboarding = isOnboarding
    )

    @Test
    fun allowsManualAndAutoEntryWhenFullyEligible() {
        val input = baseInput()
        assertTrue(PipEligibility.canEnterPipManually(input))
        assertTrue(PipEligibility.canAutoEnterPip(input))
    }

    @Test
    fun blocksAutoEntryWhenPausedWhileAllowingManualEntry() {
        val input = baseInput(isPlaying = false)
        assertTrue(PipEligibility.canEnterPipManually(input))
        assertFalse(PipEligibility.canAutoEnterPip(input))
    }

    @Test
    fun disablesPipInKodokOrUnsupportedHost() {
        val input = baseInput(isHostPipSupported = false)
        assertFalse(PipEligibility.canEnterPipManually(input))
        assertFalse(PipEligibility.canAutoEnterPip(input))
    }

    @Test
    fun disablesPipWhenUserTurnedOffSetting() {
        val input = baseInput(isPipEnabledByUser = false)
        assertFalse(PipEligibility.canEnterPipManually(input))
        assertFalse(PipEligibility.canAutoEnterPip(input))
    }

    @Test
    fun blocksPipForIneligibleScreensAndPlaybackStates() {
        assertFalse(PipEligibility.canAutoEnterPip(baseInput(isOnWatchScreen = false)))
        assertFalse(PipEligibility.canAutoEnterPip(baseInput(hasActiveMedia = false)))
        assertFalse(PipEligibility.canAutoEnterPip(baseInput(hasVideoFrame = false)))
        assertFalse(PipEligibility.canAutoEnterPip(baseInput(isAudioOnly = true)))
        assertFalse(PipEligibility.canAutoEnterPip(baseInput(hasError = true)))
        assertFalse(PipEligibility.canAutoEnterPip(baseInput(isEnded = true)))
        assertFalse(PipEligibility.canAutoEnterPip(baseInput(isInPipMode = true)))
        assertFalse(PipEligibility.canAutoEnterPip(baseInput(isOnboarding = true)))
    }

    @Test
    fun clampsAspectRatioToAndroidPipBoundsAndHandlesInvalidValues() {
        assertEquals(178 to 100, PipEligibility.computeClampedAspectRatio(16f / 9f))
        assertEquals(56 to 100, PipEligibility.computeClampedAspectRatio(9f / 16f))
        assertEquals(238 to 100, PipEligibility.computeClampedAspectRatio(4.0f))
        assertEquals(42 to 100, PipEligibility.computeClampedAspectRatio(0.1f))
        assertEquals(16 to 9, PipEligibility.computeClampedAspectRatio(0f))
        assertEquals(16 to 9, PipEligibility.computeClampedAspectRatio(Float.NaN))
        assertEquals(16 to 9, PipEligibility.computeClampedAspectRatio(Float.POSITIVE_INFINITY))
    }
}
