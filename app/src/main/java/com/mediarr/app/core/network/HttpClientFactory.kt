package com.mediarr.app.core.network

import android.annotation.SuppressLint
import okhttp3.ConnectionPool
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * In-memory cookie jar keyed by host:port so qBittorrent SID and Jellyseerr session cookies
 * persist across requests cleanly.
 */
class InMemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val key = "${url.host}:${url.port}"
        val existing = store.getOrPut(key) { mutableListOf() }
        synchronized(existing) {
            for (cookie in cookies) {
                existing.removeAll { it.name == cookie.name && it.path == cookie.path }
                if (cookie.expiresAt > System.currentTimeMillis()) {
                    existing.add(cookie)
                }
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val key = "${url.host}:${url.port}"
        val existing = store[key] ?: return emptyList()
        val now = System.currentTimeMillis()
        return synchronized(existing) {
            existing.removeAll { it.expiresAt <= now }
            existing.filter { it.matches(url) }
        }
    }

    fun clear() {
        store.clear()
    }
}

object HttpClientFactory {
    private val sharedCookieJar = InMemoryCookieJar()

    fun create(trustSelfSignedCerts: Boolean = false): OkHttpClient {
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }
        val builder = OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .cookieJar(sharedCookieJar)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)

        if (trustSelfSignedCerts) {
            applyTrustAllTls(builder)
        }

        return builder.build()
    }

    fun clearCookies() {
        sharedCookieJar.clear()
    }

    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    private fun applyTrustAllTls(builder: OkHttpClient.Builder) {
        val trustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                // Intentionally no-op when user opts into trustSelfSignedCerts
            }
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                // Intentionally no-op when user opts into trustSelfSignedCerts
            }
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        builder.sslSocketFactory(sslContext.socketFactory, trustManager)
        builder.hostnameVerifier { _, _ -> true }
    }
}
