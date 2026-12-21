package com.github.damontecres.wholphin.ui.discover

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.damontecres.wholphin.nitroplay.NitroPlayDiscoverScreen
import com.github.damontecres.wholphin.preferences.UserPreferences

@Composable
fun DiscoverPage(
    preferences: UserPreferences,
    modifier: Modifier = Modifier,
) {
    NitroPlayDiscoverScreen(modifier = modifier)
}
