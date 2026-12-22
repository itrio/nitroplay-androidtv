package com.github.damontecres.wholphin.nitroplay

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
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
    val watchRoom: NpActiveWatchRoom? = null,
    val showWatchRoomPrompt: Boolean = false,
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

        private var promptedForUserId: String? = null

        fun checkSessionStartupPrompt() {
            val uid = client.currentUserId() ?: return
            if (promptedForUserId == uid) return
            promptedForUserId = uid

            viewModelScope.launchDefault {
                try {
                    val room = client.getWatchRoom()
                    val currentNorm = uid.replace("-", "").lowercase()
                    val friends =
                        client.getUsers().filter {
                            it.id.replace("-", "").lowercase() != currentNorm
                        }
                    _state.update {
                        it.copy(
                            watchRoom = room,
                            friends = friends,
                            showWatchRoomPrompt = friends.isNotEmpty(),
                        )
                    }
                } catch (ex: Exception) {
                    Timber.d(ex, "Could not load WatchRoom on startup")
                }
            }
        }

        fun refreshWatchRoom() {
            viewModelScope.launchDefault {
                try {
                    val room = client.getWatchRoom()
                    _state.update { it.copy(watchRoom = room) }
                } catch (ex: Exception) {
                    Timber.d(ex, "Could not refresh WatchRoom")
                }
            }
        }

        fun updateWatchRoom(
            companionIds: List<String>,
            customLocation: String?,
        ) {
            _state.update { it.copy(showWatchRoomPrompt = false) }
            viewModelScope.launchDefault {
                try {
                    val updated = client.setWatchRoom(companionIds, customLocation)
                    _state.update { it.copy(watchRoom = updated) }
                    val msg =
                        if (updated.isActive) {
                            "Sessão Coletiva ativa (${updated.companions.joinToString(", ") { it.name }}) · ${updated.locationLabel}"
                        } else {
                            "Assistindo sozinho · ${updated.locationLabel}"
                        }
                    showToast(context, msg)
                } catch (ex: Exception) {
                    Timber.w(ex, "Could not update WatchRoom")
                }
            }
        }

        fun dismissWatchRoomPrompt() {
            _state.update { it.copy(showWatchRoomPrompt = false) }
        }

        fun checkPendingPrompts() {
            viewModelScope.launchDefault {
                val prompts = client.getPendingPrompts()
                val first = prompts.firstOrNull()
                if (first != null && first.id != _state.value.prompt?.id) {
                    _state.update { it.copy(prompt = first) }
                }
            }
        }

        fun dismissRatingPrompt() {
            val current = _state.value.prompt ?: return
            _state.update { it.copy(prompt = null) }
            viewModelScope.launchDefault {
                client.dismissPrompt(current.id)
            }
        }

        fun submitQuickRating(rating: Double?) {
            val current = _state.value.prompt ?: return
            _state.update { it.copy(prompt = null) }
            if (rating == null) {
                viewModelScope.launchDefault { client.dismissPrompt(current.id) }
                return
            }
            viewModelScope.launchDefault {
                try {
                    if (!current.sessionId.isNullOrBlank()) {
                        client.rateSession(
                            current.sessionId,
                            NpRateSessionRequest(rating = rating, liked = rating >= 4.5),
                        )
                    } else {
                        client.createSession(
                            NpCreateSessionRequest(
                                tmdbId = current.tmdbId,
                                mediaType = current.mediaType,
                                seasonNumber = current.seasonNumber,
                                episodeNumber = current.episodeNumber,
                                jellyfinItemId = current.jellyfinItemId,
                                location = current.location,
                                rating = rating,
                                dismissPromptId = current.id,
                                fallbackTitle = current.title,
                                fallbackPosterPath = current.posterUrl,
                            ),
                        )
                    }
                    showToast(context, "Nota $rating★ salva!")
                } catch (ex: Exception) {
                    Timber.e(ex, "Failed to save quick rating")
                    showToast(context, "Erro ao salvar nota")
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

    LaunchedEffect(Unit) {
        viewModel.checkSessionStartupPrompt()
    }

    LaunchedEffect(destination) {
        if (!isPlayback) {
            viewModel.checkPendingPrompts()
            viewModel.refreshWatchRoom()
        }
    }

    // Subtle live corner badge when Collective Watch Session is active
    val activeRoom = state.watchRoom
    if (!isPlayback && activeRoom != null && activeRoom.isActive && activeRoom.companions.isNotEmpty()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 14.dp, end = 92.dp)
                        .background(Color(0xE6FF9B26), RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "👥 +${activeRoom.companions.size} · ${activeRoom.locationLabel}",
                    color = Color(0xFF0B1B36),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }

    // Automatic startup prompt: "Quem está assistindo agora?" (pulável com 1 clique ou Back)
    if (state.showWatchRoomPrompt && !isPlayback) {
        NitroPlayWatchRoomDialog(
            room = state.watchRoom,
            friends = state.friends,
            onSkipSolo = { loc -> viewModel.updateWatchRoom(emptyList(), loc) },
            onConfirmGroup = { ids, loc -> viewModel.updateWatchRoom(ids, loc) },
            onDismiss = viewModel::dismissWatchRoomPrompt,
        )
    } else {
        // Lightweight 1-click post-playback star rating (watch was ALREADY auto-recorded!)
        state.prompt?.let { prompt ->
            val details =
                buildString {
                    append("✅ Salvo automaticamente no diário")
                    prompt.location?.takeIf { it.isNotBlank() }?.let { append(" · 📍 $it") }
                    prompt.companionsSummary?.takeIf { it.isNotBlank() }?.let { append(" · 👥 Com $it") }
                }
            NitroPlayWatchSessionDialog(
                title = prompt.title,
                subtitle = "$details\nEscolha sua nota (ou aperte Voltar para pular):",
                friends = emptyList(),
                rateOnlyMode = true,
                onDismiss = viewModel::dismissRatingPrompt,
                onConfirm = { _, _, rating -> viewModel.submitQuickRating(rating) },
            )
        }
    }
}
