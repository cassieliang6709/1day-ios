package com.cassie.oneday.ui.settings

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.cassie.oneday.BuildConfig
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.api.ApiFailure
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

sealed class GoogleSignInOutcome {
    data object Cancelled : GoogleSignInOutcome()
    data object Failed : GoogleSignInOutcome()
    data class Success(val displayName: String?) : GoogleSignInOutcome()
}

// Credential Manager + Google ID token, mirroring ios/AISetlog/Views/Settings/SignInView.swift's
// GoogleAccountButton (there backed by GIDSignIn, here by androidx.credentials).
suspend fun requestGoogleSignIn(context: Context): GoogleSignInOutcome {
    // The button flow (not GetGoogleIdOption) so a phone with no Google account gets the add-account
    // screen instead of failing with "no credentials".
    val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

    val response = try {
        CredentialManager.create(context).getCredential(context, request)
    } catch (e: GetCredentialCancellationException) {
        // Google also reports "cancelled" when it can't reach its servers, so keep the reason in logcat.
        Log.w(TAG, "credential cancelled: ${e.type} ${e.errorMessage}")
        return GoogleSignInOutcome.Cancelled
    } catch (e: GetCredentialException) {
        Log.w(TAG, "credential failed: ${e.type} ${e.errorMessage}")
        return GoogleSignInOutcome.Failed
    }

    val credential = response.credential
    if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        return GoogleSignInOutcome.Failed
    }
    val google = try {
        GoogleIdTokenCredential.createFrom(credential.data)
    } catch (e: GoogleIdTokenParsingException) {
        Log.w(TAG, "id token unreadable")
        return GoogleSignInOutcome.Failed
    }

    return try {
        OneDayApp.instance.api.signIn("google", google.idToken)
        GoogleSignInOutcome.Success(google.displayName)
    } catch (e: ApiFailure) {
        Log.w(TAG, "server rejected google sign-in: $e")
        GoogleSignInOutcome.Failed
    }
}

private const val TAG = "OneDayGoogleAuth"
