package com.example

import com.example.data.PhoneNumberMatcher
import com.example.data.RepeatMode
import com.example.data.SpotifyDistractionGuardMode
import com.example.data.SpotifyPlaylistItem
import com.example.data.StudyQuoteLibrary
import com.example.system.AntiBypassGuard
import com.example.system.SpotifyAuthAndApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `application id matches custom package name`() {
        assertEquals("me.preonic.monolith", BuildConfig.APPLICATION_ID)
    }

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
    fun `spotify track count resolver supports 2026 items total and legacy tracks total`() {
        // Spotify 2026 Web API renamed tracks.total -> items.total
        assertEquals(47, SpotifyAuthAndApiClient.resolvePlaylistTrackCount(itemsTotal = 47, tracksTotal = null, directTotal = null))
        // Legacy tracks.total still works
        assertEquals(18, SpotifyAuthAndApiClient.resolvePlaylistTrackCount(itemsTotal = null, tracksTotal = 18, directTotal = null))
        // Genuine empty playlist returns 0
        assertEquals(0, SpotifyAuthAndApiClient.resolvePlaylistTrackCount(itemsTotal = 0, tracksTotal = null, directTotal = null))
        // Omitted count (e.g. non-owned playlist) returns -1 so UI omits misleading "0 tracks"
        assertEquals(-1, SpotifyAuthAndApiClient.resolvePlaylistTrackCount(itemsTotal = null, tracksTotal = null, directTotal = null))
    }

    @Test
    fun `spotify playlist pagination url validator permits only https api spotify v1 urls`() {
        assertTrue(SpotifyAuthAndApiClient.isAllowedSpotifyApiUrl("https://api.spotify.com/v1/me/playlists?offset=50&limit=50"))
        assertFalse(SpotifyAuthAndApiClient.isAllowedSpotifyApiUrl("http://api.spotify.com/v1/me/playlists?offset=50"))
        assertFalse(SpotifyAuthAndApiClient.isAllowedSpotifyApiUrl("https://evil.example.com/v1/me/playlists"))
        assertFalse(SpotifyAuthAndApiClient.isAllowedSpotifyApiUrl(null))
    }

    @Test
    fun `spotify playlist subtitle formats singular plural zero and omitted track counts`() {
        val plural = SpotifyPlaylistItem("1", "Deep Work", "spotify:playlist:1", trackCount = 34, ownerName = "Alex")
        assertEquals("34 tracks", plural.trackCountLabel())
        assertEquals("34 tracks • Alex", plural.subtitleText())

        val singular = SpotifyPlaylistItem("2", "Solo Track", "spotify:playlist:2", trackCount = 1)
        assertEquals("1 track", singular.trackCountLabel())
        assertEquals("1 track", singular.subtitleText())

        val omitted = SpotifyPlaylistItem("3", "Editorial Mix", "spotify:playlist:3", trackCount = -1, ownerName = "Spotify")
        assertEquals("", omitted.trackCountLabel())
        assertEquals("Playlist • Spotify", omitted.subtitleText(prefix = "Playlist"))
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
