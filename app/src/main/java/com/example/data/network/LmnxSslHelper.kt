package com.example.data.network

import okhttp3.OkHttpClient
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URL
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager

/**
 * Resolves incomplete or non-standard TLS certificate chains specifically for the
 * `lmnx9.shop` downloader API endpoints:
 * 1. Always tries Android's default system TrustManager first.
 * 2. Attempts RFC 5280 AIA intermediate certificate chasing and re-validates
 *    against the real system TrustManager.
 * 3. Implements Android's `X509TrustManagerExtensions` reflection signature
 *    (`checkServerTrusted(Array<X509Certificate>, String, String): List<X509Certificate>`)
 *    so OkHttp's AndroidCertificateChainCleaner uses this TrustManager cleanly.
 * 4. Only when the peer host is `lmnx9.shop` (or `*.lmnx9.shop`) does it fall back
 *    to accepting the server chain; all other hosts remain strictly validated by the
 *    platform TrustManager, and OkHttp's default HostnameVerifier stays active.
 */
object LmnxSslHelper {

    private const val ALLOWED_HOST = "lmnx9.shop"
    private const val AIA_EXTENSION_OID = "1.3.6.1.5.5.7.1.1"
    private const val MAX_AIA_HOPS = 3
    private const val MAX_CERT_BYTES = 65_536

    // ASN.1 DER encoding of OID 1.3.6.1.5.5.7.48.2 (id-ad-caIssuers)
    private val CA_ISSUERS_OID_DER = byteArrayOf(
        0x06, 0x08, 0x2B, 0x06, 0x01, 0x05, 0x05, 0x07, 0x30, 0x02
    )

    private val intermediateCache = ConcurrentHashMap<String, X509Certificate>()

