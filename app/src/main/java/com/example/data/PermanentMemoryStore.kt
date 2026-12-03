package com.example.data

import android.content.Context
import com.example.ai.AppLanguage
import org.json.JSONArray
import org.json.JSONObject

data class MemoryTurn(
    val role: String,
    val text: String
)

data class PermanentUserMemory(
    val userName: String = "",
    val customFacts: List<String> = emptyList()
)

/**
 * Permanent cross-session user memory & rolling conversation history store (APK-ready).
 * Remembers user identity, personal facts, and recent conversation context across app closes/restarts.
 */
class PermanentMemoryStore(context: Context) {

    private val memoryPrefs = context.applicationContext.getSharedPreferences(
        STORAGE_KEY_MEMORY,
        Context.MODE_PRIVATE
    )
    private val historyPrefs = context.applicationContext.getSharedPreferences(
        STORAGE_KEY_HISTORY,
        Context.MODE_PRIVATE
    )

    fun loadUserMemory(): PermanentUserMemory {
        val raw = memoryPrefs.getString(KEY_MEMORY_JSON, "").orEmpty()
        if (raw.isBlank()) return PermanentUserMemory()
        return runCatching {
            val obj = JSONObject(raw)
            val name = obj.optString("userName", "").trim()
            val factsArr = obj.optJSONArray("customFacts")
            val facts = mutableListOf<String>()
            if (factsArr != null) {
                for (i in 0 until factsArr.length()) {
                    val fact = factsArr.optString(i).trim()
                    if (fact.isNotBlank()) facts.add(fact)
                }
            }
            PermanentUserMemory(userName = name, customFacts = facts)
        }.getOrDefault(PermanentUserMemory())
    }

    fun saveUserMemory(memory: PermanentUserMemory) {
        val obj = JSONObject().apply {
            put("userName", memory.userName.trim())
            put("customFacts", JSONArray(memory.customFacts.distinct().takeLast(25)))
        }
        memoryPrefs.edit().putString(KEY_MEMORY_JSON, obj.toString()).commit()
    }

