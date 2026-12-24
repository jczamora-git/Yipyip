package com.jeizi.youprem.data.extractor

import com.jeizi.youprem.core.network.NetworkModule
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import java.util.Locale

/**
 * Thread-safe one-time initializer for NewPipeExtractor.
 */
object NewPipeInitializer {
    const val PREFERRED_TRENDING_COUNTRY_CODE = "PH"

    @Volatile
    private var initialized = false

    fun ensureInitialized() {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                val locale = Locale.getDefault()
                val localization = Localization.fromLocale(locale)
                val supported = ServiceList.YouTube.supportedCountries
                val preferredCode = when {
                    supported.any { it.countryCode.equals(PREFERRED_TRENDING_COUNTRY_CODE, ignoreCase = true) } ->
                        PREFERRED_TRENDING_COUNTRY_CODE
                    locale.country.isNotBlank() &&
                        supported.any { it.countryCode.equals(locale.country, ignoreCase = true) } ->
                        locale.country
                    else -> locale.country.ifBlank { "US" }
                }
                val contentCountry = ContentCountry(preferredCode)
                NewPipe.init(
                    OkHttpDownloader(NetworkModule.okHttpClient),
                    localization,
                    contentCountry
                )
                initialized = true
            }
        }
    }

    /**
     * Resolves the preferred content country for YouTube trending kiosks.
     * Prefers Philippines (PH) when supported by the extractor, otherwise falls
     * back to the currently configured NewPipe content country.
     */
    fun preferredTrendingCountry(): ContentCountry {
        ensureInitialized()
        val supported = ServiceList.YouTube.supportedCountries
        val phSupported = supported.any {
            it.countryCode.equals(PREFERRED_TRENDING_COUNTRY_CODE, ignoreCase = true)
        }
        return if (phSupported) {
            ContentCountry(PREFERRED_TRENDING_COUNTRY_CODE)
        } else {
            NewPipe.getPreferredContentCountry()
        }
    }

    val youtubeServiceId: Int
        get() = ServiceList.YouTube.serviceId
}
