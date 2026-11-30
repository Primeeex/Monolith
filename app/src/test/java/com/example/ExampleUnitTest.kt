package com.example

import com.example.data.PhoneNumberMatcher
import com.example.data.RepeatMode
import com.example.data.SpotifyDistractionGuardMode
import com.example.data.StudyQuoteLibrary
import com.example.system.AntiBypassGuard
import com.example.system.SpotifyAuthAndApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `repeat mode cycles cleanly and parses spotify api values`() {
        assertEquals(RepeatMode.CONTEXT, RepeatMode.OFF.next())
        assertEquals(RepeatMode.TRACK, RepeatMode.CONTEXT.next())
        assertEquals(RepeatMode.OFF, RepeatMode.TRACK.next())
        assertEquals(RepeatMode.CONTEXT, RepeatMode.fromApi("context"))
        assertEquals(RepeatMode.TRACK, RepeatMode.fromApi("track"))
        assertEquals(RepeatMode.OFF, RepeatMode.fromApi("off"))
        assertEquals(RepeatMode.OFF, RepeatMode.fromApi(null))
    }

    @Test
    fun `spotify redirect uri and guard modes are valid`() {
        assertEquals("monolith://spotify-callback", SpotifyAuthAndApiClient.REDIRECT_URI)
        assertTrue(SpotifyAuthAndApiClient.SPOTIFY_DASHBOARD_URL.startsWith("https://"))
        assertEquals(2, SpotifyDistractionGuardMode.entries.size)
    }

    @Test
    fun `emergency numbers and phone whitelist matcher work accurately`() {
        assertTrue(AntiBypassGuard.isEmergencyNumber("911"))
        assertTrue(AntiBypassGuard.isEmergencyNumber("112"))
        assertFalse(AntiBypassGuard.isEmergencyNumber("555-0199"))
        assertTrue(PhoneNumberMatcher.matchesNumber("+1 (555) 123-4567", "5551234567"))
        assertFalse(PhoneNumberMatcher.matchesNumber("555-123-4567", "555-999-8888"))
    }

    @Test
    fun `motivational study quote library returns non-blank quotes`() {
        val quote = StudyQuoteLibrary.pickRandomQuote()
        assertTrue(quote.text.isNotBlank())
        assertTrue(quote.author.isNotBlank())
    }
}
