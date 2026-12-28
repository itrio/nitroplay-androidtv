package com.github.damontecres.wholphin.nitroplay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.github.damontecres.wholphin.data.model.DiscoverItem
import com.github.damontecres.wholphin.data.model.SeerrAvailability
import com.github.damontecres.wholphin.data.model.SeerrItemType
import com.github.damontecres.wholphin.ui.cards.DiscoverItemCard
import com.github.damontecres.wholphin.ui.components.Button
import com.github.damontecres.wholphin.ui.components.DialogItem
import com.github.damontecres.wholphin.ui.components.DialogPopup
import com.github.damontecres.wholphin.ui.components.EditTextBox
import com.github.damontecres.wholphin.ui.components.ErrorMessage
import com.github.damontecres.wholphin.ui.components.LoadingPage
import com.github.damontecres.wholphin.ui.components.TabDetails
import com.github.damontecres.wholphin.ui.components.TabbedPage
import com.github.damontecres.wholphin.ui.components.TextButton
import com.github.damontecres.wholphin.ui.nav.NavDrawerItem
import com.github.damontecres.wholphin.ui.util.StringStringProvider
import java.time.LocalDate
import java.util.UUID

/**
 * Native Wholphin-styled Discover, Requests, Activity & Diary screen backed by NitroPlay Social API.
 * Uses TabbedPage, DiscoverItemCard, DialogPopup, EditTextBox, ListItem, and MaterialTheme exclusively.
 */
