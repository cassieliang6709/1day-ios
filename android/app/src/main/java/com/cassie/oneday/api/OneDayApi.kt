package com.cassie.oneday.api

import com.cassie.oneday.BuildConfig
import com.cassie.oneday.model.IdentityTokenBody
import com.cassie.oneday.model.MediaKey
import com.cassie.oneday.model.SessionBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class ApiFailure : Exception() {
    data object NotSignedIn : ApiFailure()
    data object NotFound : ApiFailure()
    data object Conflict : ApiFailure()
    data object Forbidden : ApiFailure()
    data object Unavailable : ApiFailure()
    data class BadResponse(val status: Int) : ApiFailure()
}

class OneDayApi(
    private val sessions: SessionStore,
    private val baseUrl: String = BuildConfig.API_BASE_URL,
    private val client: OkHttpClient = defaultClient(),
) {
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }
    private val refreshLock = Mutex()

    val session: Session? get() = sessions.load()?.takeIf { it.expiresAtSeconds * 1000 > System.currentTimeMillis() }
    val isSignedIn: Boolean get() = session != null

    fun url(vararg segments: String, query: Map<String, String> = emptyMap()): HttpUrl {
        val b = baseUrl.toHttpUrl().newBuilder()
        segments.forEach { b.addPathSegment(it) }
        query.forEach { (k, v) -> b.addQueryParameter(k, v) }
        return b.build()
    }

    suspend fun signIn(provider: String, identityToken: String): Session = withContext(Dispatchers.IO) {
        val body = json.encodeToString(IdentityTokenBody.serializer(), IdentityTokenBody(identityToken))
            .toRequestBody(JSON_TYPE)
        val req = Request.Builder().url(url("auth", provider)).post(body).build()
        val resp = try { client.newCall(req).execute() } catch (e: IOException) { throw ApiFailure.Unavailable }
        resp.use {
            when (it.code) {
                200 -> Unit
                401 -> throw ApiFailure.NotSignedIn
                else -> throw ApiFailure.Unavailable
            }
            val parsed = json.decodeFromString(SessionBody.serializer(), it.body?.string().orEmpty())
            Session(parsed.token, parsed.userId, parsed.expiresAt).also(sessions::save)
        }
    }

    fun signOut() = sessions.delete()

    suspend fun <T> get(serializer: KSerializer<T>, vararg segments: String, query: Map<String, String> = emptyMap()): T {
        val text = send("GET", url(*segments, query = query), null)
        return decode(serializer, text)
    }

    suspend fun <B> send(method: String, segments: List<String>, serializer: KSerializer<B>, body: B): String {
        val payload = json.encodeToString(serializer, body).toRequestBody(JSON_TYPE)
        return send(method, url(*segments.toTypedArray()), payload)
    }

    suspend fun sendEmpty(method: String, vararg segments: String): String = send(method, url(*segments), null)

    fun <T> decode(serializer: KSerializer<T>, text: String): T =
        try { json.decodeFromString(serializer, text) } catch (e: Exception) { throw ApiFailure.Unavailable }

    suspend fun upload(file: File, contentType: String): String {
        val body = file.asRequestBody(contentType.toMediaType())
        val text = send("POST", url("media"), body, timeoutSeconds = 120)
        return decode(MediaKey.serializer(), text).key
    }

    suspend fun download(key: String, destination: File) = withContext(Dispatchers.IO) {
        val segments = listOf("media") + key.split("/")
        val req = Request.Builder().url(url(*segments.toTypedArray())).get()
            .header("authorization", "Bearer ${token()}").build()
        val resp = try { client.newBuilder().readTimeout(120, TimeUnit.SECONDS).build().newCall(req).execute() }
        catch (e: IOException) { throw ApiFailure.Unavailable }
        resp.use {
            check(it, req)
            destination.parentFile?.mkdirs()
            val tmp = File(destination.parentFile, destination.name + ".part")
            it.body?.byteStream()?.use { input -> tmp.outputStream().use { out -> input.copyTo(out) } }
            if (!tmp.renameTo(destination)) { tmp.copyTo(destination, overwrite = true); tmp.delete() }
        }
    }

    private suspend fun send(method: String, url: HttpUrl, body: RequestBody?, timeoutSeconds: Long = 30): String =
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url(url)
                .method(method, body ?: if (method == "GET" || method == "DELETE") null else ByteArray(0).toRequestBody())
                .header("authorization", "Bearer ${token()}")
                .build()
            val c = if (timeoutSeconds == 30L) client else client.newBuilder()
                .writeTimeout(timeoutSeconds, TimeUnit.SECONDS).readTimeout(timeoutSeconds, TimeUnit.SECONDS).build()
            val resp = try { c.newCall(req).execute() } catch (e: IOException) { throw ApiFailure.Unavailable }
            resp.use {
                check(it, req)
                it.body?.string().orEmpty()
            }
        }

    private fun check(resp: Response, sentWith: Request) {
        when (resp.code) {
            in 200..299 -> return
            401 -> {
                // A slow request can come back 401 after a fresh sign-in; only drop the session it carried.
                val current = sessions.load()?.let { "Bearer ${it.token}" }
                if (sentWith.header("authorization") == current) sessions.delete()
                throw ApiFailure.NotSignedIn
            }
            403 -> throw ApiFailure.Forbidden
            404 -> throw ApiFailure.NotFound
            409 -> throw ApiFailure.Conflict
            429, in 500..599 -> throw ApiFailure.Unavailable
            else -> throw ApiFailure.BadResponse(resp.code)
        }
    }

    suspend fun token(): String {
        val saved = session ?: throw ApiFailure.NotSignedIn
        val remaining = saved.expiresAtSeconds * 1000 - System.currentTimeMillis()
        if (remaining >= REFRESH_WINDOW_MS) return saved.token
        return refreshLock.withLock {
            val again = session ?: throw ApiFailure.NotSignedIn
            if (again.token != saved.token) return@withLock again.token
            refresh(saved)?.token ?: saved.token
        }
    }

    private suspend fun refresh(saved: Session): Session? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url("auth", "refresh")).post(ByteArray(0).toRequestBody())
            .header("authorization", "Bearer ${saved.token}").build()
        runCatching {
            client.newCall(req).execute().use { r ->
                if (r.code != 200) return@use null
                val b = json.decodeFromString(SessionBody.serializer(), r.body?.string().orEmpty())
                if (b.userId != saved.userId || sessions.load()?.userId != saved.userId) return@use null
                Session(b.token, b.userId, b.expiresAt).also(sessions::save)
            }
        }.getOrNull()
    }

    companion object {
        val JSON_TYPE = "application/json".toMediaType()
        const val REFRESH_WINDOW_MS = 14L * 24 * 60 * 60 * 1000
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
