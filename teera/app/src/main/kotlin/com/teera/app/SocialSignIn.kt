package com.teera.app

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.FacebookSdk
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.teera.core.ServerMessage

/**
 * Signing in with Google (Android's Credential Manager) and Facebook (its SDK), on the phone.
 * Each hands back a token that goes to the server, which checks it with Google or Facebook
 * itself (server/SocialIdentities) before keeping or finding the player. The ids come from
 * the server ([ServerMessage.SignInKeys]), so nothing about these accounts is in the app.
 */
class SocialSignIn(private val activity: ComponentActivity) {

    private val facebookCallbacks: CallbackManager = CallbackManager.Factory.create()
    private var facebookReady = false

    /** Asks for a Google account; [token] gets its ID token, or [stopped] the words to show. */
    suspend fun google(keys: ServerMessage.SignInKeys, token: (String) -> Unit, stopped: (String?) -> Unit) {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(keys.googleClientId).build())
            .build()
        try {
            val credential = CredentialManager.create(activity).getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                token(GoogleIdTokenCredential.createFrom(credential.data).idToken)
            } else {
                stopped("ما وصلنا حساب كوگل")
            }
        } catch (e: GetCredentialCancellationException) {
            stopped(null)
        } catch (e: NoCredentialException) {
            stopped("ماكو حساب كوگل على هذا التليفون")
        } catch (e: Exception) {
            stopped("ما اشتغل الدخول بكوگل: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** Opens Facebook's login; [token] gets the access token, or [stopped] the words to show. */
    fun facebook(keys: ServerMessage.SignInKeys, token: (String) -> Unit, stopped: (String?) -> Unit) {
        if (!startFacebook(activity.applicationContext, keys)) {
            stopped("الدخول بفيسبوك مو جاهز هسه")
            return
        }
        val login = LoginManager.getInstance()
        login.registerCallback(
            facebookCallbacks,
            object : FacebookCallback<LoginResult> {
                override fun onSuccess(result: LoginResult) = token(result.accessToken.token)
                override fun onCancel() = stopped(null)
                override fun onError(error: FacebookException) = stopped("ما اشتغل الدخول بفيسبوك: ${error.message}")
            },
        )
        // "email" waits until the Facebook app has that permission added (Meta: Use cases → Permissions);
        // meanwhile the player is kept under their Facebook id.
        login.logIn(activity, facebookCallbacks, listOf("public_profile"))
    }

    /** Facebook's SDK starts only once the server has said which app and client token. */
    private fun startFacebook(context: Context, keys: ServerMessage.SignInKeys): Boolean {
        if (facebookReady) return true
        if (keys.facebookAppId.isBlank() || keys.facebookClientToken.isBlank()) return false
        return runCatching {
            FacebookSdk.setApplicationId(keys.facebookAppId)
            FacebookSdk.setClientToken(keys.facebookClientToken)
            @Suppress("DEPRECATION")
            FacebookSdk.sdkInitialize(context)
            facebookReady = true
        }.isSuccess
    }
}
