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
    val searchQuery: String = "",
    val searchResults: List<NpMediaSummary>? = null,
    val searching: Boolean = false,
    val requests: List<NpMediaRequest> = emptyList(),
    val feed: List<NpActivityFeedItem> = emptyList(),
    val diary: List<NpWatchSession> = emptyList(),
    val notifications: NpNotificationListResponse = NpNotificationListResponse(),
    val friends: List<NpUserSummary> = emptyList(),
    val watchRoom: NpActiveWatchRoom? = null,
)

@HiltViewModel
class NitroPlaySocialViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        val client: NitroPlaySocialClient,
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
                    val watchRoom = try { client.getWatchRoom() } catch (_: Exception) { null }
                    val currentId = client.currentUserId()?.replace("-", "")?.lowercase()
                    val friends =
                        client.getUsers().filter {
                            it.id.replace("-", "").lowercase() != currentId
                        }
                    _uiState.update {
                        it.copy(
                            loading = false,
                            discover = discover,
                            requests = requests,
                            feed = feed,
                            diary = diary,
                            notifications = notifications,
                            friends = friends,
                            watchRoom = watchRoom,
                        )
                    }
                } catch (ex: Exception) {
                    Timber.e(ex, "Error loading NitroPlay Social Hub")
                    _uiState.update {
                        it.copy(
                            loading = false,
                            error = ex.localizedMessage ?: "Erro ao conectar com NitroPlay Social",
                        )
                    }
                }
            }
        }

        fun updateSearchQuery(query: String) {
            _uiState.update { it.copy(searchQuery = query) }
            if (query.isBlank()) {
                _uiState.update { it.copy(searchResults = null, searching = false) }
            }
        }

        fun runSearch() {
            val q = _uiState.value.searchQuery.trim()
            if (q.isBlank()) {
                _uiState.update { it.copy(searchResults = null) }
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

        fun requestOrVote(media: NpMediaSummary) {
            viewModelScope.launchDefault {
                try {
                    if (media.activeRequest != null) {
                        val updated = client.toggleRequestVote(media.activeRequest.id)
                        showToast(
                            context,
                            if (updated.hasMyVote) "+1 voto em ${media.title}!" else "Voto removido de ${media.title}",
                        )
                    } else {
                        client.createOrVoteRequest(media.tmdbId, media.mediaType)
                        showToast(context, "Pedido enviado: ${media.title}!")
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
                        if (updated.hasMyVote) "+1 voto registrado!" else "Voto removido",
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
                        if (added) "Salvo em Quero Ver!" else "Removido de Quero Ver",
                    )
                } catch (ex: Exception) {
                    showToast(context, "Erro ao atualizar Quero Ver")
                }
            }
        }

        fun saveWatchSession(
            tmdbId: Int,
            mediaType: String,
            title: String,
            posterUrl: String?,
            releaseYear: Int?,
            jellyfinItemId: String?,
            companionIds: List<String>,
            location: String?,
            rating: Double?,
            dismissPromptId: String? = null,
            onDone: () -> Unit = {},
        ) {
            viewModelScope.launchDefault {
                try {
                    client.createSession(
                        NpCreateSessionRequest(
                            tmdbId = tmdbId,
                            mediaType = mediaType,
                            jellyfinItemId = jellyfinItemId,
                            location = location,
                            companionUserIds = companionIds,
                            rating = rating,
                            dismissPromptId = dismissPromptId,
                            fallbackTitle = title,
                            fallbackPosterPath = posterUrl,
                            fallbackReleaseYear = releaseYear,
                        ),
                    )
                    val msg =
                        if (companionIds.isNotEmpty()) {
                            "Registrado para ${companionIds.size + 1} pessoas! Amigos notificados."
                        } else {
                            "Salvo no seu Diário NitroPlay!"
                        }
                    showToast(context, msg)
                    refreshAll()
                    onDone()
                } catch (ex: Exception) {
                    Timber.e(ex, "Error saving watch session")
                    showToast(context, "Erro ao registrar sessão")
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
                    client.rateSession(sessionId, NpRateSessionRequest(rating = rating))
                    showToast(context, "Avaliação salva!")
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

        fun updateWatchRoom(
            companionIds: List<String>,
            customLocation: String?,
            onDone: () -> Unit = {},
        ) {
            viewModelScope.launchDefault {
                try {
                    val updated = client.setWatchRoom(companionIds, customLocation)
                    _uiState.update { it.copy(watchRoom = updated) }
                    showToast(
                        context,
                        if (updated.isActive) {
                            "Sessão Coletiva ativa com ${updated.companions.joinToString(", ") { it.name }}!"
                        } else {
                            "Sessão Coletiva encerrada (assistindo sozinho)."
                        },
                    )
                    onDone()
                } catch (ex: Exception) {
                    showToast(context, "Erro ao atualizar Sessão Coletiva")
                }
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
