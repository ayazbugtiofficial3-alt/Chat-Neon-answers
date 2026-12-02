package com.example.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "AuthManager"

sealed interface AuthState {
    data object Loading : AuthState
    data class Authenticated(val user: FirebaseUser) : AuthState
    data object Guest : AuthState
    data class Error(val message: String) : AuthState
}

class AuthManager(private val context: Context) {
    private val auth: FirebaseAuth = Firebase.auth
    private val credentialManager = CredentialManager.create(context)

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    init {
        val current = auth.currentUser
        if (current != null) {
            _authState.value = AuthState.Authenticated(current)
        }
        auth.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user != null) {
                _authState.value = AuthState.Authenticated(user)
            } else if (_authState.value !is AuthState.Guest) {
                _authState.value = AuthState.Guest
            }
        }
    }

    private fun getWebClientId(): String {
        return context.getString(R.string.default_web_client_id)
    }

    suspend fun attemptAutoSignIn(): Boolean {
        if (auth.currentUser != null) {
            _authState.value = AuthState.Authenticated(auth.currentUser!!)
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

            val result = credentialManager.getCredential(context = context, request = request)
            handleCredentialResponse(result)
            true
        } catch (e: Exception) {
            Log.d(TAG, "Silent auto sign-in bypassed: ${e.message}")
            if (auth.currentUser == null) {
                _authState.value = AuthState.Guest
            }
            false
        }
    }

    suspend fun signInWithGoogle(): Result<FirebaseUser> {
        _authState.value = AuthState.Loading
        return try {
            val webClientId = getWebClientId()
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val result = credentialManager.getCredential(context = context, request = request)
            val user = handleCredentialResponse(result)
            if (user != null) {
                _authState.value = AuthState.Authenticated(user)
                Result.success(user)
            } else {
                _authState.value = AuthState.Guest
                Result.failure(IllegalStateException("No Google ID token found"))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "User cancelled Google Sign-In prompt")
            _authState.value = AuthState.Guest
            Result.failure(e)
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager error", e)
            _authState.value = AuthState.Error(e.localizedMessage ?: "Sign-in failed")
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Firebase authentication error", e)
            _authState.value = AuthState.Error(e.localizedMessage ?: "Authentication failed")
            Result.failure(e)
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

    suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(androidx.credentials.ClearCredentialStateRequest())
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
