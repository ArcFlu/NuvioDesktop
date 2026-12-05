package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.features.mal.MalAuthRepository
import com.nuvio.app.features.mal.MalConfig
import com.nuvio.app.features.tracking.TrackingProviderId
import com.nuvio.app.features.tracking.TrackingProviderRegistry
import com.nuvio.app.features.tracking.TrackingRefreshIntent
import kotlinx.coroutines.launch

/**
 * MyAnimeList sign-in. MAL only allows the redirect address registered for the client id, which a
 * desktop app cannot listen on, so after Allow the browser lands on a page that fails to load and
 * the user pastes that address here.
 */
@Composable
internal fun MalProviderCard(modifier: Modifier = Modifier) {
    val ui by remember { MalAuthRepository.ensureLoaded(); MalAuthRepository.uiState }.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var pasted by remember { mutableStateOf("") }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("MyAnimeList", style = MaterialTheme.typography.titleMedium)
            when {
                ui.isAuthenticated -> {
                    Text("Connected as ${ui.username ?: "MyAnimeList user"}. Anime progress is saved to your list.")
                    OutlinedButton(onClick = { MalAuthRepository.disconnect() }) { Text("Disconnect") }
                }
                !MalAuthRepository.hasRequiredCredentials() ->
                    Text("MyAnimeList is not configured in this build (set MAL_CLIENT_ID in local.properties).")
                ui.isAwaitingCallback -> {
                    Text(
                        "Click Allow in the browser. The next page will fail to load; copy its address " +
                            "(it starts with ${MalConfig.REDIRECT_URI}) and paste it here.",
                    )
                    OutlinedTextField(
                        value = pasted,
                        onValueChange = { pasted = it },
                        singleLine = true,
                        label = { Text("Address") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        enabled = pasted.isNotBlank() && !ui.isLoading,
                        onClick = {
                            val address = pasted
                            pasted = ""
                            scope.launch {
                                MalAuthRepository.completeSignIn(address)
                                TrackingProviderRegistry.libraryProvider(TrackingProviderId.MAL)
                                    ?.refresh(TrackingRefreshIntent.INVALIDATED)
                            }
                        },
                    ) { Text(if (ui.isLoading) "Connecting" else "Finish sign-in") }
                    OutlinedButton(onClick = { MalAuthRepository.cancelSignIn() }) { Text("Cancel") }
                }
                else -> {
                    Text("Sign in to save anime progress and use your MyAnimeList lists as the Library.")
                    Button(onClick = { MalAuthRepository.startSignIn()?.let(uriHandler::openUri) }) {
                        Text("Connect")
                    }
                }
            }
            ui.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}
