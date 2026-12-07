package com.example.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.repository.AppPreferencesRepository
import com.example.data.repository.BookingRepository
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.stringsFor
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class TrackableBookingTarget(
  val ownerUserId: String,
  val bookingId: String,
  val statusName: String,
  val customerLat: Double,
  val customerLng: Double,
  val technicianName: String,
  val technicianPhone: String,
  val technicianPhotoUrl: String,
  val assignedTechnicianKey: String,
  val isPrimaryProvider: Boolean,
)

data class TrackableSessionConfig(
  val localUserId: String?,
  val isBengali: Boolean,
  val targets: List<TrackableBookingTarget>,
)

object TechnicianLocationServiceState {
  private val _isServiceTracking = MutableStateFlow(false)
  val isServiceTracking: StateFlow<Boolean> = _isServiceTracking.asStateFlow()

  private val _lastSyncedCoords = MutableStateFlow<Pair<Double, Double>?>(null)
  val lastSyncedCoords: StateFlow<Pair<Double, Double>?> = _lastSyncedCoords.asStateFlow()

  private val _trackedBookingCount = MutableStateFlow(0)
  val trackedBookingCount: StateFlow<Int> = _trackedBookingCount.asStateFlow()

  private val _outsideBangladeshDetected = MutableStateFlow(false)
  val outsideBangladeshDetected: StateFlow<Boolean> = _outsideBangladeshDetected.asStateFlow()

  internal fun updateTracking(active: Boolean, count: Int) {
    _isServiceTracking.value = active
    _trackedBookingCount.value = if (active) count else 0
    if (!active) {
      _outsideBangladeshDetected.value = false
    }
  }

  internal fun updateSyncedCoords(lat: Double, lng: Double) {
    _lastSyncedCoords.value = lat to lng
    _outsideBangladeshDetected.value = false
  }

  internal fun reportOutsideBangladesh() {
    _outsideBangladeshDetected.value = true
  }
}

