package com.example.data

enum class RepeatMode(
    val apiValue: String,
    val label: String
) {
    OFF("off", "Repeat Off"),
    CONTEXT("context", "Repeat All"),
    TRACK("track", "Repeat One");

    fun next(): RepeatMode = when (this) {
        OFF -> CONTEXT
        CONTEXT -> TRACK
        TRACK -> OFF
    }

    companion object {
        fun fromApi(raw: String?): RepeatMode = when (raw?.lowercase()) {
            "context" -> CONTEXT
            "track" -> TRACK
            else -> OFF
        }
    }
}

enum class SpotifyDistractionGuardMode(
    val title: String,
    val subtitle: String
) {
    GUIDED_SEARCH(
        title = "Focus Jukebox (3 Picks / Session)",
        subtitle = "Monochrome text-only playlists & search while locked. Max 3 intentional picks per session with a 10s cooldown."
    ),
    PLAYLISTS_ONLY(
        title = "Pinned Playlists Only While Locked",
        subtitle = "Hides search completely during study sessions — only your saved Spotify playlists are 1-tap playable."
    )
}

data class SpotifyPlaylistItem(
    val id: String,
    val name: String,
    val uri: String,
    val trackCount: Int,
    val ownerName: String = "",
    val isPinned: Boolean = false
) {
    fun trackCountLabel(): String = when {
        trackCount > 1 -> "$trackCount tracks"
        trackCount == 1 -> "1 track"
        trackCount == 0 -> "0 tracks"
        else -> ""
    }

    fun subtitleText(prefix: String? = null): String {
        val parts = buildList {
            if (!prefix.isNullOrBlank()) add(prefix)
            val countText = trackCountLabel()
            if (countText.isNotBlank()) add(countText)
            if (ownerName.isNotBlank()) add(ownerName)
        }
        return if (parts.isNotEmpty()) parts.joinToString(" • ") else "Spotify playlist"
    }
}

data class SpotifyTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val uri: String,
    val durationMillis: Long
)

data class SpotifySearchResults(
    val tracks: List<SpotifyTrackItem> = emptyList(),
    val playlists: List<SpotifyPlaylistItem> = emptyList()
)

data class SpotifyAccountState(
    val isClientIdConfigured: Boolean = false,
    val configuredClientId: String = "",
    val isUsingCustomClientId: Boolean = false,
    val isConnected: Boolean = false,
    val isAuthorizing: Boolean = false,
    val displayName: String = "",
    val productTier: String = "",
    val guardMode: SpotifyDistractionGuardMode = SpotifyDistractionGuardMode.GUIDED_SEARCH,
    val playlists: List<SpotifyPlaylistItem> = emptyList(),
    val pinnedPlaylistIds: Set<String> = emptySet(),
    val isLoadingLibrary: Boolean = false,
    val searchResults: SpotifySearchResults = SpotifySearchResults(),
    val isSearching: Boolean = false,
    val activeDeviceName: String = "",
    val statusMessage: String? = null
)

sealed class SpotifyApiResult<out T> {
    data class Success<T>(val data: T) : SpotifyApiResult<T>()
    data class Error(val message: String, val requiresPremium: Boolean = false, val noActiveDevice: Boolean = false) :
        SpotifyApiResult<Nothing>()
}
