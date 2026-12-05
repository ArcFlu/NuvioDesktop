package com.nuvio.app.features.mal

import co.touchlab.kermit.Logger
import com.nuvio.app.features.addons.httpRequestRaw
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.simkl.SimklPkceCrypto
import com.nuvio.app.features.simkl.SimklPlatformClock
import com.nuvio.app.features.simkl.base64UrlWithoutPadding
import com.nuvio.app.features.tracking.TrackingAuthProvider
import com.nuvio.app.features.tracking.TrackingCapability
import com.nuvio.app.features.tracking.TrackingProviderDescriptor
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.TrackingProviderRegistry
import io.ktor.http.encodeURLParameter
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val MAL_AUTHORIZE_URL = "https://myanimelist.net/v1/oauth2/authorize"
private const val MAL_TOKEN_URL = "https://myanimelist.net/v1/oauth2/token"
private const val MAL_API_BASE = "https://api.myanimelist.net/v2"
private const val PENDING_MAX_AGE_MS = 10 * 60 * 1000L
private const val REFRESH_SKEW_MS = 60 * 1000L

@Serializable
internal data class MalAuthState(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAtMillis: Long = 0L,
    val username: String? = null,
    val pendingVerifier: String? = null,
    val pendingState: String? = null,
    val pendingStartedAtMillis: Long = 0L,
) {
    val isAuthenticated: Boolean
        get() = !accessToken.isNullOrBlank() && !refreshToken.isNullOrBlank()
}

data class MalAuthUiState(
    val credentialsConfigured: Boolean = false,
    val isAuthenticated: Boolean = false,
    val isAwaitingCallback: Boolean = false,
    val isLoading: Boolean = false,
    val username: String? = null,
    val errorMessage: String? = null,
)

@Serializable
private data class MalTokenResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
)

@Serializable
private data class MalUserResponse(val name: String? = null)

internal sealed interface MalCallback {
    data class Code(val code: String) : MalCallback
    data class Failure(val reason: String) : MalCallback
}

/** MAL only supports the "plain" PKCE method, so the challenge equals the verifier. */
internal fun buildMalAuthorizeUrl(clientId: String, redirectUri: String, verifier: String, state: String): String =
    "$MAL_AUTHORIZE_URL?response_type=code" +
        "&client_id=${clientId.encodeURLParameter()}" +
        "&code_challenge=${verifier.encodeURLParameter()}" +
        "&code_challenge_method=plain" +
        "&state=${state.encodeURLParameter()}" +
        "&redirect_uri=${redirectUri.encodeURLParameter()}"

/** Reads the address the browser was sent to after the user clicked Allow. */
internal fun parseMalCallback(pasted: String, expectedState: String?): MalCallback {
    val url = runCatching { Url(pasted.trim()) }.getOrNull()
        ?: return MalCallback.Failure("That is not a valid address")
    val params = url.parameters
    params["error"]?.let { return MalCallback.Failure(it) }
    val code = params["code"]?.takeIf { it.isNotBlank() }
        ?: return MalCallback.Failure("The address has no authorization code")
    if (expectedState.isNullOrBlank() || params["state"] != expectedState) {
        return MalCallback.Failure("Sign-in state mismatch; start again")
    }
    return MalCallback.Code(code)
}

internal enum class MalTokenResponseAction { ACCEPT, INVALIDATE, TRANSIENT_FAILURE }

/** A 400/401 on refresh means the refresh token is dead; anything else keeps credentials. */
internal fun malTokenResponseAction(status: Int): MalTokenResponseAction = when (status) {
    in 200..299 -> MalTokenResponseAction.ACCEPT
    400, 401 -> MalTokenResponseAction.INVALIDATE
    else -> MalTokenResponseAction.TRANSIENT_FAILURE
}

object MalAuthRepository : TrackingAuthProvider {
    private val log = Logger.withTag("MalAuth")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val refreshMutex = Mutex()

    private val _uiState = MutableStateFlow(MalAuthUiState(credentialsConfigured = hasRequiredCredentials()))
    val uiState: StateFlow<MalAuthUiState> = _uiState.asStateFlow()

