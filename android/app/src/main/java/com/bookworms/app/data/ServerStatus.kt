package com.bookworms.app.data

import com.bookworms.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

// Whether the server can be reached. Once it can't, the app stops waiting for it on every screen:
// loading data fails right away, so the screens show what's saved on the phone at once.
// Meanwhile the server is asked quietly every few seconds, and the first answer ends it.
// "Try again" and anything the user sends (logging in, saving) still really go to the server.
object ServerStatus {

    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var watcher: Job? = null

    // Its own client, without the token and without this guard – it only asks "are you there?".
    private val pingClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .callTimeout(3, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    // The start screen: asks the server once. true = it answered.
    suspend fun check(): Boolean = withContext(Dispatchers.IO) {
        val reachable = ping()
        if (reachable) markOnline() else markOffline()
        reachable
    }

    // "Try again": the next request goes to the server for real, even if it didn't answer a moment ago.
    fun retryNow() {
        _offline.value = false
    }

    // For ApiClient: every request goes through here.
    internal val guard = Interceptor { chain ->
        val request = chain.request()
        // Only loading – what the user sends is always tried, so logging in or saving says what really happened.
        if (_offline.value && request.method == "GET") throw ServerUnreachableException()
        val response: Response = try {
            chain.proceed(request)
        } catch (e: IOException) {
            // A request cancelled because the screen was closed says nothing about the server.
            if (!chain.call().isCanceled()) markOffline()
            throw e
        }
        markOnline()
        response
    }

    @Synchronized
    private fun markOnline() {
        _offline.value = false
        watcher?.cancel()
        watcher = null
    }

    @Synchronized
    private fun markOffline() {
        _offline.value = true
        if (watcher?.isActive == true) return
        watcher = scope.launch {
            while (isActive) {
                delay(WatchEveryMillis)
                if (ping()) {
                    markOnline()
                    return@launch
                }
            }
        }
    }

    // Any answer at all – even "log in first" – means the server is there.
    private fun ping(): Boolean = try {
        pingClient.newCall(Request.Builder().url(BuildConfig.API_BASE_URL).head().build()).execute().use { true }
    } catch (e: IOException) {
        false
    }

    private const val WatchEveryMillis = 15_000L
}

// Thrown at once, without asking, while the server is known to be unreachable.
class ServerUnreachableException : IOException("The server can't be reached right now")
