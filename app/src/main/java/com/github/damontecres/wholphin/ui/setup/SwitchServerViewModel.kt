package com.github.damontecres.wholphin.ui.setup

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.damontecres.wholphin.NitroPlayConfig
import com.github.damontecres.wholphin.data.JellyfinServerDao
import com.github.damontecres.wholphin.data.ServerRepository
import com.github.damontecres.wholphin.data.model.JellyfinServer
import com.github.damontecres.wholphin.services.SetupDestination
import com.github.damontecres.wholphin.services.SetupNavigationManager
import com.github.damontecres.wholphin.ui.launchIO
import com.github.damontecres.wholphin.util.LoadingState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.HttpClientOptions
import org.jellyfin.sdk.api.client.extensions.systemApi
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * Connects directly to the static NitroPlay server without allowing server switching.
 */
@HiltViewModel
class SwitchServerViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        val jellyfin: Jellyfin,
        val serverRepository: ServerRepository,
        val serverDao: JellyfinServerDao,
        val navigationManager: SetupNavigationManager,
    ) : ViewModel() {
        private val _state = MutableStateFlow(SwitchServerState())
        val state: StateFlow<SwitchServerState> = _state

        fun init() {
            connectStaticServer()
        }

        fun connectStaticServer() {
            _state.update { it.copy(loading = LoadingState.Loading) }
            viewModelScope.launchIO {
                try {
                    val serverUrl = NitroPlayConfig.STATIC_SERVER_URL
                    val systemInfo =
                        jellyfin
                            .createApi(
                                baseUrl = serverUrl,
                                httpClientOptions =
                                    HttpClientOptions(
                                        requestTimeout = 8.seconds,
                                        connectTimeout = 8.seconds,
                                        socketTimeout = 8.seconds,
                                    ),
                            ).systemApi
                            .getPublicSystemInfo()
                            .content
                    val id = systemInfo.id?.toUUIDOrNull()
                    if (id != null && systemInfo.startupWizardCompleted == true) {
                        val server =
                            JellyfinServer(
                                id = id,
                                name = systemInfo.serverName?.ifBlank { null } ?: NitroPlayConfig.APP_NAME,
                                url = serverUrl,
                                version = systemInfo.version,
                            )
                        serverRepository.addAndChangeServer(server)
                        _state.update { it.copy(loading = LoadingState.Success) }
                        navigationManager.navigateTo(SetupDestination.UserList(server))
                    } else {
                        val msg = "Server returned invalid response"
                        Timber.w("Invalid public system info from %s: %s", serverUrl, systemInfo)
                        _state.update { it.copy(loading = LoadingState.Error(msg)) }
                    }
                } catch (ex: Exception) {
                    Timber.w(ex, "Error connecting to static NitroPlay server")
                    _state.update { it.copy(loading = LoadingState.Error(exception = ex)) }
                }
            }
        }
    }

data class SwitchServerState(
    val loading: LoadingState = LoadingState.Pending,
)

enum class ServerVersionSupported {
    SUPPORTED,
    NOT_SUPPORTED,
    UNKNOWN,
    NOT_SUPPORTED_IN_FUTURE,
}