    private val _isAuthenticated = MutableStateFlow(false)
    override val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    override val descriptor = TrackingProviderDescriptor(
        id = TrackingProviderId.MAL,
        displayName = "MyAnimeList",
        capabilities = setOf(
            TrackingCapability.AUTHENTICATION,
            TrackingCapability.LIBRARY_READ,
            TrackingCapability.WATCHED_WRITE,
            TrackingCapability.SCROBBLE,
            TrackingCapability.RATINGS,
        ),
    )

    init {
        TrackingProviderRegistry.register(this)
    }

    private var hasLoaded = false
    private var currentProfileId = 1
    private var authState = MalAuthState()

    fun hasRequiredCredentials(): Boolean = MalConfig.CLIENT_ID.isNotBlank()

    override fun ensureLoaded() {
        val profileId = ProfileRepository.activeProfileId
        if (hasLoaded && currentProfileId == profileId) return
        loadFromDisk(profileId)
    }

    override fun onProfileChanged() = loadFromDisk(ProfileRepository.activeProfileId)

    override fun clearLocalState() {
        hasLoaded = false
        currentProfileId = 1
        authState = MalAuthState()
        publish()
    }

    override fun removeStoredProfile(profileId: Int) = MalAuthStorage.removeProfile(profileId)

    /** Starts sign-in and returns the address to open in the browser, or null when unconfigured. */
    fun startSignIn(): String? {
        ensureLoaded()
        if (!hasRequiredCredentials()) {
            publish(errorMessage = "MyAnimeList client id is not configured")
            return null
        }
        val verifier = SimklPkceCrypto.secureRandomBytes(48).base64UrlWithoutPadding()
        val state = SimklPkceCrypto.secureRandomBytes(16).base64UrlWithoutPadding()
        authState = authState.copy(
            pendingVerifier = verifier,
            pendingState = state,
            pendingStartedAtMillis = SimklPlatformClock.nowEpochMs(),
        )
        persist()
        publish()
        return buildMalAuthorizeUrl(MalConfig.CLIENT_ID, MalConfig.REDIRECT_URI, verifier, state)
    }

    fun cancelSignIn() {
        ensureLoaded()
        authState = authState.copy(pendingVerifier = null, pendingState = null, pendingStartedAtMillis = 0L)
        persist()
        publish()
    }

    /** Finishes sign-in from the address the browser was sent to after Allow. */
    suspend fun completeSignIn(pastedAddress: String) {
        ensureLoaded()
        val pending = authState
        val verifier = pending.pendingVerifier
        if (verifier == null ||
            SimklPlatformClock.nowEpochMs() - pending.pendingStartedAtMillis > PENDING_MAX_AGE_MS
        ) {
            publish(errorMessage = "Sign-in expired; start again")
            return
        }
        val code = when (val parsed = parseMalCallback(pastedAddress, pending.pendingState)) {
            is MalCallback.Code -> parsed.code
            is MalCallback.Failure -> {
                publish(errorMessage = parsed.reason)
                return
            }
        }
        publish(isLoading = true)
        val token = requestToken(
            "client_id=${MalConfig.CLIENT_ID.encodeURLParameter()}&grant_type=authorization_code" +
                "&code=${code.encodeURLParameter()}&code_verifier=${verifier.encodeURLParameter()}" +
                "&redirect_uri=${MalConfig.REDIRECT_URI.encodeURLParameter()}",
        )
        if (token == null) {
            publish(errorMessage = "MyAnimeList sign-in failed")
            return
        }
        authState = token.applyTo(authState).copy(
            pendingVerifier = null,
            pendingState = null,
            pendingStartedAtMillis = 0L,
        )
        persist()
        publish()
        refreshUsername()
    }

    fun disconnect() {
        ensureLoaded()
        authState = MalAuthState()
        persist()
        publish()
    }

    /** Bearer headers with a fresh token, or null when signed out or the refresh failed. */
    suspend fun authorizedHeaders(): Map<String, String>? {
        ensureLoaded()
        if (!authState.isAuthenticated) return null
        if (!refreshIfNeeded()) return null
        val token = authState.accessToken?.takeIf { it.isNotBlank() } ?: return null
        return mapOf("Authorization" to "Bearer $token")
    }

