package com.github.damontecres.wholphin.nitroplay

import android.content.Context
import com.github.damontecres.wholphin.data.ServerRepository
import com.github.damontecres.wholphin.services.hilt.IoCoroutineScope
import com.github.damontecres.wholphin.ui.showToast
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

data class NitroPlayWatchRoomUiState(
    val watchRoom: NpActiveWatchRoom? = null,
    val friends: List<NpUserSummary> = emptyList(),
    val showWatchRoomDialog: Boolean = false,
    val openedAutomatically: Boolean = false,
    val pendingRatingPrompt: NpPendingWatchPrompt? = null,
    val askOnSessionStart: Boolean = true,
) {
    val activeCompanionsSummary: String?
        get() {
            val room = watchRoom ?: return null
            if (!room.isActive || room.companions.isEmpty()) return null
            return room.companions.joinToString(", ") { it.name }
        }
}

/**
 * Process-wide singleton that persists Collective Watch Session state across all
 * screen transitions and ViewModel lifecycles so startup prompts never re-open mid-session.
 */
@Singleton
class NitroPlaySessionManager
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        @param:IoCoroutineScope private val ioScope: CoroutineScope,
        private val client: NitroPlaySocialClient,
        private val serverRepository: ServerRepository,
    ) {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Tracks which user IDs have already seen/handled the startup prompt in this app session.
        private val promptedUsersInSession = mutableSetOf<String>()
        private val dismissedPromptIds = mutableSetOf<String>()
        private var wasInPlayback = false

        private val _state =
            MutableStateFlow(
                NitroPlayWatchRoomUiState(
                    askOnSessionStart = prefs.getBoolean(KEY_ASK_ON_START, true),
                ),
            )
        val state: StateFlow<NitroPlayWatchRoomUiState> = _state.asStateFlow()

        init {
            ioScope.launch {
                serverRepository.currentUserFlow.collectLatest { user ->
                    if (user == null) {
                        _state.update {
                            it.copy(
                                watchRoom = null,
                                friends = emptyList(),
                                showWatchRoomDialog = false,
                                pendingRatingPrompt = null,
                            )
                        }
                    } else {
                        handleUserSessionReady(user.id.toString())
                    }
                }
            }
        }

        fun setAskOnSessionStart(enabled: Boolean) {
            prefs.edit().putBoolean(KEY_ASK_ON_START, enabled).apply()
            _state.update { it.copy(askOnSessionStart = enabled) }
        }

        private suspend fun handleUserSessionReady(userId: String) {
            val userKey = userId.replace("-", "").lowercase()
            val alreadyPrompted = userKey in promptedUsersInSession

            try {
                val room = client.getWatchRoom()
                val friends =
                    client.getUsers().filter {
                        it.id.replace("-", "").lowercase() != userKey
                    }
                val shouldAutoPrompt =
                    !alreadyPrompted &&
                        _state.value.askOnSessionStart &&
                        friends.isNotEmpty()
                if (!alreadyPrompted) {
                    promptedUsersInSession.add(userKey)
                }
                _state.update { current ->
                    val showNow = current.showWatchRoomDialog || shouldAutoPrompt
                    current.copy(
                        watchRoom = room,
                        friends = friends,
                        showWatchRoomDialog = showNow,
                        openedAutomatically = if (current.showWatchRoomDialog) current.openedAutomatically else shouldAutoPrompt,
                    )
                }
            } catch (ex: Exception) {
                Timber.d(ex, "Could not sync WatchRoom on user session start")
            }
        }

        fun openWatchRoomManually() {
            val userId = client.currentUserId() ?: return
            val userKey = userId.replace("-", "").lowercase()
            promptedUsersInSession.add(userKey)

            ioScope.launch {
                try {
                    val room = client.getWatchRoom()
                    val friends =
                        client.getUsers().filter {
                            it.id.replace("-", "").lowercase() != userKey
                        }
                    _state.update {
                        it.copy(
                            watchRoom = room,
                            friends = friends,
                            showWatchRoomDialog = true,
                            openedAutomatically = false,
                        )
                    }
                } catch (ex: Exception) {
                    Timber.w(ex, "Could not load friends for WatchRoom")
                    showToast(context, "Não foi possível carregar os usuários")
                }
            }
        }

        fun dismissWatchRoomDialog(disableFuturePrompts: Boolean = false) {
            client.currentUserId()?.replace("-", "")?.lowercase()?.let {
                promptedUsersInSession.add(it)
            }
            if (disableFuturePrompts) {
                setAskOnSessionStart(false)
            }
            _state.update {
                it.copy(
                    showWatchRoomDialog = false,
                    openedAutomatically = false,
                )
            }
        }

        fun saveWatchRoom(
            companionIds: List<String>,
            disableFuturePrompts: Boolean = false,
        ) {
            client.currentUserId()?.replace("-", "")?.lowercase()?.let {
                promptedUsersInSession.add(it)
            }
            if (disableFuturePrompts) {
                setAskOnSessionStart(false)
            }
            _state.update {
                it.copy(
                    showWatchRoomDialog = false,
                    openedAutomatically = false,
                )
            }
            ioScope.launch {
                try {
                    // Location is resolved automatically by the server from DeviceId/DeviceName
                    val updated = client.setWatchRoom(companionIds, customLocationName = null)
                    _state.update { it.copy(watchRoom = updated) }
                    val msg =
                        if (updated.isActive && updated.companions.isNotEmpty()) {
                            "Assistindo com ${updated.companions.joinToString(", ") { it.name }}"
                        } else {
                            "Assistindo sozinho"
                        }
                    showToast(context, msg)
                } catch (ex: Exception) {
                    Timber.w(ex, "Could not save WatchRoom")
                }
            }
        }

        fun onDestinationChanged(isPlayback: Boolean) {
            val justFinishedPlayback = wasInPlayback && !isPlayback
            wasInPlayback = isPlayback

            if (justFinishedPlayback) {
                ioScope.launch {
                    val prompts = client.getPendingPrompts()
                    val next = prompts.firstOrNull { it.id !in dismissedPromptIds }
                    if (next != null) {
                        _state.update { it.copy(pendingRatingPrompt = next) }
                    }
                }
            }
        }

        fun dismissRatingPrompt() {
            val current = _state.value.pendingRatingPrompt ?: return
            dismissedPromptIds.add(current.id)
            _state.update { it.copy(pendingRatingPrompt = null) }
            ioScope.launch {
                client.dismissPrompt(current.id)
            }
        }

        fun submitQuickRating(rating: Double?) {
            val current = _state.value.pendingRatingPrompt ?: return
            dismissedPromptIds.add(current.id)
            _state.update { it.copy(pendingRatingPrompt = null) }
            if (rating == null) {
                ioScope.launch { client.dismissPrompt(current.id) }
                return
            }
            ioScope.launch {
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
                                rating = rating,
                                dismissPromptId = current.id,
                                fallbackTitle = current.title,
                                fallbackPosterPath = current.posterUrl,
                            ),
                        )
                    }
                    showToast(context, "Avaliação salva (${rating.toString().removeSuffix(".0")}/5)")
                } catch (ex: Exception) {
                    Timber.e(ex, "Failed to submit quick rating")
                    showToast(context, "Erro ao salvar avaliação")
                }
            }
        }

        companion object {
            private const val PREFS_NAME = "nitroplay_social_prefs"
            private const val KEY_ASK_ON_START = "ask_watch_room_on_start"
        }
    }
