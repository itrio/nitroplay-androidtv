package com.github.damontecres.wholphin.nitroplay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text

private val NpNavyBg = Color(0xFF0B1B36)
private val NpOrange = Color(0xFFFF9B26)
private val NpSky = Color(0xFF3C99D4)
private val NpGreen = Color(0xFF2EE58D)

private val QuickLocations = listOf("Em casa", "Sala", "Cinema", "Quarto", "Casa de amigo")
private val RatingSteps = listOf(1.0, 1.5, 2.0, 2.5, 3.0, 3.5, 4.0, 4.5, 5.0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NitroPlayWatchSessionDialog(
    title: String,
    subtitle: String? = null,
    friends: List<NpUserSummary>,
    rateOnlyMode: Boolean = false,
    initialRating: Double? = 4.0,
    onDismiss: () -> Unit,
    onConfirm: (companionIds: List<String>, location: String, rating: Double?) -> Unit,
) {
    var selectedFriends by remember { mutableStateOf(setOf<String>()) }
    var selectedLocation by remember { mutableStateOf("Em casa") }
    var selectedRating by remember { mutableStateOf(initialRating) }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(NpNavyBg, RoundedCornerShape(16.dp))
                    .border(2.dp, NpOrange.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
                    .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = if (rateOnlyMode) "⭐ Avaliar sessão compartilhada" else "🎬 Assistimos Juntos / Avaliar",
                    style = MaterialTheme.typography.titleMedium,
                    color = NpOrange,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA8C6E8),
                    )
                }

                if (!rateOnlyMode && friends.isNotEmpty()) {
                    Text(
                        text = "Quem assistiu com você? (vai para o diário deles + notificação)",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF8FD3FF),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        friends.forEach { friend ->
                            val isSelected = friend.id in selectedFriends
                            Button(
                                onClick = {
                                    selectedFriends =
                                        if (isSelected) {
                                            selectedFriends - friend.id
                                        } else {
                                            selectedFriends + friend.id
                                        }
                                },
                                colors =
                                    ButtonDefaults.colors(
                                        containerColor = if (isSelected) NpOrange else Color(0xFF173059),
                                        contentColor = if (isSelected) NpNavyBg else Color.White,
                                    ),
                            ) {
                                Text(text = if (isSelected) "✓ ${friend.name}" else friend.name)
                            }
                        }
                    }
                }

                if (!rateOnlyMode) {
                    Text(
                        text = "Onde assistiram?",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF8FD3FF),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickLocations.forEach { loc ->
                            val isSelected = selectedLocation == loc
                            Button(
                                onClick = { selectedLocation = loc },
                                colors =
                                    ButtonDefaults.colors(
                                        containerColor = if (isSelected) NpSky else Color(0xFF173059),
                                        contentColor = if (isSelected) NpNavyBg else Color.White,
                                    ),
                            ) {
                                Text(text = loc)
                            }
                        }
                    }
                }

                Text(
                    text = "Sua nota: ${selectedRating?.let { "${it} ★" } ?: "Sem nota"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = NpOrange,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RatingSteps.forEach { score ->
                        val active = selectedRating == score
                        Button(
                            onClick = { selectedRating = if (active) null else score },
                            colors =
                                ButtonDefaults.colors(
                                    containerColor = if (active) NpOrange else Color(0xFF173059),
                                    contentColor = if (active) NpNavyBg else Color.White,
                                ),
                        ) {
                            Text(text = "${score.toString().removeSuffix(".0")}★")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancelar")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            onConfirm(selectedFriends.toList(), selectedLocation, selectedRating)
                        },
                        colors =
                            ButtonDefaults.colors(
                                containerColor = NpGreen,
                                contentColor = NpNavyBg,
                            ),
                    ) {
                        Text(
                            text =
                                when {
                                    rateOnlyMode -> "Salvar Nota"
                                    selectedFriends.isNotEmpty() -> "Registrar para ${selectedFriends.size + 1}"
                                    else -> "Salvar no Diário"
                                },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
