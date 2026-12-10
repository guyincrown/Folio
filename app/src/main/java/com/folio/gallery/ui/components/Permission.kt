package com.folio.gallery.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class PermissionActions(val request: () -> Unit, val openSettings: () -> Unit, val deniedBefore: Boolean)

val LocalPermissionActions = staticCompositionLocalOf { PermissionActions({}, {}, false) }

@Composable
fun PermissionScreen(modifier: Modifier = Modifier) {
    val p = LocalPermissionActions.current
    Column(modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        EmptyState(
            icon = Icons.Rounded.PhotoLibrary,
            title = "Let Folio see your photos",
            body = "Folio reads the photos and videos on this device to show them here. " +
                "Everything stays on your phone, and Folio has no internet access at all.",
            modifier = Modifier.weight(1f, fill = false),
            actionLabel = if (p.deniedBefore) "Open app settings" else "Allow access",
            onAction = if (p.deniedBefore) p.openSettings else p.request,
        )
        if (p.deniedBefore) {
            Text(
                "Turn on Photos and videos under Permissions.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/** Android 14+: the user granted access to selected photos only. */
@Composable
fun LimitedAccessBanner(modifier: Modifier = Modifier) {
    val p = LocalPermissionActions.current
    Surface(
        modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
        shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Folio can only see the photos you selected.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
            )
            TextButton(onClick = p.request) { Text("Select more") }
            TextButton(onClick = p.openSettings) { Text("Allow all") }
        }
    }
}