    fun loadHistory(): List<MemoryTurn> {
        val raw = historyPrefs.getString(KEY_HISTORY_JSON, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val turns = mutableListOf<MemoryTurn>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val role = obj.optString("role", "").trim()
                val text = obj.optString("text", "").trim()
                if ((role == "user" || role == "model") && text.isNotBlank()) {
                    turns.add(MemoryTurn(role = role, text = text))
                }
            }
            turns.takeLast(MAX_HISTORY_TURNS)
        }.getOrDefault(emptyList())
    }

    fun recordTurn(role: String, text: String) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) return
        val normalizedRole = if (role == "user") "user" else "model"
        val current = loadHistory().toMutableList()
        val last = current.lastOrNull()
        if (last != null && last.role == normalizedRole && last.text == cleanText) {
            return
        }
        current.add(MemoryTurn(role = normalizedRole, text = cleanText.take(1500)))
        val trimmed = current.takeLast(MAX_HISTORY_TURNS)
        val arr = JSONArray()
        for (turn in trimmed) {
            arr.put(
                JSONObject()
                    .put("role", turn.role)
                    .put("text", turn.text)
            )
        }
        historyPrefs.edit().putString(KEY_HISTORY_JSON, arr.toString()).commit()
    }

    /**
     * Automatically detects and persists the user's name or memorable preferences across
     * English, Hindi, Hinglish, Urdu, and Arabic.
     */
    fun extractAndRemember(userText: String): PermanentUserMemory {
        val trimmed = userText.trim()
        if (trimmed.isEmpty()) return loadUserMemory()

        var memory = loadUserMemory()
        var updated = false

        val detectedName = extractUserName(trimmed)
        if (!detectedName.isNullOrBlank() && detectedName != memory.userName) {
            memory = memory.copy(userName = detectedName)
            updated = true
        }

        val detectedFact = extractCustomFact(trimmed)
        if (!detectedFact.isNullOrBlank() && !memory.customFacts.contains(detectedFact)) {
            memory = memory.copy(customFacts = (memory.customFacts + detectedFact).takeLast(25))
            updated = true
        }

        if (updated) {
            saveUserMemory(memory)
        }
        return memory
    }

    fun buildMemorySystemPrompt(): String {
        val memory = loadUserMemory()
        val userInfo = if (memory.userName.isNotBlank()) {
            "The user's name is ${memory.userName}. Always remember their name permanently across sessions and address them respectfully when appropriate or when asked."
        } else {
            "If the user tells you their name or personal details, remember them permanently."
        }
        val factsBlock = if (memory.customFacts.isNotEmpty()) {
            "\nPermanent user facts remembered across sessions:\n" +
                memory.customFacts.joinToString("\n") { "- $it" }
        } else {
            ""
        }
        return """
            Permanent Memory & Assistant Intelligence:
            - You have complete world knowledge (science, history, technology, current events, coding, poetry, entertainment, and general facts).
            - Always reply in the exact same language the user speaks (Hindi, Urdu, English, Hinglish, or Arabic).
            - $userInfo$factsBlock
            - Never crash or produce cryptic errors; always give clear, accurate, helpful answers.
        """.trimIndent()
    }

    fun matchMemoryQuestionResponse(prompt: String, language: AppLanguage): String? {
        val memory = loadUserMemory()
        val lower = prompt.lowercase().trim()

        val askingOwnName = lower.contains("what is my name") ||
            lower.contains("what's my name") ||
            lower.contains("do you remember my name") ||
            lower.contains("do you know my name") ||
            lower.contains("mera naam kya") ||
            lower.contains("mera name kya") ||
            prompt.contains("मेरा नाम क्या") ||
            prompt.contains("میرا نام کیا")

        if (askingOwnName) {
            return if (memory.userName.isNotBlank()) {
                when (language) {
                    AppLanguage.HINDI -> "आपका नाम ${memory.userName} है! मुझे यह हमेशा याद रहेगा।"
                    AppLanguage.URDU -> "آپ کا نام ${memory.userName} ہے! مجھے یہ ہمیشہ یاد رہے گا۔"
                    AppLanguage.ARABIC -> "اسمك هو ${memory.userName}! سأتذكره دائماً."
                    else -> "Your name is ${memory.userName}! I remember it permanently."
                }
            } else {
                when (language) {
                    AppLanguage.HINDI -> "आपने अभी मुझे अपना नाम नहीं बताया है। कृपया अपना नाम बताएं, मैं इसे हमेशा के लिए याद रखूँगा!"
                    AppLanguage.URDU -> "آپ نے ابھی مجھے اپنا نام نہیں بتایا۔ براہِ کرم اپنا نام بتائیں، میں اسے ہمیشہ یاد رکھوں گا!"
                    AppLanguage.ARABIC -> "لم تخبرني باسمك بعد. أخبرني باسمك وسأتذكره دائماً!"
                    else -> "You haven't told me your name yet! Let me know your name and I'll remember it permanently."
                }
            }
        }

        val justSharedName = extractUserName(prompt)
        if (!justSharedName.isNullOrBlank() && prompt.length <= 45) {
            return when (language) {
                AppLanguage.HINDI -> "नमस्ते $justSharedName! मुझे खुशी हुई — मैंने आपका नाम हमेशा के लिए याद कर लिया है। मैं आपकी क्या मदद कर सकता हूँ?"
                AppLanguage.URDU -> "سلام $justSharedName! خوشی ہوئی — میں نے آپ کا نام ہمیشہ کے لیے یاد رکھ لیا ہے۔ میں آپ کی کیا مدد کروں؟"
                AppLanguage.ARABIC -> "أهلاً بك يا $justSharedName! لقد حفظت اسمك بشكل دائم. كيف يمكنني مساعدتك اليوم؟"
                else -> "Nice to meet you, $justSharedName! I've permanently remembered your name. How can I help you today?"
            }
        }

        return null
    }

    companion object {
        const val STORAGE_KEY_MEMORY = "neon_chat_permanent_user_memory"
        const val STORAGE_KEY_HISTORY = "neon_chat_conversation_history"
        private const val KEY_MEMORY_JSON = "user_memory_json"
        private const val KEY_HISTORY_JSON = "conversation_history_json"
        private const val MAX_HISTORY_TURNS = 20

        private val NAME_PATTERNS = listOf(
            Regex("""मेरा नाम\s+([^\s।,?!]+(?:\s+(?!(?:है|हूँ|हूं)(?:\s|$|[।,?!]))[^\s।,?!]+)?)(?:\s+(?:है|हूँ|हूं))?""", RegexOption.IGNORE_CASE),
            Regex("""mera\s+(?:naam|name)\s+(?:hai\s+)?([^\s.,?!]+(?:\s+(?!(?:hai|hoon|hu|h)(?:\s|$|[.,?!]))[^\s.,?!]+)?)(?:\s+(?:hai|hoon|hu|h))?""", RegexOption.IGNORE_CASE),
            Regex("""میرا نام\s+([^\s۔،؟!]+(?:\s+(?!ہے(?:\s|$|[۔،؟!]))[^\s۔،؟!]+)?)(?:\s+ہے)?""", RegexOption.IGNORE_CASE),
            Regex("""my name is\s+([^\s.,?!]+(?:\s+[^\s.,?!]+)?)""", RegexOption.IGNORE_CASE),
            Regex("""call me\s+([^\s.,?!]+(?:\s+[^\s.,?!]+)?)""", RegexOption.IGNORE_CASE),
            Regex("""اسمي\s+([^\s،؟.!]+(?:\s+[^\s،؟.!]+)?)""", RegexOption.IGNORE_CASE)
        )

        private val NAME_STOP_TOKENS = setOf(
            "what", "kya", "क्या", "کیا", "who", "kon", "कौन", "کون", "is", "hai", "है", "ہے", "not", "nahi"
        )

        fun extractUserName(text: String): String? {
            val lower = text.lowercase()
            if (lower.contains("kya") || text.contains("क्या") || text.contains("کیا") || text.contains("?")) {
                return null
            }
            for (pattern in NAME_PATTERNS) {
                val match = pattern.find(text) ?: continue
                val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
                    .replace(
                        Regex("""(?:^|\s+)(?:hai|hoon|hu|h|is|है|हूँ|हूं|ہے)[।.!?۔،؟]*$""", RegexOption.IGNORE_CASE),
                        ""
                    )
                    .trim()
                if (candidate.isNotBlank() &&
                    candidate.length in 2..40 &&
                    candidate.lowercase() !in NAME_STOP_TOKENS
                ) {
                    return candidate
                }
            }
            return null
        }

        private val FACT_PATTERNS = listOf(
            Regex("""remember(?:\s+that)?\s+(.{4,100})""", RegexOption.IGNORE_CASE),
            Regex("""yaad\s+rakh(?:na|o)?\s+(?:ki\s+)?(.{4,100})""", RegexOption.IGNORE_CASE),
            Regex("""याद रख(?:ना|ो)\s+(?:कि\s+)?(.{4,100})""", RegexOption.IGNORE_CASE)
        )

        fun extractCustomFact(text: String): String? {
            for (pattern in FACT_PATTERNS) {
                val match = pattern.find(text) ?: continue
                val fact = match.groupValues.getOrNull(1)?.trim()?.trim('.', '!', '?', '।')
                if (!fact.isNullOrBlank() && fact.length >= 4) {
                    return fact
                }
            }
            return null
        }
    }
}
