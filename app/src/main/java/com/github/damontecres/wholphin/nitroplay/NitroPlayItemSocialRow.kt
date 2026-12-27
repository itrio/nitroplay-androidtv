package com.github.damontecres.wholphin.nitroplay

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.github.damontecres.wholphin.data.model.BaseItem
import com.github.damontecres.wholphin.ui.components.TextButton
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
)

@HiltViewModel
class NitroPlayItemSocialViewModel
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val client: NitroPlaySocialClient,
        private val sessionManager: NitroPlaySessionManager,
    ) : ViewModel() {
        private val _state = MutableStateFlow(ItemSocialUiState())
        val state: StateFlow<ItemSocialUiState> = _state

        fun loadForItem(itemId: UUID) {
            viewModelScope.launchDefault {
                val detail = client.getLibraryItemSocial(itemId)
                _state.update { ItemSocialUiState(detail = detail) }
            }
        }

        fun rateItem(
            itemId: UUID,
            detail: NpCatalogDetail,
            rating: Double?,
        ) {
            if (rating == null) return
            viewModelScope.launchDefault {
                try {
                    val activeCompanions = sessionManager.state.value.watchRoom?.companionUserIds.orEmpty()
                    val autoLocation = sessionManager.state.value.watchRoom?.locationLabel
                    client.createSession(
                        NpCreateSessionRequest(
                            tmdbId = detail.media.tmdbId,
                            mediaType = detail.media.mediaType,
                            jellyfinItemId = itemId.toString(),
                            location = autoLocation,
                            companionUserIds = activeCompanions,
                            rating = rating,
                            liked = rating >= 4.5,
                            fallbackTitle = detail.media.title,
                            fallbackPosterPath = detail.media.posterUrl,
                            fallbackReleaseYear = detail.media.releaseYear,
                        ),
                    )
                    showToast(context, "Avaliação salva (${rating.toString().removeSuffix(".0")}/5)")
                    loadForItem(itemId)
                } catch (ex: Exception) {
                    showToast(context, "Erro ao salvar avaliação")
                }
            }
        }
    }

/**
 * Discreet, native Wholphin-styled friends rating line + Rate action for MovieDetails.
 */
@Composable
fun NitroPlayItemSocialRow(
    item: BaseItem,
    modifier: Modifier = Modifier,
    viewModel: NitroPlayItemSocialViewModel = hiltViewModel(key = "np_social_${item.id}"),
) {
    val state by viewModel.state.collectAsState()
    var showRatingDialog by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        viewModel.loadForItem(item.id)
    }

    val detail = state.detail ?: return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        if (detail.media.friendsAverageRating != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                val names =
                    detail.friendsRatings.take(3).joinToString(", ") { fr ->
                        fr.rating?.let { "${fr.user.name} ${it.toString().removeSuffix(".0")}" } ?: fr.user.name
                    }
                val summary =
                    buildString {
                        append("Amigos: ${detail.media.friendsAverageRating}/5")
                        if (names.isNotBlank()) append(" ($names)")
                    }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        TextButton(onClick = { showRatingDialog = true }) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = detail.myLatestRating?.let { "Minha nota: ${it.toString().removeSuffix(".0")}/5" } ?: "Avaliar")
        }
    }

    if (showRatingDialog) {
        NitroPlayWatchSessionDialog(
            title = detail.media.title,
            subtitle = "Avaliar no Diário NitroPlay",
            initialRating = detail.myLatestRating ?: 4.0,
            onDismiss = { showRatingDialog = false },
            onConfirm = { rating ->
                showRatingDialog = false
                viewModel.rateItem(item.id, detail, rating)
            },
        )
    }
}
