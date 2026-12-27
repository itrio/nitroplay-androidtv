package com.github.damontecres.wholphin.nitroplay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.surfaceColorAtElevation
import com.github.damontecres.wholphin.ui.components.Button
import com.github.damontecres.wholphin.ui.components.TextButton

private val RatingSteps = listOf(1.0, 1.5, 2.0, 2.5, 3.0, 3.5, 4.0, 4.5, 5.0)

/**
 * Native Wholphin-styled star rating dialog (zero manual location/date forms).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NitroPlayWatchSessionDialog(
    title: String,
    subtitle: String? = null,
    initialRating: Double? = 4.0,
    onDismiss: () -> Unit,
    onConfirm: (rating: Double?) -> Unit,
) {
    var selectedRating by remember { mutableStateOf(initialRating) }

    Dialog(onDismissRequest = onDismiss) {
        val elevation = 3.dp
        val containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(elevation)

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .shadow(elevation = elevation, shape = RoundedCornerShape(28.dp))
                    .graphicsLayer {
                        clip = true
                        shape = RoundedCornerShape(28.dp)
                    }.drawBehind { drawRect(color = containerColor) }
                    .padding(24.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text =
                    selectedRating?.let {
                        "Nota selecionada: ${it.toString().removeSuffix(".0")}/5"
                    } ?: "Selecione uma nota",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RatingSteps.forEach { score ->
                    val active = selectedRating == score
                    Button(
                        onClick = { selectedRating = if (active) null else score },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors =
                            if (active) {
                                ClickableSurfaceDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    focusedContainerColor = MaterialTheme.colorScheme.onSurface,
                                    focusedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
                                )
                            } else {
                                ClickableSurfaceDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                                    contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    focusedContainerColor = MaterialTheme.colorScheme.onSurface,
                                    focusedContentColor = MaterialTheme.colorScheme.inverseOnSurface,
                                )
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = score.toString().removeSuffix(".0"))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(text = "Pular")
                }
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = { onConfirm(selectedRating) },
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Text(text = "Salvar avaliação")
                }
            }
        }
    }
}
