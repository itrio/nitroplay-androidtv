package com.github.damontecres.wholphin.nitroplay

import android.content.Context
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.github.damontecres.wholphin.R
import com.github.damontecres.wholphin.data.model.DiscoverItem
import com.github.damontecres.wholphin.data.model.RemoteTrailer
import com.github.damontecres.wholphin.data.model.SeerrAvailability
import com.github.damontecres.wholphin.data.model.SeerrItemType
import com.github.damontecres.wholphin.data.model.Trailer
import com.github.damontecres.wholphin.preferences.UserPreferences
import com.github.damontecres.wholphin.services.BackdropService
import com.github.damontecres.wholphin.services.NavigationManager
import com.github.damontecres.wholphin.services.TrailerService
import com.github.damontecres.wholphin.ui.Cards
import com.github.damontecres.wholphin.ui.cards.DiscoverItemCard
import com.github.damontecres.wholphin.ui.cards.DiscoverPersonRow
import com.github.damontecres.wholphin.ui.cards.ItemCardImageType
import com.github.damontecres.wholphin.ui.cards.ItemRow
import com.github.damontecres.wholphin.ui.cards.SeasonCard
import com.github.damontecres.wholphin.ui.components.Button
import com.github.damontecres.wholphin.ui.components.GenreText
import com.github.damontecres.wholphin.ui.components.HeaderUtils
import com.github.damontecres.wholphin.ui.components.LoadingPage
import com.github.damontecres.wholphin.ui.components.OverviewText
import com.github.damontecres.wholphin.ui.components.QuickDetailsText
import com.github.damontecres.wholphin.ui.components.TitleOrLogo
import com.github.damontecres.wholphin.ui.components.TrailerButton
import com.github.damontecres.wholphin.ui.data.ItemDetailsDialog
import com.github.damontecres.wholphin.ui.data.ItemDetailsDialogInfo
import com.github.damontecres.wholphin.ui.launchDefault
import com.github.damontecres.wholphin.ui.launchIO
import com.github.damontecres.wholphin.ui.letNotEmpty
import com.github.damontecres.wholphin.ui.listToDotString
import com.github.damontecres.wholphin.ui.nav.Destination
import com.github.damontecres.wholphin.ui.showToast
import com.github.damontecres.wholphin.ui.tryRequestFocus
import com.github.damontecres.wholphin.util.ExceptionHandler
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

data class NitroPlayMediaDetailUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val detail: NpCatalogDetail? = null,
    val actionBusy: Boolean = false,
)

