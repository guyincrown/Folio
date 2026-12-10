@file:OptIn(ExperimentalMaterial3Api::class)

package com.folio.gallery.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.gallery.R
import com.folio.gallery.DiscordPresence
import com.folio.gallery.data.prefs.Keys
import com.folio.gallery.ui.components.*
import com.folio.gallery.ui.theme.Accents
import com.folio.gallery.ui.theme.LocalIsDark
import com.folio.gallery.ui.theme.LocalMessage
import com.folio.gallery.ui.theme.LocalSettings
import com.folio.gallery.ui.vm.LibraryViewModel

const val DISCORD_URL = "https://discord.gg/xKRhDPcRu"

@Composable
fun SettingsScreen(vm: LibraryViewModel, bottomInset: Dp, onNavigate: (String) -> Unit) {
    val s = LocalSettings.current
    val message = LocalMessage.current
    var confirmClear by remember { mutableStateOf(false) }
    val chev: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomInset + 24.dp)) {
        item { FolioTopBar("Settings") }

        item { SectionLabel("Appearance") }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("System", "Dark", "Light").forEachIndexed { i, label ->
                        SegmentedButton(selected = s.themeMode == i, onClick = { DiscordPresence.trackAction("Changing Appearance", "$label theme"); vm.setSetting(Keys.themeMode, i) }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(label) }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text("Accent colour", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                val dark = LocalIsDark.current
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Accents.forEachIndexed { i, a ->
                        val c = if (dark) a.dark else a.light
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(c)
                                .then(if (s.accent == i) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape) else Modifier)
                                .clickable(onClickLabel = "Use ${a.name} accent") { DiscordPresence.trackAction("Customizing Folio", "${a.name} accent"); vm.setSetting(Keys.accent, i) },
                            contentAlignment = Alignment.Center,
                        ) { if (s.accent == i) Icon(Icons.Rounded.Check, "${a.name}, selected", tint = MaterialTheme.colorScheme.onPrimary) }
                    }
                }
            }
        }

        item { SectionLabel("Grid") }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("Columns: ${s.columns}", style = MaterialTheme.typography.bodyLarge)
                Slider(value = s.columns.toFloat(), onValueChange = { DiscordPresence.trackAction("Customizing Photo Grid", "${it.toInt()} columns"); vm.setSetting(Keys.columns, it.toInt()) }, valueRange = 2f..6f, steps = 3)
                Text("Thumbnail quality", style = MaterialTheme.typography.bodyLarge)
                Text("Sharper thumbnails use more memory while scrolling.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Fast", "Balanced", "Sharp").forEachIndexed { i, label ->
                        SegmentedButton(selected = s.quality == i, onClick = { DiscordPresence.trackAction("Adjusting Photo Quality", "$label thumbnails"); vm.setSetting(Keys.quality, i) }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(label) }
                    }
                }
            }
        }

        item { SectionLabel("Feel") }
        item { SettingsRow(Icons.Rounded.Animation, "Animations", "Screen transitions and selection effects", trailing = { Switch(s.animations, { DiscordPresence.trackAction("Customizing Folio", if (it) "Animations enabled" else "Animations disabled"); vm.setSetting(Keys.animations, it) }) }) }
        item { SettingsRow(Icons.Rounded.Vibration, "Haptic feedback", "A small tick when you start selecting", trailing = { Switch(s.haptics, { DiscordPresence.trackAction("Customizing Folio", if (it) "Haptic feedback enabled" else "Haptic feedback disabled"); vm.setSetting(Keys.haptics, it) }) }) }
        item { SettingsRow(Icons.Rounded.Share, "Discord Rich Presence", "Show what you are doing in Folio", trailing = { Switch(s.discordPresence, { DiscordPresence.trackAction("Discord Rich Presence", if (it) "Presence enabled" else "Presence disabled"); vm.setSetting(Keys.discordPresence, it) }) }) }

        item { SectionLabel("Privacy and storage") }
        item { SettingsRow(Icons.Rounded.Lock, "Private album", "Encrypted, locked behind your screen lock", { onNavigate("vault") }, trailing = chev) }
        item { SettingsRow(Icons.Rounded.History, "Clear search history", "Recent searches are stored only on this phone", { confirmClear = true }) }
        item { SettingsRow(Icons.Rounded.RestoreFromTrash, "Recently deleted", null, { onNavigate("trash") }, trailing = chev) }
        item { SettingsRow(Icons.Rounded.ContentCopy, "Find duplicates", "Compares file contents with SHA-256", { onNavigate("duplicates") }, trailing = chev) }
        item { SettingsRow(Icons.Rounded.Storage, "Storage", null, { onNavigate("storage") }, trailing = chev) }
        item { SettingsRow(Icons.Rounded.Shield, "Privacy policy", null, { onNavigate("privacy") }, trailing = chev) }

        item { SectionLabel("About") }
        item { SettingsRow(Icons.Rounded.Face, "Developer", "IsDivReal", { onNavigate("about") }, trailing = chev) }
        item {
            val ctx = LocalContext.current
            SettingsRow(Icons.Rounded.Forum, "Discord community", DISCORD_URL, { openUrl(ctx, DISCORD_URL) { message("No browser available") } })
        }
        item { SettingsRow(Icons.Rounded.Description, "Open-source licenses", null, { onNavigate("licenses") }, trailing = chev) }
        item {
            val ctx = LocalContext.current
            val version = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (_: Exception) { "" } }
            SettingsRow(Icons.Rounded.Info, "Version", version)
        }
    }

    if (confirmClear) ConfirmDialog("Clear search history?", "Your recent searches will be removed from this phone.", "Clear", onDismiss = { confirmClear = false }, onConfirm = { vm.clearSearches(); confirmClear = false; message("Search history cleared") })
}

