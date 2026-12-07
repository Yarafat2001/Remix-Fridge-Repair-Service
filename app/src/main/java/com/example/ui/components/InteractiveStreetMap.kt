package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.ParvezServiceCatalog
import com.example.ui.i18n.AppLanguage
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

object StreetMapProjection {
  fun clampToBangladesh(lat: Double, lng: Double): Pair<Double, Double> =
    lat.coerceIn(ParvezServiceCatalog.BD_MIN_LAT, ParvezServiceCatalog.BD_MAX_LAT) to
      lng.coerceIn(ParvezServiceCatalog.BD_MIN_LNG, ParvezServiceCatalog.BD_MAX_LNG)

  fun latLngToNormalized(lat: Double, lng: Double): Pair<Double, Double> {
    val clampedLat = lat.coerceIn(-85.0511, 85.0511)
    val nx = ((lng + 180.0) / 360.0).coerceIn(0.0, 1.0)
    val latRad = Math.toRadians(clampedLat)
    val ny = ((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0).coerceIn(0.0, 1.0)
    return nx to ny
  }

  fun normalizedToLatLng(nx: Double, ny: Double): Pair<Double, Double> {
    val wrappedX = nx.coerceIn(0.0, 1.0)
    val clampedY = ny.coerceIn(0.0, 1.0)
    val lng = wrappedX * 360.0 - 180.0
    val latRad = atan(sinh(PI * (1.0 - 2.0 * clampedY)))
    val lat = Math.toDegrees(latRad)
    return clampToBangladesh(lat, lng)
  }

  fun panByScreenDelta(
    centerLat: Double,
    centerLng: Double,
    deltaX: Float,
    deltaY: Float,
    zoom: Float,
    tileDisplayPx: Float,
  ): Pair<Double, Double> {
    val worldSize = tileDisplayPx.toDouble() * 2.0.pow(zoom.toDouble())
    if (worldSize <= 0.0) return clampToBangladesh(centerLat, centerLng)
    val (nx, ny) = latLngToNormalized(centerLat, centerLng)
    val nextNx = nx - deltaX.toDouble() / worldSize
    val nextNy = ny - deltaY.toDouble() / worldSize
    return normalizedToLatLng(nextNx, nextNy)
  }

  fun screenOffsetToLatLng(
    centerLat: Double,
    centerLng: Double,
    tapX: Float,
    tapY: Float,
    viewportWidth: Float,
    viewportHeight: Float,
    zoom: Float,
    tileDisplayPx: Float,
  ): Pair<Double, Double> {
    val worldSize = tileDisplayPx.toDouble() * 2.0.pow(zoom.toDouble())
    if (worldSize <= 0.0) return clampToBangladesh(centerLat, centerLng)
    val (nx, ny) = latLngToNormalized(centerLat, centerLng)
    val nextNx = nx + (tapX - viewportWidth / 2f).toDouble() / worldSize
    val nextNy = ny + (tapY - viewportHeight / 2f).toDouble() / worldSize
    return normalizedToLatLng(nextNx, nextNy)
  }

  fun latLngToScreenOffset(
    targetLat: Double,
    targetLng: Double,
    centerLat: Double,
    centerLng: Double,
    viewportWidth: Float,
    viewportHeight: Float,
    zoom: Float,
    tileDisplayPx: Float,
  ): Offset {
    val worldSize = tileDisplayPx.toDouble() * 2.0.pow(zoom.toDouble())
    val (cx, cy) = latLngToNormalized(centerLat, centerLng)
    val (tx, ty) = latLngToNormalized(targetLat, targetLng)
    val dx = ((tx - cx) * worldSize).toFloat()
    val dy = ((ty - cy) * worldSize).toFloat()
    return Offset(viewportWidth / 2f + dx, viewportHeight / 2f + dy)
  }

  fun fitZoomForPair(
    lat1: Double,
    lng1: Double,
    lat2: Double,
    lng2: Double,
  ): Float {
    val km = ParvezServiceCatalog.haversineKm(lat1, lng1, lat2, lng2)
    return when {
      km < 0.8 -> 15.5f
      km < 2.2 -> 14.5f
      km < 5.0 -> 13.5f
      km < 12.0 -> 12.5f
      else -> 11.5f
    }
  }
}

private object StreetTileCache {
  private val memoryCache = LruCache<String, ImageBitmap>(160)
  private val networkSemaphore = Semaphore(8)
  private val inFlight = mutableSetOf<String>()

