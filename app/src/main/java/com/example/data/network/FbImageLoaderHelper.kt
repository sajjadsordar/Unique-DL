package com.example.data.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil.ImageLoader
import coil.request.ImageRequest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Dedicated Coil ImageLoader & HD bitmap downloader for Facebook CDN / lookaside image URLs.
 *
 * Why this fixes blank avatars & cover photos:
 * - Facebook's `lookaside.fbsbx.com` crawler media endpoint returns HTTP 403/HTML unless
 *   requested with the `facebookexternalhit/1.1` User-Agent.
 * - Signed `scontent-*.fbcdn.net` URLs load cleanly with a standard browser User-Agent
 *   and `Referer: https://www.facebook.com/`.
 * - Never includes HttpLoggingInterceptor so session cookies can never leak to logs.
 */
object FbImageLoaderHelper {

    private const val CRAWLER_UA = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    @Volatile
    private var cachedOkHttp: OkHttpClient? = null

    @Volatile
    private var cachedImageLoader: ImageLoader? = null

    private fun getOkHttpClient(): OkHttpClient {
        cachedOkHttp?.let { return it }
        return synchronized(this) {
            cachedOkHttp ?: OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .addInterceptor { chain ->
                    val orig = chain.request()
                    val host = orig.url.host.lowercase(Locale.US)
                    val isLookaside = host.contains("lookaside.fbsbx.com")
                    val isFbHost = isLookaside ||
                        host.endsWith("fbcdn.net") ||
                        host.endsWith("fbsbx.com") ||
                        host.endsWith("facebook.com")

                    val reqBuilder = orig.newBuilder()
                    if (isLookaside) {
                        reqBuilder
                            .header("User-Agent", CRAWLER_UA)
                            .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                    } else if (isFbHost) {
                        reqBuilder
                            .header("User-Agent", BROWSER_UA)
                            .header("Referer", "https://www.facebook.com/")
                            .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                    }
                    chain.proceed(reqBuilder.build())
                }
                .build()
                .also { cachedOkHttp = it }
        }
    }

    fun getImageLoader(context: Context): ImageLoader {
        cachedImageLoader?.let { return it }
        return synchronized(this) {
            cachedImageLoader ?: ImageLoader.Builder(context.applicationContext)
                .okHttpClient(getOkHttpClient())
                .crossfade(true)
                .build()
                .also { cachedImageLoader = it }
        }
    }

    fun buildRequest(context: Context, url: String): ImageRequest =
        ImageRequest.Builder(context)
            .data(url)
            .crossfade(true)
            .allowHardware(true)
            .build()

    /**
     * Downloads the full-resolution image bytes using the Facebook-aware OkHttp client
     * and decodes them into a Bitmap ready for `MediaSaver.saveBitmapToGallery`.
     */
    suspend fun downloadBitmap(
        url: String,
        optionalCookie: String? = null
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) return@withContext null

        val reqBuilder = Request.Builder()
            .url(cleanUrl)
            .get()

        if (!optionalCookie.isNullOrBlank()) {
            val host = runCatching { java.net.URI(cleanUrl).host?.lowercase(Locale.US) }.getOrNull().orEmpty()
            if (host.endsWith("facebook.com") || host.endsWith("fbsbx.com")) {
                reqBuilder.header("Cookie", optionalCookie.trim())
            }
        }

        runCatching {
            getOkHttpClient().newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
                if (contentType.startsWith("text/html")) return@use null
                val bytes = resp.body?.bytes() ?: return@use null
                if (bytes.isEmpty()) return@use null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }.getOrNull()
    }
}
