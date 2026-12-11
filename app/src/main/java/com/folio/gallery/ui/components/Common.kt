@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.folio.gallery.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.gallery.R
import com.folio.gallery.ui.theme.Folio
import com.folio.gallery.ui.theme.FolioShape
import com.folio.gallery.ui.theme.LocalSettings
import kotlinx.coroutines.delay

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Returns a function that performs a light haptic tick when the user enabled haptics. */
@Composable
fun rememberHaptic(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    val enabled = LocalSettings.current.haptics
    return remember(haptic, enabled) {
        val tick: () -> Unit = { if (enabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
        tick
    }
}

/** The rainbow Folio mark, decoded from a small copy so headers never hold a full-size bitmap. */
@Composable
fun FolioLogo(size: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.folio_logo_small), "Folio", modifier.size(size).clip(RoundedCornerShape(size * 0.28f)))
}

/** Round 40dp action button with Mochy's press bounce. */
@Composable
fun FolioIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = true,
    tint: Color = LocalContentColor.current,
    size: Dp = 40.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier.size(size)
            .pressBounce(interaction, 0.86f)
            .clip(CircleShape)
            .background(if (filled) Folio.colors.field else Color.Transparent)
            .clickable(interaction, ripple(bounded = true), enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, Modifier.size(size * 0.5f), tint = if (enabled) tint else tint.copy(alpha = 0.38f))
    }
}

/** Shared header: large editorial title (Mochy NavigationTitle), round actions, back as a round button. */
@Composable
fun FolioTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth()
            .statusBarsPadding()
            .padding(start = if (onBack == null) 20.dp else 12.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)
            .heightIn(min = 60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            FolioIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
            Spacer(Modifier.width(12.dp))
        } else {
            FolioLogo(30.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.Center) {
            Text(
                title,
                style = if (onBack == null) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                AnimatedContent(subtitle, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "subtitle") { s ->
                    Text(s, style = MaterialTheme.typography.labelMedium, color = Folio.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { actions() }
    }
}

@Composable
fun SelectionTopBar(count: Int, total: Int, onClose: () -> Unit, onToggleAll: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp).heightIn(min = 60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FolioIconButton(Icons.Rounded.Close, "Cancel selection", onClose)
        Spacer(Modifier.width(12.dp))
        AnimatedContent(
            count, Modifier.weight(1f),
            transitionSpec = {
                val up = targetState > initialState
                (slideInVertically { if (up) it else -it } + fadeIn(tween(160))) togetherWith
                    (slideOutVertically { if (up) -it else it } + fadeOut(tween(120)))
            },
            label = "selectionCount",
        ) { n -> Text("$n selected", style = MaterialTheme.typography.headlineSmall) }
        val all = count >= total && total > 0
        FolioIconButton(if (all) Icons.Rounded.Deselect else Icons.Rounded.SelectAll, if (all) "Deselect all" else "Select all", onToggleAll)
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 36.dp).revealOnAppear(title),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(80.dp).clip(CircleShape).background(Folio.colors.field), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(34.dp), tint = Folio.colors.muted)
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Folio.colors.muted, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(24.dp))
            FolioButton(actionLabel, onAction)
        }
    }
}

/** Spinner that only appears if loading takes longer than a moment, so fast loads never flash. */
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(220); show = true }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AnimatedVisibility(show, enter = fadeIn(tween(240))) {
            CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Mochy's primary pill button: solid, high contrast, bouncing on press. */
@Composable
fun FolioButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick, enabled = enabled, interactionSource = interaction,
        modifier = modifier.heightIn(min = 48.dp).pressBounce(interaction, 0.94f),
        shape = FolioShape.pill,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface, contentColor = MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/** Selectable pill chip in Mochy's ChipsRow style. */
@Composable
fun FolioChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val bg by androidx.compose.animation.animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onSurface else Folio.colors.field, tween(200), label = "chipBg",
    )
    val fg by androidx.compose.animation.animateColorAsState(
        if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface, tween(200), label = "chipFg",
    )
    Box(
        modifier.pressBounce(interaction, 0.92f).clip(FolioShape.pill).background(bg)
            .clickable(interaction, ripple(), role = Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) { Text(label, style = MaterialTheme.typography.labelLarge, color = fg) }
}

/** Search field: Mochy SearchColors.Field that brightens to FieldFocused. */
@Composable
fun FolioSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
    onClear: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val container by androidx.compose.animation.animateColorAsState(
        if (focused) Folio.colors.fieldFocused else Folio.colors.field, tween(200), label = "searchField",
    )
    TextField(
        value = value, onValueChange = onValueChange, singleLine = true,
        placeholder = { Text(placeholder, color = Folio.colors.placeholder) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Folio.colors.muted) },
        trailingIcon = {
            AnimatedVisibility(value.isNotEmpty(), enter = fadeIn() + androidx.compose.animation.scaleIn(), exit = fadeOut() + androidx.compose.animation.scaleOut()) {
                IconButton(onClick = { (onClear ?: { onValueChange("") })() }) { Icon(Icons.Rounded.Close, "Clear search") }
            }
        },
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp)
            .onFocusChanged { focused = it.isFocused },
        shape = FolioShape.pill,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
            focusedContainerColor = container, unfocusedContainerColor = container,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = FolioShape.cardLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium, color = Folio.colors.muted) },
        confirmButton = {
            TextButton(onClick = onConfirm, shape = FolioShape.pill) {
                Text(confirmLabel, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, shape = FolioShape.pill) { Text("Cancel", color = Folio.colors.muted) } },
    )
}

@Composable
fun NameDialog(title: String, initial: String, confirmLabel: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = FolioShape.cardLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            TextField(
                value = name, onValueChange = { if (it.length <= 40) name = it },
                singleLine = true, shape = FolioShape.card, placeholder = { Text("Name", color = Folio.colors.placeholder) },
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = Folio.colors.fieldFocused, unfocusedContainerColor = Folio.colors.field,
                ),
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name.trim()) }, shape = FolioShape.pill) {
                Text(confirmLabel, color = if (name.isNotBlank()) MaterialTheme.colorScheme.onSurface else Folio.colors.placeholder)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, shape = FolioShape.pill) { Text("Cancel", color = Folio.colors.muted) } },
    )
}

/** Bottom sheet with Folio's surface, corners and handle. */
@Composable
fun FolioSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = FolioShape.sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(width = 36.dp, height = 4.dp).clip(FolioShape.pill).background(Folio.colors.placeholder.copy(alpha = 0.5f)))
        },
        content = content,
    )
}

/** Section label used above settings groups and lists. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge, color = Folio.colors.muted,
    )
}

/** Mochy SettingsGroup (Grouped): rows share one 28dp card on the field surface. */
@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(FolioShape.cardLarge).background(Folio.colors.field).padding(vertical = 6.dp),
        content = content,
    )
}

@Composable
fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(22.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Folio.colors.tileHigh), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Folio.colors.muted)
        }
        if (trailing != null) { Spacer(Modifier.width(12.dp)); trailing() }
    }
}

/** Small tag used to be explicit about things that are NOT folders on disk. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.clip(RoundedCornerShape(8.dp)).background(Folio.colors.tileHigh).padding(horizontal = 7.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall, color = Folio.colors.muted,
    )
}

fun Modifier.a11y(description: String): Modifier = semantics { contentDescription = description }