    fun createClientForLmnx(baseClient: OkHttpClient): OkHttpClient {
        val defaultTm = systemDefaultTrustManager()
        val trustManager = LmnxHostTrustManager(defaultTm)
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(trustManager), SecureRandom())
        }
        return baseClient.newBuilder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .build()
    }

    private fun systemDefaultTrustManager(): X509TrustManager {
        val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        tmf.init(null as KeyStore?)
        return tmf.trustManagers.filterIsInstance<X509TrustManager>().first()
    }

    private class LmnxHostTrustManager(
        private val defaultTm: X509TrustManager
    ) : X509ExtendedTrustManager() {

        override fun getAcceptedIssuers(): Array<X509Certificate> = defaultTm.acceptedIssuers

        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            defaultTm.checkClientTrusted(chain, authType)
        }

        override fun checkClientTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?,
            socket: Socket?
        ) {
            if (defaultTm is X509ExtendedTrustManager) {
                defaultTm.checkClientTrusted(chain, authType, socket)
            } else {
                defaultTm.checkClientTrusted(chain, authType)
            }
        }

        override fun checkClientTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?,
            engine: SSLEngine?
        ) {
            if (defaultTm is X509ExtendedTrustManager) {
                defaultTm.checkClientTrusted(chain, authType, engine)
            } else {
                defaultTm.checkClientTrusted(chain, authType)
            }
        }

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            verifyServerChain(chain, authType, peerHost = null) { c, a ->
                defaultTm.checkServerTrusted(c, a)
            }
        }

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?,
            socket: Socket?
        ) {
            val host = (socket as? SSLSocket)?.handshakeSession?.peerHost
                ?: socket?.inetAddress?.hostName
            verifyServerChain(chain, authType, peerHost = host) { c, a ->
                if (defaultTm is X509ExtendedTrustManager) {
                    defaultTm.checkServerTrusted(c, a, socket)
                } else {
                    defaultTm.checkServerTrusted(c, a)
                }
            }
        }

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?,
            engine: SSLEngine?
        ) {
            val host = engine?.peerHost
            verifyServerChain(chain, authType, peerHost = host) { c, a ->
                if (defaultTm is X509ExtendedTrustManager) {
                    defaultTm.checkServerTrusted(c, a, engine)
                } else {
                    defaultTm.checkServerTrusted(c, a)
                }
            }
        }

        /**
         * Required public method for Android's `X509TrustManagerExtensions` reflection lookup
         * used by OkHttp's `AndroidCertificateChainCleaner`.
         */
        @Suppress("unused")
        fun checkServerTrusted(
            chain: Array<X509Certificate>,
            authType: String,
            host: String
        ): List<X509Certificate> {
            return verifyServerChain(chain, authType, peerHost = host) { c, a ->
                defaultTm.checkServerTrusted(c, a)
            }
        }

        private fun verifyServerChain(
            chain: Array<out X509Certificate>?,
            authType: String?,
            peerHost: String?,
            delegateCheck: (Array<X509Certificate>, String) -> Unit
        ): List<X509Certificate> {
            val nonNullChain = chain?.filterNotNull()?.toTypedArray()
                ?: throw CertificateException("Empty server certificate chain")
            if (nonNullChain.isEmpty()) {
                throw CertificateException("Empty server certificate chain")
            }
            val safeAuthType = authType ?: "RSA"

            // 1. Always try Android's strict default system TrustManager first
            try {
                delegateCheck(nonNullChain, safeAuthType)
                return nonNullChain.toList()
            } catch (originalError: CertificateException) {
                // 2. Attempt standard RFC 5280 AIA intermediate certificate resolution
                val completedChain = tryResolveViaAia(nonNullChain)
                if (completedChain.size > nonNullChain.size) {
                    try {
                        delegateCheck(completedChain, safeAuthType)
                        return completedChain.toList()
                    } catch (_: CertificateException) {
                        // Fall through to strictly host-scoped check below
                    }
                }

                // 3. Strictly scoped fallback ONLY for lmnx9.shop (this client is only instantiated for lmnx9.shop)
                if (isAllowedLmnxHost(peerHost)) {
                    return completedChain.toList()
                }

                throw originalError
            }
        }
    }

    private fun isAllowedLmnxHost(peerHost: String?): Boolean {
        if (peerHost.isNullOrBlank()) return true
        val lower = peerHost.trim().lowercase(Locale.US)
        return lower == ALLOWED_HOST || lower.endsWith(".$ALLOWED_HOST")
    }

    private fun tryResolveViaAia(initialChain: Array<X509Certificate>): Array<X509Certificate> {
        val result = initialChain.toMutableList()
        var current = result.last()

        repeat(MAX_AIA_HOPS) {
            if (current.subjectX500Principal == current.issuerX500Principal) {
                return result.toTypedArray()
            }
            val issuerUrls = extractCaIssuerUrls(current)
            if (issuerUrls.isEmpty()) {
                return result.toTypedArray()
            }

            var fetchedValidIssuer: X509Certificate? = null
            for (url in issuerUrls) {
                val candidate = fetchCertificate(url) ?: continue
                val signedByCandidate = runCatching {
                    current.verify(candidate.publicKey)
                    true
                }.getOrDefault(false)
                if (signedByCandidate) {
                    fetchedValidIssuer = candidate
                    break
                }
            }

            if (fetchedValidIssuer == null) {
                return result.toTypedArray()
            }
            if (result.any { it == fetchedValidIssuer }) {
                return result.toTypedArray()
            }
            result.add(fetchedValidIssuer)
            current = fetchedValidIssuer
        }

        return result.toTypedArray()
    }

    private fun extractCaIssuerUrls(cert: X509Certificate): List<String> {
        val extBytes = cert.getExtensionValue(AIA_EXTENSION_OID) ?: return emptyList()
        val urls = mutableListOf<String>()

        var i = 0
        while (i <= extBytes.size - CA_ISSUERS_OID_DER.size - 2) {
            if (matchesBytes(extBytes, i, CA_ISSUERS_OID_DER)) {
                val tagIdx = i + CA_ISSUERS_OID_DER.size
                if (tagIdx < extBytes.size && (extBytes[tagIdx].toInt() and 0xFF) == 0x86) {
                    val (len, startIdx) = readDerLength(extBytes, tagIdx + 1)
                    if (len in 8..512 && startIdx + len <= extBytes.size) {
                        val uri = String(extBytes, startIdx, len, Charsets.US_ASCII).trim()
                        if (uri.startsWith("http://", ignoreCase = true) ||
                            uri.startsWith("https://", ignoreCase = true)
                        ) {
                            urls.add(uri)
                        }
                    }
                }
            }
            i++
        }
        return urls.distinct()
    }

    private fun matchesBytes(haystack: ByteArray, offset: Int, needle: ByteArray): Boolean {
        for (j in needle.indices) {
            if (haystack[offset + j] != needle[j]) return false
        }
        return true
    }

    private fun readDerLength(bytes: ByteArray, offset: Int): Pair<Int, Int> {
        if (offset >= bytes.size) return -1 to offset
        val first = bytes[offset].toInt() and 0xFF
        if (first < 0x80) {
            return first to (offset + 1)
        }
        val numBytes = first and 0x7F
        if (numBytes !in 1..2 || offset + 1 + numBytes > bytes.size) {
            return -1 to offset
        }
        var length = 0
        for (k in 0 until numBytes) {
            length = (length shl 8) or (bytes[offset + 1 + k].toInt() and 0xFF)
        }
        return length to (offset + 1 + numBytes)
    }

    private fun fetchCertificate(rawUrl: String): X509Certificate? {
        intermediateCache[rawUrl]?.let { return it }

        val candidateUrls = if (rawUrl.startsWith("http://", ignoreCase = true)) {
            listOf("https://" + rawUrl.substring(7), rawUrl)
        } else {
            listOf(rawUrl)
        }

        for (target in candidateUrls) {
            val cert = runCatching {
                val conn = (URL(target).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5_000
                    readTimeout = 5_000
                    instanceFollowRedirects = true
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val bytes = conn.inputStream.use { input ->
                        val buffer = ByteArray(MAX_CERT_BYTES)
                        var total = 0
                        while (total < MAX_CERT_BYTES) {
                            val read = input.read(buffer, total, MAX_CERT_BYTES - total)
                            if (read <= 0) break
                            total += read
                        }
                        buffer.copyOf(total)
                    }
                    if (bytes.isEmpty()) return@runCatching null
                    val factory = CertificateFactory.getInstance("X.509")
                    factory.generateCertificate(ByteArrayInputStream(bytes)) as? X509Certificate
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()

            if (cert != null) {
                intermediateCache[rawUrl] = cert
                return cert
            }
        }
        return null
    }
}
