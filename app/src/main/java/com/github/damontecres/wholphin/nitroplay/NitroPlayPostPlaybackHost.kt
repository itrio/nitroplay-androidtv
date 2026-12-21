package com.github.damontecres.wholphin.nitroplay

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.damontecres.wholphin.ui.launchDefault
import com.github.damontecres.wholphin.ui.nav.Destination
import com.github.damontecres.wholphin.ui.showToast
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import timber.log.Timber
import javax.inject.Inject

data class PostPlaybackPromptState(
    val prompt: NpPendingWatchPrompt? = null,
    val friends: List<NpUserSummary> = emptyList(),
)

@HiltViewModel
class NitroPlayPostPlaybackViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val client: NitroPlaySocialClient,
    ) : ViewModel() {
        private val _state = MutableStateFlow(PostPlaybackPromptState())
        val state: StateFlow<PostPlaybackPromptState> = _state

        fun checkPendingPrompts() {
            viewModelScope.launchDefault {
                val prompts = client.getPendingPrompts()
                val first = prompts.firstOrNull()
                if (first != null && first.id != _state.value.prompt?.id) {
                    val currentId = client.currentUserId()?.replace("-", "")?.lowercase()
                    val friends =
                        try {
                            client.getUsers().filter {
                                it.id.replace("-", "").lowercase() != currentId
                            }
                        } catch (ex: Exception) {
                            emptyList()
                        }
                    _state.update { PostPlaybackPromptState(prompt = first, friends = friends) }
                }
            }
        }

        fun dismiss() {
            val current = _state.value.prompt ?: return
            _state.update { it.copy(prompt = null) }
            viewModelScope.launchDefault {
                client.dismissPrompt(current.id)
            }
        }

        fun submit(
            companions: List<String>,
            location: String,
            rating: Double?,
        ) {
            val current = _state.value.prompt ?: return
            _state.update { it.copy(prompt = null) }
            viewModelScope.launchDefault {
                try {
                    client.createSession(
                        NpCreateSessionRequest(
                            tmdbId = current.tmdbId,
                            mediaType = current.mediaType,
                            seasonNumber = current.seasonNumber,
                            episodeNumber = current.episodeNumber,
                            jellyfinItemId = current.jellyfinItemId,
                            location = location,
                            companionUserIds = companions,
                            rating = rating,
                            dismissPromptId = current.id,
                            fallbackTitle = current.title,
                            fallbackPosterPath = current.posterUrl,
                        ),
                    )
                    val msg =
                        if (companions.isNotEmpty()) {
                            "Sessão registrada para ${companions.size + 1} pessoas! Amigos notificados."
                        } else {
                            "Salvo no seu Diário NitroPlay!"
                        }
                    showToast(context, msg)
                } catch (ex: Exception) {
                    Timber.e(ex, "Failed to submit post-playback watch session")
                    showToast(context, "Erro ao salvar no Diário NitroPlay")
                }
            }
        }
    }

@Composable
fun NitroPlayPostPlaybackHost(
    destination: Destination,
    viewModel: NitroPlayPostPlaybackViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val isPlayback = destination is Destination.Playback || destination is Destination.PlaybackList

    LaunchedEffect(destination) {
        if (!isPlayback) {
            viewModel.checkPendingPrompts()
        }
    }

    state.prompt?.let { prompt ->
        NitroPlayWatchSessionDialog(
            title = prompt.title,
            subtitle = "Acabou de assistir! Marque quem estava com você e dê sua nota:",
            friends = state.friends,
            onDismiss = viewModel::dismiss,
            onConfirm = viewModel::submit,
        )
    }
}