  fun getFromMemory(key: String): ImageBitmap? = memoryCache.get(key)

  suspend fun loadTile(context: Context, z: Int, x: Int, y: Int): ImageBitmap? {
    val key = "$z/$x/$y"
    memoryCache.get(key)?.let { return it }

    val shouldFetch = synchronized(inFlight) {
      if (inFlight.contains(key)) false
      else {
        inFlight.add(key)
        true
      }
    }
    if (!shouldFetch) return null

    return try {
      withContext(Dispatchers.IO) {
        val cacheDir = File(context.cacheDir, "street_tiles_v3/$z/$x")
        val diskFile = File(cacheDir, "$y.png")
        if (diskFile.exists() && diskFile.length() > 128L) {
          val bytes = runCatching { diskFile.readBytes() }.getOrNull()
          val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
          if (bmp != null) {
            memoryCache.put(key, bmp)
            return@withContext bmp
          }
        }

        val osmSub = listOf("a", "b", "c")[(x + y) % 3]
        val urls = listOf(
          "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/$z/$y/$x",
          "https://tile.openstreetmap.org/$z/$x/$y.png",
          "https://$osmSub.tile.openstreetmap.fr/hot/$z/$x/$y.png",
        )
        for (urlStr in urls) {
          val bytes = networkSemaphore.withPermit { downloadTileBytes(urlStr) }
          if (bytes != null && bytes.size > 128) {
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            if (bmp != null) {
              runCatching {
                cacheDir.mkdirs()
                diskFile.writeBytes(bytes)
              }
              memoryCache.put(key, bmp)
              return@withContext bmp
            }
          }
        }
        null
      }
    } finally {
      synchronized(inFlight) {
        inFlight.remove(key)
      }
    }
  }

