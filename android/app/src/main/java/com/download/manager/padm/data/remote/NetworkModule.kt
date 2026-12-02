package com.download.manager.padm.data.remote

import android.webkit.CookieManager
import com.download.manager.padm.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.OkHttpClient
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

object NetworkModule {
    private const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private var client: OkHttpClient = createDefaultClient()
    
    fun getClient(): OkHttpClient = client

    fun observeSettings(settingsRepository: SettingsRepository, scope: CoroutineScope) {
        combine(
            listOf(
                settingsRepository.proxyModeFlow,
                settingsRepository.proxyTypeFlow,
                settingsRepository.proxyHostFlow,
                settingsRepository.proxyPortFlow,
                settingsRepository.proxyUserFlow,
                settingsRepository.proxyPassFlow
            )
        ) { flows ->
            ProxySettings(
                mode = flows[0] as String,
                type = flows[1] as String,
                host = flows[2] as String,
                port = flows[3] as Int,
                user = flows[4] as String,
                pass = flows[5] as String
            )
        }.onEach { settings ->
            client = rebuildClient(settings)
        }.launchIn(scope)
    }

    private fun createDefaultClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request()
                val builder = request.newBuilder()
                if (request.header("User-Agent") == null) {
                    builder.header("User-Agent", DEFAULT_USER_AGENT)
                }
                // Reuse the WebView session for downloads. Hosts such as gofile
                // only hand out the real file after their page has set cookies;
                // without this the request fell back to the HTML landing page
                // and a tiny "APK" was saved.
                if (request.header("Cookie") == null) {
                    runCatching {
                        CookieManager.getInstance().getCookie(request.url.toString())
                    }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { builder.header("Cookie", it) }
                }
                val response = chain.proceed(builder.build())
                runCatching {
                    val cookies = response.headers("Set-Cookie")
                    if (cookies.isNotEmpty()) {
                        val manager = CookieManager.getInstance()
                        manager.setAcceptCookie(true)
                        cookies.forEach { manager.setCookie(request.url.toString(), it) }
                    }
                }
                response
            }
            .build()
    }

    private fun rebuildClient(settings: ProxySettings): OkHttpClient {
        val builder = createDefaultClient().newBuilder()
        
        if (settings.mode == "MANUAL" && settings.host.isNotBlank()) {
            val proxyType = if (settings.type == "SOCKS") Proxy.Type.SOCKS else Proxy.Type.HTTP
            val proxy = Proxy(proxyType, InetSocketAddress(settings.host, settings.port))
            builder.proxy(proxy)
            
            if (settings.user.isNotBlank()) {
                val authenticator = Authenticator { _, response ->
                    val credential = Credentials.basic(settings.user, settings.pass)
                    response.request.newBuilder()
                        .header("Proxy-Authorization", credential)
                        .build()
                }
                builder.proxyAuthenticator(authenticator)
            }
        }
        
        return builder.build()
    }

    private data class ProxySettings(
        val mode: String,
        val type: String,
        val host: String,
        val port: Int,
        val user: String,
        val pass: String
    )
}