@Composable
fun NitroPlayDiscoverScreen(
    modifier: Modifier = Modifier,
    viewModel: NitroPlaySocialViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var showHeader by rememberSaveable { mutableStateOf(true) }
    var selectedMedia by remember { mutableStateOf<NpMediaSummary?>(null) }
    var rateMediaTarget by remember { mutableStateOf<NpMediaSummary?>(null) }
    var rateSessionTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    val tabs =
        remember {
            listOf(
                TabDetails(StringStringProvider("Descobrir")),
                TabDetails(StringStringProvider("Pedidos")),
                TabDetails(StringStringProvider("Buscar")),
                TabDetails(StringStringProvider("Atividade")),
                TabDetails(StringStringProvider("Diário")),
            )
        }

    TabbedPage(
        itemId = NavDrawerItem.Discover.id,
        tabs = tabs,
        modifier = modifier,
        showTabs = showHeader,
    ) { tabIndex, tabDetails ->
        if (state.loading && tabIndex != 2) {
            LoadingPage(Modifier.fillMaxSize())
        } else if (state.error != null && tabIndex != 2) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = state.error ?: "Erro ao carregar",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Button(onClick = { viewModel.refreshAll() }) {
                        Text("Tentar novamente")
                    }
                }
            }
        } else {
            when (tabIndex) {
                0 -> {
                    DiscoverRowsContent(
                        discover = state.discover,
                        resolveUrl = viewModel.client::resolveImageUrl,
                        onClickMedia = viewModel::openMediaDetail,
                        onLongClickMedia = { selectedMedia = it },
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .focusRequester(tabDetails.contentFocusRequester),
                    )
                }

                1 -> {
                    RequestsListContent(
                        requests = state.requests,
                        resolveUrl = viewModel.client::resolveImageUrl,
                        onVote = viewModel::toggleRequestVote,
                        onPlay = { req ->
                            req.fulfilledJellyfinItemId?.let { id ->
                                viewModel.openLibraryItem(id, req.media.mediaType)
                            }
                        },
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .focusRequester(tabDetails.contentFocusRequester),
                    )
                }

                2 -> {
                    DiscoverSearchContent(
                        results = state.searchResults,
                        searching = state.searching,
                        resolveUrl = viewModel.client::resolveImageUrl,
                        onSearch = viewModel::runSearch,
                        onClickMedia = viewModel::openMediaDetail,
                        onLongClickMedia = { selectedMedia = it },
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .focusRequester(tabDetails.contentFocusRequester),
                    )
                }

                3 -> {
                    ActivityAndNotificationsContent(
                        feed = state.feed,
                        notifications = state.notifications,
                        onMarkAllRead = viewModel::markNotificationsRead,
                        onRateSession = { sessionId, title -> rateSessionTarget = sessionId to title },
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .focusRequester(tabDetails.contentFocusRequester),
                    )
                }

                4 -> {
                    DiaryListContent(
                        diary = state.diary,
                        resolveUrl = viewModel.client::resolveImageUrl,
                        onRateSession = { sessionId, title -> rateSessionTarget = sessionId to title },
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .focusRequester(tabDetails.contentFocusRequester),
                    )
                }

                else -> {
                    ErrorMessage("Aba inválida $tabIndex", null)
                }
            }
        }
    }

    // Native Wholphin DialogPopup for long-clicking a Discover/Search poster
    selectedMedia?.let { media ->
        val actions =
            buildList {
                add(
                    DialogItem(
                        text = "Ver detalhes",
                        icon = Icons.Default.Info,
                        dismissOnClick = true,
                    ) {
                        viewModel.openMediaDetail(media)
                    },
                )
                if (media.isAvailableInLibrary && !media.jellyfinItemId.isNullOrBlank()) {
                    add(
                        DialogItem(
                            text = "Assistir agora",
                            icon = Icons.Default.PlayArrow,
                            dismissOnClick = true,
                        ) {
                            viewModel.openLibraryItem(media.jellyfinItemId, media.mediaType)
                        },
                    )
                } else {
                    val reqLabel =
                        if (media.activeRequest != null) {
                            if (media.activeRequest.hasMyVote) {
                                "Remover voto (${media.activeRequest.voteCount})"
                            } else {
                                "Votar no pedido +1 (${media.activeRequest.voteCount})"
                            }
                        } else {
                            "Pedir na NitroPlay"
                        }
                    add(
                        DialogItem(
                            text = reqLabel,
                            icon = if (media.activeRequest != null) Icons.Default.ThumbUp else Icons.Default.Add,
                            dismissOnClick = true,
                        ) {
                            viewModel.requestOrVote(media)
                        },
                    )
                }
                add(
                    DialogItem(
                        text = "Avaliar",
                        icon = Icons.Default.Star,
                        dismissOnClick = true,
                    ) {
                        rateMediaTarget = media
                    },
                )
                add(
                    DialogItem(
                        text = "Quero Ver",
                        icon = Icons.Default.Favorite,
                        dismissOnClick = true,
                    ) {
                        viewModel.toggleWatchlist(media)
                    },
                )
            }
        val titleText =
            buildString {
                append(media.title)
                media.releaseYear?.let { append(" ($it)") }
                media.friendsAverageRating?.let { append(" · $it/5") }
            }
        DialogPopup(
            showDialog = true,
            title = titleText,
            dialogItems = actions,
            onDismissRequest = { selectedMedia = null },
            waitToLoad = false,
        )
    }

    rateMediaTarget?.let { media ->
        NitroPlayWatchSessionDialog(
            title = media.title,
            subtitle = "Avaliar no Diário NitroPlay",
            onDismiss = { rateMediaTarget = null },
            onConfirm = { rating ->
                rateMediaTarget = null
                viewModel.rateMedia(media, rating)
            },
        )
    }

    rateSessionTarget?.let { (sessionId, title) ->
        NitroPlayWatchSessionDialog(
            title = title,
            subtitle = "Avaliar sessão compartilhada",
            onDismiss = { rateSessionTarget = null },
            onConfirm = { rating ->
                viewModel.rateExistingSession(sessionId, rating) {
                    rateSessionTarget = null
                }
            },
        )
    }
}

