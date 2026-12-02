package com.example.model

import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val messageCount: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId
    val id: String = "",
    val conversationId: String = "",
    val sender: String = SENDER_USER,
    val text: String = "",
    val messageType: String = TYPE_TEXT,
    val imageUrl: String? = null,
    @get:PropertyName("isLiked")
    val isLiked: Boolean? = null,
    @get:PropertyName("isDisliked")
    val isDisliked: Boolean? = null,
    val groundingSources: String? = null,
    val createdAt: Timestamp? = null
) {
    companion object {
        const val SENDER_USER = "user"
        const val SENDER_MODEL = "model"

        const val TYPE_TEXT = "text"
        const val TYPE_IMAGE_GEN = "image_generation"
        const val TYPE_PHOTO_QA = "photo_understanding"
        const val TYPE_VIDEO_QA = "video_understanding"
        const val TYPE_AUDIO_QA = "audio_understanding"
        const val TYPE_MUSIC_GEN = "music_generation"
    }

    val isUser: Boolean get() = sender == SENDER_USER
}

data class GroundingSource(
    val title: String,
    val url: String
)

enum class AttachmentType {
    IMAGE,
    VIDEO,
    AUDIO
}

data class PendingAttachment(
    val uri: Uri,
    val type: AttachmentType = AttachmentType.IMAGE,
    val bitmap: Bitmap? = null,
    val mediaBytes: ByteArray? = null,
    val mimeType: String,
    val fileName: String,
    val sizeBytes: Long
)

data class GeneratedMusicTrack(
    val fileUri: String,
    val fileName: String,
    val mimeType: String,
    val prompt: String
)

enum class ComposerMode {
    CHAT,
    IMAGE_GEN
}
