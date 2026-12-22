package com.jeizi.youprem.data.repository

import com.jeizi.youprem.data.model.ExtractorError
import com.jeizi.youprem.data.model.ExtractorErrorKind
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ContentNotSupportedException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException

object ExtractorErrorMapper {
    fun map(throwable: Throwable): ExtractorError {
        return when (throwable) {
            is PrivateContentException -> ExtractorError(
                kind = ExtractorErrorKind.PRIVATE_VIDEO,
                message = "This video is private and cannot be played.",
                cause = throwable
            )
            is AgeRestrictedContentException -> ExtractorError(
                kind = ExtractorErrorKind.AGE_RESTRICTED,
                message = "This video is age-restricted and cannot be accessed without sign-in.",
                cause = throwable
            )
            is GeographicRestrictionException -> ExtractorError(
                kind = ExtractorErrorKind.GEO_RESTRICTED,
                message = "This video is not available in your region.",
                cause = throwable
            )
            is ContentNotSupportedException -> ExtractorError(
                kind = ExtractorErrorKind.UNSUPPORTED,
                message = "This content format is not currently supported.",
                cause = throwable
            )
            is ContentNotAvailableException -> ExtractorError(
                kind = ExtractorErrorKind.CONTENT_NOT_AVAILABLE,
                message = throwable.message?.takeIf { it.isNotBlank() }
                    ?: "This video is unavailable.",
                cause = throwable
            )
            is ReCaptchaException -> ExtractorError(
                kind = ExtractorErrorKind.RECAPTCHA,
                message = "YouTube requested a verification challenge. Please try again later.",
                cause = throwable
            )
            is IOException -> ExtractorError(
                kind = ExtractorErrorKind.NETWORK,
                message = "Network error. Check your internet connection and try again.",
                cause = throwable
            )
            else -> ExtractorError(
                kind = ExtractorErrorKind.UNKNOWN,
                message = throwable.message?.takeIf { it.isNotBlank() }
                    ?: "Something went wrong while loading data.",
                cause = throwable
            )
        }
    }
}
