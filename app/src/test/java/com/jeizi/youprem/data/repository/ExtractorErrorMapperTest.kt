package com.jeizi.youprem.data.repository

import com.jeizi.youprem.data.model.ExtractorErrorKind
import org.junit.Assert.assertEquals
import org.junit.Test
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException

class ExtractorErrorMapperTest {

    @Test
    fun mapsCommonExtractorAndNetworkErrors() {
        assertEquals(
            ExtractorErrorKind.PRIVATE_VIDEO,
            ExtractorErrorMapper.map(PrivateContentException("private")).kind
        )
        assertEquals(
            ExtractorErrorKind.AGE_RESTRICTED,
            ExtractorErrorMapper.map(AgeRestrictedContentException("age")).kind
        )
        assertEquals(
            ExtractorErrorKind.GEO_RESTRICTED,
            ExtractorErrorMapper.map(GeographicRestrictionException("geo")).kind
        )
        assertEquals(
            ExtractorErrorKind.CONTENT_NOT_AVAILABLE,
            ExtractorErrorMapper.map(ContentNotAvailableException("unavailable")).kind
        )
        assertEquals(
            ExtractorErrorKind.RECAPTCHA,
            ExtractorErrorMapper.map(ReCaptchaException("captcha", "https://youtube.com")).kind
        )
        assertEquals(
            ExtractorErrorKind.NETWORK,
            ExtractorErrorMapper.map(IOException("offline")).kind
        )
    }
}