    private suspend fun refreshIfNeeded(): Boolean = refreshMutex.withLock {
        val now = SimklPlatformClock.nowEpochMs()
        if (authState.expiresAtMillis - now > REFRESH_SKEW_MS) return true
        val refresh = authState.refreshToken ?: return false
        val body = "client_id=${MalConfig.CLIENT_ID.encodeURLParameter()}&grant_type=refresh_token" +
            "&refresh_token=${refresh.encodeURLParameter()}"
        val response = runCatching {
            httpRequestRaw(
                method = "POST",
                url = MAL_TOKEN_URL,
                headers = mapOf("Content-Type" to "application/x-www-form-urlencoded", "Accept" to "application/json"),
                body = body,
            )
        }.onFailure { if (it is CancellationException) throw it }.getOrNull() ?: return false
        when (malTokenResponseAction(response.status)) {
            MalTokenResponseAction.ACCEPT -> {
                val parsed = runCatching { json.decodeFromString<MalTokenResponse>(response.body) }.getOrNull()
                    ?: return false
                authState = parsed.applyTo(authState)
                persist()
                publish()
                true
            }
            MalTokenResponseAction.INVALIDATE -> {
                log.w { "MyAnimeList refresh token rejected; signing out" }
                authState = MalAuthState()
                persist()
                publish(errorMessage = "MyAnimeList session expired; sign in again")
                false
            }
            MalTokenResponseAction.TRANSIENT_FAILURE -> false
        }
    }

    private suspend fun requestToken(form: String): MalTokenResponse? {
        val response = runCatching {
            httpRequestRaw(
                method = "POST",
                url = MAL_TOKEN_URL,
                headers = mapOf("Content-Type" to "application/x-www-form-urlencoded", "Accept" to "application/json"),
                body = form,
            )
        }.onFailure { if (it is CancellationException) throw it }.getOrNull() ?: return null
        if (malTokenResponseAction(response.status) != MalTokenResponseAction.ACCEPT) return null
        return runCatching { json.decodeFromString<MalTokenResponse>(response.body) }.getOrNull()
            ?.takeIf { !it.accessToken.isNullOrBlank() && !it.refreshToken.isNullOrBlank() }
    }

    private suspend fun refreshUsername() {
        val headers = authorizedHeaders() ?: return
        val response = runCatching {
            httpRequestRaw(method = "GET", url = "$MAL_API_BASE/users/@me", headers = headers, body = "")
        }.onFailure { if (it is CancellationException) throw it }.getOrNull() ?: return
        if (response.status !in 200..299) return
        val name = runCatching { json.decodeFromString<MalUserResponse>(response.body).name }.getOrNull()
        authState = authState.copy(username = name)
        persist()
        publish()
    }

    private fun MalTokenResponse.applyTo(state: MalAuthState): MalAuthState = state.copy(
        accessToken = accessToken,
        refreshToken = refreshToken ?: state.refreshToken,
        expiresAtMillis = SimklPlatformClock.nowEpochMs() + (expiresIn ?: 3600L) * 1_000L,
    )

    private fun loadFromDisk(profileId: Int) {
        currentProfileId = profileId
        hasLoaded = true
        authState = MalAuthStorage.loadPayload(profileId)
            ?.let { runCatching { json.decodeFromString<MalAuthState>(it) }.getOrNull() }
            ?: MalAuthState()
        publish()
    }

    private fun persist() {
        MalAuthStorage.savePayload(currentProfileId, json.encodeToString(MalAuthState.serializer(), authState))
    }

    private fun publish(isLoading: Boolean = false, errorMessage: String? = null) {
        _isAuthenticated.value = authState.isAuthenticated
        _uiState.value = MalAuthUiState(
            credentialsConfigured = hasRequiredCredentials(),
            isAuthenticated = authState.isAuthenticated,
            isAwaitingCallback = !authState.isAuthenticated && authState.pendingVerifier != null,
            isLoading = isLoading,
            username = authState.username,
            errorMessage = errorMessage,
        )
    }
}
