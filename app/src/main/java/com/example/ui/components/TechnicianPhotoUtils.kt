package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_PHOTO_DIMENSION_PX = 160
private const val MAX_DATA_URL_LENGTH = 32_000

suspend fun encodePickedTechnicianPhotoToDataUrl(
  context: Context,
  uri: Uri,
): String? = withContext(Dispatchers.IO) {
  runCatching {
    val resolver = context.applicationContext.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

    var sampleSize = 1
    while (
      bounds.outWidth / sampleSize > MAX_PHOTO_DIMENSION_PX * 2 ||
      bounds.outHeight / sampleSize > MAX_PHOTO_DIMENSION_PX * 2
    ) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = resolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, decodeOpts)
    } ?: return@runCatching null

    val scale = minOf(
      MAX_PHOTO_DIMENSION_PX.toFloat() / decoded.width.coerceAtLeast(1),
      MAX_PHOTO_DIMENSION_PX.toFloat() / decoded.height.coerceAtLeast(1),
      1f,
    )
    val targetWidth = (decoded.width * scale).toInt().coerceAtLeast(1)
    val targetHeight = (decoded.height * scale).toInt().coerceAtLeast(1)
    val scaled =
      if (targetWidth != decoded.width || targetHeight != decoded.height) {
        Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true)
      } else {
        decoded
      }

    var quality = 70
    var dataUrl = ""
    while (quality >= 30) {
      val baos = ByteArrayOutputStream()
      scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
      val candidate = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
      if (candidate.length <= MAX_DATA_URL_LENGTH) {
        dataUrl = candidate
        break
      }
      quality -= 15
    }
    if (scaled !== decoded) {
      scaled.recycle()
    }
    decoded.recycle()
    dataUrl.takeIf { it.isNotBlank() }
  }.getOrNull()
}

fun decodeTechnicianPhotoDataUrl(photoUrl: String): ImageBitmap? {
  val trimmed = photoUrl.trim()
  if (!trimmed.startsWith("data:image", ignoreCase = true)) return null
  val base64Part = trimmed.substringAfter("base64,", missingDelimiterValue = "")
  if (base64Part.isBlank()) return null
  return runCatching {
    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
  }.getOrNull()
}