internal fun NpMediaSummary.toWholphinDiscoverItem(resolveUrl: (String?) -> String?): DiscoverItem {
    val availability =
        when {
            isAvailableInLibrary -> SeerrAvailability.AVAILABLE
            activeRequest?.status == "approved" -> SeerrAvailability.PROCESSING
            activeRequest?.status == "pending" -> SeerrAvailability.PENDING
            else -> SeerrAvailability.UNKNOWN
        }
    val itemUuid =
        jellyfinItemId?.let {
            try {
                UUID.fromString(NitroPlaySocialViewModel.formatUuid(it))
            } catch (_: Exception) {
                null
            }
        }
    return DiscoverItem(
        id = tmdbId,
        type = if (mediaType == "tv") SeerrItemType.TV else SeerrItemType.MOVIE,
        title = title,
        subtitle = friendsAverageRating?.let { "$it/5" },
        overview = overview,
        availability = availability,
        releaseDate = releaseYear?.let { LocalDate.of(it, 1, 1) },
        posterUrl = resolveUrl(posterUrl),
        backDropUrl = resolveUrl(backdropUrl),
        logoUrl = null,
        jellyfinItemId = itemUuid,
    )
}

@Composable
private fun DiscoverRowsContent(
    discover: NpDiscoverHome,
    resolveUrl: (String?) -> String?,
    onClickMedia: (NpMediaSummary) -> Unit,
    onLongClickMedia: (NpMediaSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shelves =
        remember(discover) {
            listOf(
                "Em alta na semana" to discover.trending,
                "Filmes populares" to discover.popularMovies,
                "Séries populares" to discover.popularSeries,
                "Filmes mais bem avaliados" to discover.topRatedMovies,
                "Séries mais bem avaliadas" to discover.topRatedSeries,
                "Próximos lançamentos" to discover.upcomingMovies,
            ).filter { it.second.isNotEmpty() }
        }

    if (shelves.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = "Nenhum título disponível no momento.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        modifier = modifier,
    ) {
        items(shelves, key = { it.first }) { (shelfTitle, items) ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = shelfTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) {
                    items(items, key = { "${it.mediaType}_${it.tmdbId}" }) { media ->
                        val discoverItem =
                            remember(media) {
                                media.toWholphinDiscoverItem(resolveUrl)
                            }
                        DiscoverItemCard(
                            item = discoverItem,
                            onClick = { onClickMedia(media) },
                            onLongClick = { onLongClickMedia(media) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverSearchContent(
    results: List<NpMediaSummary>?,
    searching: Boolean,
    resolveUrl: (String?) -> String?,
    onSearch: (String) -> Unit,
    onClickMedia: (NpMediaSummary) -> Unit,
    onLongClickMedia: (NpMediaSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    val queryState = rememberTextFieldState()

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.padding(top = 8.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            EditTextBox(
                state = queryState,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = { onSearch(queryState.text.toString()) },
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { onSearch(queryState.text.toString()) },
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Text(text = if (searching) "Buscando..." else "Buscar")
            }
        }

        if (results == null) {
            Text(
                text = "Digite o nome de um filme ou série para descobrir, pedir ou avaliar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (results.isEmpty()) {
            Text(
                text = "Nenhum resultado encontrado.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) {
                items(results, key = { "${it.mediaType}_${it.tmdbId}" }) { media ->
                    val discoverItem =
                        remember(media) {
                            media.toWholphinDiscoverItem(resolveUrl)
                        }
                    DiscoverItemCard(
                        item = discoverItem,
                        onClick = { onClickMedia(media) },
                        onLongClick = { onLongClickMedia(media) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RequestsListContent(
    requests: List<NpMediaRequest>,
    resolveUrl: (String?) -> String?,
    onVote: (NpMediaRequest) -> Unit,
    onPlay: (NpMediaRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (requests.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = "Nenhum pedido na fila.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        modifier = modifier,
    ) {
        items(requests, key = { it.id }) { req ->
            val isAvailable = req.status == "available" && !req.fulfilledJellyfinItemId.isNullOrBlank()
            val statusLabel =
                when (req.status) {
                    "available" -> "Disponível"
                    "approved" -> "Aprovado"
                    "declined" -> "Recusado"
                    else -> "Pendente"
                }
            ListItem(
                selected = false,
                onClick = { if (isAvailable) onPlay(req) else onVote(req) },
                leadingContent = {
                    AsyncImage(
                        model = resolveUrl(req.media.posterUrl),
                        contentDescription = req.media.title,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .width(44.dp)
                                .height(66.dp)
                                .clip(RoundedCornerShape(6.dp)),
                    )
                },
                headlineContent = {
                    Text(text = req.media.title)
                },
                supportingContent = {
                    val sub =
                        buildString {
                            append("Pedido por ${req.requestedBy.name} · $statusLabel")
                            req.note?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                        }
                    Text(text = sub)
                },
                trailingContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isAvailable) Icons.Default.PlayArrow else if (req.hasMyVote) Icons.Default.Check else Icons.Default.ThumbUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isAvailable) "Assistir" else "+1 (${req.voteCount})",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun ActivityAndNotificationsContent(
    feed: List<NpActivityFeedItem>,
    notifications: NpNotificationListResponse,
    onMarkAllRead: () -> Unit,
    onRateSession: (sessionId: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        modifier = modifier,
    ) {
        if (notifications.items.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Notificações (${notifications.unreadCount} não lidas)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (notifications.unreadCount > 0) {
                        TextButton(onClick = onMarkAllRead) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Marcar lidas")
                        }
                    }
                }
            }
            items(notifications.items.take(6), key = { it.id }) { n ->
                val canRate = n.type == "tagged_watch" && !n.referenceId.isNullOrBlank()
                ListItem(
                    selected = !n.isRead,
                    onClick = {
                        if (canRate && n.referenceId != null) {
                            onRateSession(n.referenceId, n.title)
                        }
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                        )
                    },
                    headlineContent = { Text(text = n.title) },
                    supportingContent = { Text(text = n.body) },
                    trailingContent =
                        if (canRate) {
                            {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Avaliar", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        } else {
                            null
                        },
                )
            }
        }

        item {
            Text(
                text = "Atividade dos amigos",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            )
        }

        if (feed.isEmpty()) {
            item {
                Text(
                    text = "Nenhuma atividade recente.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(feed, key = { it.id }) { ev ->
                val action =
                    when (ev.eventType) {
                        "watch_session" -> if (ev.session?.isGroupSession == true) "assistiu em grupo" else "assistiu"
                        "rating" -> "avaliou"
                        "request" -> "pediu na NitroPlay"
                        "request_available" -> "adicionou à biblioteca"
                        else -> "interagiu com"
                    }
                val supporting =
                    ev.session?.let { s ->
                        val participants =
                            s.participants.joinToString(", ") { p ->
                                p.rating?.let { "${p.user.name} (${it.toString().removeSuffix(".0")}/5)" } ?: p.user.name
                            }
                        val loc = s.location?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                        "$participants$loc"
                    }
                ListItem(
                    selected = false,
                    onClick = {
                        ev.session?.let { s ->
                            onRateSession(s.id, ev.media?.title ?: "")
                        }
                    },
                    headlineContent = {
                        Text(text = "${ev.actor.name} $action ${ev.media?.title ?: ""}")
                    },
                    supportingContent = supporting?.let { { Text(text = it) } },
                )
            }
        }
    }
}

@Composable
private fun DiaryListContent(
    diary: List<NpWatchSession>,
    resolveUrl: (String?) -> String?,
    onRateSession: (sessionId: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (diary.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = "Seu diário está vazio. Tudo que você assistir será registrado automaticamente.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        modifier = modifier,
    ) {
        items(diary, key = { it.id }) { s ->
            val details =
                buildString {
                    append(s.watchedAtUtc.take(10))
                    s.location?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                    if (s.participants.size > 1) {
                        append(" · Com ${s.participants.joinToString(", ") { it.user.name }}")
                    }
                }
            ListItem(
                selected = false,
                onClick = { onRateSession(s.id, s.media.title) },
                leadingContent = {
                    AsyncImage(
                        model = resolveUrl(s.media.posterUrl),
                        contentDescription = s.media.title,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .width(44.dp)
                                .height(66.dp)
                                .clip(RoundedCornerShape(6.dp)),
                    )
                },
                headlineContent = { Text(text = s.media.title) },
                supportingContent = { Text(text = details) },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Avaliar", style = MaterialTheme.typography.labelLarge)
                    }
                },
            )
        }
    }
}
