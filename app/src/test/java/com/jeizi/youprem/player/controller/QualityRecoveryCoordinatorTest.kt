package com.jeizi.youprem.player.controller

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityRecoveryCoordinatorTest {

    @Test
    fun failedManualQualityRestoresPreviousWorkingStreamFirst() {
        val coordinator = QualityRecoveryCoordinator()
        coordinator.beginQualitySwitch(previousKey = "https://v/720")

        val action = coordinator.nextAction(
            failedKey = "https://v/1080",
            failureKind = QualityRecoveryFailureKind.CODEC_OR_DECODER,
            canRefreshUrl = true,
            hasAutoFallback = true
        )

        assertEquals(QualityRecoveryAction.RestorePrevious("https://v/720"), action)
        assertTrue(coordinator.isCandidateFailed("https://v/1080"))
        assertFalse(coordinator.isCandidateFailed("https://v/720"))
    }

    @Test
    fun fallsBackToAutoWhenPreviousWorkingStreamUnavailableOrFailed() {
        val coordinator = QualityRecoveryCoordinator()
        coordinator.beginQualitySwitch(previousKey = "https://v/720")
        coordinator.markCandidateFailed("https://v/720")

        val action = coordinator.nextAction(
            failedKey = "https://v/1080",
            failureKind = QualityRecoveryFailureKind.CODEC_OR_DECODER,
            canRefreshUrl = false,
            hasAutoFallback = true
        )

        assertEquals(QualityRecoveryAction.TryAutoFallback, action)
    }

    @Test
    fun refreshesExpiredUrlOnceDuringQualitySwitchWhenNoPreviousWorkingStream() {
        val coordinator = QualityRecoveryCoordinator()
        coordinator.beginQualitySwitch(previousKey = null)

        val first = coordinator.nextAction(
            failedKey = "https://v/1080",
            failureKind = QualityRecoveryFailureKind.EXPIRED_OR_FORBIDDEN,
            canRefreshUrl = true,
            hasAutoFallback = true
        )
        assertEquals(QualityRecoveryAction.RefreshStreamUrl, first)

        val second = coordinator.nextAction(
            failedKey = "https://v/1080-refreshed",
            failureKind = QualityRecoveryFailureKind.EXPIRED_OR_FORBIDDEN,
            canRefreshUrl = true,
            hasAutoFallback = true
        )
        assertEquals(QualityRecoveryAction.TryAutoFallback, second)
    }

    @Test
    fun returnsFailWhenNoFallbackCandidatesExist() {
        val coordinator = QualityRecoveryCoordinator()
        coordinator.beginQualitySwitch(previousKey = null)

        val action = coordinator.nextAction(
            failedKey = "https://v/1080",
            failureKind = QualityRecoveryFailureKind.CODEC_OR_DECODER,
            canRefreshUrl = false,
            hasAutoFallback = false
        )

        assertTrue(action is QualityRecoveryAction.Fail)
        val fail = action as QualityRecoveryAction.Fail
        assertEquals("Can't play this quality", fail.title)
        assertEquals("Try another quality or switch to Auto.", fail.message)
    }

    @Test
    fun boundsRecoveryAttemptsToPreventInfiniteLoops() {
        val coordinator = QualityRecoveryCoordinator(maxRecoveryAttempts = 2)
        coordinator.beginQualitySwitch(previousKey = "https://v/720")

        val first = coordinator.nextAction(
            failedKey = "https://v/1080",
            failureKind = QualityRecoveryFailureKind.EXPIRED_OR_FORBIDDEN,
            canRefreshUrl = true,
            hasAutoFallback = true
        )
        assertEquals(QualityRecoveryAction.RestorePrevious("https://v/720"), first)

        val second = coordinator.nextAction(
            failedKey = "https://v/720",
            failureKind = QualityRecoveryFailureKind.EXPIRED_OR_FORBIDDEN,
            canRefreshUrl = true,
            hasAutoFallback = true
        )
        assertEquals(QualityRecoveryAction.RefreshStreamUrl, second)

        val third = coordinator.nextAction(
            failedKey = "https://v/480",
            failureKind = QualityRecoveryFailureKind.EXPIRED_OR_FORBIDDEN,
            canRefreshUrl = true,
            hasAutoFallback = true
        )
        assertTrue(third is QualityRecoveryAction.Fail)
    }

    @Test
    fun newVideoResetsStateAndInvalidatesStaleGeneration() {
        val coordinator = QualityRecoveryCoordinator()
        coordinator.beginQualitySwitch(previousKey = "https://v/720")
        val oldGen = coordinator.generation
        coordinator.markCandidateFailed("https://v/1080")

        coordinator.resetForNewVideo()

        assertTrue(coordinator.isStale(oldGen))
        assertFalse(coordinator.inQualitySwitch)
        assertFalse(coordinator.isCandidateFailed("https://v/1080"))
        assertEquals(0, coordinator.attemptsUsed)
    }

    @Test
    fun networkFailurePerformsSingleBoundedRetryBeforeFallback() {
        val coordinator = QualityRecoveryCoordinator()

        val first = coordinator.nextAction(
            failedKey = "https://v/720",
            failureKind = QualityRecoveryFailureKind.NETWORK,
            canRefreshUrl = false,
            hasAutoFallback = true
        )
        assertEquals(QualityRecoveryAction.BoundedRetry, first)

        val second = coordinator.nextAction(
            failedKey = "https://v/720",
            failureKind = QualityRecoveryFailureKind.NETWORK,
            canRefreshUrl = false,
            hasAutoFallback = true
        )
        assertEquals(QualityRecoveryAction.TryAutoFallback, second)
    }
}
