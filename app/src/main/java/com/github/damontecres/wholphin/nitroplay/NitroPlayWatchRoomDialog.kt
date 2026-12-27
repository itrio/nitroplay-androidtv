package com.github.damontecres.wholphin.nitroplay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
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
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import androidx.tv.material3.surfaceColorAtElevation
import com.github.damontecres.wholphin.ui.components.Button
import com.github.damontecres.wholphin.ui.components.TextButton
import com.github.damontecres.wholphin.ui.preferences.SwitchColors

@Composable
fun NitroPlayWatchRoomDialog(
    room: NpActiveWatchRoom?,
    friends: List<NpUserSummary>,
    openedAutomatically: Boolean,
    onSkipSolo: (disableFuturePrompts: Boolean) -> Unit,
    onConfirmGroup: (companionIds: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedFriends by remember(room) {
        mutableStateOf((room?.companionUserIds ?: emptyList()).toSet())
    }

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
                text = "Quem está assistindo?",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "O que vocês assistirem entra automaticamente no diário de todos os marcados.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (friends.isEmpty()) {
                Text(
                    text = "Nenhum outro usuário encontrado neste servidor.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.heightIn(max = 260.dp),
                ) {
                    items(friends, key = { it.id }) { friend ->
                        val isSelected = friend.id in selectedFriends
                        ListItem(
                            selected = isSelected,
                            onClick = {
                                selectedFriends =
                                    if (isSelected) {
                                        selectedFriends - friend.id
                                    } else {
                                        selectedFriends + friend.id
                                    }
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                )
                            },
                            headlineContent = {
                                Text(text = friend.name)
                            },
                            trailingContent = {
                                Switch(
                                    checked = isSelected,
                                    onCheckedChange = {
                                        selectedFriends =
                                            if (isSelected) {
                                                selectedFriends - friend.id
                                            } else {
                                                selectedFriends + friend.id
                                            }
                                    },
                                    colors = SwitchColors(),
                                )
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onSkipSolo(false) },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(text = "Só eu")
                    }
                    if (openedAutomatically) {
                        TextButton(
                            onClick = { onSkipSolo(true) },
                        ) {
                            Text(text = "Não perguntar ao abrir")
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = {
                        if (selectedFriends.isEmpty()) {
                            onSkipSolo(false)
                        } else {
                            onConfirmGroup(selectedFriends.toList())
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Text(
                        text =
                            if (selectedFriends.isNotEmpty()) {
                                "Confirmar (${selectedFriends.size + 1})"
                            } else {
                                "Continuar"
                            },
                    )
                }
            }
        }
    }
}
