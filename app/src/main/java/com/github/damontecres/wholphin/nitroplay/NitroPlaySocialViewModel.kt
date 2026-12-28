package com.github.damontecres.wholphin.nitroplay

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.damontecres.wholphin.services.NavigationManager
import com.github.damontecres.wholphin.ui.launchDefault
import com.github.damontecres.wholphin.ui.nav.Destination
import com.github.damontecres.wholphin.ui.showToast
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

data class NitroPlayHubUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val discover: NpDiscoverHome = NpDiscoverHome(),
    val searchResults: List<NpMediaSummary>? = null,
    val searching: Boolean = false,
    val requests: List<NpMediaRequest> = emptyList(),
    val feed: List<NpActivityFeedItem> = emptyList(),
    val diary: List<NpWatchSession> = emptyList(),
    val notifications: NpNotificationListResponse = NpNotificationListResponse(),
)

@HiltViewModel
class NitroPlaySocialViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        val client: NitroPlaySocialClient,
        val sessionManager: NitroPlaySessionManager,
        val navigationManager: NavigationManager,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(NitroPlayHubUiState())
        val uiState: StateFlow<NitroPlayHubUiState> = _uiState

        init {
            refreshAll()
        }

        fun refreshAll() {
            viewModelScope.launchDefault {
                _uiState.update { it.copy(loading = true, error = null) }
                try {
                    val discover = client.getDiscover()
                    val requests = client.listRequests("all")
                    val feed = client.getFeed()
                    val diary = client.getDiary()
                    val notifications = client.getNotifications()
                    _uiState.update {
                        it.copy(
                            loading = false,
                            discover = discover,
                            requests = requests,
                            feed = feed,
                            diary = diary,
                            notifications = notifications,
                        )
                    }
                } catch (ex: Exception) {
                    Timber.e(ex, "Error loading NitroPlay Discover & Social")
                    _uiState.update {
                        it.copy(
                            loading = false,
                            error = ex.localizedMessage ?: "Erro ao conectar com o servidor",
                        )
                    }
                }
            }
        }

        fun runSearch(query: String) {
            val q = query.trim()
            if (q.isBlank()) {
                _uiState.update { it.copy(searchResults = null, searching = false) }
                return
            }
            viewModelScope.launchDefault {
                _uiState.update { it.copy(searching = true) }
                try {
                    val res = client.search(q)
                    _uiState.update { it.copy(searchResults = res, searching = false) }
                } catch (ex: Exception) {
                    Timber.w(ex, "Search failed")
                    showToast(context, "Erro na busca")
                    _uiState.update { it.copy(searching = false) }
                }
            }
        }

        fun openLibraryItem(
            jellyfinItemId: String,
            mediaType: String,
        ) {
            try {
                val uuid = UUID.fromString(formatUuid(jellyfinItemId))
                val kind = if (mediaType == "tv") BaseItemKind.SERIES else BaseItemKind.MOVIE
                navigationManager.navigateTo(Destination.MediaItem(uuid, kind))
            } catch (ex: Exception) {
                Timber.w(ex, "Invalid Jellyfin item id %s", jellyfinItemId)
            }
        }

        fun openMediaDetail(media: NpMediaSummary) {
            navigationManager.navigateTo(
                Destination.NitroPlayMediaDetail(
                    mediaType = media.mediaType,
                    tmdbId = media.tmdbId,
                ),
            )
        }

        fun requestOrVote(media: NpMediaSummary) {
            viewModelScope.launchDefault {
                try {
                    if (media.activeRequest != null) {
                        val updated = client.toggleRequestVote(media.activeRequest.id)
                        showToast(
                            context,
                            if (updated.hasMyVote) "Voto registrado em ${media.title}" else "Voto removido de ${media.title}",
                        )
                    } else {
                        client.createOrVoteRequest(media.tmdbId, media.mediaType)
                        showToast(context, "Pedido enviado: ${media.title}")
                    }
                    refreshAll()
                } catch (ex: Exception) {
                    Timber.w(ex, "Failed to request media")
                    showToast(context, "Erro ao enviar pedido")
                }
            }
        }

        fun toggleRequestVote(request: NpMediaRequest) {
            viewModelScope.launchDefault {
                try {
                    val updated = client.toggleRequestVote(request.id)
                    showToast(
                        context,
                        if (updated.hasMyVote) "Voto registrado" else "Voto removido",
                    )
                    refreshAll()
                } catch (ex: Exception) {
                    showToast(context, "Erro ao votar")
                }
            }
        }

        fun toggleWatchlist(media: NpMediaSummary) {
            viewModelScope.launchDefault {
                try {
                    val added = client.toggleWatchlist(media.mediaType, media.tmdbId)
                    showToast(
                        context,
                        if (added) "Adicionado em Quero Ver" else "Removido de Quero Ver",
                    )
                } catch (ex: Exception) {
                    showToast(context, "Erro ao atualizar Quero Ver")
                }
            }
        }

        fun rateMedia(
            media: NpMediaSummary,
            rating: Double?,
        ) {
            if (rating == null) return
            viewModelScope.launchDefault {
                try {
                    val activeRoom = sessionManager.state.value.watchRoom
                    client.createSession(
                        NpCreateSessionRequest(
                            tmdbId = media.tmdbId,
                            mediaType = media.mediaType,
                            jellyfinItemId = media.jellyfinItemId,
                            location = activeRoom?.locationLabel,
                            companionUserIds = activeRoom?.companionUserIds.orEmpty(),
                            rating = rating,
                            liked = rating >= 4.5,
                            fallbackTitle = media.title,
                            fallbackPosterPath = media.posterUrl,
                            fallbackReleaseYear = media.releaseYear,
                        ),
                    )
                    showToast(context, "Avaliação salva no diário")
                    refreshAll()
                } catch (ex: Exception) {
                    Timber.e(ex, "Error saving watch rating")
                    showToast(context, "Erro ao salvar avaliação")
                }
            }
        }

        fun rateExistingSession(
            sessionId: String,
            rating: Double?,
            onDone: () -> Unit = {},
        ) {
            viewModelScope.launchDefault {
                try {
                    client.rateSession(sessionId, NpRateSessionRequest(rating = rating, liked = (rating ?: 0.0) >= 4.5))
                    showToast(context, "Avaliação salva")
                    refreshAll()
                    onDone()
                } catch (ex: Exception) {
                    showToast(context, "Erro ao salvar avaliação")
                }
            }
        }

        fun markNotificationsRead() {
            viewModelScope.launchDefault {
                client.markAllNotificationsRead()
                refreshAll()
            }
        }

        companion object {
            fun formatUuid(raw: String): String {
                val clean = raw.replace("-", "")
                if (clean.length != 32) return raw
                return "${clean.substring(0, 8)}-${clean.substring(8, 12)}-${clean.substring(12, 16)}-${clean.substring(16, 20)}-${clean.substring(20)}"
            }
        }
    }
