@file:OptIn(ExperimentalMaterial3Api::class)

package com.folio.gallery.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.folio.gallery.container
import com.folio.gallery.DiscordPresence
import com.folio.gallery.data.MediaFile
import com.folio.gallery.domain.EditParams
import com.folio.gallery.domain.ImageEdit
import com.folio.gallery.ui.components.*
import com.folio.gallery.ui.theme.LocalMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Tool(val label: String, val icon: ImageVector) {
    Crop("Crop", Icons.Rounded.Crop), Rotate("Rotate", Icons.Rounded.RotateRight),
    Light("Light", Icons.Rounded.WbSunny), Tint("Color", Icons.Rounded.Opacity),
}

private val aspects = listOf<Pair<String, Float?>>(
    "Original" to null, "1:1" to 1f, "4:5" to 0.8f, "3:4" to 0.75f, "16:9" to 16f / 9f, "9:16" to 9f / 16f,
)

@Composable
fun EditorScreen(item: MediaFile?, onClose: () -> Unit) {
    if (item == null) { LoadingState(); return }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val message = LocalMessage.current

    var params by remember { mutableStateOf(EditParams()) }
    var tool by remember { mutableStateOf(Tool.Light) }
    var showOriginal by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }

    val base by produceState<Bitmap?>(null, item.id) {
        value = withContext(Dispatchers.IO) { try { ImageEdit.decode(context, item.uri, 1_600_000L) } catch (e: Throwable) { null } }
    }
    val src = base
    val preview = remember(src, params.rotation, params.flipH, params.flipV) { src?.let { ImageEdit.transformed(it, params) } }

    fun close() { if (params.isUnchanged) onClose() else confirmDiscard = true }
    BackHandler { close() }

    fun save() {
        DiscordPresence.trackAction("Saving an Edited Photo", item.name)
        saving = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val full = ImageEdit.decode(context, item.uri, 16_000_000L) ?: return@withContext false
                    val out = ImageEdit.render(full, params)
                    val png = item.mime == "image/png"
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val name = "Folio_$stamp." + if (png) "png" else "jpg"
                    val uri = context.container.mediaOps.writeNew(name, if (png) "image/png" else "image/jpeg", false) { os ->
                        out.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, os)
                    }
                    full.recycle(); out.recycle()
                    uri != null
                } catch (e: Throwable) { false }
            }
            saving = false
            if (ok) { message("Saved a copy to Pictures/Folio. The original is unchanged"); onClose() } else message("Could not save the edited copy")
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp).heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { close() }) { Icon(Icons.Rounded.Close, "Close editor") }
            Spacer(Modifier.weight(1f))
            // Press and hold to see the original.
            Box(
                Modifier.size(48.dp).pointerInput(Unit) {
                    detectTapGestures(onPress = { showOriginal = true; tryAwaitRelease(); showOriginal = false })
                },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Compare, "Hold to compare with original") }
            IconButton(onClick = { DiscordPresence.trackAction("Resetting Photo Edits", item.name); params = EditParams() }, enabled = !params.isUnchanged) { Icon(Icons.Rounded.Restore, "Reset all changes") }
            Button(onClick = { save() }, enabled = !params.isUnchanged && !saving && src != null, shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(end = 8.dp)) {
                if (saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary) else Text("Save copy")
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            if (preview == null) CircularProgressIndicator() else {
                PreviewWithCrop(preview, params, showOriginal, tool == Tool.Crop) { params = it }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
            Column(Modifier.navigationBarsPadding().padding(top = 12.dp, bottom = 8.dp)) {
                Box(Modifier.heightIn(min = 132.dp).padding(horizontal = 20.dp)) {
                    when (tool) {
                        Tool.Crop -> CropPanel(params) { params = it }
                        Tool.Rotate -> Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            ToolButton(Icons.Rounded.RotateLeft, "Rotate left") { params = params.copy(rotation = (params.rotation + 3) % 4, cropCx = .5f, cropCy = .5f) }
                            ToolButton(Icons.Rounded.RotateRight, "Rotate right") { params = params.copy(rotation = (params.rotation + 1) % 4, cropCx = .5f, cropCy = .5f) }
                            ToolButton(Icons.Rounded.Flip, "Flip horizontally") { params = params.copy(flipH = !params.flipH) }
                            ToolButton(Icons.Rounded.Flip, "Flip vertically", rotated = true) { params = params.copy(flipV = !params.flipV) }
                        }
                        Tool.Light -> Column {
                            Adjust("Brightness", params.brightness, -1f..1f, 0f) { params = params.copy(brightness = it) }
                            Adjust("Contrast", params.contrast, 0.5f..1.5f, 1f) { params = params.copy(contrast = it) }
                            Adjust("Exposure", params.exposure, -1f..1f, 0f) { params = params.copy(exposure = it) }
                        }
                        Tool.Tint -> Adjust("Saturation", params.saturation, 0f..2f, 1f) { params = params.copy(saturation = it) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Tool.entries.forEach { t ->
                        Column(
                            Modifier.clickable { DiscordPresence.trackAction("Editing Photo · ${t.label}", item.name); tool = t }.padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(t.icon, null, tint = if (t == tool) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(t.label, style = MaterialTheme.typography.labelSmall, color = if (t == tool) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (confirmDiscard) ConfirmDialog("Discard edits?", "Your changes have not been saved.", "Discard", destructive = true, onDismiss = { confirmDiscard = false }, onConfirm = { confirmDiscard = false; onClose() })
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, rotated: Boolean = false, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
        Icon(icon, label, modifier = if (rotated) Modifier.rotate(90f) else Modifier)
    }
}


@Composable
private fun Adjust(label: String, value: Float, range: ClosedFloatingPointRange<Float>, neutral: Float, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            val pct = ((value - neutral) / (range.endInclusive - range.start) * 200).toInt()
            Text(if (pct > 0) "+$pct" else "$pct", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.height(36.dp))
    }
}

@Composable
private fun CropPanel(p: EditParams, onChange: (EditParams) -> Unit) {
    Column {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(aspects) { (label, ratio) ->
                FilterChip(selected = p.aspect == ratio, onClick = { onChange(p.copy(aspect = ratio, cropCx = .5f, cropCy = .5f)) }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(8.dp))
        Adjust("Crop size", p.cropSize, 0.2f..1f, 1f) { onChange(p.copy(cropSize = it)) }
        Text("Drag on the photo to move the crop area.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PreviewWithCrop(bitmap: Bitmap, p: EditParams, showOriginal: Boolean, cropping: Boolean, onChange: (EditParams) -> Unit) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    val filter = remember(p.brightness, p.contrast, p.saturation, p.exposure) {
        if (p.hasColorChanges) ColorFilter.colorMatrix(ColorMatrix(ImageEdit.colorMatrix(p))) else null
    }
    // Where the fitted image sits inside the box.
    val scale = if (box.width == 0) 1f else minOf(box.width.toFloat() / bitmap.width, box.height.toFloat() / bitmap.height)
    val dw = bitmap.width * scale
    val dh = bitmap.height * scale
    val left = (box.width - dw) / 2f
    val top = (box.height - dh) / 2f
    val (sw, sh) = ImageEdit.rotatedSize(bitmap.width, bitmap.height, 0)

    Box(Modifier.fillMaxSize().onSizeChanged { box = it }, contentAlignment = Alignment.Center) {
        Image(
            bitmap.asImageBitmap(), "Photo preview", Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
            colorFilter = if (showOriginal) null else filter,
        )
        if (cropping && !showOriginal && dw > 0f) {
            // The preview bitmap is already rotated/flipped, so crop maths use the preview's own shape.
            val rect = ImageEdit.cropRect(p.copy(rotation = 0), sw, sh)
            Canvas(
                Modifier.fillMaxSize().pointerInput(dw, dh) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        onChange(p.copy(cropCx = (rect[0] + rect[2]) / 2f + drag.x / dw, cropCy = (rect[1] + rect[3]) / 2f + drag.y / dh))
                    }
                }
            ) {
                val l = left + rect[0] * dw; val t = top + rect[1] * dh
                val r = left + rect[2] * dw; val b = top + rect[3] * dh
                val dim = Color.Black.copy(alpha = 0.55f)
                drawRect(dim, Offset(left, top), Size(dw, t - top))
                drawRect(dim, Offset(left, b), Size(dw, top + dh - b))
                drawRect(dim, Offset(left, t), Size(l - left, b - t))
                drawRect(dim, Offset(r, t), Size(left + dw - r, b - t))
                drawRect(Color.White, Offset(l, t), Size(r - l, b - t), style = Stroke(2.dp.toPx()))
                val third = Color.White.copy(alpha = 0.35f)
                for (i in 1..2) {
                    drawLine(third, Offset(l + (r - l) * i / 3f, t), Offset(l + (r - l) * i / 3f, b), 1.dp.toPx())
                    drawLine(third, Offset(l, t + (b - t) * i / 3f), Offset(r, t + (b - t) * i / 3f), 1.dp.toPx())
                }
            }
        }
    }
}