class TechnicianLocationTrackingService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var locationJob: Job? = null
  private lateinit var fusedClient: FusedLocationProviderClient

  @Volatile
  private var activeConfig: TrackableSessionConfig? = null

  private var lastPushedLat: Double? = null
  private var lastPushedLng: Double? = null
  private var lastPushedTargetSignature: String = ""
  private var lastPushedAtMillis: Long = 0L

  override fun onCreate() {
    super.onCreate()
    fusedClient = LocationServices.getFusedLocationProviderClient(applicationContext)
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      stopTrackingAndSelf()
      return START_NOT_STICKY
    }

    val parsed = decodeConfig(intent?.getStringExtra(EXTRA_CONFIG_JSON))
    if (
      parsed == null ||
      parsed.targets.isEmpty() ||
      !BangladeshLocationHelper.hasLocationPermission(applicationContext) ||
      !BangladeshLocationHelper.isDeviceLocationEnabled(applicationContext)
    ) {
      stopTrackingAndSelf()
      return START_NOT_STICKY
    }

    activeConfig = parsed
    ensureNotificationChannel(parsed.isBengali)
    val notification = buildTrackingNotification(parsed.isBengali, parsed.targets.size)
    val fgType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
      } else {
        0
      }

    val foregroundStarted = runCatching {
      ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
    }.onFailure { err ->
      Log.w(TAG, "Unable to enter foreground for live location tracking", err)
    }.isSuccess

    if (!foregroundStarted) {
      stopTrackingAndSelf()
      return START_NOT_STICKY
    }

    TechnicianLocationServiceState.updateTracking(active = true, count = parsed.targets.size)
    ensureLocationCollectorRunning()
    syncLatestCoordinateImmediately(parsed)
    return START_REDELIVER_INTENT
  }

  private fun syncLatestCoordinateImmediately(config: TrackableSessionConfig) {
    val cachedLat = lastPushedLat
    val cachedLng = lastPushedLng
    if (cachedLat != null && cachedLng != null) {
      serviceScope.launch(Dispatchers.IO) {
        pushLocationToTargets(config, cachedLat, cachedLng, forceIfTargetChanged = true)
      }
    }
    BangladeshLocationHelper.fetchCurrentDeviceLocation(applicationContext, fusedClient) { result ->
      when (result) {
        is BangladeshGpsResult.InsideBangladesh -> {
          val latestConfig = activeConfig ?: config
          serviceScope.launch(Dispatchers.IO) {
            pushLocationToTargets(latestConfig, result.lat, result.lng, forceIfTargetChanged = true)
          }
        }
        is BangladeshGpsResult.OutsideBangladesh -> {
          TechnicianLocationServiceState.reportOutsideBangladesh()
        }
        BangladeshGpsResult.Unavailable -> Unit
      }
    }
  }

  private fun ensureLocationCollectorRunning() {
    if (locationJob?.isActive == true) return
    locationJob = serviceScope.launch {
      BangladeshLocationHelper.observeDeviceLocationUpdates(
        context = applicationContext,
        fusedClient = fusedClient,
        intervalMs = 5_000L,
        minDistanceMeters = 10f,
      ).collect { result ->
        when (result) {
          is BangladeshGpsResult.InsideBangladesh -> {
            val latestConfig = activeConfig ?: return@collect
            if (latestConfig.targets.isEmpty()) {
              stopTrackingAndSelf()
              return@collect
            }
            launch(Dispatchers.IO) {
              pushLocationToTargets(latestConfig, result.lat, result.lng, forceIfTargetChanged = false)
            }
          }
          is BangladeshGpsResult.OutsideBangladesh -> {
            TechnicianLocationServiceState.reportOutsideBangladesh()
          }
          BangladeshGpsResult.Unavailable -> Unit
        }
      }
    }
  }

  private suspend fun pushLocationToTargets(
    config: TrackableSessionConfig,
    lat: Double,
    lng: Double,
    forceIfTargetChanged: Boolean,
  ) {
    if (!ParvezServiceCatalog.isWithinBangladesh(lat, lng)) {
      TechnicianLocationServiceState.reportOutsideBangladesh()
      return
    }
    if (config.targets.isEmpty()) return

    val targetSignature = config.targets.joinToString("|") { "${it.bookingId}:${it.statusName}" }
    val nowMillis = System.currentTimeMillis()
    val prevLat = lastPushedLat
    val prevLng = lastPushedLng
    val movedKm =
      if (prevLat != null && prevLng != null) {
        ParvezServiceCatalog.haversineKm(prevLat, prevLng, lat, lng)
      } else {
        Double.MAX_VALUE
      }
    val elapsedMs = nowMillis - lastPushedAtMillis
    val targetChanged = targetSignature != lastPushedTargetSignature

    if (!targetChanged && movedKm < 0.003 && elapsedMs < 15_000L) {
      if (!forceIfTargetChanged) return
    }
    if (targetChanged && prevLat != null && prevLng != null && movedKm < 0.003 && elapsedMs < 2_000L && !forceIfTargetChanged) {
      return
    }

    lastPushedLat = lat
    lastPushedLng = lng
    lastPushedTargetSignature = targetSignature
    lastPushedAtMillis = nowMillis
    TechnicianLocationServiceState.updateSyncedCoords(lat, lng)

    val appPrefs = AppPreferencesRepository(applicationContext)
    val dbId = applicationContext.getString(R.string.firestore_database_id)
    val db = runCatching { FirebaseFirestore.getInstance(dbId) }.getOrNull() ?: return
    val bookingRepo = BookingRepository(
      db = db,
      preferencesRepository = appPrefs,
      localUserId = config.localUserId,
    )

    for (target in config.targets) {
      val status = BookingStatus.fromName(target.statusName)
      if (status != BookingStatus.CONFIRMED && status != BookingStatus.ON_THE_WAY) continue
      val distanceKm = ParvezServiceCatalog.haversineKm(
        lat,
        lng,
        target.customerLat,
        target.customerLng,
      )
      val updatedEta = ParvezServiceCatalog.estimateDhakaTravelMinutes(distanceKm)
      runCatching {
        bookingRepo.updateBookingStatusByProvider(
          ownerUserId = target.ownerUserId,
          bookingId = target.bookingId,
          nextStatus = status,
          etaMinutes = updatedEta,
          technicianLat = lat,
          technicianLng = lng,
          technicianName = target.technicianName,
          technicianPhone = target.technicianPhone,
          technicianPhotoUrl = target.technicianPhotoUrl,
          actingTechnicianKey = target.assignedTechnicianKey,
          isPrimaryProvider = target.isPrimaryProvider,
        )
      }.onFailure { err ->
        Log.w(TAG, "Failed to sync background GPS for ${target.bookingId}", err)
      }
    }
  }

  private fun ensureNotificationChannel(isBengali: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val strings = stringsFor(if (isBengali) AppLanguage.BN else AppLanguage.EN)
    runCatching {
      val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
      val channel = NotificationChannel(
        CHANNEL_ID,
        strings.techBgLocationChannelName,
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = strings.techBgLocationChannelDesc
        setShowBadge(false)
      }
      manager.createNotificationChannel(channel)
    }
  }

  private fun buildTrackingNotification(isBengali: Boolean, activeCount: Int): Notification {
    val strings = stringsFor(if (isBengali) AppLanguage.BN else AppLanguage.EN)
    val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      applicationContext,
      NOTIFICATION_ID,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    return NotificationCompat.Builder(applicationContext, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification_booking)
      .setContentTitle(strings.techBgLocationNotifTitle)
      .setContentText(String.format(strings.techBgLocationNotifBody, activeCount))
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
      .setContentIntent(pendingIntent)
      .build()
  }

  private fun stopTrackingAndSelf() {
    locationJob?.cancel()
    locationJob = null
    activeConfig = null
    TechnicianLocationServiceState.updateTracking(active = false, count = 0)
    runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
    stopSelf()
  }

  override fun onDestroy() {
    locationJob?.cancel()
    locationJob = null
    TechnicianLocationServiceState.updateTracking(active = false, count = 0)
    serviceScope.cancel()
    super.onDestroy()
  }

  companion object {
    private const val TAG = "TechLocationService"
    const val CHANNEL_ID = "tech_live_location_v1"
    const val NOTIFICATION_ID = 4901
    const val ACTION_START_OR_UPDATE = "com.example.location.ACTION_START_OR_UPDATE"
    const val ACTION_STOP = "com.example.location.ACTION_STOP"
    const val EXTRA_CONFIG_JSON = "extra_config_json"

    fun startOrUpdate(
      context: Context,
      localUserId: String?,
      isBengali: Boolean,
      targets: List<TrackableBookingTarget>,
    ): Boolean {
      if (targets.isEmpty()) {
        stop(context)
        return false
      }
      if (
        !BangladeshLocationHelper.hasLocationPermission(context) ||
        !BangladeshLocationHelper.isDeviceLocationEnabled(context)
      ) {
        stop(context)
        return false
      }
      val config = TrackableSessionConfig(
        localUserId = localUserId,
        isBengali = isBengali,
        targets = targets,
      )
      val intent = Intent(context, TechnicianLocationTrackingService::class.java).apply {
        action = ACTION_START_OR_UPDATE
        putExtra(EXTRA_CONFIG_JSON, encodeConfig(config))
      }
      return runCatching {
        ContextCompat.startForegroundService(context, intent)
        true
      }.onFailure { err ->
        Log.w(TAG, "Unable to start TechnicianLocationTrackingService", err)
      }.getOrDefault(false)
    }

    fun stop(context: Context) {
      TechnicianLocationServiceState.updateTracking(active = false, count = 0)
      runCatching {
        context.stopService(Intent(context, TechnicianLocationTrackingService::class.java))
      }
    }

    internal fun encodeConfig(config: TrackableSessionConfig): String {
      val root = JSONObject()
      root.put("localUserId", config.localUserId ?: JSONObject.NULL)
      root.put("isBengali", config.isBengali)
      val arr = JSONArray()
      config.targets.forEach { target ->
        arr.put(
          JSONObject().apply {
            put("ownerUserId", target.ownerUserId)
            put("bookingId", target.bookingId)
            put("statusName", target.statusName)
            put("customerLat", target.customerLat)
            put("customerLng", target.customerLng)
            put("technicianName", target.technicianName)
            put("technicianPhone", target.technicianPhone)
            put("technicianPhotoUrl", target.technicianPhotoUrl)
            put("assignedTechnicianKey", target.assignedTechnicianKey)
            put("isPrimaryProvider", target.isPrimaryProvider)
          }
        )
      }
      root.put("targets", arr)
      return root.toString()
    }

    internal fun decodeConfig(json: String?): TrackableSessionConfig? {
      if (json.isNullOrBlank()) return null
      return runCatching {
        val root = JSONObject(json)
        val localUserId =
          if (root.isNull("localUserId")) null else root.optString("localUserId").takeIf { it.isNotBlank() }
        val isBengali = root.optBoolean("isBengali", true)
        val arr = root.optJSONArray("targets") ?: JSONArray()
        val targets = buildList {
          for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val bookingId = obj.optString("bookingId").trim()
            val ownerUserId = obj.optString("ownerUserId").trim()
            if (bookingId.isBlank() || (localUserId == null && ownerUserId.isBlank())) continue
            add(
              TrackableBookingTarget(
                ownerUserId = ownerUserId,
                bookingId = bookingId,
                statusName = obj.optString("statusName"),
                customerLat = obj.optDouble("customerLat", ParvezServiceCatalog.HUB_LAT),
                customerLng = obj.optDouble("customerLng", ParvezServiceCatalog.HUB_LNG),
                technicianName = obj.optString("technicianName"),
                technicianPhone = obj.optString("technicianPhone"),
                technicianPhotoUrl = obj.optString("technicianPhotoUrl"),
                assignedTechnicianKey = obj.optString("assignedTechnicianKey"),
                isPrimaryProvider = obj.optBoolean("isPrimaryProvider", false),
              )
            )
          }
        }
        TrackableSessionConfig(
          localUserId = localUserId,
          isBengali = isBengali,
          targets = targets,
        )
      }.getOrNull()
    }
  }
}
