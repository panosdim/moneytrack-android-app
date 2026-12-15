package com.panosdim.moneytrack.rest

import android.util.Log
import com.panosdim.moneytrack.BACKEND_URL
import com.panosdim.moneytrack.BuildConfig
import com.panosdim.moneytrack.TAG
import com.panosdim.moneytrack.models.LoginRequest
import com.panosdim.moneytrack.models.LoginResponse
import com.panosdim.moneytrack.prefs
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.authProvider
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.accept
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.withCharset
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

val client = HttpClient(OkHttp) {
    expectSuccess = true
    install(ContentNegotiation) {
        json(Json {
            prettyPrint = true
            isLenient = true
            encodeDefaults = true
        })
    }
    install(Logging) {
        if (BuildConfig.DEBUG) {
            logger = object : Logger {
                override fun log(message: String) {
                    Log.d(TAG, message)
                }
            }
            level = LogLevel.ALL
        }
    }
    install(Auth) {
        bearer {
            // Send the stored JWT with every request.
            loadTokens {
                prefs.token.takeIf { it.isNotBlank() }?.let { BearerTokens(it, null) }
            }
            // On a 401 the plugin calls this once (concurrent requests wait for it),
            // re-logs in with the stored credentials and retries the failed requests.
            refreshTokens {
                val response = client.post("login") {
                    markAsRefreshTokenRequest()
                    contentType(ContentType.Application.Json)
                    setBody(LoginRequest())
                }.body<LoginResponse>()
                prefs.token = response.token
                BearerTokens(response.token, null)
            }
        }
    }
    defaultRequest {
        url(BACKEND_URL)
        accept(ContentType.Application.Json.withCharset(Charsets.UTF_8))
    }
}

/** Drops the cached bearer token so the next request reloads it from [prefs]. */
fun clearCachedAuthToken() {
    client.authProvider<BearerAuthProvider>()?.clearToken()
}
