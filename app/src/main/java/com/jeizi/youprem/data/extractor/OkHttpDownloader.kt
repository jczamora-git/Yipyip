package com.jeizi.youprem.data.extractor

import com.jeizi.youprem.core.network.NetworkModule
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as ExtractorRequest
import org.schabi.newpipe.extractor.downloader.Response as ExtractorResponse
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException

/**
 * OkHttp-backed [Downloader] implementation for NewPipeExtractor.
 * Executed on background dispatchers by repositories; never called on the UI thread.
 */
class OkHttpDownloader(
    private val client: OkHttpClient
) : Downloader() {

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: ExtractorRequest): ExtractorResponse {
        val httpMethod = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val dataToSend = request.dataToSend()

        val requestBody = if (dataToSend != null) {
            dataToSend.toRequestBody(null)
        } else if (httpMethod == "POST" || httpMethod == "PUT" || httpMethod == "PATCH") {
            ByteArray(0).toRequestBody(null)
        } else {
            null
        }

        val okHttpRequestBuilder = Request.Builder()
            .method(httpMethod, requestBody)
            .url(url)
            .header("User-Agent", NetworkModule.USER_AGENT)

        for ((headerName, headerValues) in headers) {
            if (headerValues.size > 1) {
                okHttpRequestBuilder.removeHeader(headerName)
                for (value in headerValues) {
                    okHttpRequestBuilder.addHeader(headerName, value)
                }
            } else if (headerValues.size == 1) {
                okHttpRequestBuilder.header(headerName, headerValues[0])
            }
        }

        client.newCall(okHttpRequestBuilder.build()).execute().use { response ->
            if (response.code == 429) {
                throw ReCaptchaException("reCaptcha Challenge requested", url)
            }

            val bodyString = response.body?.string()
            val latestUrl = response.request.url.toString()

            return ExtractorResponse(
                response.code,
                response.message,
                response.headers.toMultimap(),
                bodyString,
                latestUrl
            )
        }
    }
}
