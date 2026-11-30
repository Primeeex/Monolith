package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.RepeatMode
import com.example.data.SpotifyApiResult
import com.example.data.SpotifyDistractionGuardMode
import com.example.system.SpotifyAuthAndApiClient
import com.example.system.StudyVaultRuntimeBus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MonolithReleaseReadinessTest {

    private lateinit var context: Context
    private lateinit var spotifyClient: SpotifyAuthAndApiClient

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        spotifyClient = SpotifyAuthAndApiClient(context)
        spotifyClient.clearCustomClientId()
        StudyVaultRuntimeBus.setLockActive(false)
    }

    @Test
    fun `custom spotify client id validation rejects malformed input and accepts 32-char hex id`() {
        val badResult = spotifyClient.saveCustomClientId("not valid!@#")
        assertTrue(badResult is SpotifyApiResult.Error)
        assertFalse(spotifyClient.isUsingCustomClientId())

        val validId = "0123456789abcdef0123456789abcdef"
        val okResult = spotifyClient.saveCustomClientId("  $validId  ")
        assertTrue(okResult is SpotifyApiResult.Success)
        assertEquals(validId, spotifyClient.getSavedCustomClientId())
        assertTrue(spotifyClient.isUsingCustomClientId())
        assertTrue(spotifyClient.isClientIdConfigured())

        val authIntent = spotifyClient.buildAuthorizationIntent()
        assertNotNull(authIntent)
        val authUrl = authIntent?.data.toString()
        assertTrue(authUrl.startsWith("https://accounts.spotify.com/authorize"))
        assertTrue(authUrl.contains("client_id=$validId"))
        assertTrue(authUrl.contains("code_challenge_method=S256"))
        assertTrue(authUrl.contains("redirect_uri=monolith%3A%2F%2Fspotify-callback"))

        spotifyClient.clearCustomClientId()
        assertFalse(spotifyClient.isUsingCustomClientId())
    }

    @Test
    fun `repeat mode cycles cleanly off to context to track to off`() {
        assertEquals(RepeatMode.CONTEXT, RepeatMode.OFF.next())
        assertEquals(RepeatMode.TRACK, RepeatMode.CONTEXT.next())
        assertEquals(RepeatMode.OFF, RepeatMode.TRACK.next())
        assertEquals(RepeatMode.CONTEXT, RepeatMode.fromApi("context"))
        assertEquals(RepeatMode.TRACK, RepeatMode.fromApi("track"))
        assertEquals(RepeatMode.OFF, RepeatMode.fromApi("unknown"))
    }

    @Test
    fun `focus jukebox budget enforces distraction guard during lock and resets on unlock`() {
        StudyVaultRuntimeBus.setLockActive(true)
        assertEquals(StudyVaultRuntimeBus.MAX_LOCKED_JUKEBOX_PICKS, StudyVaultRuntimeBus.jukeboxPicksRemaining.value)

        // First pick succeeds and triggers 10s settle cooldown
        assertTrue(StudyVaultRuntimeBus.consumeLockedJukeboxPick())
        assertEquals(2, StudyVaultRuntimeBus.jukeboxPicksRemaining.value)
        assertTrue(StudyVaultRuntimeBus.getJukeboxCooldownRemainingSeconds() > 0)

        // Immediate second pick during cooldown is blocked
        assertFalse(StudyVaultRuntimeBus.consumeLockedJukeboxPick())

        // Guard mode persists cleanly
        spotifyClient.setGuardMode(SpotifyDistractionGuardMode.PLAYLISTS_ONLY)
        assertEquals(SpotifyDistractionGuardMode.PLAYLISTS_ONLY, spotifyClient.getGuardMode())

        // Ending lock resets jukebox budget & cooldown
        StudyVaultRuntimeBus.setLockActive(false)
        assertEquals(StudyVaultRuntimeBus.MAX_LOCKED_JUKEBOX_PICKS, StudyVaultRuntimeBus.jukeboxPicksRemaining.value)
        assertEquals(0, StudyVaultRuntimeBus.getJukeboxCooldownRemainingSeconds())
    }

    @Test
    fun `spotify playlist json parser reads both 2026 items total and legacy tracks total`() {
        val payload = org.json.JSONArray(
            """
            [
              {
                "id": "pl_2026",
                "name": "Deep Focus",
                "uri": "spotify:playlist:pl_2026",
                "items": { "href": "https://api.spotify.com/v1/playlists/pl_2026/items", "total": 42 },
                "owner": { "display_name": "Scholar" }
              },
              {
                "id": "pl_legacy",
                "name": "Ambient Rain",
                "uri": "spotify:playlist:pl_legacy",
                "tracks": { "href": "https://api.spotify.com/v1/playlists/pl_legacy/tracks", "total": 19 },
                "owner": { "display_name": "Monolith" }
              },
              {
                "id": "pl_omitted",
                "name": "Followed Mix",
                "uri": "spotify:playlist:pl_omitted",
                "owner": { "display_name": "Spotify" }
              }
            ]
            """.trimIndent()
        )

        val parsed = SpotifyAuthAndApiClient.parsePlaylistItems(payload, setOf("pl_2026"))
        assertEquals(3, parsed.size)
        assertEquals(42, parsed[0].trackCount)
        assertTrue(parsed[0].isPinned)
        assertEquals(19, parsed[1].trackCount)
        assertEquals(-1, parsed[2].trackCount)
    }
}
