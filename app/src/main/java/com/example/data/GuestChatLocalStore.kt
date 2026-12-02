package com.example.data

import android.content.Context
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists guest-mode conversations and messages locally so message additions,
 * individual message deletions, and conversation clears survive app restarts.
 */
class GuestChatLocalStore(context: Context) {

    private val prefs = context.getSharedPreferences("neon_chat_guest_history", Context.MODE_PRIVATE)

    fun loadConversations(): List<Conversation> {
        val raw = prefs.getString(KEY_CONVERSATIONS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        Conversation(
                            id = obj.getString("id"),
                            userId = obj.optString("userId", "guest"),
                            title = obj.optString("title", "New Conversation"),
                            messageCount = obj.optInt("messageCount", 0),
                            createdAt = Timestamp(obj.optLong("createdSec", 0L), 0),
                            updatedAt = Timestamp(obj.optLong("updatedSec", 0L), 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun loadMessages(): Map<String, List<ChatMessage>> {
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, List<ChatMessage>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val convId = keys.next()
                val arr = root.getJSONArray(convId)
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        add(
                            ChatMessage(
                                id = obj.getString("id"),
                                conversationId = obj.optString("conversationId", convId),
                                sender = obj.optString("sender", ChatMessage.SENDER_USER),
                                text = obj.optString("text", ""),
                                messageType = obj.optString("messageType", ChatMessage.TYPE_TEXT),
                                imageUrl = obj.optString("imageUrl").takeIf { obj.has("imageUrl") && !obj.isNull("imageUrl") },
                                isLiked = if (obj.has("isLiked") && !obj.isNull("isLiked")) obj.getBoolean("isLiked") else null,
                                isDisliked = if (obj.has("isDisliked") && !obj.isNull("isDisliked")) obj.getBoolean("isDisliked") else null,
                                groundingSources = obj.optString("groundingSources").takeIf { obj.has("groundingSources") && !obj.isNull("groundingSources") },
                                createdAt = Timestamp(obj.optLong("createdSec", 0L), 0)
                            )
                        )
                    }
                }
                result[convId] = list
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun saveState(
        conversations: List<Conversation>,
        messages: Map<String, List<ChatMessage>>
    ) {
        val convArr = JSONArray()
        conversations.forEach { conv ->
            val obj = JSONObject().apply {
                put("id", conv.id)
                put("userId", conv.userId)
                put("title", conv.title)
                put("messageCount", conv.messageCount)
                put("createdSec", conv.createdAt?.seconds ?: 0L)
                put("updatedSec", conv.updatedAt?.seconds ?: 0L)
            }
            convArr.put(obj)
        }

        val msgRoot = JSONObject()
        messages.forEach { (convId, msgList) ->
            val arr = JSONArray()
            msgList.forEach { msg ->
                val obj = JSONObject().apply {
                    put("id", msg.id)
                    put("conversationId", msg.conversationId)
                    put("sender", msg.sender)
                    put("text", msg.text)
                    put("messageType", msg.messageType)
                    if (msg.imageUrl != null) put("imageUrl", msg.imageUrl) else put("imageUrl", JSONObject.NULL)
                    if (msg.isLiked != null) put("isLiked", msg.isLiked) else put("isLiked", JSONObject.NULL)
                    if (msg.isDisliked != null) put("isDisliked", msg.isDisliked) else put("isDisliked", JSONObject.NULL)
                    if (msg.groundingSources != null) put("groundingSources", msg.groundingSources) else put("groundingSources", JSONObject.NULL)
                    put("createdSec", msg.createdAt?.seconds ?: 0L)
                }
                arr.put(obj)
            }
            msgRoot.put(convId, arr)
        }

        prefs.edit()
            .putString(KEY_CONVERSATIONS, convArr.toString())
            .putString(KEY_MESSAGES, msgRoot.toString())
            .apply()
    }

    private companion object {
        const val KEY_CONVERSATIONS = "conversations_json"
        const val KEY_MESSAGES = "messages_json"
    }
}
