package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "AuthManager"

class GoogleSignInCancelledException(message: String, cause: Throwable? = null) : Exception(message, cause)
class NoGoogleAccountException(message: String, cause: Throwable? = null) : Exception(message, cause)

sealed interface AuthState {
    data object Loading : AuthState
    data class Authenticated(val user: FirebaseUser) : AuthState
    data object Guest : AuthState
    data class Error(val message: String) : AuthState
}

class AuthManager(private val appContext: Context) {
    private val auth: FirebaseAuth = Firebase.auth
    private val appCredentialManager = CredentialManager.create(appContext)

    private val _authState = MutableStateFlow<AuthState>(
        auth.currentUser?.let { AuthState.Authenticated(it) } ?: AuthState.Loading
    )
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    init {
        auth.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user != null) {
                _authState.value = AuthState.Authenticated(user)
            } else if (_authState.value is AuthState.Authenticated || _authState.value is AuthState.Loading) {
                _authState.value = AuthState.Guest
            }
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun getWebClientId(context: Context = appContext): String {
        val id = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull().orEmpty()
        require(id.isNotBlank()) {
            "Google Sign-In Web Client ID (default_web_client_id) is not configured."
        }
        return id
    }

    suspend fun attemptAutoSignIn(): Boolean {
        auth.currentUser?.let { existing ->
            _authState.value = AuthState.Authenticated(existing)
            return true
        }
        return try {
            val webClientId = getWebClientId()
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = appCredentialManager.getCredential(context = appContext, request = request)
            val user = handleCredentialResponse(result)
            if (user != null) {
                _authState.value = AuthState.Authenticated(user)
                true
            } else {
                if (auth.currentUser == null) {
                    _authState.value = AuthState.Guest
                }
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Silent auto sign-in bypassed: ${e.message}")
            if (auth.currentUser == null) {
                _authState.value = AuthState.Guest
            }
            false
        }
    }

    /**
     * Launches the interactive Google Account Picker popup using an Activity context
     * and signs the selected Google account into Firebase Authentication.
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        val activity = activityContext.findActivity()
        if (activity == null) {
            val msg = "Unable to open Google Account Picker without an active screen."
            Log.e(TAG, "signInWithGoogle called with non-Activity context: ${activityContext::class.java.name}")
            _authState.value = AuthState.Error(msg)
            return Result.failure(IllegalStateException(msg))
        }

        _authState.value = AuthState.Loading
        return try {
            val webClientId = getWebClientId(activity)
            val activityCredentialManager = CredentialManager.create(activity)

            // Strictly ONE credential option per GetCredentialRequest
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId)
                .build()
            val primaryRequest = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val result = try {
                activityCredentialManager.getCredential(
                    context = activity,
                    request = primaryRequest
                )
            } catch (noCred: NoCredentialException) {
                Log.w(TAG, "Primary GetSignInWithGoogleOption found no credentials; trying GetGoogleIdOption picker.", noCred)
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                activityCredentialManager.getCredential(
                    context = activity,
                    request = fallbackRequest
                )
            }

            val user = handleCredentialResponse(result)
            if (user != null) {
                _authState.value = AuthState.Authenticated(user)
                Result.success(user)
            } else {
                val msg = "Selected account did not provide a valid Google ID token."
                _authState.value = AuthState.Error(msg)
                Result.failure(IllegalStateException(msg))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            _authState.value = AuthState.Guest
            Result.failure(GoogleSignInCancelledException("Sign-in cancelled. Select a Google account to continue.", e))
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google account available on device: ${e.message}", e)
            val msg = "No Google account found on this device. Add a Google account in Settings > Accounts and tap Sign in again."
            _authState.value = AuthState.Error(msg)
            Result.failure(NoGoogleAccountException(msg, e))
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e(TAG, "Credential Manager provider configuration error", e)
            val msg = "Google Play Services Credential Manager is not configured or needs an update on this device."
            _authState.value = AuthState.Error(msg)
            Result.failure(IllegalStateException(msg, e))
        } catch (e: GetCredentialUnsupportedException) {
            Log.e(TAG, "Credential Manager unsupported on this device", e)
            val msg = "Google Sign-In requires Google Play Services on this device."
            _authState.value = AuthState.Error(msg)
            Result.failure(IllegalStateException(msg, e))
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Failed to parse Google ID token", e)
            val msg = "Could not verify the Google account token. Please try again."
            _authState.value = AuthState.Error(msg)
            Result.failure(IllegalStateException(msg, e))
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager error (${e.type}): ${e.errorMessage}", e)
            val msg = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: e.localizedMessage
                ?: "Google Sign-In could not be completed. Please try again."
            _authState.value = AuthState.Error(msg)
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google authentication error", e)
            val msg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Google authentication failed. Please try again."
            _authState.value = AuthState.Error(msg)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    private suspend fun handleCredentialResponse(response: GetCredentialResponse): FirebaseUser? {
        val credential = response.credential
        if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val idToken = googleIdTokenCredential.idToken
            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = auth.signInWithCredential(firebaseCredential).await()
            return authResult.user
        }
        return null
    }

    fun continueAsGuest() {
        _authState.value = AuthState.Guest
    }

    fun clearAuthError() {
        if (_authState.value is AuthState.Error) {
            _authState.value = if (auth.currentUser != null) {
                AuthState.Authenticated(auth.currentUser!!)
            } else {
                AuthState.Guest
            }
        }
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                appCredentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state", e)
            }
            auth.signOut()
            _authState.value = AuthState.Guest
        }
    }

    suspend fun updateAuthProfile(displayName: String, photoUrl: String?) {
        val user = auth.currentUser ?: return
        runCatching {
            val builder = UserProfileChangeRequest.Builder()
                .setDisplayName(displayName)
            if (!photoUrl.isNullOrBlank()) {
                builder.setPhotoUri(android.net.Uri.parse(photoUrl))
            }
            user.updateProfile(builder.build()).await()
            user.reload().await()
            auth.currentUser?.let { refreshed ->
                _authState.value = AuthState.Authenticated(refreshed)
            }
        }.onFailure { e ->
            Log.w(TAG, "Failed to mirror profile changes to FirebaseAuth user", e)
        }
    }

    val currentUserId: String?
        get() = auth.currentUser?.uid
}
