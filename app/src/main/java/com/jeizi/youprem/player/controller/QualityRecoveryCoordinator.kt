package com.jeizi.youprem.player.controller

enum class QualityRecoveryFailureKind {
    EXPIRED_OR_FORBIDDEN,
    CODEC_OR_DECODER,
    NETWORK,
    MANIFEST_OR_SOURCE,
    UNKNOWN
}

sealed interface QualityRecoveryAction {
    data class RestorePrevious(val previousKey: String) : QualityRecoveryAction
    data object RefreshStreamUrl : QualityRecoveryAction
    data object TryAutoFallback : QualityRecoveryAction
    data object BoundedRetry : QualityRecoveryAction
    data class Fail(val title: String, val message: String) : QualityRecoveryAction
}

/**
 * Pure Kotlin state machine coordinating bounded, loop-free recovery when a
 * manually selected video quality or active stream fails during playback.
 */
class QualityRecoveryCoordinator(
    private val maxRecoveryAttempts: Int = MAX_RECOVERY_ATTEMPTS
) {
    var generation: Long = 0L
        private set
    var inQualitySwitch: Boolean = false
        private set
    var previousWorkingKey: String? = null
        private set
    var attemptsUsed: Int = 0
        private set
    var hasRefreshedUrl: Boolean = false
        private set
    var hasRetriedNetwork: Boolean = false
        private set
    var hasTriedAutoFallback: Boolean = false
        private set

    private val failedKeys = mutableSetOf<String>()

    fun resetForNewVideo() {
        generation++
        inQualitySwitch = false
        previousWorkingKey = null
        attemptsUsed = 0
        hasRefreshedUrl = false
        hasRetriedNetwork = false
        hasTriedAutoFallback = false
        failedKeys.clear()
    }

    fun beginQualitySwitch(previousKey: String?) {
        generation++
        inQualitySwitch = true
        previousWorkingKey = previousKey?.takeIf { it.isNotBlank() }
        attemptsUsed = 0
        hasRefreshedUrl = false
        hasRetriedNetwork = false
        hasTriedAutoFallback = false
    }

    fun markPlaybackRecovered() {
        inQualitySwitch = false
        attemptsUsed = 0
        hasRefreshedUrl = false
        hasRetriedNetwork = false
        hasTriedAutoFallback = false
        failedKeys.clear()
    }

    fun markCandidateFailed(key: String?) {
        if (!key.isNullOrBlank()) {
            failedKeys.add(key)
        }
    }

    fun isCandidateFailed(key: String?): Boolean {
        return !key.isNullOrBlank() && key in failedKeys
    }

    fun isStale(capturedGeneration: Long): Boolean = capturedGeneration != generation

    fun nextAction(
        failedKey: String?,
        failureKind: QualityRecoveryFailureKind,
        canRefreshUrl: Boolean,
        hasAutoFallback: Boolean
    ): QualityRecoveryAction {
        markCandidateFailed(failedKey)

        if (attemptsUsed >= maxRecoveryAttempts) {
            return terminalFailure()
        }

        val prev = previousWorkingKey
        if (inQualitySwitch) {
            // A. Prefer restoring the previous known-working stream when still eligible.
            if (!prev.isNullOrBlank() && prev !in failedKeys) {
                attemptsUsed++
                return QualityRecoveryAction.RestorePrevious(prev)
            }
            // B. Try one controlled re-extraction for expired/forbidden URLs.
            if (failureKind == QualityRecoveryFailureKind.EXPIRED_OR_FORBIDDEN &&
                canRefreshUrl && !hasRefreshedUrl
            ) {
                attemptsUsed++
                hasRefreshedUrl = true
                return QualityRecoveryAction.RefreshStreamUrl
            }
            // C. Try a different compatible stream via Auto selection.
            if (hasAutoFallback && !hasTriedAutoFallback) {
                attemptsUsed++
                hasTriedAutoFallback = true
                return QualityRecoveryAction.TryAutoFallback
            }
            return terminalFailure()
        }

        // Standard (non-quality-switch) failure handling.
        return when (failureKind) {
            QualityRecoveryFailureKind.EXPIRED_OR_FORBIDDEN -> {
                when {
                    canRefreshUrl && !hasRefreshedUrl -> {
                        attemptsUsed++
                        hasRefreshedUrl = true
                        QualityRecoveryAction.RefreshStreamUrl
                    }
                    hasAutoFallback && !hasTriedAutoFallback -> {
                        attemptsUsed++
                        hasTriedAutoFallback = true
                        QualityRecoveryAction.TryAutoFallback
                    }
                    else -> terminalFailure()
                }
            }
            QualityRecoveryFailureKind.NETWORK -> {
                when {
                    !hasRetriedNetwork -> {
                        attemptsUsed++
                        hasRetriedNetwork = true
                        QualityRecoveryAction.BoundedRetry
                    }
                    hasAutoFallback && !hasTriedAutoFallback -> {
                        attemptsUsed++
                        hasTriedAutoFallback = true
                        QualityRecoveryAction.TryAutoFallback
                    }
                    else -> terminalFailure()
                }
            }
            QualityRecoveryFailureKind.CODEC_OR_DECODER,
            QualityRecoveryFailureKind.MANIFEST_OR_SOURCE,
            QualityRecoveryFailureKind.UNKNOWN -> {
                if (hasAutoFallback && !hasTriedAutoFallback) {
                    attemptsUsed++
                    hasTriedAutoFallback = true
                    QualityRecoveryAction.TryAutoFallback
                } else {
                    terminalFailure()
                }
            }
        }
    }

    private fun terminalFailure(): QualityRecoveryAction.Fail {
        return if (inQualitySwitch) {
            QualityRecoveryAction.Fail(
                title = "Can't play this quality",
                message = "Try another quality or switch to Auto."
            )
        } else {
            QualityRecoveryAction.Fail(
                title = "Playback error",
                message = "This video stream is currently unavailable."
            )
        }
    }

    companion object {
        const val MAX_RECOVERY_ATTEMPTS = 3
    }
}
