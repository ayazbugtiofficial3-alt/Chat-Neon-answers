package com.example

import com.example.config.CreatorIdentityConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreatorIdentityConfigTest {

    @Test
    fun `canonical creator constants match specification`() {
        assertEquals("Ayaz Bugti", CreatorIdentityConfig.CREATOR_NAME)
        assertEquals("AYAZ BUGTI", CreatorIdentityConfig.CREATOR_FULL_SPELLING)
        assertEquals("Neon Chat", CreatorIdentityConfig.APP_NAME)
        assertEquals(
            "Neon Chat was developed and created by Ayaz Bugti.",
            CreatorIdentityConfig.CREATOR_DESCRIPTION
        )
    }

    @Test
    fun `creator questions return Hindi or Urdu responses naming Ayaz Bugti`() {
        assertEquals(
            CreatorIdentityConfig.RESPONSE_WHO_CREATED_YOU,
            CreatorIdentityConfig.matchDirectCreatorResponse("Who created you?")
        )
        assertEquals(
            CreatorIdentityConfig.RESPONSE_WHO_CREATED_YOU,
            CreatorIdentityConfig.matchDirectCreatorResponse("तुम्हें किसने बनाया?")
        )
        assertEquals(
            CreatorIdentityConfig.RESPONSE_WHO_CREATED_YOU_URDU,
            CreatorIdentityConfig.matchDirectCreatorResponse("تمہیں کس نے بنایا؟", com.example.ai.AppLanguage.AUTO)
        )
        assertEquals(
            CreatorIdentityConfig.RESPONSE_WHO_IS_AYAZ,
            CreatorIdentityConfig.matchDirectCreatorResponse("Who is Ayaz Bugti?")
        )
        assertEquals(
            CreatorIdentityConfig.RESPONSE_WHY_MENTION_AYAZ,
            CreatorIdentityConfig.matchDirectCreatorResponse("Why do you mention Ayaz Bugti?")
        )

        val contactReply = CreatorIdentityConfig.matchDirectCreatorResponse("Can I contact Ayaz?")
        assertTrue(contactReply != null && contactReply == CreatorIdentityConfig.RESPONSE_CAN_I_CONTACT_AYAZ)

        assertNull(CreatorIdentityConfig.matchDirectCreatorResponse("Explain quantum computing"))
    }

    @Test
    fun `system instruction separates Neon Chat creator from Google Gemini models`() {
        val block = CreatorIdentityConfig.buildSystemInstructionBlock("Speak warmly.")
        assertTrue(block.contains("Ayaz Bugti"))
        assertTrue(block.contains("AYAZ BUGTI"))
        assertTrue(block.contains("NOT the creator of Google Gemini"))
        assertTrue(block.contains("Never claim Ayaz Bugti created Google Gemini"))
    }
}