fun openUrl(ctx: android.content.Context, url: String, onFail: () -> Unit) {
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) { onFail() }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val message = LocalMessage.current
    val version = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (_: Exception) { "" } }
    Column(Modifier.fillMaxSize()) {
        FolioTopBar("Developer", onBack = onBack)
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.dev_avatar), "IsDivReal profile picture",
                Modifier.size(112.dp).clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape), contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(16.dp))
            Text("IsDivReal", style = MaterialTheme.typography.headlineSmall)
            Text("Independent developer of Folio", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))
            Button(onClick = { openUrl(ctx, DISCORD_URL) { message("No browser available") } }, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.Forum, null); Spacer(Modifier.width(8.dp)); Text("Join the Discord community")
            }
            Spacer(Modifier.height(8.dp))
            Text(DISCORD_URL, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(32.dp))
            Text("Folio $version", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Free and works fully offline. No ads, no accounts, no tracking.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val points = listOf(
        "Your photos stay on your phone" to "Folio reads your photos and videos through Android's media library so it can show them. It never uploads them anywhere.",
        "No internet access" to "Folio does not request the internet permission. It cannot send data off your device. The Discord link opens in your browser only when you tap it.",
        "No tracking" to "No analytics, no ads, no accounts and no crash reporters are built in.",
        "What Folio stores on the phone" to "Your settings, favorites, collections, recent searches, and the encrypted private album. This data lives in Folio's private storage and is excluded from Android backups.",
        "Private album" to "File contents are encrypted with AES-256-GCM. Each file has its own key, and those keys are protected by a key that stays inside the Android Keystore. Names are encrypted too. Image sizes and types are kept in Folio's private database unencrypted. The album opens only after fingerprint, face or screen lock, locks whenever you leave the app, and blocks screenshots while open.",
        "What the private album cannot do" to "If you uninstall Folio or clear its data, the encryption key and private files are gone and cannot be recovered. Folio cannot protect against someone who knows your screen lock, or a phone that is already compromised.",
        "Deleting" to "Folio never deletes anything on its own. Android asks you to confirm every deletion. On Android 11 and newer deleted items go to Recently deleted first.",
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item { FolioTopBar("Privacy policy", onBack = onBack) }
        points.forEach { (t, b) ->
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Text(t, style = MaterialTheme.typography.titleMedium)
                    Text(b, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val libs = listOf(
        "Jetpack Compose, Material 3, Navigation, Lifecycle, Activity, Core, Fragment, DataStore, Room, Biometric, ExifInterface, Core SplashScreen" to "Google / AndroidX, Apache License 2.0",
        "Material Icons (Rounded)" to "Google, Apache License 2.0",
        "Media3 (ExoPlayer, UI, DataSource)" to "Google / AndroidX, Apache License 2.0",
        "Coil and Coil Video" to "Coil Contributors, Apache License 2.0",
        "Kotlin and kotlinx.coroutines" to "JetBrains, Apache License 2.0",
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item { FolioTopBar("Open-source licenses", onBack = onBack) }
        libs.forEach { (n, l) ->
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Text(n, style = MaterialTheme.typography.bodyLarge)
                    Text(l, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Text("The full license text is at apache.org/licenses/LICENSE-2.0 and in the THIRD_PARTY_LICENSES.md file in the source repository.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp)) }
    }
}
