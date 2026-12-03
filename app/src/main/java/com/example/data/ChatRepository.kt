package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.R
import com.example.model.AiVoiceOption
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.ThemeColorPreference
import com.example.model.UserProfile
import com.example.model.VoicePreference
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

private const val TAG = "ChatRepository"

class ChatRepository(private val context: Context) {

    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    }

    private val storage by lazy {
        Firebase.storage
    }

    // Guest Mode persistent local storage (survives app restarts)
    private val guestLocalStore by lazy { GuestChatLocalStore(context) }
    private val guestConversations = MutableStateFlow(guestLocalStore.loadConversations())
    private val guestMessages = MutableStateFlow(guestLocalStore.loadMessages())

    private fun persistGuestState() {
        guestLocalStore.saveState(guestConversations.value, guestMessages.value)
    }

    // --- CONVERSATION OPERATIONS ---

    fun observeConversations(userId: String?): Flow<List<Conversation>> {
        if (userId.isNullOrBlank()) {
            return guestConversations
        }

        return callbackFlow {
            val collectionRef = firestore.collection("users")
                .document(userId)
                .collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)

            val registration = collectionRef.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing conversations", error)
                    close(error)
                    return@addSnapshotListener
                }
                val conversations = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Conversation::class.java, ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList()
                trySend(conversations)
            }

            awaitClose {
                registration.remove()
            }
        }
    }

    suspend fun createConversation(userId: String?, title: String): Result<Conversation> {
        val convId = UUID.randomUUID().toString()
        val now = Timestamp.now()

        if (userId.isNullOrBlank()) {
            val conv = Conversation(
                id = convId,
                userId = "guest",
                title = title.ifBlank { "New Conversation" },
                messageCount = 0,
                createdAt = now,
                updatedAt = now
            )
            guestConversations.value = listOf(conv) + guestConversations.value
            persistGuestState()
            return Result.success(conv)
        }

        return try {
            val docRef = firestore.collection("users")
                .document(userId)
                .collection("conversations")
                .document(convId)

            val payload = hashMapOf<String, Any>(
                "userId" to userId,
                "title" to title.ifBlank { "New Conversation" },
                "messageCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            docRef.set(payload).await()
            val createdConv = Conversation(
                id = convId,
                userId = userId,
                title = title.ifBlank { "New Conversation" },
                messageCount = 0,
                createdAt = now,
                updatedAt = now
            )
            Result.success(createdConv)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create conversation", e)
            Result.failure(e)
        }
    }

    suspend fun renameConversation(userId: String?, conversationId: String, newTitle: String): Result<Unit> {
        if (userId.isNullOrBlank()) {
            guestConversations.value = guestConversations.value.map {
                if (it.id == conversationId) it.copy(title = newTitle, updatedAt = Timestamp.now()) else it
            }
            persistGuestState()
            return Result.success(Unit)
        }

        return try {
            firestore.collection("users")
                .document(userId)
                .collection("conversations")
                .document(conversationId)
                .update(
                    mapOf(
                        "title" to newTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to rename conversation", e)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(userId: String?, conversationId: String): Result<Unit> {
        if (userId.isNullOrBlank()) {
            guestConversations.value = guestConversations.value.filterNot { it.id == conversationId }
            guestMessages.value = guestMessages.value - conversationId
            persistGuestState()
            return Result.success(Unit)
        }

        return try {
            firestore.collection("users")
                .document(userId)
                .collection("conversations")
                .document(conversationId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete conversation", e)
            Result.failure(e)
        }
    }

    // --- MESSAGE OPERATIONS ---

    fun observeMessages(userId: String?, conversationId: String): Flow<List<ChatMessage>> {
        if (userId.isNullOrBlank()) {
            return guestMessages.map { map -> map[conversationId] ?: emptyList() }
        }

        return callbackFlow {
            val collectionRef = firestore.collection("users")
                .document(userId)
                .collection("conversations")
                .document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)

            val registration = collectionRef.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observing messages", error)
                    close(error)
                    return@addSnapshotListener
                }
                val messages = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(ChatMessage::class.java, ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList()
                trySend(messages)
            }

            awaitClose {
                registration.remove()
            }
        }
    }

    suspend fun saveMessage(
        userId: String?,
        conversationId: String,
        message: ChatMessage
    ): Result<ChatMessage> {
        val messageId = message.id.ifBlank { UUID.randomUUID().toString() }
        val now = Timestamp.now()
        val finalMessage = message.copy(id = messageId, conversationId = conversationId, createdAt = now)

        if (userId.isNullOrBlank()) {
            val currentList = guestMessages.value[conversationId] ?: emptyList()
            guestMessages.value = guestMessages.value + (conversationId to (currentList + finalMessage))
            // Update messageCount in guest conversation
            guestConversations.value = guestConversations.value.map {
                if (it.id == conversationId) it.copy(messageCount = currentList.size + 1, updatedAt = now) else it
            }
            persistGuestState()
            return Result.success(finalMessage)
        }

        return try {
            val docRef = firestore.collection("users")
                .document(userId)
                .collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)

            val payload = hashMapOf<String, Any?>(
                "conversationId" to conversationId,
                "sender" to message.sender,
                "text" to message.text,
                "messageType" to message.messageType,
                "imageUrl" to message.imageUrl,
                "isLiked" to message.isLiked,
                "isDisliked" to message.isDisliked,
                "groundingSources" to message.groundingSources,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()

            // Update conversation updatedAt & messageCount
            firestore.collection("users")
                .document(userId)
                .collection("conversations")
                .document(conversationId)
                .update(
                    mapOf(
                        "messageCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            Result.success(finalMessage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save message", e)
            Result.failure(e)
        }
    }

    suspend fun updateMessageFeedback(
        userId: String?,
        conversationId: String,
        messageId: String,
        isLiked: Boolean?,
        isDisliked: Boolean?
    ): Result<Unit> {
        if (userId.isNullOrBlank()) {
            val list = guestMessages.value[conversationId] ?: emptyList()
            guestMessages.value = guestMessages.value + (conversationId to list.map {
                if (it.id == messageId) it.copy(isLiked = isLiked, isDisliked = isDisliked) else it
            })
            persistGuestState()
            return Result.success(Unit)
        }

        return try {
            val updates = hashMapOf<String, Any?>()
            if (isLiked != null) updates["isLiked"] = isLiked
            if (isDisliked != null) updates["isDisliked"] = isDisliked

            firestore.collection("users")
                .document(userId)
                .collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
                .update(updates)
                .await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update feedback", e)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(
        userId: String?,
        conversationId: String,
        messageId: String,
        remainingCountHint: Int? = null
    ): Result<Unit> {
        if (userId.isNullOrBlank()) {
            val updatedList = (guestMessages.value[conversationId] ?: emptyList())
                .filterNot { it.id == messageId }
            guestMessages.value = guestMessages.value + (conversationId to updatedList)
            guestConversations.value = guestConversations.value.map {
                if (it.id == conversationId) {
                    it.copy(messageCount = updatedList.size, updatedAt = Timestamp.now())
                } else {
                    it
                }
            }
            persistGuestState()
            return Result.success(Unit)
        }

        return try {
            val convRef = firestore.collection("users")
                .document(userId)
                .collection("conversations")
                .document(conversationId)

            convRef.collection("messages")
                .document(messageId)
                .delete()
                .await()

            val resolvedCount = remainingCountHint?.coerceAtLeast(0)
                ?: convRef.collection("messages").get().await().size().coerceAtLeast(0)

            convRef.update(
                mapOf(
                    "messageCount" to resolvedCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete single message", e)
            Result.failure(e)
        }
    }

    suspend fun clearConversationMessages(
        userId: String?,
        conversationId: String
    ): Result<Unit> {
        if (userId.isNullOrBlank()) {
            guestMessages.value = guestMessages.value + (conversationId to emptyList())
            guestConversations.value = guestConversations.value.map {
                if (it.id == conversationId) {
                    it.copy(messageCount = 0, updatedAt = Timestamp.now())
                } else {
                    it
                }
            }
            persistGuestState()
            return Result.success(Unit)
        }

        return try {
            val convRef = firestore.collection("users")
                .document(userId)
                .collection("conversations")
                .document(conversationId)

            val snapshot = convRef.collection("messages").get().await()
            val docs = snapshot.documents
            if (docs.isNotEmpty()) {
                docs.chunked(450).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit().await()
                }
            }

            convRef.update(
                mapOf(
                    "messageCount" to 0,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear conversation messages", e)
            Result.failure(e)
        }
    }

    // --- PER-USER ISOLATED VOICE PREFERENCES ---

    suspend fun loadVoicePreference(userId: String): Result<VoicePreference?> {
        if (userId.isBlank()) return Result.success(null)
        return try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("preferences")
                .document("voice")
                .get()
                .await()

            if (!snapshot.exists()) {
                Result.success(null)
            } else {
                val pref = snapshot.toObject(VoicePreference::class.java, ServerTimestampBehavior.ESTIMATE)
                Result.success(pref)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load voice preference for user", e)
            Result.failure(e)
        }
    }

    suspend fun saveVoicePreference(
        userId: String,
        voice: AiVoiceOption,
        autoSpeakResponses: Boolean,
        voiceIdentityConsent: Boolean
    ): Result<Unit> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated userId required for Firestore voice preference."))
        }
        return try {
            val docRef = firestore.collection("users")
                .document(userId)
                .collection("preferences")
                .document("voice")

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "selectedVoiceId" to voice.id,
                        "autoSpeakResponses" to autoSpeakResponses,
                        "voiceIdentityConsent" to voiceIdentityConsent,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "selectedVoiceId" to voice.id,
                        "autoSpeakResponses" to autoSpeakResponses,
                        "voiceIdentityConsent" to voiceIdentityConsent,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save voice preference to Firestore", e)
            Result.failure(e)
        }
    }

    // --- USER PROFILE (CLOUD FIRESTORE & FIREBASE STORAGE) ---

    suspend fun loadUserProfile(userId: String): Result<UserProfile?> {
        if (userId.isBlank()) return Result.success(null)
        return try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .get()
                .await()
            if (!snapshot.exists()) {
                Result.success(null)
            } else {
                Result.success(snapshot.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load user profile", e)
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfileInitialized(user: FirebaseUser): Result<UserProfile> {
        val uid = user.uid
        if (uid.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated user ID required."))
        }
        return try {
            val docRef = firestore.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val existing = snapshot.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                val merged = UserProfile(
                    userId = uid,
                    displayName = existing?.displayName?.takeIf { it.isNotBlank() } ?: user.displayName,
                    email = existing?.email?.takeIf { it.isNotBlank() } ?: user.email,
                    photoUrl = existing?.photoUrl?.takeIf { it.isNotBlank() } ?: user.photoUrl?.toString(),
                    createdAt = existing?.createdAt,
                    updatedAt = existing?.updatedAt
                )
                Result.success(merged)
            } else {
                val payload = hashMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to user.displayName?.take(128),
                    "email" to user.email?.take(256),
                    "photoUrl" to user.photoUrl?.toString()?.take(1024),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                Result.success(
                    UserProfile(
                        userId = uid,
                        displayName = user.displayName,
                        email = user.email,
                        photoUrl = user.photoUrl?.toString(),
                        createdAt = Timestamp.now(),
                        updatedAt = Timestamp.now()
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize user profile", e)
            Result.failure(e)
        }
    }

    suspend fun uploadProfilePhoto(userId: String, imageUri: Uri): Result<String> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("Sign in with Google to upload your profile photo."))
        }
        return try {
            val compressedBytes = withContext(Dispatchers.IO) {
                compressProfileImage(imageUri)
            }
            val ref = storage.reference.child("users/$userId/profile/avatar_${System.currentTimeMillis()}.jpg")
            ref.putBytes(compressedBytes).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Profile photo upload to Firebase Storage failed", e)
            val detail = e.localizedMessage ?: "Storage error"
            Result.failure(
                IllegalStateException(
                    "Could not upload photo to Firebase Storage ($detail). Please ensure Firebase Storage is enabled in your Firebase Console."
                )
            )
        }
    }

    private fun compressProfileImage(uri: Uri): ByteArray {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Unable to read the selected gallery photo.")
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: throw IllegalStateException("The selected file is not a supported image.")

        val maxDim = 512
        val scale = minOf(
            maxDim.toFloat() / decoded.width.coerceAtLeast(1),
            maxDim.toFloat() / decoded.height.coerceAtLeast(1),
            1f
        )
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        } else {
            decoded
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
        if (scaled !== decoded) {
            scaled.recycle()
        }
        decoded.recycle()
        return out.toByteArray()
    }

    suspend fun saveUserProfile(
        userId: String,
        displayName: String,
        photoUrl: String?,
        email: String?
    ): Result<UserProfile> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated user ID required."))
        }
        val cleanName = displayName.trim().take(128)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Display name cannot be empty."))
        }
        return try {
            val docRef = firestore.collection("users").document(userId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = hashMapOf<String, Any?>(
                    "displayName" to cleanName,
                    "photoUrl" to photoUrl?.take(1024),
                    "email" to email?.take(256),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            } else {
                val payload = hashMapOf<String, Any?>(
                    "userId" to userId,
                    "displayName" to cleanName,
                    "photoUrl" to photoUrl?.take(1024),
                    "email" to email?.take(256),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(
                UserProfile(
                    userId = userId,
                    displayName = cleanName,
                    email = email,
                    photoUrl = photoUrl,
                    updatedAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save user profile to Firestore", e)
            Result.failure(e)
        }
    }

    // --- PER-USER ISOLATED GLOBAL BUTTON COLOR PREFERENCES ---

    suspend fun loadThemePreference(userId: String): Result<ThemeColorPreference?> {
        if (userId.isBlank()) return Result.success(null)
        return try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("preferences")
                .document("theme")
                .get()
                .await()

            if (!snapshot.exists()) {
                Result.success(null)
            } else {
                val pref = snapshot.toObject(ThemeColorPreference::class.java, ServerTimestampBehavior.ESTIMATE)
                Result.success(pref?.sanitized(userId))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load theme preference from Firestore", e)
            Result.failure(e)
        }
    }

    suspend fun saveThemePreference(userId: String, preference: ThemeColorPreference): Result<Unit> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated userId required for Firestore theme preference."))
        }
        val clean = preference.sanitized(userId)
        return try {
            val docRef = firestore.collection("users")
                .document(userId)
                .collection("preferences")
                .document("theme")

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "sendButtonColor" to clean.sendButtonColor,
                        "plusButtonColor" to clean.plusButtonColor,
                        "chatBubbleColor" to clean.chatBubbleColor,
                        "googleSignInButtonColor" to clean.googleSignInButtonColor,
                        "signOutButtonColor" to clean.signOutButtonColor,
                        "playAudioButtonColor" to clean.playAudioButtonColor,
                        "mainActionButtonsColor" to clean.mainActionButtonsColor,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "sendButtonColor" to clean.sendButtonColor,
                        "plusButtonColor" to clean.plusButtonColor,
                        "chatBubbleColor" to clean.chatBubbleColor,
                        "googleSignInButtonColor" to clean.googleSignInButtonColor,
                        "signOutButtonColor" to clean.signOutButtonColor,
                        "playAudioButtonColor" to clean.playAudioButtonColor,
                        "mainActionButtonsColor" to clean.mainActionButtonsColor,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save theme preference to Firestore", e)
            Result.failure(e)
        }
    }

    // --- PER-USER APP GENERAL, CODEX & VOICE SETTINGS (CLOUD FIRESTORE) ---

    suspend fun loadAppSettings(userId: String): Result<com.example.model.AppGeneralSettings?> {
        if (userId.isBlank()) return Result.success(null)
        return try {
            val snapshot = firestore.collection("users")
                .document(userId)
                .collection("preferences")
                .document("settings")
                .get()
                .await()

            if (!snapshot.exists()) {
                Result.success(null)
            } else {
                val settings = snapshot.toObject(com.example.model.AppGeneralSettings::class.java, ServerTimestampBehavior.ESTIMATE)
                Result.success(settings?.copy(userId = userId))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load app settings from Firestore", e)
            Result.failure(e)
        }
    }

    suspend fun saveAppSettings(userId: String, settings: com.example.model.AppGeneralSettings): Result<Unit> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated userId required for Firestore settings preference."))
        }
        val clean = settings.copy(userId = userId)
        return try {
            val docRef = firestore.collection("users")
                .document(userId)
                .collection("preferences")
                .document("settings")

            val payload = hashMapOf<String, Any?>(
                "userId" to userId,
                "voiceModel" to clean.voiceModel,
                "selectedVoiceId" to clean.selectedVoiceId,
                "voiceLanguageTag" to clean.voiceLanguageTag,
                "backgroundConversationsEnabled" to clean.backgroundConversationsEnabled,
                "backgroundConversations" to clean.backgroundConversations,
                "useAsDefaultAssistant" to clean.useAsDefaultAssistant,
                "codexVersionMode" to clean.codexVersionMode,
                "codexThreadsOptionId" to clean.codexThreadsSidebar,
                "codexThreadsSidebar" to clean.codexThreadsSidebar,
                "codexFollowUpBehaviorId" to clean.followUpBehavior,
                "followUpBehavior" to clean.followUpBehavior,
                "appLanguageTag" to clean.appLanguageTag,
                "referencePhotoUris" to clean.referencePhotoUris,
                "visualAnswersEnabled" to clean.visualAnswersEnabled,
                "homepageSuggestionsEnabled" to clean.homepageSuggestionsEnabled,
                "webSearchEnabled" to clean.webSearchEnabled,
                "higherIntelligenceEnabled" to clean.higherIntelligenceEnabled,
                "higherIntelligenceMode" to clean.higherIntelligenceMode,
                "librarySearchEnabled" to clean.librarySearchEnabled,
                "keepSignedInAcrossRestarts" to clean.keepSignedInAcrossRestarts,
                "loginVerificationAlerts" to clean.loginVerificationAlerts,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(payload).await()
            } else {
                val mutablePayload = payload.toMutableMap()
                mutablePayload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(mutablePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save app settings to Firestore", e)
            Result.failure(e)
        }
    }
}
