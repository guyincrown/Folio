package com.folio.gallery.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlin.math.pow

/** All edit parameters. Edits are applied to a copy; the original file is never modified. */
data class EditParams(
    val rotation: Int = 0,          // quarter turns clockwise, 0..3
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val brightness: Float = 0f,     // -1..1
    val contrast: Float = 1f,       // 0.5..1.5
    val saturation: Float = 1f,     // 0..2
    val exposure: Float = 0f,       // -1..1 stops
    val aspect: Float? = null,      // crop aspect (w/h); null = keep original shape
    val cropSize: Float = 1f,       // 0.2..1 of the largest fitting crop box
    val cropCx: Float = 0.5f,       // crop centre in the rotated image, 0..1
    val cropCy: Float = 0.5f,
) {
    val hasColorChanges get() = brightness != 0f || contrast != 1f || saturation != 1f || exposure != 0f
    val hasCrop get() = aspect != null || cropSize < 0.999f
    val isUnchanged get() = this == EditParams()
}

object ImageEdit {
    /** Decodes with EXIF orientation applied, sampled down so it has at most about [maxPixels] pixels. */
    fun decode(context: Context, uri: Uri, maxPixels: Long): Bitmap? {
        val res = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        res.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while ((bounds.outWidth.toLong() / sample) * (bounds.outHeight / sample) > maxPixels) sample *= 2
        val raw = res.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val exif = try { res.openInputStream(uri)?.use { ExifInterface(it) } } catch (_: Exception) { null }
        val deg = exif?.rotationDegrees ?: 0
        val flipped = exif?.isFlipped ?: false
        if (deg == 0 && !flipped) return raw
        val m = Matrix().apply { postRotate(deg.toFloat()); if (flipped) postScale(-1f, 1f) }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also { if (it !== raw) raw.recycle() }
    }

    fun rotatedSize(w: Int, h: Int, rotation: Int) = if (rotation % 2 == 0) w to h else h to w

    /** Crop box in normalized coordinates (0..1) of the rotated image: left, top, right, bottom. */
    fun cropRect(p: EditParams, srcW: Int, srcH: Int): FloatArray {
        val (w, h) = rotatedSize(srcW, srcH, p.rotation)
        val imgAspect = w.toFloat() / h
        val r = p.aspect ?: imgAspect
        var cw: Float; var ch: Float
        if (r > imgAspect) { cw = 1f; ch = imgAspect / r } else { ch = 1f; cw = r / imgAspect }
        cw *= p.cropSize; ch *= p.cropSize
        val cx = p.cropCx.coerceIn(cw / 2, 1 - cw / 2)
        val cy = p.cropCy.coerceIn(ch / 2, 1 - ch / 2)
        return floatArrayOf(cx - cw / 2, cy - ch / 2, cx + cw / 2, cy + ch / 2)
    }

    private fun transformMatrix(p: EditParams, srcW: Int, srcH: Int, cropLeft: Float, cropTop: Float): Matrix {
        val (tw, th) = rotatedSize(srcW, srcH, p.rotation)
        return Matrix().apply {
            postTranslate(-srcW / 2f, -srcH / 2f)
            postRotate(p.rotation * 90f)
            postScale(if (p.flipH) -1f else 1f, if (p.flipV) -1f else 1f)
            postTranslate(tw / 2f - cropLeft, th / 2f - cropTop)
        }
    }

    /** Rotate/flip only (used for the on-screen preview, where colour is applied live as a filter). */
    fun transformed(src: Bitmap, p: EditParams): Bitmap {
        if (p.rotation == 0 && !p.flipH && !p.flipV) return src
        val (tw, th) = rotatedSize(src.width, src.height, p.rotation)
        val out = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, transformMatrix(p, src.width, src.height, 0f, 0f), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    fun colorMatrix(p: EditParams): FloatArray {
        val ex = 2f.pow(p.exposure)
        val cm = ColorMatrix().apply { setScale(ex, ex, ex, 1f) }
        cm.postConcat(ColorMatrix().apply { setSaturation(p.saturation) })
        val c = p.contrast
        val t = (1f - c) * 128f + p.brightness * 80f
        cm.postConcat(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f)))
        return cm.array
    }

    /** Full render: rotate, flip, crop and colour in a single pass into one new bitmap. */
    fun render(src: Bitmap, p: EditParams): Bitmap {
        val (tw, th) = rotatedSize(src.width, src.height, p.rotation)
        val n = cropRect(p, src.width, src.height)
        val rect = Rect(
            (n[0] * tw).toInt(), (n[1] * th).toInt(),
            (n[2] * tw).toInt().coerceAtMost(tw), (n[3] * th).toInt().coerceAtMost(th),
        )
        val out = Bitmap.createBitmap(rect.width().coerceAtLeast(1), rect.height().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        if (p.hasColorChanges) paint.colorFilter = ColorMatrixColorFilter(ColorMatrix(colorMatrix(p)))
        Canvas(out).drawBitmap(src, transformMatrix(p, src.width, src.height, rect.left.toFloat(), rect.top.toFloat()), paint)
        return out
    }
}
