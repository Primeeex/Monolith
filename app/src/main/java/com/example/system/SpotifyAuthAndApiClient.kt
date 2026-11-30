package com.example.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.example.BuildConfig
import com.example.data.NowPlayingInfo
import com.example.data.RepeatMode
import com.example.data.SpotifyApiResult
import com.example.data.SpotifyDistractionGuardMode
import com.example.data.SpotifyPlaylistItem
import com.example.data.SpotifySearchResults
import com.example.data.SpotifyTrackItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/**
 * Real Spotify Account OAuth 2.0 PKCE + Web API Client.
 *
 * Security design:
 * - Public PKCE flow (SHA-256 code challenge) — requires zero client secrets in the APK.
 * - Client ID injected exclusively via [BuildConfig.SPOTIFY_CLIENT_ID] (configured in Secrets panel).
 * - Cryptographically random CSRF state verified with constant-time comparison and wiped after single use.
 * - Strict HTTPS-only Spotify endpoints; tokens persisted in MODE_PRIVATE storage and never logged.
 */
class SpotifyAuthAndApiClient(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val refreshMutex = Mutex()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val buildConfigClientId: String
        get() = runCatching { BuildConfig.SPOTIFY_CLIENT_ID.trim() }
            .getOrDefault("")
            .takeIf { it.isNotBlank() && it != PLACEHOLDER_CLIENT_ID }
            .orEmpty()

    private val clientId: String
        get() {
            val custom = getSavedCustomClientId()
            return if (custom.isNotBlank()) custom else buildConfigClientId
        }

    fun getSavedCustomClientId(): String = prefs.getString(KEY_CUSTOM_CLIENT_ID, "").orEmpty().trim()

    fun getEffectiveClientId(): String = clientId

    fun isUsingCustomClientId(): Boolean = getSavedCustomClientId().isNotBlank()

    fun isClientIdConfigured(): Boolean {
        val id = clientId
        return id.isNotBlank() && id != PLACEHOLDER_CLIENT_ID
    }

    /**
     * Validates and stores an end-user's public Spotify Developer Client ID (OAuth 2.0 PKCE).
     * Spotify Client IDs are 32-character hexadecimal public identifiers (no Client Secret needed).
     */
    fun saveCustomClientId(rawInput: String): SpotifyApiResult<String> {
        val cleaned = rawInput.trim()
        if (cleaned.isBlank()) {
            return SpotifyApiResult.Error("Paste your Spotify Client ID before saving.")
        }
        if (!CLIENT_ID_REGEX.matches(cleaned)) {
            return SpotifyApiResult.Error(
                "Invalid Client ID format. Copy the 32-character Client ID from your Spotify Developer Dashboard Settings (letters and numbers only)."
            )
        }
        val previous = clientId
        prefs.edit().putString(KEY_CUSTOM_CLIENT_ID, cleaned).apply()
        if (previous.isNotBlank() && previous != cleaned) {
            disconnect()
        }
        return SpotifyApiResult.Success(cleaned)
    }

    fun clearCustomClientId() {
        prefs.edit().remove(KEY_CUSTOM_CLIENT_ID).apply()
        disconnect()
    }

    fun isConnected(): Boolean {
        return !prefs.getString(KEY_REFRESH_TOKEN, null).isNullOrBlank() ||
            !prefs.getString(KEY_ACCESS_TOKEN, null).isNullOrBlank()
    }

    fun getSavedDisplayName(): String = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty()

    fun getSavedProductTier(): String = prefs.getString(KEY_PRODUCT_TIER, "").orEmpty()

    fun getGuardMode(): SpotifyDistractionGuardMode {
        val raw = prefs.getString(KEY_GUARD_MODE, SpotifyDistractionGuardMode.GUIDED_SEARCH.name)
        return runCatching {
            SpotifyDistractionGuardMode.valueOf(raw ?: SpotifyDistractionGuardMode.GUIDED_SEARCH.name)
        }.getOrDefault(SpotifyDistractionGuardMode.GUIDED_SEARCH)
    }

    fun setGuardMode(mode: SpotifyDistractionGuardMode) {
        prefs.edit().putString(KEY_GUARD_MODE, mode.name).apply()
    }

    fun getPinnedPlaylistIds(): Set<String> {
        return prefs.getStringSet(KEY_PINNED_PLAYLISTS, emptySet())?.toSet() ?: emptySet()
    }

    fun togglePinnedPlaylist(playlistId: String): Set<String> {
        val updated = getPinnedPlaylistIds().toMutableSet()
        if (!updated.add(playlistId)) {
            updated.remove(playlistId)
        }
        prefs.edit().putStringSet(KEY_PINNED_PLAYLISTS, updated).apply()
        return updated
    }

    /**
     * Generates a fresh PKCE verifier/challenge and CSRF state, stores them privately,
     * and returns an Intent to launch Spotify's HTTPS authorization page.
     */
    fun buildAuthorizationIntent(): Intent? {
        if (!isClientIdConfigured()) return null
        val verifier = generateSecureUrlSafeString(64)
        val challenge = sha256Base64Url(verifier)
        val state = generateSecureUrlSafeString(32)

        prefs.edit()
            .putString(KEY_PKCE_VERIFIER, verifier)
            .putString(KEY_PKCE_STATE, state)
            .apply()

        val authUrl = "https://accounts.spotify.com/authorize".toHttpUrl().newBuilder()
            .addQueryParameter("client_id", clientId)
            .addQueryParameter("response_type", "code")
            .addQueryParameter("redirect_uri", REDIRECT_URI)
            .addQueryParameter("code_challenge_method", "S256")
            .addQueryParameter("code_challenge", challenge)
            .addQueryParameter("state", state)
            .addQueryParameter("scope", SCOPES)
            .build()
            .toString()

        return Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun isSpotifyCallbackUri(uri: Uri?): Boolean {
        return uri != null &&
            uri.scheme.equals(REDIRECT_SCHEME, ignoreCase = true) &&
            uri.host.equals(REDIRECT_HOST, ignoreCase = true)
    }

    /**
     * Validates the OAuth callback state against our stored CSRF nonce and exchanges
     * the authorization code for access + refresh tokens using PKCE.
     */
    suspend fun handleCallbackUri(uri: Uri): SpotifyApiResult<String> = withContext(Dispatchers.IO) {
        if (!isSpotifyCallbackUri(uri)) {
            return@withContext SpotifyApiResult.Error("Invalid Spotify callback URI.")
        }

        val errorParam = uri.getQueryParameter("error")
        val code = uri.getQueryParameter("code")
        val incomingState = uri.getQueryParameter("state")

        val expectedState = prefs.getString(KEY_PKCE_STATE, null)
        val verifier = prefs.getString(KEY_PKCE_VERIFIER, null)

        // One-time use: always clear ephemeral PKCE values immediately
        prefs.edit()
            .remove(KEY_PKCE_STATE)
            .remove(KEY_PKCE_VERIFIER)
            .apply()

        if (!errorParam.isNullOrBlank()) {
            return@withContext SpotifyApiResult.Error("Spotify sign-in cancelled ($errorParam).")
        }
        if (code.isNullOrBlank() || incomingState.isNullOrBlank() || expectedState.isNullOrBlank() || verifier.isNullOrBlank()) {
            return@withContext SpotifyApiResult.Error("Spotify authorization session expired. Please try again.")
        }
        if (!MessageDigest.isEqual(incomingState.toByteArray(Charsets.UTF_8), expectedState.toByteArray(Charsets.UTF_8))) {
            return@withContext SpotifyApiResult.Error("Security state mismatch during Spotify sign-in.")
        }

        val formBody = FormBody.Builder()
            .add("client_id", clientId)
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", REDIRECT_URI)
            .add("code_verifier", verifier)
            .build()

        val request = Request.Builder()
            .url(TOKEN_ENDPOINT)
            .post(formBody)
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext SpotifyApiResult.Error(
                        parseSpotifyError(rawBody, "Failed to exchange Spotify token (${response.code}).")
                    )
                }
                val json = JSONObject(rawBody)
                val accessToken = json.optString("access_token")
                val refreshToken = json.optString("refresh_token")
                val expiresInSec = json.optLong("expires_in", 3600L)
                if (accessToken.isBlank()) {
                    return@withContext SpotifyApiResult.Error("Spotify returned an empty access token.")
                }
                saveTokens(
                    accessToken = accessToken,
                    refreshToken = refreshToken.ifBlank { null },
                    expiresInSec = expiresInSec
                )
            }
            val profileName = fetchAndStoreUserProfile()
            SpotifyApiResult.Success(profileName.ifBlank { "Spotify User" })
        }.getOrElse { err ->
            SpotifyApiResult.Error("Could not reach Spotify: ${err.localizedMessage ?: "network error"}")
        }
    }

    fun disconnect() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_TOKEN_EXPIRY)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_PRODUCT_TIER)
            .remove(KEY_PKCE_STATE)
            .remove(KEY_PKCE_VERIFIER)
            .apply()
    }

    private fun saveTokens(accessToken: String, refreshToken: String?, expiresInSec: Long) {
        val expiryMillis = System.currentTimeMillis() + (expiresInSec.coerceAtLeast(60L) * 1000L)
        prefs.edit().apply {
            putString(KEY_ACCESS_TOKEN, accessToken)
            if (!refreshToken.isNullOrBlank()) {
                putString(KEY_REFRESH_TOKEN, refreshToken)
            }
            putLong(KEY_TOKEN_EXPIRY, expiryMillis)
        }.apply()
    }

    private suspend fun getValidAccessToken(): String? = refreshMutex.withLock {
        val currentToken = prefs.getString(KEY_ACCESS_TOKEN, null)
        val expiry = prefs.getLong(KEY_TOKEN_EXPIRY, 0L)
        if (!currentToken.isNullOrBlank() && System.currentTimeMillis() < expiry - 60_000L) {
            return currentToken
        }
        val refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)
        if (refreshToken.isNullOrBlank() || !isClientIdConfigured()) {
            return currentToken
        }

        val formBody = FormBody.Builder()
            .add("client_id", clientId)
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .build()

        val request = Request.Builder()
            .url(TOKEN_ENDPOINT)
            .post(formBody)
            .build()

        return withContext(Dispatchers.IO) {
            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        if (response.code == 400 || response.code == 401) {
                            disconnect()
                        }
                        return@withContext null
                    }
                    val json = JSONObject(response.body?.string().orEmpty())
                    val newAccess = json.optString("access_token")
                    val newRefresh = json.optString("refresh_token")
                    val expiresIn = json.optLong("expires_in", 3600L)
                    if (newAccess.isNotBlank()) {
                        saveTokens(newAccess, newRefresh.ifBlank { null }, expiresIn)
                        newAccess
                    } else {
                        null
                    }
                }
            }.getOrNull()
        }
    }

    suspend fun fetchAndStoreUserProfile(): String = withContext(Dispatchers.IO) {
        val token = getValidAccessToken() ?: return@withContext getSavedDisplayName()
        val request = Request.Builder()
            .url("$API_BASE/me")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext getSavedDisplayName()
                val json = JSONObject(response.body?.string().orEmpty())
                val name = json.optString("display_name").ifBlank { json.optString("id") }
                val product = json.optString("product")
                prefs.edit()
                    .putString(KEY_DISPLAY_NAME, name)
                    .putString(KEY_PRODUCT_TIER, product)
                    .apply()
                name
            }
        }.getOrDefault(getSavedDisplayName())
    }

    suspend fun fetchPlaybackState(): SpotifyApiResult<NowPlayingInfo?> = withContext(Dispatchers.IO) {
        val token = getValidAccessToken()
            ?: return@withContext SpotifyApiResult.Error("Spotify session disconnected.")

        val request = Request.Builder()
            .url("$API_BASE/me/player")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (response.code == 204) {
                    return@withContext SpotifyApiResult.Success(null)
                }
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext mapHttpError(response.code, raw, "Could not sync Spotify playback.")
                }
                val json = JSONObject(raw)
                val isPlaying = json.optBoolean("is_playing", false)
                val shuffleState = json.optBoolean("shuffle_state", false)
                val repeatMode = RepeatMode.fromApi(json.optString("repeat_state", "off"))
                val progressMs = json.optLong("progress_ms", 0L).coerceAtLeast(0L)
                val deviceName = json.optJSONObject("device")?.optString("name").orEmpty()

                val item = json.optJSONObject("item")
                val title = item?.optString("name").orEmpty()
                val durationMs = item?.optLong("duration_ms", 0L)?.coerceAtLeast(0L) ?: 0L
                val album = item?.optJSONObject("album")?.optString("name").orEmpty()
                val artistsArray = item?.optJSONArray("artists")
                val artists = buildArtistList(artistsArray)

                SpotifyApiResult.Success(
                    NowPlayingInfo(
                        title = title.ifBlank { "Spotify Connected" },
                        artist = artists.ifBlank { deviceName.ifBlank { "Spotify" } },
                        album = album,
                        sourceApp = "Spotify",
                        isPlaying = isPlaying,
                        hasActiveSession = true,
                        positionMillis = progressMs,
                        durationMillis = durationMs,
                        shuffleEnabled = shuffleState,
                        repeatMode = repeatMode,
                        isSpotifyConnected = true,
                        deviceName = deviceName
                    )
                )
            }
        }.getOrElse { err ->
            SpotifyApiResult.Error(err.localizedMessage ?: "Network error syncing Spotify.")
        }
    }

    suspend fun setPlayState(shouldPlay: Boolean): SpotifyApiResult<Unit> {
        val endpoint = if (shouldPlay) "$API_BASE/me/player/play" else "$API_BASE/me/player/pause"
        return executePlayerMutation(method = "PUT", url = endpoint, jsonBody = "{}")
    }

    suspend fun skipNext(): SpotifyApiResult<Unit> {
        return executePlayerMutation(method = "POST", url = "$API_BASE/me/player/next")
    }

    suspend fun skipPrevious(): SpotifyApiResult<Unit> {
        return executePlayerMutation(method = "POST", url = "$API_BASE/me/player/previous")
    }

    suspend fun seekTo(positionMillis: Long): SpotifyApiResult<Unit> {
        val clamped = positionMillis.coerceAtLeast(0L)
        val url = "$API_BASE/me/player/seek".toHttpUrl().newBuilder()
            .addQueryParameter("position_ms", clamped.toString())
            .build()
            .toString()
        return executePlayerMutation(method = "PUT", url = url)
    }

    suspend fun setShuffle(enabled: Boolean): SpotifyApiResult<Unit> {
        val url = "$API_BASE/me/player/shuffle".toHttpUrl().newBuilder()
            .addQueryParameter("state", enabled.toString())
            .build()
            .toString()
        return executePlayerMutation(method = "PUT", url = url)
    }

    suspend fun setRepeat(mode: RepeatMode): SpotifyApiResult<Unit> {
        val url = "$API_BASE/me/player/repeat".toHttpUrl().newBuilder()
            .addQueryParameter("state", mode.apiValue)
            .build()
            .toString()
        return executePlayerMutation(method = "PUT", url = url)
    }

    /**
     * Plays a Spotify playlist/album context URI (`spotify:playlist:...`) or single track URI (`spotify:track:...`).
     */
    suspend fun playUri(spotifyUri: String): SpotifyApiResult<Unit> {
        val clean = spotifyUri.trim()
        val isTrack = clean.startsWith("spotify:track:") || clean.startsWith("spotify:episode:")
        val payload = if (isTrack) {
            JSONObject().put("uris", JSONArray().put(clean)).toString()
        } else {
            JSONObject().put("context_uri", clean).toString()
        }
        return executePlayerMutation(
            method = "PUT",
            url = "$API_BASE/me/player/play",
            jsonBody = payload
        )
    }

    suspend fun fetchUserPlaylists(
        pageSize: Int = DEFAULT_PLAYLIST_PAGE_SIZE,
        maxPages: Int = MAX_PLAYLIST_PAGES
    ): SpotifyApiResult<List<SpotifyPlaylistItem>> =
        withContext(Dispatchers.IO) {
            val token = getValidAccessToken()
                ?: return@withContext SpotifyApiResult.Error("Connect Spotify to load your playlists.")

            val pinned = getPinnedPlaylistIds()
            val playlistsById = LinkedHashMap<String, SpotifyPlaylistItem>()
            var nextUrl: String? = "$API_BASE/me/playlists".toHttpUrl().newBuilder()
                .addQueryParameter("limit", pageSize.coerceIn(1, 50).toString())
                .addQueryParameter("offset", "0")
                .build()
                .toString()

            var pagesFetched = 0
            while (!nextUrl.isNullOrBlank() && pagesFetched < maxPages) {
                val currentUrl = nextUrl
                if (!isAllowedSpotifyApiUrl(currentUrl)) break

                val request = Request.Builder()
                    .url(currentUrl)
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()

                val pageOutcome = runCatching {
                    httpClient.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            return@use mapHttpError(response.code, raw, "Could not load Spotify playlists.")
                        }
                        val root = JSONObject(raw)
                        val parsed = parsePlaylistItems(root.optJSONArray("items"), pinned)
                        for (item in parsed) {
                            playlistsById[item.id] = item
                        }
                        val rawNext = if (root.isNull("next")) null else root.optString("next").trim()
                        SpotifyApiResult.Success(rawNext?.takeIf { it.isNotBlank() && isAllowedSpotifyApiUrl(it) })
                    }
                }.getOrElse { err ->
                    SpotifyApiResult.Error("Playlist load failed: ${err.localizedMessage ?: "network error"}")
                }

                when (pageOutcome) {
                    is SpotifyApiResult.Success -> {
                        pagesFetched++
                        nextUrl = pageOutcome.data
                    }

                    is SpotifyApiResult.Error -> {
                        if (playlistsById.isEmpty()) {
                            return@withContext pageOutcome
                        }
                        // Preserve already-fetched playlists if a later page fails transiently
                        break
                    }
                }
            }

            SpotifyApiResult.Success(
                playlistsById.values.sortedWith(
                    compareByDescending<SpotifyPlaylistItem> { it.isPinned }
                        .thenBy { it.name.lowercase() }
                )
            )
        }

    suspend fun searchTracksAndPlaylists(query: String): SpotifyApiResult<SpotifySearchResults> =
        withContext(Dispatchers.IO) {
            val cleanQuery = query.trim().take(80)
            if (cleanQuery.length < 2) {
                return@withContext SpotifyApiResult.Success(SpotifySearchResults())
            }
            val token = getValidAccessToken()
                ?: return@withContext SpotifyApiResult.Error("Connect Spotify to search tracks.")

            val url = "$API_BASE/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", cleanQuery)
                .addQueryParameter("type", "track,playlist")
                .addQueryParameter("limit", "6")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .get()
                .build()

            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext mapHttpError(response.code, raw, "Spotify search failed.")
                    }
                    val root = JSONObject(raw)
                    val pinned = getPinnedPlaylistIds()

                    val tracks = mutableListOf<SpotifyTrackItem>()
                    val trackItems = root.optJSONObject("tracks")?.optJSONArray("items") ?: JSONArray()
                    for (i in 0 until trackItems.length()) {
                        val obj = trackItems.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        val name = obj.optString("name")
                        val uri = obj.optString("uri")
                        if (id.isBlank() || name.isBlank() || uri.isBlank()) continue
                        tracks.add(
                            SpotifyTrackItem(
                                id = id,
                                title = name,
                                artist = buildArtistList(obj.optJSONArray("artists")),
                                album = obj.optJSONObject("album")?.optString("name").orEmpty(),
                                uri = uri,
                                durationMillis = obj.optLong("duration_ms", 0L)
                            )
                        )
                    }

                    val playlists = parsePlaylistItems(
                        root.optJSONObject("playlists")?.optJSONArray("items"),
                        pinned
                    )

                    SpotifyApiResult.Success(
                        SpotifySearchResults(tracks = tracks, playlists = playlists)
                    )
                }
            }.getOrElse { err ->
                SpotifyApiResult.Error("Search failed: ${err.localizedMessage ?: "network error"}")
            }
        }

    private suspend fun executePlayerMutation(
        method: String,
        url: String,
        jsonBody: String? = null
    ): SpotifyApiResult<Unit> = withContext(Dispatchers.IO) {
        val token = getValidAccessToken()
            ?: return@withContext SpotifyApiResult.Error("Spotify session not connected.")

        val body = (jsonBody ?: "").toRequestBody(jsonMediaType)
        val builder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")

        val request = when (method) {
            "POST" -> builder.post(body).build()
            else -> builder.put(body).build()
        }

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.isSuccessful || response.code == 204) {
                    SpotifyApiResult.Success(Unit)
                } else {
                    mapHttpError(response.code, raw, "Spotify playback command failed.")
                }
            }
        }.getOrElse { err ->
            SpotifyApiResult.Error("Spotify unreachable: ${err.localizedMessage ?: "network error"}")
        }
    }

    private fun mapHttpError(code: Int, rawBody: String, fallback: String): SpotifyApiResult.Error {
        val reason = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("reason").orEmpty()
        }.getOrDefault("")

        return when {
            code == 404 || reason.equals("NO_ACTIVE_DEVICE", ignoreCase = true) ->
                SpotifyApiResult.Error(
                    message = "Open Spotify once to wake playback on this phone, then control it right from Monolith.",
                    noActiveDevice = true
                )

            code == 403 && reason.equals("PREMIUM_REQUIRED", ignoreCase = true) ->
                SpotifyApiResult.Error(
                    message = "Spotify Premium is required by Spotify's API for remote track & shuffle/repeat control.",
                    requiresPremium = true
                )

            code == 401 -> {
                disconnect()
                SpotifyApiResult.Error("Spotify session expired — reconnect in Shield & Calls.")
            }

            else -> SpotifyApiResult.Error(parseSpotifyError(rawBody, "$fallback ($code)"))
        }
    }

    private fun parseSpotifyError(raw: String, fallback: String): String {
        return runCatching {
            val root = JSONObject(raw)
            root.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: root.optString("error_description").takeIf { it.isNotBlank() }
                ?: fallback
        }.getOrDefault(fallback)
    }

    private fun buildArtistList(array: JSONArray?): String {
        if (array == null || array.length() == 0) return ""
        val names = mutableListOf<String>()
        for (i in 0 until array.length()) {
            array.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { names.add(it) }
        }
        return names.joinToString(", ")
    }

    private fun generateSecureUrlSafeString(length: Int): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        val rng = SecureRandom()
        return buildString(length) {
            repeat(length) {
                append(alphabet[rng.nextInt(alphabet.length)])
            }
        }
    }

    private fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    companion object {
        private const val PREFS_NAME = "monolith_spotify_session"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_TOKEN_EXPIRY = "token_expiry"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_PRODUCT_TIER = "product_tier"
        private const val KEY_PKCE_VERIFIER = "pkce_verifier"
        private const val KEY_PKCE_STATE = "pkce_state"
        private const val KEY_GUARD_MODE = "guard_mode"
        private const val KEY_PINNED_PLAYLISTS = "pinned_playlists"
        private const val KEY_CUSTOM_CLIENT_ID = "custom_client_id"

        private val CLIENT_ID_REGEX = Regex("^[A-Za-z0-9]{16,64}$")
        private const val PLACEHOLDER_CLIENT_ID = "YOUR_SPOTIFY_CLIENT_ID"
        const val REDIRECT_SCHEME = "monolith"
        const val REDIRECT_HOST = "spotify-callback"
        const val REDIRECT_URI = "$REDIRECT_SCHEME://$REDIRECT_HOST"
        const val SPOTIFY_DASHBOARD_URL = "https://developer.spotify.com/dashboard"

        private const val TOKEN_ENDPOINT = "https://accounts.spotify.com/api/token"
        private const val API_BASE = "https://api.spotify.com/v1"
        private const val DEFAULT_PLAYLIST_PAGE_SIZE = 50
        private const val MAX_PLAYLIST_PAGES = 20
        private const val SCOPES =
            "user-read-playback-state user-modify-playback-state user-read-currently-playing " +
                "playlist-read-private playlist-read-collaborative user-read-private"

        internal fun isAllowedSpotifyApiUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            val parsed = runCatching { url.toHttpUrl() }.getOrNull() ?: return false
            return parsed.isHttps &&
                parsed.host.equals("api.spotify.com", ignoreCase = true) &&
                parsed.encodedPath.startsWith("/v1/")
        }

        internal fun resolvePlaylistTrackCount(
            itemsTotal: Int?,
            tracksTotal: Int?,
            directTotal: Int?
        ): Int {
            return when {
                itemsTotal != null && itemsTotal >= 0 -> itemsTotal
                tracksTotal != null && tracksTotal >= 0 -> tracksTotal
                directTotal != null && directTotal >= 0 -> directTotal
                else -> -1
            }
        }

        internal fun parsePlaylistTrackCount(obj: JSONObject): Int {
            val itemsObj = obj.optJSONObject("items")
            val itemsTotal = if (itemsObj != null && itemsObj.has("total") && !itemsObj.isNull("total")) {
                itemsObj.optInt("total", -1)
            } else {
                null
            }

            val tracksObj = obj.optJSONObject("tracks")
            val tracksTotal = if (tracksObj != null && tracksObj.has("total") && !tracksObj.isNull("total")) {
                tracksObj.optInt("total", -1)
            } else {
                null
            }

            val directTotal = if (obj.has("total") && !obj.isNull("total")) {
                obj.optInt("total", -1)
            } else {
                null
            }

            return resolvePlaylistTrackCount(
                itemsTotal = itemsTotal,
                tracksTotal = tracksTotal,
                directTotal = directTotal
            )
        }

        internal fun parsePlaylistItems(
            items: JSONArray?,
            pinnedIds: Set<String>
        ): List<SpotifyPlaylistItem> {
            if (items == null || items.length() == 0) return emptyList()
            val result = mutableListOf<SpotifyPlaylistItem>()
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val name = obj.optString("name")
                val uri = obj.optString("uri")
                if (id.isBlank() || name.isBlank() || uri.isBlank()) continue
                val count = parsePlaylistTrackCount(obj)
                val owner = obj.optJSONObject("owner")?.optString("display_name").orEmpty()
                result.add(
                    SpotifyPlaylistItem(
                        id = id,
                        name = name,
                        uri = uri,
                        trackCount = count,
                        ownerName = owner,
                        isPinned = id in pinnedIds
                    )
                )
            }
            return result
        }
    }
}
