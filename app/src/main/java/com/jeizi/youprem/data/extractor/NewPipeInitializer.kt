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
    @Volatile
    private var initialized = false

    fun ensureInitialized() {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                val locale = Locale.getDefault()
                val localization = Localization.fromLocale(locale)
                val contentCountry = ContentCountry(locale.country.ifBlank { "US" })
                NewPipe.init(
                    OkHttpDownloader(NetworkModule.okHttpClient),
                    localization,
                    contentCountry
                )
                initialized = true
            }
        }
    }

    val youtubeServiceId: Int
        get() = ServiceList.YouTube.serviceId
}
