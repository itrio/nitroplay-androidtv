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

private val RoomNavyBg = Color(0xFF0B1B36)
private val RoomOrange = Color(0xFFFF9B26)
private val RoomSky = Color(0xFF3C99D4)
private val RoomGreen = Color(0xFF2EE58D)

private val DeviceLocationPresets = listOf("TV da Sala", "TV do Quarto", "Sala de TV", "Casa")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NitroPlayWatchRoomDialog(
    room: NpActiveWatchRoom?,
    friends: List<NpUserSummary>,
    onSkipSolo: (customLocation: String?) -> Unit,
    onConfirmGroup: (companionIds: List<String>, customLocation: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedFriends by remember(room) {
        mutableStateOf((room?.companionUserIds ?: emptyList()).toSet())
    }
    var customLocation by remember(room) { mutableStateOf<String?>(null) }
    val currentLocationDisplay = customLocation ?: room?.locationLabel?.ifBlank { "Android TV" } ?: "Android TV"

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(RoomNavyBg, RoundedCornerShape(18.dp))
                    .border(2.dp, RoomOrange.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
                    .padding(24.dp),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "🍿 Quem está assistindo agora?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Sessão Coletiva — tudo que assistirem nesta TV será salvo automaticamente no diário e nos assistidos de todos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA8C6E8),
                )

                // Automatic device location badge + quick rename presets
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF14284B), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "📍 Local automático desta TV: $currentLocationDisplay",
                        style = MaterialTheme.typography.labelLarge,
                        color = RoomSky,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DeviceLocationPresets.forEach { preset ->
                            val isSelected = currentLocationDisplay == preset
                            Button(
                                onClick = { customLocation = preset },
                                colors =
                                    ButtonDefaults.colors(
                                        containerColor = if (isSelected) RoomSky else Color(0xFF1D3966),
                                        contentColor = if (isSelected) RoomNavyBg else Color.White,
                                    ),
                            ) {
                                Text(text = preset, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Multi-select friends
                if (friends.isNotEmpty()) {
                    Text(
                        text = "Selecione quem está com você:",
                        style = MaterialTheme.typography.labelLarge,
                        color = RoomOrange,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                        containerColor = if (isSelected) RoomOrange else Color(0xFF173059),
                                        contentColor = if (isSelected) RoomNavyBg else Color.White,
                                    ),
                            ) {
                                Text(
                                    text = if (isSelected) "✓ ${friend.name}" else friend.name,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = { onSkipSolo(customLocation) }) {
                        Text("Só eu (Pular)")
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            if (selectedFriends.isEmpty()) {
                                onSkipSolo(customLocation)
                            } else {
                                onConfirmGroup(selectedFriends.toList(), customLocation)
                            }
                        },
                        colors =
                            ButtonDefaults.colors(
                                containerColor = if (selectedFriends.isNotEmpty()) RoomGreen else RoomOrange,
                                contentColor = RoomNavyBg,
                            ),
                    ) {
                        Text(
                            text =
                                if (selectedFriends.isNotEmpty()) {
                                    "Assistir juntos (${selectedFriends.size + 1} pessoas)"
                                } else {
                                    "Continuar sozinho"
                                },
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
    }
}
