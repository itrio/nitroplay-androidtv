package com.github.damontecres.wholphin.nitroplay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.github.damontecres.wholphin.ui.components.LoadingPage

private val BgCard = Color(0xFF102344)
private val AccentOrange = Color(0xFFFF9B26)
private val AccentSky = Color(0xFF3C99D4)
private val AccentGreen = Color(0xFF2EE58D)

@Composable
fun NitroPlayDiscoverScreen(
    modifier: Modifier = Modifier,
    viewModel: NitroPlaySocialViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    var activeTab by remember { mutableIntStateOf(0) }
    var selectedMedia by remember { mutableStateOf<NpMediaSummary?>(null) }
    var logMediaTarget by remember { mutableStateOf<NpMediaSummary?>(null) }
    var rateSessionTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showWatchRoomDialog by remember { mutableStateOf(false) }

    val tabTitles =
        listOf(
            "Descobrir",
            "Pedidos (${state.requests.count { it.status == "pending" || it.status == "approved" }})",
            "Feed & Avisos${if (state.notifications.unreadCount > 0) " (${state.notifications.unreadCount})" else ""}",
            "Meu Diário (${state.diary.size})",
        )

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(top = 16.dp, start = 16.dp, end = 16.dp),
    ) {
        // Top tab bar
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        ) {
            tabTitles.forEachIndexed { idx, label ->
                val active = activeTab == idx
                Button(
                    onClick = { activeTab = idx },
                    colors =
                        ButtonDefaults.colors(
                            containerColor = if (active) AccentOrange else BgCard,
                            contentColor = if (active) Color(0xFF0B1B36) else Color.White,
                        ),
                ) {
                    Text(text = label, fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium)
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = { showWatchRoomDialog = true },
                colors =
                    ButtonDefaults.colors(
                        containerColor = if (state.watchRoom?.isActive == true) AccentGreen else AccentSky,
                        contentColor = Color(0xFF0B1B36),
                    ),
            ) {
                val roomLabel =
                    if (state.watchRoom?.isActive == true) {
                        "👥 Juntos (+${state.watchRoom?.companions?.size ?: 0})"
                    } else {
                        "👥 Sessão Coletiva"
                    }
                Text(roomLabel, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { viewModel.refreshAll() }) {
                Text("Atualizar")
            }
        }

        if (state.loading) {
            LoadingPage(Modifier.fillMaxSize())
        } else if (state.error != null) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = state.error ?: "Erro desconhecido",
                    style = MaterialTheme.typography.titleMedium,
                    color = AccentOrange,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = { viewModel.refreshAll() }) {
                    Text("Tentar novamente")
                }
            }
        } else {
            when (activeTab) {
                0 -> {
                    DiscoverTabContent(
                        state = state,
                        resolveUrl = viewModel.client::resolveImageUrl,
                        onQueryChange = viewModel::updateSearchQuery,
                        onSearch = viewModel::runSearch,
                        onClickMedia = { selectedMedia = it },
                    )
                }

                1 -> {
                    RequestsTabContent(
                        requests = state.requests,
                        resolveUrl = viewModel.client::resolveImageUrl,
                        onVote = viewModel::toggleRequestVote,
                        onPlay = { req ->
                            req.fulfilledJellyfinItemId?.let { id ->
                                viewModel.openLibraryItem(id, req.media.mediaType)
                            }
                        },
                    )
                }

                2 -> {
                    FeedAndNotificationsTabContent(
                        feed = state.feed,
                        notifications = state.notifications,
                        onMarkAllRead = viewModel::markNotificationsRead,
                        onRateSession = { sessionId, title -> rateSessionTarget = sessionId to title },
                    )
                }

                3 -> {
                    DiaryTabContent(
                        diary = state.diary,
                        resolveUrl = viewModel.client::resolveImageUrl,
                        onRateSession = { sessionId, title -> rateSessionTarget = sessionId to title },
                    )
                }
            }
        }
    }

    // Media quick-action dialog
    selectedMedia?.let { media ->
        Dialog(onDismissRequest = { selectedMedia = null }) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0B1B36), RoundedCornerShape(16.dp))
                        .border(2.dp, AccentSky.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(24.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = media.title + (media.releaseYear?.let { " ($it)" } ?: ""),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    if (media.friendsAverageRating != null) {
                        Text(
                            text = "⭐ Nota dos amigos: ${media.friendsAverageRating}/5 (${media.friendsWatchedCount} assistiram)",
                            color = AccentOrange,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (!media.overview.isNullOrBlank()) {
                        Text(
                            text = media.overview,
                            color = Color(0xFFC6DAEF),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (media.isAvailableInLibrary && !media.jellyfinItemId.isNullOrBlank()) {
                            Button(
                                onClick = {
                                    selectedMedia = null
                                    viewModel.openLibraryItem(media.jellyfinItemId, media.mediaType)
                                },
                                colors = ButtonDefaults.colors(containerColor = AccentGreen, contentColor = Color(0xFF0B1B36)),
                            ) {
                                Text("▶ Assistir", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = {
                                    selectedMedia = null
                                    viewModel.requestOrVote(media)
                                },
                                colors = ButtonDefaults.colors(containerColor = AccentSky, contentColor = Color(0xFF0B1B36)),
                            ) {
                                val label =
                                    if (media.activeRequest != null) {
                                        "+1 Pedir (${media.activeRequest.voteCount})"
                                    } else {
                                        "📥 Pedir na NitroPlay"
                                    }
                                Text(label, fontWeight = FontWeight.Bold)
                            }
                        }

                        Button(
                            onClick = {
                                val target = media
                                selectedMedia = null
                                logMediaTarget = target
                            },
                            colors = ButtonDefaults.colors(containerColor = AccentOrange, contentColor = Color(0xFF0B1B36)),
                        ) {
                            Text("🎬 Assistimos Juntos / Avaliar", fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = {
                            selectedMedia = null
                            viewModel.toggleWatchlist(media)
                        }) {
                            Text("📌 Quero Ver")
                        }
                        OutlinedButton(onClick = { selectedMedia = null }) {
                            Text("Fechar")
                        }
                    }
                }
            }
        }
    }

    // Log Watch Session ("Assistimos Juntos") Dialog
    logMediaTarget?.let { media ->
        NitroPlayWatchSessionDialog(
            title = media.title,
            friends = state.friends,
            onDismiss = { logMediaTarget = null },
            onConfirm = { companions, location, rating ->
                viewModel.saveWatchSession(
                    tmdbId = media.tmdbId,
                    mediaType = media.mediaType,
                    title = media.title,
                    posterUrl = media.posterUrl,
                    releaseYear = media.releaseYear,
                    jellyfinItemId = media.jellyfinItemId,
                    companionIds = companions,
                    location = location,
                    rating = rating,
                ) {
                    logMediaTarget = null
                }
            },
        )
    }

    // Rate Existing Shared Session Dialog
    rateSessionTarget?.let { (sessionId, title) ->
        NitroPlayWatchSessionDialog(
            title = title,
            subtitle = "Você assistiu junto — escolha sua nota!",
            friends = emptyList(),
            rateOnlyMode = true,
            onDismiss = { rateSessionTarget = null },
            onConfirm = { _, _, rating ->
                viewModel.rateExistingSession(sessionId, rating) {
                    rateSessionTarget = null
                }
            },
        )
    }

    if (showWatchRoomDialog) {
        NitroPlayWatchRoomDialog(
            room = state.watchRoom,
            friends = state.friends,
            onSkipSolo = { loc ->
                viewModel.updateWatchRoom(emptyList(), loc) { showWatchRoomDialog = false }
            },
            onConfirmGroup = { ids, loc ->
                viewModel.updateWatchRoom(ids, loc) { showWatchRoomDialog = false }
            },
            onDismiss = { showWatchRoomDialog = false },
        )
    }
}

@Composable
private fun DiscoverTabContent(
    state: NitroPlayHubUiState,
    resolveUrl: (String?) -> String?,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClickMedia: (NpMediaSummary) -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    placeholder = { Text("Buscar qualquer filme ou série para pedir ou avaliar...") },
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onSearch,
                    colors = ButtonDefaults.colors(containerColor = AccentOrange, contentColor = Color(0xFF0B1B36)),
                ) {
                    Text(if (state.searching) "Buscando..." else "Buscar", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (state.searchResults != null) {
            item {
                MediaShelfRow(
                    title = "Resultados (${state.searchResults.size})",
                    items = state.searchResults,
                    resolveUrl = resolveUrl,
                    onClick = onClickMedia,
                )
            }
        } else {
            if (state.discover.trending.isNotEmpty()) {
                item {
                    MediaShelfRow("🔥 Em Alta na Semana", state.discover.trending, resolveUrl, onClickMedia)
                }
            }
            if (state.discover.popularMovies.isNotEmpty()) {
                item {
                    MediaShelfRow("🎬 Filmes Populares", state.discover.popularMovies, resolveUrl, onClickMedia)
                }
            }
            if (state.discover.popularSeries.isNotEmpty()) {
                item {
                    MediaShelfRow("📺 Séries Populares", state.discover.popularSeries, resolveUrl, onClickMedia)
                }
            }
            if (state.discover.upcomingMovies.isNotEmpty()) {
                item {
                    MediaShelfRow("🗓️ Próximos Lançamentos", state.discover.upcomingMovies, resolveUrl, onClickMedia)
                }
            }
        }
    }
}

@Composable
private fun MediaShelfRow(
    title: String,
    items: List<NpMediaSummary>,
    resolveUrl: (String?) -> String?,
    onClick: (NpMediaSummary) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(items, key = { "${it.mediaType}_${it.tmdbId}" }) { media ->
                Card(
                    onClick = { onClick(media) },
                    modifier = Modifier.width(142.dp),
                ) {
                    Column(modifier = Modifier.background(BgCard)) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                                    .background(Color(0xFF091529)),
                        ) {
                            AsyncImage(
                                model = resolveUrl(media.posterUrl),
                                contentDescription = media.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            val badgeText =
                                when {
                                    media.isAvailableInLibrary -> "Disponível"
                                    media.activeRequest != null -> "Pedido (${media.activeRequest.voteCount})"
                                    else -> null
                                }
                            if (badgeText != null) {
                                Box(
                                    modifier =
                                        Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                            .background(
                                                if (media.isAvailableInLibrary) AccentGreen else AccentOrange,
                                                RoundedCornerShape(6.dp),
                                            ).padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = badgeText,
                                        color = Color(0xFF0B1B36),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = media.title,
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val meta =
                                buildString {
                                    append(if (media.mediaType == "tv") "Série" else "Filme")
                                    media.releaseYear?.let { append(" · $it") }
                                    media.friendsAverageRating?.let { append(" · ★$it") }
                                }
                            Text(
                                text = meta,
                                color = Color(0xFF9AB6D6),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestsTabContent(
    requests: List<NpMediaRequest>,
    resolveUrl: (String?) -> String?,
    onVote: (NpMediaRequest) -> Unit,
    onPlay: (NpMediaRequest) -> Unit,
) {
    if (requests.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Nenhum pedido na fila ainda. Use a aba Descobrir para pedir filmes e séries!", color = Color(0xFF9AB6D6))
        }
        return
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        items(requests, key = { it.id }) { req ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(BgCard, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AsyncImage(
                    model = resolveUrl(req.media.posterUrl),
                    contentDescription = req.media.title,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .width(56.dp)
                            .height(84.dp)
                            .clip(RoundedCornerShape(8.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = req.media.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Pedido por ${req.requestedBy.name} · Status: ${req.status.uppercase()}",
                        color = Color(0xFF9AB6D6),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (!req.note.isNullOrBlank()) {
                        Text(
                            text = "“${req.note}”",
                            color = Color(0xFFDBE8F7),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (req.status == "available" && !req.fulfilledJellyfinItemId.isNullOrBlank()) {
                    Button(
                        onClick = { onPlay(req) },
                        colors = ButtonDefaults.colors(containerColor = AccentGreen, contentColor = Color(0xFF0B1B36)),
                    ) {
                        Text("▶ Assistir", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = { onVote(req) },
                        colors =
                            ButtonDefaults.colors(
                                containerColor = if (req.hasMyVote) AccentSky else AccentOrange,
                                contentColor = Color(0xFF0B1B36),
                            ),
                    ) {
                        Text("+1 (${req.voteCount})", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedAndNotificationsTabContent(
    feed: List<NpActivityFeedItem>,
    notifications: NpNotificationListResponse,
    onMarkAllRead: () -> Unit,
    onRateSession: (sessionId: String, title: String) -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        if (notifications.items.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "🔔 Notificações (${notifications.unreadCount} não lidas)",
                        style = MaterialTheme.typography.titleMedium,
                        color = AccentOrange,
                        fontWeight = FontWeight.Bold,
                    )
                    if (notifications.unreadCount > 0) {
                        OutlinedButton(onClick = onMarkAllRead) {
                            Text("Marcar lidas")
                        }
                    }
                }
            }
            items(notifications.items.take(6), key = { it.id }) { n ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(
                                if (n.isRead) BgCard else Color(0xFF1A335C),
                                RoundedCornerShape(10.dp),
                            ).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(n.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Text(n.body, color = Color(0xFFC6DAEF), style = MaterialTheme.typography.bodySmall)
                    }
                    if (n.type == "tagged_watch" && !n.referenceId.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = { onRateSession(n.referenceId, n.title) },
                            colors = ButtonDefaults.colors(containerColor = AccentOrange, contentColor = Color(0xFF0B1B36)),
                        ) {
                            Text("⭐ Avaliar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "🍿 Atividade dos Amigos",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        if (feed.isEmpty()) {
            item {
                Text("Nenhuma atividade recente ainda.", color = Color(0xFF9AB6D6))
            }
        } else {
            items(feed, key = { it.id }) { ev ->
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(BgCard, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val action =
                        when (ev.eventType) {
                            "watch_session" -> if (ev.session?.isGroupSession == true) "assistiu em grupo" else "assistiu"
                            "rating" -> "avaliou"
                            "request" -> "pediu na NitroPlay"
                            "request_available" -> "adicionou à biblioteca"
                            else -> "interagiu com"
                        }
                    Text(
                        text = "${ev.actor.name} $action ${ev.media?.title ?: ""}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    ev.session?.let { s ->
                        val companions = s.participants.joinToString(", ") { p ->
                            p.rating?.let { "${p.user.name} (${it}★)" } ?: p.user.name
                        }
                        val locText = s.location?.let { " · 📍 $it" } ?: ""
                        Text(
                            text = "Participantes: $companions$locText",
                            color = Color(0xFF8FD3FF),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryTabContent(
    diary: List<NpWatchSession>,
    resolveUrl: (String?) -> String?,
    onRateSession: (sessionId: String, title: String) -> Unit,
) {
    if (diary.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Seu diário está vazio. Registre o que você assistiu!", color = Color(0xFF9AB6D6))
        }
        return
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        items(diary, key = { it.id }) { s ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(BgCard, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AsyncImage(
                    model = resolveUrl(s.media.posterUrl),
                    contentDescription = s.media.title,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .width(52.dp)
                            .height(78.dp)
                            .clip(RoundedCornerShape(8.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.media.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    val details =
                        buildString {
                            append(s.watchedAtUtc.take(10))
                            s.location?.let { append(" · 📍 $it") }
                            if (s.participants.size > 1) {
                                append(" · 👥 ${s.participants.joinToString(", ") { it.user.name }}")
                            }
                        }
                    Text(details, color = Color(0xFF9AB6D6), style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(onClick = { onRateSession(s.id, s.media.title) }) {
                    Text("⭐ Avaliar")
                }
            }
        }
    }
}
