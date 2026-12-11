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
import com.folio.gallery.PresenceAction
import com.folio.gallery.ui.theme.Folio
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.Color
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
    val chev: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Folio.colors.muted) }
    val ctx = LocalContext.current
    val version = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (_: Exception) { "" } }
    fun <T> set(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T, kind: PresenceAction = PresenceAction.Settings, what: String? = null) {
        DiscordPresence.track(kind, what)
        vm.setSetting(key, value)
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomInset + 24.dp)) {
        item { FolioTopBar("Settings") }

        item { SectionLabel("Appearance") }
        item {
            SettingsCard {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Text("Theme", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("System", "Dark", "Light").forEachIndexed { i, label ->
                            FolioChip(label, s.themeMode == i, { if (s.themeMode != i) set(Keys.themeMode, i, PresenceAction.Theme, "$label theme") })
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Accent colour", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(10.dp))
                    val dark = LocalIsDark.current
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        Accents.forEachIndexed { i, a ->
                            val c = if (dark) a.dark else a.light
                            val picked = s.accent == i
                            val ring by animateDpAsState(if (picked) 3.dp else 0.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "accentRing")
                            val interaction = remember { MutableInteractionSource() }
                            Box(
                                Modifier.size(38.dp).pressBounce(interaction, 0.85f).clip(CircleShape).background(c)
                                    .then(if (ring > 0.2.dp) Modifier.border(ring, MaterialTheme.colorScheme.onBackground, CircleShape) else Modifier)
                                    .clickable(interaction, null, onClickLabel = "Use ${a.name} accent") { if (!picked) set(Keys.accent, i, PresenceAction.Theme, "${a.name} accent") },
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.animation.AnimatedVisibility(picked, enter = scaleIn(spring(dampingRatio = 0.5f, stiffness = 600f)) + fadeIn(), exit = scaleOut() + fadeOut()) {
                                    Icon(Icons.Rounded.Check, "${a.name}, selected", Modifier.size(18.dp), tint = if (dark) Color.Black else Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { SectionLabel("Grid") }
        item {
            SettingsCard {
                Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Columns", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        AnimatedContent(s.columns, transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) }, label = "cols") {
                            Text("$it", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Slider(
                        value = s.columns.toFloat(),
                        onValueChange = { v -> val n = v.toInt(); if (n != s.columns) set(Keys.columns, n, PresenceAction.ViewMode, "$n columns") },
                        valueRange = 2f..6f, steps = 3,
                        colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.onSurface, activeTrackColor = MaterialTheme.colorScheme.onSurface, inactiveTrackColor = Folio.colors.tileHigh),
                    )
                    Text("Thumbnail quality", style = MaterialTheme.typography.bodyLarge)
                    Text("Sharper thumbnails use more memory while scrolling.", style = MaterialTheme.typography.bodySmall, color = Folio.colors.muted)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Fast", "Balanced", "Sharp").forEachIndexed { i, label ->
                            FolioChip(label, s.quality == i, { if (s.quality != i) set(Keys.quality, i, what = "$label thumbnails") })
                        }
                    }
                }
            }
        }

        item { SectionLabel("Feel") }
        item {
            SettingsCard {
                SettingsRow(Icons.Rounded.Animation, "Animations", "Screen transitions and motion effects", trailing = { FolioSwitch(s.animations) { set(Keys.animations, it) } })
                SettingsRow(Icons.Rounded.Vibration, "Haptic feedback", "A small tick when you start selecting", trailing = { FolioSwitch(s.haptics) { set(Keys.haptics, it) } })
            }
        }

        item { SectionLabel("Discord") }
        item {
            SettingsCard {
                SettingsRow(Icons.Rounded.SportsEsports, "Rich Presence", "Show what you are doing in Folio on Discord", trailing = {
                    FolioSwitch(s.discordPresence) { DiscordPresence.track(PresenceAction.Settings, "Discord Rich Presence"); vm.setSetting(Keys.discordPresence, it) }
                })
                androidx.compose.animation.AnimatedVisibility(s.discordPresence, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    SettingsRow(Icons.Rounded.Badge, "Show file names", "Private album items are never shown", trailing = {
                        FolioSwitch(s.discordFileNames) { set(Keys.discordFileNames, it) }
                    })
                }
            }
        }

        item { SectionLabel("Privacy and storage") }
        item {
            SettingsCard {
                SettingsRow(Icons.Rounded.Lock, "Private album", "Encrypted, locked behind your screen lock", { onNavigate("vault") }, trailing = chev)
                SettingsRow(Icons.Rounded.History, "Clear search history", "Recent searches are stored only on this phone", { confirmClear = true })
                SettingsRow(Icons.Rounded.RestoreFromTrash, "Recently deleted", null, { onNavigate("trash") }, trailing = chev)
                SettingsRow(Icons.Rounded.ContentCopy, "Find duplicates", "Compares file contents with SHA-256", { onNavigate("duplicates") }, trailing = chev)
                SettingsRow(Icons.Rounded.Storage, "Storage", null, { onNavigate("storage") }, trailing = chev)
                SettingsRow(Icons.Rounded.Shield, "Privacy policy", null, { onNavigate("privacy") }, trailing = chev)
            }
        }

        item { SectionLabel("About") }
        item {
            SettingsCard {
                SettingsRow(Icons.Rounded.Face, "Developer", "IsDivReal", { onNavigate("about") }, trailing = chev)
                SettingsRow(Icons.Rounded.Forum, "Discord community", DISCORD_URL, { openUrl(ctx, DISCORD_URL) { message("No browser available") } })
                SettingsRow(Icons.Rounded.Description, "Open-source licenses", null, { onNavigate("licenses") }, trailing = chev)
                SettingsRow(Icons.Rounded.Info, "Version", version)
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                FolioLogo(40.dp)
                Spacer(Modifier.height(8.dp))
                Text("Folio $version", style = MaterialTheme.typography.labelMedium, color = Folio.colors.muted)
            }
        }
    }

    if (confirmClear) ConfirmDialog("Clear search history?", "Your recent searches will be removed from this phone.", "Clear", onDismiss = { confirmClear = false }, onConfirm = { vm.clearSearches(); confirmClear = false; message("Search history cleared") })
}

/** Mochy AppSwitch colours: white thumb on a bright track when on, muted when off. */
@Composable
fun FolioSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Switch(
        checked, onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.surface, checkedTrackColor = MaterialTheme.colorScheme.onSurface,
            uncheckedThumbColor = Folio.colors.muted, uncheckedTrackColor = Folio.colors.tileHigh, uncheckedBorderColor = Color.Transparent,
        ),
    )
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
            FolioButton("Join the Discord community", { openUrl(ctx, DISCORD_URL) { message("No browser available") } }, icon = Icons.Rounded.Forum)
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
        "Internet use" to "Folio only uses the network for optional Discord Rich Presence, which tells Discord what you are doing in Folio (for example \"Viewing a Photo\" and, if you allow it, the file name). Your photos are never uploaded. Private album activity always shows only \"Private Activity\". Turn Rich Presence off in Settings and Folio sends nothing.",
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