@HiltViewModel(assistedFactory = NitroPlayMediaDetailViewModel.Factory::class)
class NitroPlayMediaDetailViewModel
    @AssistedInject
    constructor(
        @param:ApplicationContext private val context: Context,
        val client: NitroPlaySocialClient,
        private val sessionManager: NitroPlaySessionManager,
        private val navigationManager: NavigationManager,
        private val backdropService: BackdropService,
        @Assisted val destination: Destination.NitroPlayMediaDetail,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(destination: Destination.NitroPlayMediaDetail): NitroPlayMediaDetailViewModel
        }

        private val _state = MutableStateFlow(NitroPlayMediaDetailUiState())
        val state: StateFlow<NitroPlayMediaDetailUiState> = _state

        init {
            refresh()
        }

        fun refresh() {
            viewModelScope.launchIO {
                _state.update { it.copy(loading = it.detail == null, error = null) }
                try {
                    val detail = client.getCatalogDetail(destination.mediaType, destination.tmdbId)
                    _state.update { it.copy(loading = false, detail = detail, error = null) }
                    val backdrop = client.resolveImageUrl(detail.media.backdropUrl ?: detail.media.posterUrl)
                    backdropService.submit("np_${destination.mediaType}_${destination.tmdbId}", backdrop)
                } catch (ex: Exception) {
                    Timber.e(ex, "Error loading NitroPlay catalog detail %s/%d", destination.mediaType, destination.tmdbId)
                    _state.update {
                        it.copy(
                            loading = false,
                            error = ex.localizedMessage ?: "Erro ao carregar detalhes da obra",
                        )
                    }
                }
            }
        }

        fun navigateTo(dest: Destination) {
            navigationManager.navigateTo(dest)
        }

        fun openLibraryItem(
            jellyfinItemId: String,
            mediaType: String,
        ) {
            try {
                val uuid = UUID.fromString(NitroPlaySocialViewModel.formatUuid(jellyfinItemId))
                val kind = if (mediaType == "tv") BaseItemKind.SERIES else BaseItemKind.MOVIE
                navigationManager.navigateTo(Destination.MediaItem(uuid, kind))
            } catch (ex: Exception) {
                Timber.w(ex, "Invalid Jellyfin item id %s", jellyfinItemId)
            }
        }

        fun requestOrVote() {
            val detail = _state.value.detail ?: return
            if (_state.value.actionBusy) return
            viewModelScope.launchDefault {
                _state.update { it.copy(actionBusy = true) }
                try {
                    val active = detail.media.activeRequest
                    if (active != null) {
                        val updated = client.toggleRequestVote(active.id)
                        showToast(
                            context,
                            if (updated.hasMyVote) "Voto +1 registrado" else "Voto removido",
                        )
                    } else {
                        client.createOrVoteRequest(detail.media.tmdbId, detail.media.mediaType)
                        showToast(context, "Pedido enviado na NitroPlay")
                    }
                    refresh()
                } catch (ex: Exception) {
                    Timber.w(ex, "Failed to request/vote")
                    showToast(context, "Erro ao processar pedido")
                } finally {
                    _state.update { it.copy(actionBusy = false) }
                }
            }
        }

        fun toggleWatchlist() {
            val detail = _state.value.detail ?: return
            viewModelScope.launchDefault {
                try {
                    val added = client.toggleWatchlist(detail.media.mediaType, detail.media.tmdbId)
                    _state.update { current ->
                        current.copy(detail = current.detail?.copy(inMyWatchlist = added))
                    }
                    showToast(
                        context,
                        if (added) "Adicionado em Quero Ver" else "Removido de Quero Ver",
                    )
                } catch (ex: Exception) {
                    Timber.w(ex, "Failed to toggle watchlist")
                    showToast(context, "Erro ao atualizar Quero Ver")
                }
            }
        }

        fun rateMedia(rating: Double?) {
            val detail = _state.value.detail ?: return
            if (rating == null) return
            viewModelScope.launchDefault {
                try {
                    val activeRoom = sessionManager.state.value.watchRoom
                    client.createSession(
                        NpCreateSessionRequest(
                            tmdbId = detail.media.tmdbId,
                            mediaType = detail.media.mediaType,
                            jellyfinItemId = detail.media.jellyfinItemId,
                            location = activeRoom?.locationLabel,
                            companionUserIds = activeRoom?.companionUserIds.orEmpty(),
                            rating = rating,
                            liked = rating >= 4.5,
                            fallbackTitle = detail.media.title,
                            fallbackPosterPath = detail.media.posterUrl,
                            fallbackReleaseYear = detail.media.releaseYear,
                        ),
                    )
                    showToast(context, "Avaliação salva no diário")
                    refresh()
                } catch (ex: Exception) {
                    Timber.e(ex, "Error rating media")
                    showToast(context, "Erro ao salvar avaliação")
                }
            }
        }
    }

private val STATUS_LABELS =
    mapOf(
        "Released" to "Lançado",
        "Returning Series" to "Em exibição",
        "Ended" to "Finalizada",
        "Canceled" to "Cancelada",
        "In Production" to "Em produção",
        "Post Production" to "Pós-produção",
        "Planned" to "Planejado",
        "Upcoming" to "Em breve",
    )

private val LANG_LABELS =
    mapOf(
        "en" to "Inglês",
        "pt" to "Português",
        "es" to "Espanhol",
        "fr" to "Francês",
        "de" to "Alemão",
        "it" to "Italiano",
        "ja" to "Japonês",
        "ko" to "Coreano",
        "zh" to "Chinês",
        "hi" to "Hindi",
        "ru" to "Russo",
    )