  private fun downloadTileBytes(urlStr: String): ByteArray? =
    runCatching {
      val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
        connectTimeout = 2_500
        readTimeout = 3_500
        setRequestProperty(
          "User-Agent",
          "ParvezRefrigerationAndroid/1.0 (+https://parvez-refrigeration.app)",
        )
        setRequestProperty("Accept", "image/png,image/*;q=0.8")
      }
      try {
        if (conn.responseCode in 200..299) {
          conn.inputStream.use { it.readBytes() }
        } else {
          null
        }
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
}

@Composable
fun InteractiveStreetMap(
  pinLat: Double,
  pinLng: Double,
  language: AppLanguage,
  modifier: Modifier = Modifier,
  interactivePicker: Boolean = false,
  secondaryPinLatLng: Pair<Double, Double>? = null,
  originLatLng: Pair<Double, Double>? = null,
  pinLabel: String = "",
  secondaryPinLabel: String = "",
  testTagPrefix: String = "interactive_street_map",
  onTouchActiveChanged: (Boolean) -> Unit = {},
  onLocationPicked: ((Double, Double) -> Unit)? = null,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val tileDisplayPx = with(density) { 256.dp.toPx() }
  val viewConfig = LocalViewConfiguration.current
  val tileFetchScope = rememberCoroutineScope()
  val latestOnTouchActiveChanged by rememberUpdatedState(onTouchActiveChanged)
  val latestOnLocationPicked by rememberUpdatedState(onLocationPicked)

  val techLogoBitmap = remember(context) {
    BitmapFactory.decodeResource(
      context.resources,
      com.example.R.drawable.ic_technician_logo_marker,
    )?.asImageBitmap()
  }

  val initialCenter = remember(pinLat, pinLng, secondaryPinLatLng) {
    if (secondaryPinLatLng != null && !interactivePicker) {
      val midLat = (pinLat + secondaryPinLatLng.first) / 2.0
      val midLng = (pinLng + secondaryPinLatLng.second) / 2.0
      StreetMapProjection.clampToBangladesh(midLat, midLng)
    } else {
      StreetMapProjection.clampToBangladesh(pinLat, pinLng)
    }
  }
  val initialZoom = remember(pinLat, pinLng, secondaryPinLatLng) {
    if (secondaryPinLatLng != null && !interactivePicker) {
      StreetMapProjection.fitZoomForPair(
        pinLat,
        pinLng,
        secondaryPinLatLng.first,
        secondaryPinLatLng.second,
      )
    } else {
      15.2f
    }
  }

  var viewLat by remember { mutableStateOf(initialCenter.first) }
  var viewLng by remember { mutableStateOf(initialCenter.second) }
  var zoom by remember { mutableFloatStateOf(initialZoom) }
  var isDragging by remember { mutableStateOf(false) }
  var tileRevision by remember { mutableIntStateOf(0) }

  LaunchedEffect(pinLat, pinLng, secondaryPinLatLng) {
    if (!isDragging) {
      if (secondaryPinLatLng != null && !interactivePicker) {
        val mid = StreetMapProjection.clampToBangladesh(
          (pinLat + secondaryPinLatLng.first) / 2.0,
          (pinLng + secondaryPinLatLng.second) / 2.0,
        )
        viewLat = mid.first
        viewLng = mid.second
      } else {
        val clamped = StreetMapProjection.clampToBangladesh(pinLat, pinLng)
        viewLat = clamped.first
        viewLng = clamped.second
      }
    }
  }

  val pinLiftDp by animateDpAsState(targetValue = if (isDragging) 10.dp else 0.dp, label = "pin_lift")

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(Color(0xFFF3F1EA))
      .testTag(testTagPrefix),
  ) {
    val viewportW = with(density) { maxWidth.toPx() }
    val viewportH = with(density) { maxHeight.toPx() }
    val tileZoom = zoom.roundToInt().coerceIn(11, 18)
    val scaleFactor = 2.0.pow((zoom - tileZoom).toDouble()).toFloat()
    val renderedTileSize = tileDisplayPx * scaleFactor
    val numTiles = 1 shl tileZoom

    val (normCenterX, normCenterY) = StreetMapProjection.latLngToNormalized(viewLat, viewLng)
    val centerTileX = normCenterX * numTiles
    val centerTileY = normCenterY * numTiles

    val minTileX = floor(centerTileX - (viewportW / 2f) / renderedTileSize).toInt().coerceIn(0, numTiles - 1)
    val maxTileX = ceil(centerTileX + (viewportW / 2f) / renderedTileSize).toInt().coerceIn(0, numTiles - 1)
    val minTileY = floor(centerTileY - (viewportH / 2f) / renderedTileSize).toInt().coerceIn(0, numTiles - 1)
    val maxTileY = ceil(centerTileY + (viewportH / 2f) / renderedTileSize).toInt().coerceIn(0, numTiles - 1)

    val visibleTiles = remember(tileZoom, minTileX, maxTileX, minTileY, maxTileY) {
      buildList {
        for (ty in minTileY..maxTileY) {
          for (tx in minTileX..maxTileX) {
            add(Triple(tileZoom, tx, ty))
          }
        }
      }
    }

    // Launch on composition-scoped tileFetchScope so panning across tile boundaries
    // never cancels in-flight tile downloads.
    LaunchedEffect(visibleTiles) {
      visibleTiles.forEach { (tz, tx, ty) ->
        if (StreetTileCache.getFromMemory("$tz/$tx/$ty") == null) {
          tileFetchScope.launch {
            val loaded = StreetTileCache.loadTile(context, tz, tx, ty)
            if (loaded != null) {
              tileRevision++
            }
          }
        }
      }
    }

    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .pointerInput(interactivePicker, viewportW, viewportH, tileDisplayPx) {
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            latestOnTouchActiveChanged(true)
            var totalDragDistance = 0f
            var movedDuringGesture = false

            try {
              do {
                val event = awaitPointerEvent()
                val pressed = event.changes.any { it.pressed }
                val zoomChange = event.calculateZoom()
                val panChange = event.calculatePan()

                if (zoomChange != 1f && event.changes.count { it.pressed } >= 2) {
                  zoom = (zoom + ln(zoomChange) / ln(2f)).coerceIn(11f, 18f)
                  movedDuringGesture = true
                }

                if (panChange != Offset.Zero) {
                  totalDragDistance += panChange.getDistance()
                  if (totalDragDistance > viewConfig.touchSlop * 0.4f) {
                    isDragging = true
                    movedDuringGesture = true
                  }
                  val (nextLat, nextLng) = StreetMapProjection.panByScreenDelta(
                    centerLat = viewLat,
                    centerLng = viewLng,
                    deltaX = panChange.x,
                    deltaY = panChange.y,
                    zoom = zoom,
                    tileDisplayPx = tileDisplayPx,
                  )
                  viewLat = nextLat
                  viewLng = nextLng
                }

                event.changes.forEach { change ->
                  if (change.positionChanged()) {
                    change.consume()
                  }
                }
              } while (pressed)

              if (isDragging) {
                val finalLat = viewLat
                val finalLng = viewLng
                isDragging = false
                if (interactivePicker) {
                  latestOnLocationPicked?.invoke(finalLat, finalLng)
                }
              } else if (!movedDuringGesture && totalDragDistance <= viewConfig.touchSlop && interactivePicker) {
                val (tapLat, tapLng) = StreetMapProjection.screenOffsetToLatLng(
                  centerLat = viewLat,
                  centerLng = viewLng,
                  tapX = down.position.x,
                  tapY = down.position.y,
                  viewportWidth = viewportW,
                  viewportHeight = viewportH,
                  zoom = zoom,
                  tileDisplayPx = tileDisplayPx,
                )
                viewLat = tapLat
                viewLng = tapLng
                latestOnLocationPicked?.invoke(tapLat, tapLng)
              }
            } finally {
              isDragging = false
              latestOnTouchActiveChanged(false)
            }
          }
        },
    ) {
      @Suppress("UNUSED_VARIABLE")
      val rev = tileRevision

      // Base pastel street-map land + clear moving grid + Dhaka reference markers while tiles load
      drawRect(Color(0xFFF3F1EA))
      val majorRoadColor = Color(0xFFD9D3C5)
      val minorRoadColor = Color(0xFFE6E1D6)
      val gridStep = renderedTileSize / 4f
      if (gridStep > 16f) {
        val offsetX = ((size.width / 2f - centerTileX * renderedTileSize) % gridStep).toFloat()
        val offsetY = ((size.height / 2f - centerTileY * renderedTileSize) % gridStep).toFloat()
        var gx = offsetX
        var colIndex = 0
        while (gx < size.width) {
          drawLine(
            color = if (colIndex % 2 == 0) majorRoadColor else minorRoadColor,
            start = Offset(gx, 0f),
            end = Offset(gx, size.height),
            strokeWidth = if (colIndex % 2 == 0) 3.5f else 1.5f,
          )
          gx += gridStep
          colIndex++
        }
        var gy = offsetY
        var rowIndex = 0
        while (gy < size.height) {
          drawLine(
            color = if (rowIndex % 2 == 0) majorRoadColor else minorRoadColor,
            start = Offset(0f, gy),
            end = Offset(size.width, gy),
            strokeWidth = if (rowIndex % 2 == 0) 3.5f else 1.5f,
          )
          gy += gridStep
          rowIndex++
        }
      }

      // Draw Dhaka reference zone dots so motion is immediately obvious even offline
      ParvezServiceCatalog.dhakaZones.forEach { zone ->
        val zoneScreen = StreetMapProjection.latLngToScreenOffset(
          targetLat = zone.lat,
          targetLng = zone.lng,
          centerLat = viewLat,
          centerLng = viewLng,
          viewportWidth = size.width,
          viewportHeight = size.height,
          zoom = zoom,
          tileDisplayPx = tileDisplayPx,
        )
        if (zoneScreen.x in -20f..(size.width + 20f) && zoneScreen.y in -20f..(size.height + 20f)) {
          drawCircle(
            color = Color(0xFF94A3B8).copy(alpha = 0.45f),
            radius = 7f,
            center = zoneScreen,
          )
        }
      }

      // Draw crisp Carto Voyager / ArcGIS / OSM street tiles
      visibleTiles.forEach { (tz, tx, ty) ->
        val bmp = StreetTileCache.getFromMemory("$tz/$tx/$ty")
        if (bmp != null) {
          val left = (size.width / 2f + (tx - centerTileX) * renderedTileSize).roundToInt()
          val top = (size.height / 2f + (ty - centerTileY) * renderedTileSize).roundToInt()
          val tileDrawSize = ceil(renderedTileSize).toInt() + 1
          drawImage(
            image = bmp,
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(tileDrawSize, tileDrawSize),
          )
        }
      }

      // Route polyline & pins when displaying tracking / technician-customer route
      val primaryScreen = StreetMapProjection.latLngToScreenOffset(
        targetLat = pinLat,
        targetLng = pinLng,
        centerLat = viewLat,
        centerLng = viewLng,
        viewportWidth = size.width,
        viewportHeight = size.height,
        zoom = zoom,
        tileDisplayPx = tileDisplayPx,
      )

      if (secondaryPinLatLng != null) {
        val techScreen = StreetMapProjection.latLngToScreenOffset(
          targetLat = secondaryPinLatLng.first,
          targetLng = secondaryPinLatLng.second,
          centerLat = viewLat,
          centerLng = viewLng,
          viewportWidth = size.width,
          viewportHeight = size.height,
          zoom = zoom,
          tileDisplayPx = tileDisplayPx,
        )
        if (originLatLng != null) {
          val originScreen = StreetMapProjection.latLngToScreenOffset(
            targetLat = originLatLng.first,
            targetLng = originLatLng.second,
            centerLat = viewLat,
            centerLng = viewLng,
            viewportWidth = size.width,
            viewportHeight = size.height,
            zoom = zoom,
            tileDisplayPx = tileDisplayPx,
          )
          drawLine(
            color = Color(0xFF10B981).copy(alpha = 0.85f),
            start = originScreen,
            end = techScreen,
            strokeWidth = 7f,
            cap = StrokeCap.Round,
          )
          drawCircle(
            color = Color(0xFF10B981),
            radius = 8f,
            center = originScreen,
          )
          drawCircle(
            color = Color.White,
            radius = 3.5f,
            center = originScreen,
          )
        }
        drawLine(
          color = Color(0xFF0077B6).copy(alpha = 0.85f),
          start = techScreen,
          end = primaryScreen,
          strokeWidth = 7f,
          cap = StrokeCap.Round,
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 10f), 0f),
        )
        val haloRadiusPx = 19.dp.toPx()
        val badgeRadiusPx = 13.5.dp.toPx()
        drawCircle(
          color = Color(0xFF0077B6).copy(alpha = 0.18f),
          radius = haloRadiusPx,
          center = techScreen,
        )
        drawCircle(
          color = Color.Black.copy(alpha = 0.22f),
          radius = badgeRadiusPx,
          center = techScreen + Offset(0f, 1.5.dp.toPx()),
        )
        drawCircle(
          color = Color.White,
          radius = badgeRadiusPx,
          center = techScreen,
        )
        drawCircle(
          color = Color(0xFF0077B6),
          radius = badgeRadiusPx,
          center = techScreen,
          style = Stroke(width = 1.8.dp.toPx()),
        )
        if (techLogoBitmap != null) {
          val logoSizePx = (badgeRadiusPx * 1.72f).roundToInt().coerceAtLeast(1)
          drawImage(
            image = techLogoBitmap,
            dstOffset = IntOffset(
              (techScreen.x - logoSizePx / 2f).roundToInt(),
              (techScreen.y - logoSizePx / 2f).roundToInt(),
            ),
            dstSize = IntSize(logoSizePx, logoSizePx),
          )
        } else {
          drawCircle(
            color = Color(0xFF0077B6),
            radius = 7.dp.toPx(),
            center = techScreen,
          )
        }
      }

      if (!interactivePicker) {
        drawMapTeardropPin(
          tip = primaryScreen,
          fillColor = Color(0xFFEA4335),
          scale = 1f,
        )
      }
    }

    // Center fixed red teardrop pin in interactive picker mode
    if (interactivePicker) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val tip = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
          color = Color.Black.copy(alpha = if (isDragging) 0.35f else 0.20f),
          radius = if (isDragging) 8f else 6f,
          center = tip,
        )
        drawMapTeardropPin(
          tip = tip - Offset(0f, pinLiftDp.toPx()),
          fillColor = Color(0xFFEA4335),
          scale = 1.15f,
        )
      }
    }

    val hintText =
      if (interactivePicker) {
        if (isDragging) {
          String.format(Locale.US, "%.5f, %.5f", viewLat, viewLng)
        } else if (language == AppLanguage.BN) {
          "আঙুল দিয়ে ম্যাপ সরান বা ট্যাপ করে পিন বসান"
        } else {
          "Drag map around or tap to set pin"
        }
      } else {
        listOfNotNull(
          pinLabel.takeIf { it.isNotBlank() },
          secondaryPinLabel.takeIf { it.isNotBlank() },
        ).joinToString(" • ")
      }
    if (hintText.isNotBlank()) {
      Surface(
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(start = 10.dp, bottom = 10.dp, end = 64.dp),
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, Color(0xFFD0D5DD)),
        shadowElevation = 3.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(8.dp)
              .background(Color(0xFFEA4335), CircleShape),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = hintText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1E293B),
            maxLines = 1,
          )
        }
      }
    }

    // Bottom-right Zoom +/- and Re-center controls
    Column(
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(end = 10.dp, bottom = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
      horizontalAlignment = Alignment.End,
    ) {
      if (!interactivePicker) {
        Surface(
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.95f),
          border = BorderStroke(1.dp, Color(0xFFD0D5DD)),
          shadowElevation = 3.dp,
        ) {
          IconButton(
            onClick = {
              if (secondaryPinLatLng != null) {
                val mid = StreetMapProjection.clampToBangladesh(
                  (pinLat + secondaryPinLatLng.first) / 2.0,
                  (pinLng + secondaryPinLatLng.second) / 2.0,
                )
                viewLat = mid.first
                viewLng = mid.second
                zoom = StreetMapProjection.fitZoomForPair(
                  pinLat,
                  pinLng,
                  secondaryPinLatLng.first,
                  secondaryPinLatLng.second,
                )
              } else {
                val clamped = StreetMapProjection.clampToBangladesh(pinLat, pinLng)
                viewLat = clamped.first
                viewLng = clamped.second
                zoom = 15.2f
              }
            },
            modifier = Modifier
              .size(40.dp)
              .minimumInteractiveComponentSize()
              .testTag("${testTagPrefix}_recenter"),
          ) {
            Icon(
              imageVector = Icons.Filled.CenterFocusStrong,
              contentDescription = if (language == AppLanguage.BN) "পিনে ফোকাস করুন" else "Re-center map",
              tint = Color(0xFF1E293B),
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, Color(0xFFD0D5DD)),
        shadowElevation = 3.dp,
      ) {
        Column {
          IconButton(
            onClick = { zoom = (zoom + 1f).coerceIn(11f, 18f) },
            modifier = Modifier
              .size(40.dp)
              .minimumInteractiveComponentSize()
              .testTag("${testTagPrefix}_zoom_in"),
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = if (language == AppLanguage.BN) "জুম ইন" else "Zoom in",
              tint = Color(0xFF1E293B),
              modifier = Modifier.size(18.dp),
            )
          }
          Box(
            modifier = Modifier
              .width(48.dp)
              .height(1.dp)
              .background(Color(0xFFE2E8F0)),
          )
          IconButton(
            onClick = { zoom = (zoom - 1f).coerceIn(11f, 18f) },
            modifier = Modifier
              .size(40.dp)
              .minimumInteractiveComponentSize()
              .testTag("${testTagPrefix}_zoom_out"),
          ) {
            Icon(
              imageVector = Icons.Filled.Remove,
              contentDescription = if (language == AppLanguage.BN) "জুম আউট" else "Zoom out",
              tint = Color(0xFF1E293B),
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMapTeardropPin(
  tip: Offset,
  fillColor: Color,
  scale: Float = 1f,
) {
  val headRadius = 15f * scale
  val pinHeight = 40f * scale
  val headCenter = Offset(tip.x, tip.y - pinHeight + headRadius)

  val path = Path().apply {
    moveTo(tip.x, tip.y)
    cubicTo(
      tip.x - headRadius * 0.45f,
      tip.y - pinHeight * 0.35f,
      headCenter.x - headRadius,
      headCenter.y + headRadius * 0.65f,
      headCenter.x - headRadius,
      headCenter.y,
    )
    cubicTo(
      headCenter.x - headRadius,
      headCenter.y - headRadius * 1.1f,
      headCenter.x + headRadius,
      headCenter.y - headRadius * 1.1f,
      headCenter.x + headRadius,
      headCenter.y,
    )
    cubicTo(
      headCenter.x + headRadius,
      headCenter.y + headRadius * 0.65f,
      tip.x + headRadius * 0.45f,
      tip.y - pinHeight * 0.35f,
      tip.x,
      tip.y,
    )
    close()
  }

  drawPath(
    path = path,
    color = fillColor,
  )
  drawPath(
    path = path,
    color = Color.White,
    style = Stroke(width = 2.2f * scale),
  )
  drawCircle(
    color = Color.White,
    radius = headRadius * 0.38f,
    center = headCenter,
  )
}
