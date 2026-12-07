package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.data.model.ParvezServiceCatalog
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

sealed interface BangladeshGpsResult {
  data class InsideBangladesh(val lat: Double, val lng: Double) : BangladeshGpsResult
  data class OutsideBangladesh(val rawLat: Double, val rawLng: Double) : BangladeshGpsResult
  data object Unavailable : BangladeshGpsResult
}

object BangladeshLocationHelper {
  fun hasLocationPermission(context: Context): Boolean {
    val fineOk =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarseOk =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fineOk || coarseOk
  }

  fun isDeviceLocationEnabled(context: Context): Boolean {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
    return LocationManagerCompat.isLocationEnabled(manager)
  }

  fun classifyCoordinate(lat: Double, lng: Double): BangladeshGpsResult =
    if (ParvezServiceCatalog.isWithinBangladesh(lat, lng)) {
      BangladeshGpsResult.InsideBangladesh(lat, lng)
    } else {
      BangladeshGpsResult.OutsideBangladesh(lat, lng)
    }

  @SuppressLint("MissingPermission")
  fun fetchCurrentDeviceLocation(
    context: Context,
    fusedClient: FusedLocationProviderClient,
    onResult: (BangladeshGpsResult) -> Unit,
  ) {
    if (!hasLocationPermission(context)) {
      onResult(BangladeshGpsResult.Unavailable)
      return
    }
    fusedClient
      .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
      .addOnSuccessListener { location ->
        if (location != null) {
          onResult(classifyCoordinate(location.latitude, location.longitude))
        } else {
          fusedClient.lastLocation
            .addOnSuccessListener { fallback ->
              if (fallback != null) {
                onResult(classifyCoordinate(fallback.latitude, fallback.longitude))
              } else {
                onResult(BangladeshGpsResult.Unavailable)
              }
            }
            .addOnFailureListener {
              onResult(BangladeshGpsResult.Unavailable)
            }
        }
      }
      .addOnFailureListener {
        onResult(BangladeshGpsResult.Unavailable)
      }
  }

  @SuppressLint("MissingPermission")
  fun observeDeviceLocationUpdates(
    context: Context,
    fusedClient: FusedLocationProviderClient,
    intervalMs: Long = 5_000L,
    minDistanceMeters: Float = 10f,
  ): Flow<BangladeshGpsResult> = callbackFlow {
    if (!hasLocationPermission(context)) {
      trySend(BangladeshGpsResult.Unavailable)
      close()
      return@callbackFlow
    }
    val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
      .setMinUpdateIntervalMillis((intervalMs / 2L).coerceAtLeast(2_000L))
      .setMinUpdateDistanceMeters(minDistanceMeters)
      .build()
    val callback = object : LocationCallback() {
      override fun onLocationResult(result: LocationResult) {
        val loc = result.lastLocation ?: return
        trySend(classifyCoordinate(loc.latitude, loc.longitude))
      }
    }
    try {
      fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
    } catch (_: SecurityException) {
      trySend(BangladeshGpsResult.Unavailable)
    }
    awaitClose {
      runCatching { fusedClient.removeLocationUpdates(callback) }
    }
  }

  @Suppress("DEPRECATION")
  suspend fun reverseGeocodeSafe(
    context: Context,
    lat: Double,
    lng: Double,
  ): String? =
    withContext(Dispatchers.IO) {
      if (!ParvezServiceCatalog.isWithinBangladesh(lat, lng)) return@withContext null
      try {
        if (!Geocoder.isPresent()) return@withContext null
        val geocoder = Geocoder(context, Locale.getDefault())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          var result: String? = null
          val latch = java.util.concurrent.CountDownLatch(1)
          geocoder.getFromLocation(lat, lng, 1) { list ->
            result = list.firstOrNull()?.getAddressLine(0)
            latch.countDown()
          }
          latch.await(1500, java.util.concurrent.TimeUnit.MILLISECONDS)
          result
        } else {
          geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()?.getAddressLine(0)
        }
      } catch (_: Exception) {
        null
      }
    }

  @Suppress("DEPRECATION")
  suspend fun geocodePlaceInBangladesh(
    context: Context,
    query: String,
  ): Pair<Double, Double>? =
    withContext(Dispatchers.IO) {
      val clean = query.trim()
      if (clean.isEmpty()) return@withContext null
      ParvezServiceCatalog.findBangladeshLocationByHint(clean)?.let { return@withContext it }
      try {
        if (!Geocoder.isPresent()) return@withContext null
        val geocoder = Geocoder(context, Locale.getDefault())
        val searchQuery = if (clean.contains("bangladesh", ignoreCase = true) || clean.contains("বাংলাদেশ")) {
          clean
        } else {
          "$clean, Bangladesh"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          var matched: Pair<Double, Double>? = null
          val latch = java.util.concurrent.CountDownLatch(1)
          geocoder.getFromLocationName(searchQuery, 3) { list ->
            val bdAddr = list.firstOrNull { ParvezServiceCatalog.isWithinBangladesh(it.latitude, it.longitude) }
            if (bdAddr != null) {
              matched = bdAddr.latitude to bdAddr.longitude
            }
            latch.countDown()
          }
          latch.await(1500, java.util.concurrent.TimeUnit.MILLISECONDS)
          matched
        } else {
          val list = geocoder.getFromLocationName(searchQuery, 3).orEmpty()
          val bdAddr = list.firstOrNull { ParvezServiceCatalog.isWithinBangladesh(it.latitude, it.longitude) }
          bdAddr?.let { it.latitude to it.longitude }
        }
      } catch (_: Exception) {
        null
      }
    }
}