private fun formatRuntimeBr(minutes: Int?): String? {
    if (minutes == null || minutes <= 0) return null
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "${m}min"
        m == 0 -> "${h}h"
        else -> "${h}h ${m}min"
    }
}

private fun formatDateBr(isoDate: String?): String? {
    if (isoDate.isNullOrBlank()) return null
    val parts = isoDate.split("-")
    return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else isoDate
}

private fun formatUsd(amount: Long?): String? {
    if (amount == null || amount <= 0L) return null
    return try {
        val fmt = NumberFormat.getCurrencyInstance(Locale.US)
        fmt.maximumFractionDigits = 0
        fmt.format(amount)
    } catch (_: Exception) {
        "US$ $amount"
    }
}

private fun buildFullFactsText(detail: NpCatalogDetail): String =
    buildString {
        detail.media.overview?.takeIf { it.isNotBlank() }?.let {
            append(it)
            append("\n\n")
        }
        detail.media.originalTitle?.takeIf { it.isNotBlank() && it != detail.media.title }?.let {
            append("Título original: $it\n")
        }
        detail.status?.let {
            append("Status: ${STATUS_LABELS[it] ?: it}\n")
        }
        detail.releaseDate?.let {
            val label = if (detail.media.mediaType == "tv") "Estreia" else "Lançamento"
            append("$label: ${formatDateBr(it)}\n")
        }
        detail.certification?.takeIf { it.isNotBlank() }?.let {
            append("Classificação: $it\n")
        }
        detail.originalLanguage?.takeIf { it.isNotBlank() }?.let {
            val lang = LANG_LABELS[it.lowercase(Locale.ROOT)] ?: it.uppercase(Locale.ROOT)
            append("Idioma original: $lang\n")
        }
        if (detail.directors.isNotEmpty()) {
            val label = if (detail.media.mediaType == "tv") "Criação" else "Direção"
            append("$label: ${detail.directors.joinToString(", ")}\n")
        }
        if (detail.writers.isNotEmpty()) {
            append("Roteiro: ${detail.writers.joinToString(", ")}\n")
        }
        if (detail.studios.isNotEmpty()) {
            val label = if (detail.media.mediaType == "tv") "Emissoras / Estúdios" else "Estúdios"
            append("$label: ${detail.studios.joinToString(", ")}\n")
        }
        if (detail.countries.isNotEmpty()) {
            append("País: ${detail.countries.joinToString(", ")}\n")
        }
        formatUsd(detail.budget)?.let {
            append("Orçamento: $it\n")
        }
        formatUsd(detail.revenue)?.let {
            append("Bilheteria: $it\n")
        }
        detail.numberOfEpisodes?.takeIf { it > 0 }?.let { eps ->
            append("Episódios: $eps em ${detail.numberOfSeasons ?: 1} temporada(s)\n")
        }
        if (detail.keywords.isNotEmpty()) {
            append("Temas: ${detail.keywords.joinToString(", ")}")
        }
    }.trim()

/**
 * Full-screen native Wholphin TV detail page for NitroPlay Discover titles (Seerr-grade metadata,
 * trailers via TrailerService, cast, seasons, friends ratings, recommendations, and similar titles).
 */
