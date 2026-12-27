package com.github.damontecres.wholphin.nitroplay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.github.damontecres.wholphin.services.NavigationManager
import com.github.damontecres.wholphin.ui.nav.Destination
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class NitroPlayPostPlaybackViewModel
    @Inject
    constructor(
        val sessionManager: NitroPlaySessionManager,
    ) : ViewModel()

@Composable
fun NitroPlayPostPlaybackHost(
    navigationManager: NavigationManager,
    viewModel: NitroPlayPostPlaybackViewModel = hiltViewModel(),
) {
    val state by viewModel.sessionManager.state.collectAsState()
    val isPlayback by remember(navigationManager) {
        derivedStateOf {
            val destination = navigationManager.backStack.lastOrNull()
            destination is Destination.Playback ||
                destination is Destination.PlaybackList ||
                destination is Destination.Slideshow
        }
    }

    LaunchedEffect(isPlayback) {
        viewModel.sessionManager.onDestinationChanged(isPlayback)
    }

    if (state.showWatchRoomDialog && !isPlayback) {
        NitroPlayWatchRoomDialog(
            room = state.watchRoom,
            friends = state.friends,
            openedAutomatically = state.openedAutomatically,
            onSkipSolo = { disableFuture ->
                viewModel.sessionManager.saveWatchRoom(emptyList(), disableFuturePrompts = disableFuture)
            },
            onConfirmGroup = { ids ->
                viewModel.sessionManager.saveWatchRoom(ids)
            },
            onDismiss = {
                viewModel.sessionManager.dismissWatchRoomDialog(disableFuturePrompts = false)
            },
        )
    } else if (!isPlayback) {
        state.pendingRatingPrompt?.let { prompt ->
            val subtitle =
                buildString {
                    append("Salvo automaticamente no diário")
                    prompt.companionsSummary?.takeIf { it.isNotBlank() }?.let {
                        append(" com $it")
                    }
                    prompt.location?.takeIf { it.isNotBlank() }?.let {
                        append(" ($it)")
                    }
                }
            NitroPlayWatchSessionDialog(
                title = prompt.title,
                subtitle = subtitle,
                onDismiss = viewModel.sessionManager::dismissRatingPrompt,
                onConfirm = viewModel.sessionManager::submitQuickRating,
            )
        }
    }
}
