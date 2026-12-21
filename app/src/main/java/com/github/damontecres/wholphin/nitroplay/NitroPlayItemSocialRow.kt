package com.github.damontecres.wholphin.nitroplay

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.github.damontecres.wholphin.data.model.BaseItem
import com.github.damontecres.wholphin.ui.launchDefault
import com.github.damontecres.wholphin.ui.showToast
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject

data class ItemSocialUiState(
    val detail: NpCatalogDetail? = null,
    val friends: List<NpUserSummary> = emptyList(),
)

@HiltViewModel
class NitroPlayItemSocialViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val client: NitroPlaySocialClient,
    ) : ViewModel() {
        private val _state = MutableStateFlow(ItemSocialUiState())
        val state: StateFlow<ItemSocialUiState> = _state

        fun loadForItem(itemId: UUID) {
            viewModelScope.launchDefault {
                val detail = client.getLibraryItemSocial(itemId)
                val currentId = client.currentUserId()?.replace("-", "")?.lowercase()
                val friends =
                    try {
                        client.getUsers().filter { it.id.replace("-", "").lowercase() != currentId }
                    } catch (ex: Exception) {
                        emptyList()
                    }
                _state.update { ItemSocialUiState(detail = detail, friends = friends) }
            }
        }

        fun logWatch(
            itemId: UUID,
            detail: NpCatalogDetail,
            companions: List<String>,
            location: String,
            rating: Double?,
        ) {
            viewModelScope.launchDefault {
                try {
                    client.createSession(
                        NpCreateSessionRequest(
                            tmdbId = detail.media.tmdbId,
                            mediaType = detail.media.mediaType,
                            jellyfinItemId = itemId.toString(),
                            location = location,
                            companionUserIds = companions,
                            rating = rating,
                            fallbackTitle = detail.media.title,
                            fallbackPosterPath = detail.media.posterUrl,
                            fallbackReleaseYear = detail.media.releaseYear,
                        ),
                    )
                    showToast(
                        context,
                        if (companions.isNotEmpty()) {
                            "Registrado para ${companions.size + 1} pessoas!"
                        } else {
                            "Salvo no Diário NitroPlay!"
                        },
                    )
                    loadForItem(itemId)
                } catch (ex: Exception) {
                    showToast(context, "Erro ao salvar avaliação")
                }
            }
        }
    }

@Composable
fun NitroPlayItemSocialRow(
    item: BaseItem,
    modifier: Modifier = Modifier,
    viewModel: NitroPlayItemSocialViewModel = hiltViewModel(key = "np_social_${item.id}"),
) {
    val state by viewModel.state.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        viewModel.loadForItem(item.id)
    }

    val detail = state.detail ?: return

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(Color(0xCC0B1B36), RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val ratingSummary =
                detail.media.friendsAverageRating?.let {
                    "⭐ Média dos amigos: $it/5 (${detail.media.friendsWatchedCount} assistiram)"
                } ?: "🎬 NitroPlay Social — Seja o primeiro a avaliar!"
            Text(
                text = ratingSummary,
                color = Color(0xFFFF9B26),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            if (detail.friendsRatings.isNotEmpty()) {
                val names =
                    detail.friendsRatings.take(5).joinToString(" · ") { fr ->
                        fr.rating?.let { "${fr.user.name} (${it}★)" } ?: fr.user.name
                    }
                Text(
                    text = names,
                    color = Color(0xFFC6DAEF),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Button(
            onClick = { showDialog = true },
            colors =
                ButtonDefaults.colors(
                    containerColor = Color(0xFFFF9B26),
                    contentColor = Color(0xFF0B1B36),
                ),
        ) {
            Text("👥 Assistimos Juntos / Avaliar", fontWeight = FontWeight.Bold)
        }
    }

    if (showDialog) {
        NitroPlayWatchSessionDialog(
            title = detail.media.title,
            friends = state.friends,
            onDismiss = { showDialog = false },
            onConfirm = { companions, location, rating ->
                showDialog = false
                viewModel.logWatch(item.id, detail, companions, location, rating)
            },
        )
    }
}