@Composable
fun NitroPlayMediaDetailScreen(
    preferences: UserPreferences,
    destination: Destination.NitroPlayMediaDetail,
    modifier: Modifier = Modifier,
    viewModel: NitroPlayMediaDetailViewModel =
        hiltViewModel<NitroPlayMediaDetailViewModel, NitroPlayMediaDetailViewModel.Factory>(
            key = "np_detail_${destination.mediaType}_${destination.tmdbId}",
            creationCallback = { it.create(destination) },
        ),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var detailsDialog by remember { mutableStateOf<ItemDetailsDialogInfo?>(null) }
    var showRateDialog by remember { mutableStateOf(false) }

    when {
        state.loading && state.detail == null -> {
            LoadingPage(modifier.fillMaxSize())
        }

        state.error != null && state.detail == null -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = state.error ?: "Erro ao carregar",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Button(onClick = viewModel::refresh) {
                        Text("Tentar novamente")
                    }
                }
            }
        }

        state.detail != null -> {
            val detail = state.detail!!
            NitroPlayMediaDetailContent(
                detail = detail,
                resolveUrl = viewModel.client::resolveImageUrl,
                actionBusy = state.actionBusy,
                onPlayLibrary = {
                    detail.media.jellyfinItemId?.let { id ->
                        viewModel.openLibraryItem(id, detail.media.mediaType)
                    }
                },
                onRequestOrVote = viewModel::requestOrVote,
                onToggleWatchlist = viewModel::toggleWatchlist,
                onOpenRate = { showRateDialog = true },
                onOpenDetails = {
                    detailsDialog =
                        ItemDetailsDialogInfo(
                            title = detail.media.title,
                            overview = buildFullFactsText(detail),
                            genres = detail.media.genres,
                            files = emptyList(),
                            studios = detail.studios,
                        )
                },
                onOpenSeason = { season ->
                    val seasonBody =
                        buildString {
                            append("${season.episodeCount} episódio(s)")
                            formatDateBr(season.airDate)?.let { append(" · Estreia: $it") }
                            season.overview?.takeIf { it.isNotBlank() }?.let {
                                append("\n\n")
                                append(it)
                            }
                        }
                    detailsDialog =
                        ItemDetailsDialogInfo(
                            title = "${detail.media.title} — ${season.name}",
                            overview = seasonBody,
                            genres = emptyList(),
                            files = emptyList(),
                        )
                },
                onClickTrailer = { trailer ->
                    TrailerService.onClick(
                        context = context,
                        trailer = trailer,
                        navigateTo = viewModel::navigateTo,
                        trailerApp = preferences.appPreferences.interfacePreferences.trailerApp,
                    )
                },
                onClickRelatedMedia = { related ->
                    viewModel.navigateTo(
                        Destination.NitroPlayMediaDetail(
                            mediaType = related.mediaType,
                            tmdbId = related.tmdbId,
                        ),
                    )
                },
                modifier = modifier,
            )

            if (showRateDialog) {
                NitroPlayWatchSessionDialog(
                    title = detail.media.title,
                    subtitle = "Avaliar no Diário NitroPlay",
                    onDismiss = { showRateDialog = false },
                    onConfirm = { rating ->
                        showRateDialog = false
                        viewModel.rateMedia(rating)
                    },
                )
            }
        }
    }

    detailsDialog?.let { info ->
        ItemDetailsDialog(
            info = info,
            showFilePath = false,
            onDismissRequest = { detailsDialog = null },
        )
    }
}

