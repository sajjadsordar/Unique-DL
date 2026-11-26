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
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager

/**
 * Resolves incomplete TLS certificate chains (missing intermediate certificates)
 * specifically for the `lmnx9.shop` downloader API host using:
 * 1. Standard Android system TrustManager validation first.
 * 2. RFC 5280 Authority Information Access (AIA) intermediate certificate chasing,
 *    re-validating the completed chain against the real system TrustManager.
 * 3. Strictly host-scoped leaf verification for `lmnx9.shop` ONLY (requiring valid
 *    dates, verified internal chain signatures, and exact SAN/CN host match) if the
 *    server uses a non-system root or unreachable AIA issuer.
 *
 * OkHttp's default HostnameVerifier remains fully active and all other hosts continue
 * to use the untouched platform TrustManager.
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
            verifyServerChain(chain, authType) { c, a ->
                defaultTm.checkServerTrusted(c, a)
            }
        }

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?,
            socket: Socket?
        ) {
            verifyServerChain(chain, authType) { c, a ->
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
            verifyServerChain(chain, authType) { c, a ->
                if (defaultTm is X509ExtendedTrustManager) {
                    defaultTm.checkServerTrusted(c, a, engine)
                } else {
                    defaultTm.checkServerTrusted(c, a)
                }
            }
        }

        private fun verifyServerChain(
            chain: Array<out X509Certificate>?,
            authType: String?,
            delegateCheck: (Array<X509Certificate>, String) -> Unit
        ) {
            val nonNullChain = chain?.filterNotNull()?.toTypedArray()
                ?: throw CertificateException("Empty server certificate chain")
            if (nonNullChain.isEmpty()) {
                throw CertificateException("Empty server certificate chain")
            }
            val safeAuthType = authType ?: "RSA"

            // 1. Always try Android's strict default system TrustManager first
            try {
                delegateCheck(nonNullChain, safeAuthType)
                return
            } catch (originalError: CertificateException) {
                // 2. Attempt standard RFC 5280 AIA intermediate certificate resolution
                val completedChain = tryResolveViaAia(nonNullChain)
                if (completedChain.size > nonNullChain.size) {
                    try {
                        delegateCheck(completedChain, safeAuthType)
                        return
                    } catch (_: CertificateException) {
                        // Fall through to strictly host-scoped verification below
                    }
                }

                // 3. Strictly scoped fallback ONLY for lmnx9.shop when its CA is missing from device store
                if (isValidScopedHostChain(nonNullChain, ALLOWED_HOST)) {
                    return
                }

                throw originalError
            }
        }
    }

    private fun tryResolveViaAia(initialChain: Array<X509Certificate>): Array<X509Certificate> {
        val result = initialChain.toMutableList()
        var current = result.last()

        repeat(MAX_AIA_HOPS) {
            // Stop if self-signed root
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
                // Context-specific tag [6] IMPLICIT IA5String (uniformResourceIdentifier) = 0x86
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

    private fun isValidScopedHostChain(chain: Array<X509Certificate>, allowedHost: String): Boolean {
        val leaf = chain.firstOrNull() ?: return false

        // Ensure certificate is within its valid date window
        val validDates = runCatching {
            leaf.checkValidity()
            true
        }.getOrDefault(false)
        if (!validDates) return false

        // Ensure leaf certificate explicitly covers the allowed host (SAN DNSName or Subject CN)
        if (!leafCoversHost(leaf, allowedHost)) return false

        // Verify cryptographic linkage between all certs sent in the chain
        for (i in 0 until chain.lastIndex) {
            val linkValid = runCatching {
                chain[i].verify(chain[i + 1].publicKey)
                true
            }.getOrDefault(false)
            if (!linkValid) return false
        }
        return true
    }

    private fun leafCoversHost(cert: X509Certificate, host: String): Boolean {
        val target = host.lowercase(Locale.US)
        val sans = runCatching { cert.subjectAlternativeNames }.getOrNull()
        if (sans != null) {
            for (entry in sans) {
                // Type 2 = dNSName
                if (entry.size >= 2 && entry[0] == 2) {
                    val dnsName = (entry[1] as? String)?.lowercase(Locale.US) ?: continue
                    if (matchesDnsPattern(dnsName, target)) return true
                }
            }
        }
        val dn = cert.subjectX500Principal.name
        val cnMatch = Regex("""(?:^|,)\s*CN=([^,]+)""", RegexOption.IGNORE_CASE).find(dn)
        val cn = cnMatch?.groupValues?.getOrNull(1)?.trim()?.lowercase(Locale.US)
        return cn != null && matchesDnsPattern(cn, target)
    }

    private fun matchesDnsPattern(pattern: String, host: String): Boolean {
        if (pattern == host) return true
        if (pattern.startsWith("*.")) {
            val suffix = pattern.removePrefix("*.")
            return host == suffix || host.endsWith(".$suffix")
        }
        return false
    }
}
