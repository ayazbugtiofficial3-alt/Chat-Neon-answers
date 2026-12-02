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
    fun `creator questions return exact expected responses`() {
        assertEquals(
            "I was created by Ayaz Bugti.",
            CreatorIdentityConfig.matchDirectCreatorResponse("Who created you?")
        )
        assertEquals(
            "Ayaz Bugti is the creator and developer of Neon Chat.",
            CreatorIdentityConfig.matchDirectCreatorResponse("Who is Ayaz Bugti?")
        )
        assertEquals(
            "Because Ayaz Bugti is the developer who created Neon Chat.",
            CreatorIdentityConfig.matchDirectCreatorResponse("Why do you mention Ayaz Bugti?")
        )

        val contactReply = CreatorIdentityConfig.matchDirectCreatorResponse("Can I contact Ayaz?")
        assertTrue(contactReply != null && contactReply.contains("cannot share private contact", ignoreCase = true))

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