@Composable
private fun NitroPlayMediaDetailContent(
    detail: NpCatalogDetail,
    resolveUrl: (String?) -> String?,
    actionBusy: Boolean,
    onPlayLibrary: () -> Unit,
    onRequestOrVote: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onOpenRate: () -> Unit,
    onOpenDetails: () -> Unit,
    onOpenSeason: (NpSeasonSummary) -> Unit,
    onClickTrailer: (Trailer) -> Unit,
    onClickRelatedMedia: (NpMediaSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val primaryButtonFocus = remember { FocusRequester() }

    LaunchedEffect(detail.media.tmdbId) {
        primaryButtonFocus.tryRequestFocus()
    }

    val trailers =
        remember(detail.trailers) {
            detail.trailers
                .filter { it.url.isNotBlank() }
                .map { RemoteTrailer(name = it.name.ifBlank { "Trailer" }, url = it.url, subtitle = it.site) }
        }

    val castItems =
        remember(detail.cast) {
            detail.cast.map { member ->
                DiscoverItem(
                    id = member.id,
                    type = SeerrItemType.PERSON,
                    title = member.name,
                    subtitle = member.character,
                    overview = null,
                    availability = SeerrAvailability.UNKNOWN,
                    releaseDate = null,
                    posterUrl = member.profileUrl,
                    backDropUrl = null,
                    logoUrl = null,
                    jellyfinItemId = null,
                )
            }
        }

    val quickDetails =
        remember(detail) {
            val parts =
                buildList {
                    add(if (detail.media.mediaType == "tv") "Série" else "Filme")
                    detail.media.releaseYear?.let { add(it.toString()) }
                    formatRuntimeBr(detail.media.runtimeMinutes)?.let(::add)
                    detail.numberOfSeasons?.takeIf { it > 0 }?.let { n ->
                        add("$n temporada${if (n > 1) "s" else ""}")
                    }
                    detail.certification?.takeIf { it.isNotBlank() }?.let(::add)
                    detail.status?.let { add(STATUS_LABELS[it] ?: it) }
                    when {
                        detail.media.isAvailableInLibrary -> add("Disponível na NitroPlay")
                        detail.media.activeRequest?.status == "approved" -> add("Pedido aprovado")
                        detail.media.activeRequest != null ->
                            add("Pedido pendente (${detail.media.activeRequest.voteCount})")
                    }
                    detail.media.friendsAverageRating?.let {
                        add("Amigos ${String.format(Locale.US, "%.1f", it)}/5")
                    }
                }
            listToDotString(
                parts,
                detail.media.tmdbRating?.toFloat(),
                null,
            )
        }

    val metadataSummaryLine =
        remember(detail) {
            buildList {
                detail.releaseDate?.let {
                    val label = if (detail.media.mediaType == "tv") "Estreia" else "Lançamento"
                    add("$label: ${formatDateBr(it)}")
                }
                detail.originalLanguage?.takeIf { it.isNotBlank() }?.let {
                    val lang = LANG_LABELS[it.lowercase(Locale.ROOT)] ?: it.uppercase(Locale.ROOT)
                    add("Idioma: $lang")
                }
                if (detail.countries.isNotEmpty()) {
                    add(detail.countries.take(2).joinToString(", "))
                }
                formatUsd(detail.budget)?.let { add("Orçamento: $it") }
                formatUsd(detail.revenue)?.let { add("Bilheteria: $it") }
            }.joinToString(" · ")
        }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Native Wholphin Hero Header + Action Row
            item("header") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(bringIntoViewRequester),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth(0.68f)
                                .padding(top = HeaderUtils.topPadding),
                    ) {
                        TitleOrLogo(
                            title = detail.media.title,
                            logoImageUrl = null,
                            showLogo = false,
                            modifier = Modifier.padding(start = HeaderUtils.startPadding),
                        )

                        detail.media.originalTitle
                            ?.takeIf { it.isNotBlank() && it != detail.media.title }
                            ?.let { orig ->
                                Text(
                                    text = orig,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = HeaderUtils.startPadding),
                                )
                            }

                        QuickDetailsText(
                            str = quickDetails,
                            modifier = Modifier.padding(start = HeaderUtils.startPadding),
                        )

                        detail.media.genres.letNotEmpty { genres ->
                            GenreText(
                                genres = genres,
                                modifier = Modifier.padding(start = HeaderUtils.startPadding),
                            )
                        }

                        detail.tagline?.takeIf { it.isNotBlank() }?.let { tagline ->
                            Text(
                                text = "“$tagline”",
                                style = MaterialTheme.typography.bodyLarge,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = HeaderUtils.startPadding),
                            )
                        }

                        detail.media.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                            OverviewText(
                                overview = overview,
                                maxLines = 4,
                                onClick = onOpenDetails,
                                textBoxHeight = Dp.Unspecified,
                                modifier =
                                    Modifier.onFocusChanged {
                                        if (it.isFocused) {
                                            scope.launch(ExceptionHandler()) {
                                                bringIntoViewRequester.bringIntoView()
                                            }
                                        }
                                    },
                            )
                        }

                        if (detail.directors.isNotEmpty()) {
                            val roleLabel = if (detail.media.mediaType == "tv") "Criação" else "Direção"
                            Text(
                                text = "$roleLabel: ${detail.directors.joinToString(", ")}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = HeaderUtils.startPadding),
                            )
                        }

                        if (detail.studios.isNotEmpty()) {
                            val studioLabel = if (detail.media.mediaType == "tv") "Emissoras" else "Estúdios"
                            Text(
                                text = "$studioLabel: ${detail.studios.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = HeaderUtils.startPadding),
                            )
                        }

                        if (metadataSummaryLine.isNotBlank()) {
                            Text(
                                text = metadataSummaryLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = HeaderUtils.startPadding),
                            )
                        }
                    }

                    // Action Buttons Row (Native Wholphin Buttons + TrailerButton)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(start = HeaderUtils.startPadding, top = 12.dp, bottom = 8.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .focusGroup()
                                .focusRestorer(primaryButtonFocus),
                    ) {
                        item("primary_action") {
                            val isAvailable =
                                detail.media.isAvailableInLibrary && !detail.media.jellyfinItemId.isNullOrBlank()
                            val activeReq = detail.media.activeRequest
                            val label =
                                when {
                                    isAvailable -> "Assistir na NitroPlay"
                                    activeReq != null && activeReq.hasMyVote -> "Votado (${activeReq.voteCount})"
                                    activeReq != null -> "Votar +1 (${activeReq.voteCount})"
                                    else -> "Pedir na NitroPlay"
                                }
                            val icon =
                                when {
                                    isAvailable -> Icons.Default.PlayArrow
                                    activeReq != null && activeReq.hasMyVote -> Icons.Default.Check
                                    activeReq != null -> Icons.Default.ThumbUp
                                    else -> Icons.Default.Add
                                }
                            Button(
                                onClick = { if (isAvailable) onPlayLibrary() else onRequestOrVote() },
                                enabled = !actionBusy,
                                modifier =
                                    Modifier
                                        .focusRequester(primaryButtonFocus)
                                        .onFocusChanged {
                                            if (it.isFocused) {
                                                scope.launch(ExceptionHandler()) {
                                                    bringIntoViewRequester.bringIntoView()
                                                }
                                            }
                                        },
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(label)
                            }
                        }

                        if (trailers.isNotEmpty()) {
                            item("trailer") {
                                TrailerButton(
                                    trailers = trailers,
                                    trailerOnClick = onClickTrailer,
                                    modifier =
                                        Modifier.onFocusChanged {
                                            if (it.isFocused) {
                                                scope.launch(ExceptionHandler()) {
                                                    bringIntoViewRequester.bringIntoView()
                                                }
                                            }
                                        },
                                )
                            }
                        }

                        item("rate") {
                            val myRatingText =
                                detail.myLatestRating?.let {
                                    "Minha nota: ${String.format(Locale.US, "%.1f", it).removeSuffix(".0")}/5"
                                } ?: "Avaliar"
                            Button(
                                onClick = onOpenRate,
                                modifier =
                                    Modifier.onFocusChanged {
                                        if (it.isFocused) {
                                            scope.launch(ExceptionHandler()) {
                                                bringIntoViewRequester.bringIntoView()
                                            }
                                        }
                                    },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(myRatingText)
                            }
                        }

                        item("watchlist") {
                            Button(
                                onClick = onToggleWatchlist,
                                modifier =
                                    Modifier.onFocusChanged {
                                        if (it.isFocused) {
                                            scope.launch(ExceptionHandler()) {
                                                bringIntoViewRequester.bringIntoView()
                                            }
                                        }
                                    },
                            ) {
                                Icon(
                                    imageVector = if (detail.inMyWatchlist) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (detail.inMyWatchlist) "Em Quero Ver" else "Quero Ver")
                            }
                        }

                        item("full_info") {
                            Button(
                                onClick = onOpenDetails,
                                modifier =
                                    Modifier.onFocusChanged {
                                        if (it.isFocused) {
                                            scope.launch(ExceptionHandler()) {
                                                bringIntoViewRequester.bringIntoView()
                                            }
                                        }
                                    },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Mais informações")
                            }
                        }
                    }
                }
            }

            // Seasons Row (TV Series)
            if (detail.seasons.isNotEmpty()) {
                item("seasons") {
                    ItemRow(
                        title = "Temporadas (${detail.seasons.size})",
                        items = detail.seasons,
                        onClickItem = { _, season -> onOpenSeason(season) },
                        onLongClickItem = { _, season -> onOpenSeason(season) },
                        cardContent = { _, season, mod, onClick, onLongClick ->
                            if (season != null) {
                                val year = season.airDate?.take(4)
                                val sub =
                                    buildString {
                                        append("${season.episodeCount} ep.")
                                        if (!year.isNullOrBlank()) append(" · $year")
                                    }
                                SeasonCard(
                                    type = ItemCardImageType.UNKNOWN,
                                    title = season.name,
                                    subtitle = sub,
                                    name = season.name,
                                    imageUrl = resolveUrl(season.posterUrl),
                                    isFavorite = false,
                                    isPlayed = false,
                                    unplayedItemCount = 0,
                                    playedPercentage = 0.0,
                                    numberOfVersions = -1,
                                    onClick = onClick,
                                    onLongClick = onLongClick,
                                    showImageOverlay = false,
                                    imageHeight = Cards.height2x3,
                                    imageWidth = Dp.Unspecified,
                                    modifier = mod,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Cast Row
            if (castItems.isNotEmpty()) {
                item("cast") {
                    DiscoverPersonRow(
                        people = castItems,
                        title = R.string.people_title,
                        onClick = {},
                        onLongClick = { _, _ -> },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Friends Ratings Section
            if (detail.friendsRatings.isNotEmpty()) {
                item("friends_ratings") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Avaliações dos amigos (${detail.friendsRatings.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        detail.friendsRatings.take(6).forEach { fr ->
                            val headline =
                                buildString {
                                    append(fr.user.name)
                                    fr.rating?.let {
                                        append(" · ${String.format(Locale.US, "%.1f", it).removeSuffix(".0")}/5")
                                    }
                                }
                            val supporting =
                                buildString {
                                    fr.reviewText?.takeIf { it.isNotBlank() }?.let {
                                        append("“$it”")
                                    } ?: append(fr.watchedAtUtc.take(10))
                                    fr.location?.takeIf { it.isNotBlank() }?.let {
                                        append(" · $it")
                                    }
                                }
                            ListItem(
                                selected = false,
                                onClick = onOpenRate,
                                leadingContent = {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                    )
                                },
                                headlineContent = {
                                    Text(
                                        text = headline,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = supporting,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingContent =
                                    fr.rating?.let { r ->
                                        {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Star,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = String.format(Locale.US, "%.1f", r).removeSuffix(".0"),
                                                    style = MaterialTheme.typography.labelLarge,
                                                )
                                            }
                                        }
                                    },
                            )
                        }
                    }
                }
            }

            // Recommendations Row
            if (detail.recommendations.isNotEmpty()) {
                item("recommendations") {
                    ItemRow(
                        title = "Recomendações",
                        items = detail.recommendations,
                        onClickItem = { _, item -> onClickRelatedMedia(item) },
                        onLongClickItem = { _, item -> onClickRelatedMedia(item) },
                        cardContent = { _, item, mod, onClick, onLongClick ->
                            if (item != null) {
                                val discoverItem = remember(item) { item.toWholphinDiscoverItem(resolveUrl) }
                                DiscoverItemCard(
                                    item = discoverItem,
                                    onClick = onClick,
                                    onLongClick = onLongClick,
                                    showOverlay = true,
                                    modifier = mod,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Similar Titles Row
            if (detail.similar.isNotEmpty()) {
                item("similar") {
                    ItemRow(
                        title = "Títulos similares",
                        items = detail.similar,
                        onClickItem = { _, item -> onClickRelatedMedia(item) },
                        onLongClickItem = { _, item -> onClickRelatedMedia(item) },
                        cardContent = { _, item, mod, onClick, onLongClick ->
                            if (item != null) {
                                val discoverItem = remember(item) { item.toWholphinDiscoverItem(resolveUrl) }
                                DiscoverItemCard(
                                    item = discoverItem,
                                    onClick = onClick,
                                    onLongClick = onLongClick,
                                    showOverlay = true,
                                    modifier = mod,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
