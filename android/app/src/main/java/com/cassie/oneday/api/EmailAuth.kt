package com.cassie.oneday.api

import com.cassie.oneday.model.EmailErrorBody
import com.cassie.oneday.model.EmailStartBody
import com.cassie.oneday.model.EmailVerifyBody
import com.cassie.oneday.model.SessionBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

sealed class EmailAuthFailure : Exception() {
    data object BadEmail : EmailAuthFailure()
    data class TooSoon(val retryAfterSeconds: Int) : EmailAuthFailure()
    data object TooMany : EmailAuthFailure()
    data class WrongCode(val attemptsLeft: Int) : EmailAuthFailure()
    data object Expired : EmailAuthFailure()
    data object Unavailable : EmailAuthFailure()
}

class EmailAuth(private val api: OneDayApi, private val sessions: SessionStore, private val client: OkHttpClient) {
    private val jsonType = "application/json".toMediaType()

    suspend fun start(email: String, chinese: Boolean) {
        val body = api.json.encodeToString(EmailStartBody.serializer(), EmailStartBody(email, if (chinese) "zh" else "en"))
        post("start", body)
    }

    suspend fun verify(email: String, code: String): Session {
        val text = post("verify", api.json.encodeToString(EmailVerifyBody.serializer(), EmailVerifyBody(email, code)))
        val parsed = api.json.decodeFromString(SessionBody.serializer(), text)
        return Session(parsed.token, parsed.userId, parsed.expiresAt).also(sessions::save)
    }

    private suspend fun post(step: String, body: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(api.url("auth", "email", step)).post(body.toRequestBody(jsonType)).build()
        val resp = try { client.newCall(req).execute() } catch (e: IOException) { throw EmailAuthFailure.Unavailable }
        resp.use {
            val text = it.body?.string().orEmpty()
            if (it.code == 200) return@withContext text
            val err = runCatching { api.json.decodeFromString(EmailErrorBody.serializer(), text) }.getOrNull()
            throw when (err?.error) {
                "bad_email" -> EmailAuthFailure.BadEmail
                "too_soon" -> EmailAuthFailure.TooSoon(err.retryAfter ?: 60)
                "too_many" -> EmailAuthFailure.TooMany
                "wrong_code" -> EmailAuthFailure.WrongCode(err.attemptsLeft ?: 0)
                "code_expired" -> EmailAuthFailure.Expired
                else -> EmailAuthFailure.Unavailable
            }
        }
    }
}
