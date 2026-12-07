package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.ApplianceType
import com.example.data.model.FridgeBrand
import com.example.data.model.InvoiceDateHelper
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.TimeSlot
import com.example.ui.components.DhakaAreaQuickChipsRow
import com.example.ui.components.InteractiveStreetMap
import com.example.ui.components.buildWhatsAppOrderMessage
import com.example.ui.components.hasConfiguredMapsApiKey
import com.example.ui.components.openWhatsAppChat
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.location.BangladeshGpsResult
import com.example.location.BangladeshLocationHelper
import com.example.ui.theme.PureSurface
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.appColors
import com.example.ui.viewmodel.BookingDraftState
import com.example.ui.viewmodel.BookingFlowViewModel
import com.example.ui.viewmodel.defaultDateChoices
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import java.util.Locale
import kotlinx.coroutines.launch

@SuppressLint("MissingPermission")
@Composable
fun BookingFlowScreen(
  viewModel: BookingFlowViewModel,
  language: AppLanguage,
  strings: AppStrings,
  onBookingCreated: (String) -> Unit,
  onNavigateBack: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val state by viewModel.state.collectAsStateWithLifecycle()

  val fusedClient = remember(context) { LocationServices.getFusedLocationProviderClient(context) }
  var isLocating by remember { mutableStateOf(false) }
  var permissionDeniedNotice by remember { mutableStateOf(false) }
  var showLocationEnableDialog by remember { mutableStateOf(false) }
  var gpsActiveState by remember {
    mutableStateOf(
      BangladeshLocationHelper.hasLocationPermission(context) &&
        BangladeshLocationHelper.isDeviceLocationEnabled(context)
    )
  }

  fun refreshLocationReadiness() {
    gpsActiveState =
      BangladeshLocationHelper.hasLocationPermission(context) &&
        BangladeshLocationHelper.isDeviceLocationEnabled(context)
  }

  fun handleReceivedLocation(
    lat: Double,
    lng: Double,
    onLocated: ((Double, Double) -> Unit)? = null,
  ) {
    scope.launch {
      val isBn = language == AppLanguage.BN
      if (!ParvezServiceCatalog.isWithinBangladesh(lat, lng)) {
        viewModel.updateMapLocation(lat, lng, geocodedAddress = null, isLiveGps = true, isBengali = isBn)
        refreshLocationReadiness()
        val safeState = viewModel.state.value
        onLocated?.invoke(safeState.customerLat, safeState.customerLng)
        return@launch
      }
      val addr = BangladeshLocationHelper.reverseGeocodeSafe(context, lat, lng)
      viewModel.updateMapLocation(lat, lng, addr, isLiveGps = true, isBengali = isBn)
      refreshLocationReadiness()
      onLocated?.invoke(lat, lng)
    }
  }

  fun fetchLiveDeviceLocation(onLocated: ((Double, Double) -> Unit)? = null) {
    if (!BangladeshLocationHelper.hasLocationPermission(context)) return
    isLocating = true
    BangladeshLocationHelper.fetchCurrentDeviceLocation(context, fusedClient) { result ->
      isLocating = false
      when (result) {
        is BangladeshGpsResult.InsideBangladesh -> handleReceivedLocation(result.lat, result.lng, onLocated)
        is BangladeshGpsResult.OutsideBangladesh -> handleReceivedLocation(result.rawLat, result.rawLng, onLocated)
        BangladeshGpsResult.Unavailable -> refreshLocationReadiness()
      }
    }
  }

  val locationSettingsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
      refreshLocationReadiness()
      if (
        BangladeshLocationHelper.hasLocationPermission(context) &&
        BangladeshLocationHelper.isDeviceLocationEnabled(context)
      ) {
        fetchLiveDeviceLocation()
      }
    }

  fun promptGpsSettingsAndFetch(onLocated: ((Double, Double) -> Unit)? = null) {
    val settingsRequest =
      LocationSettingsRequest.Builder()
        .addLocationRequest(
          LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L).build()
        )
        .setAlwaysShow(true)
        .build()

    LocationServices.getSettingsClient(context)
      .checkLocationSettings(settingsRequest)
      .addOnSuccessListener {
        refreshLocationReadiness()
        fetchLiveDeviceLocation(onLocated)
      }
      .addOnFailureListener { exception ->
        if (exception is ResolvableApiException) {
          runCatching {
            locationSettingsLauncher.launch(
              IntentSenderRequest.Builder(exception.resolution).build()
            )
          }.onFailure {
            runCatching {
              context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
          }
        } else if (!BangladeshLocationHelper.isDeviceLocationEnabled(context)) {
          runCatching {
            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
          }
        } else {
          fetchLiveDeviceLocation(onLocated)
        }
      }
  }

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
      val granted =
        grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      if (granted) {
        permissionDeniedNotice = false
        promptGpsSettingsAndFetch()
      } else {
        permissionDeniedNotice = true
        refreshLocationReadiness()
      }
    }

  fun requestOrEnableCurrentLocation(onLocated: ((Double, Double) -> Unit)? = null) {
    if (BangladeshLocationHelper.hasLocationPermission(context)) {
      permissionDeniedNotice = false
      promptGpsSettingsAndFetch(onLocated)
    } else {
      locationPermissionLauncher.launch(
        arrayOf(
          Manifest.permission.ACCESS_FINE_LOCATION,
          Manifest.permission.ACCESS_COARSE_LOCATION,
        )
      )
    }
  }

  LaunchedEffect(state.currentStep) {
    refreshLocationReadiness()
    when (state.currentStep) {
      1 -> {
        val permOk = BangladeshLocationHelper.hasLocationPermission(context)
        val gpsOk = BangladeshLocationHelper.isDeviceLocationEnabled(context)
        if (!permOk || !gpsOk) {
          showLocationEnableDialog = true
        } else {
          showLocationEnableDialog = false
          fetchLiveDeviceLocation()
        }
      }
      else -> {
        showLocationEnableDialog = false
      }
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, state.currentStep) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME && state.currentStep == 1) {
        refreshLocationReadiness()
        if (
          BangladeshLocationHelper.hasLocationPermission(context) &&
          BangladeshLocationHelper.isDeviceLocationEnabled(context)
        ) {
          showLocationEnableDialog = false
          if (!state.hasLiveGpsFix && !state.outsideBangladeshGpsDetected) {
            fetchLiveDeviceLocation()
          }
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(state.createdBookingId) {
    val newId = state.createdBookingId
    if (!newId.isNullOrBlank()) {
      viewModel.consumeCreatedBooking()
      onBookingCreated(newId)
    }
  }

  BackHandler {
    if (state.currentStep > 0) {
      viewModel.previousStep()
    } else {
      onNavigateBack()
    }
  }

  if (showLocationEnableDialog) {
    AlertDialog(
      onDismissRequest = { showLocationEnableDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Filled.MyLocation,
          contentDescription = strings.locationPromptTitle,
          tint = MaterialTheme.colorScheme.primary,
        )
      },
      title = {
        Text(
          text = strings.locationPromptTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Text(
          text = strings.locationPromptMessage,
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showLocationEnableDialog = false
            requestOrEnableCurrentLocation()
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("enable_location_dialog_confirm"),
        ) {
          Text(strings.okBtn)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showLocationEnableDialog = false },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("enable_location_dialog_later"),
        ) {
          Text(strings.laterBtn)
        }
      },
    )
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp)
        .align(Alignment.TopCenter),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = {
            if (state.currentStep > 0) viewModel.previousStep() else onNavigateBack()
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("booking_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = strings.backBtn,
          )
        }
        Text(
          text = strings.bookingTitle,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
      }

      BookingStepperHeader(
        currentStep = state.currentStep,
        strings = strings,
        modifier = Modifier.padding(horizontal = 16.dp),
      )

      Spacer(modifier = Modifier.height(12.dp))

      val scrollState = rememberScrollState()
      var isMapTouching by remember { mutableStateOf(false) }
      Column(
        modifier = Modifier
          .weight(1f)
          .verticalScroll(scrollState, enabled = !isMapTouching)
          .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        when (state.currentStep) {
          0 -> StepApplianceAndIssues(state = state, viewModel = viewModel, language = language, strings = strings)
          1 -> StepMapAndSchedule(
            state = state,
            viewModel = viewModel,
            language = language,
            strings = strings,
            isLocating = isLocating,
            isLocationTrackerActive = gpsActiveState && (state.hasLiveGpsFix || isLocating),
            permissionDeniedNotice = permissionDeniedNotice,
            onMapTouchChanged = { isMapTouching = it },
            onRequestCurrentLocation = ::requestOrEnableCurrentLocation,
          )
          else -> StepEstimateAndConfirm(
            state = state,
            language = language,
            strings = strings,
          )
        }

        val err = state.validationError ?: state.submitError
        if (!err.isNullOrBlank()) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.tertiaryContainer,
          ) {
            Text(
              text = err,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
      }

      Surface(
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (state.currentStep > 0) {
            OutlinedButton(
              onClick = { viewModel.previousStep() },
              enabled = !state.isSubmitting,
              modifier = Modifier.weight(0.4f).height(50.dp).minimumInteractiveComponentSize(),
              shape = RoundedCornerShape(14.dp),
            ) {
              Text(text = strings.previousStep, style = MaterialTheme.typography.labelLarge)
            }
          }

          if (state.currentStep < 2) {
            Button(
              onClick = { viewModel.nextStep(strings, isBengali = language == AppLanguage.BN) },
              modifier = Modifier
                .weight(if (state.currentStep > 0) 0.6f else 1f)
                .height(50.dp)
                .minimumInteractiveComponentSize()
                .testTag("booking_next_step_button"),
              shape = RoundedCornerShape(14.dp),
            ) {
              Text(
                text = strings.nextStep,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
            }
          } else {
            Button(
              onClick = { viewModel.submitBooking(strings, isBengali = language == AppLanguage.BN) },
              enabled = !state.isSubmitting,
              modifier = Modifier
                .weight(0.6f)
                .height(50.dp)
                .minimumInteractiveComponentSize()
                .testTag("confirm_booking_button"),
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            ) {
              if (state.isSubmitting) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = strings.submittingBooking, style = MaterialTheme.typography.labelLarge)
              } else {
                Text(
                  text = strings.confirmBookingBtn,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BookingStepperHeader(
  currentStep: Int,
  strings: AppStrings,
  modifier: Modifier = Modifier,
) {
  val labels = listOf(strings.stepApplianceIssue, strings.stepMapSchedule, strings.stepEstimateConfirm)
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    labels.forEachIndexed { index, label ->
      val active = index == currentStep
      val done = index < currentStep
      Surface(
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(12.dp),
        color =
          when {
            active -> MaterialTheme.colorScheme.primary
            done -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceVariant
          },
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = if (active || done) FontWeight.Bold else FontWeight.Medium,
          color =
            when {
              active -> MaterialTheme.colorScheme.onPrimary
              done -> MaterialTheme.colorScheme.onSecondaryContainer
              else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepApplianceAndIssues(
  state: BookingDraftState,
  viewModel: BookingFlowViewModel,
  language: AppLanguage,
  strings: AppStrings,
) {
  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        viewModel.updateAttachedPhoto(uri)
      }
    }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = strings.fridgeBrandLabel,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FridgeBrand.entries.forEach { brand ->
          FilterChip(
            selected = state.fridgeBrand == brand,
            onClick = { viewModel.selectFridgeBrand(brand) },
            label = {
              Text(
                text = if (brand.isOther) strings.otherBrandLabel else brand.displayName,
                style = MaterialTheme.typography.labelMedium,
              )
            },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("brand_chip_${brand.name}"),
          )
        }
      }

      HorizontalDivider()

      Text(
        text = strings.applianceTypeLabel,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ApplianceType.entries.forEach { type ->
          FilterChip(
            selected = state.applianceType == type,
            onClick = { viewModel.selectAppliance(type) },
            label = {
              Text(
                text = if (language == AppLanguage.BN) type.titleBn else type.titleEn,
                style = MaterialTheme.typography.labelMedium,
              )
            },
            modifier = Modifier.minimumInteractiveComponentSize(),
          )
        }
      }
    }
  }

  Text(
    text = strings.selectIssuesLabel,
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.Bold,
  )

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    ParvezServiceCatalog.services.forEach { service ->
      val checked = service.id in state.selectedServiceIds
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .clickable { viewModel.toggleService(service.id) },
        shape = RoundedCornerShape(14.dp),
        color =
          if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
          else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
          1.dp,
          if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        ),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (language == AppLanguage.BN) service.titleBn else service.titleEn,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = ParvezServiceCatalog.formatBdtRange(service.estimatedMinBdt, service.estimatedMaxBdt),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
              fontWeight = FontWeight.Bold,
            )
          }
          if (checked) {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = strings.selectedLabel,
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }
  }

  OutlinedTextField(
    value = state.issueNotes,
    onValueChange = viewModel::updateIssueNotes,
    label = { Text(strings.issueNotesLabel) },
    placeholder = { Text(strings.issueNotesPlaceholder) },
    modifier = Modifier.fillMaxWidth(),
    minLines = 2,
    maxLines = 4,
    shape = RoundedCornerShape(14.dp),
  )

  // Zero-permission Android Photo Picker (Play-policy compliant)
  if (state.attachedPhotoUri == null) {
    OutlinedButton(
      onClick = {
        photoPickerLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("attach_photo_button"),
      shape = RoundedCornerShape(14.dp),
    ) {
      Icon(imageVector = Icons.Filled.AddAPhoto, contentDescription = strings.attachPhotoLabel)
      Spacer(modifier = Modifier.width(8.dp))
      Text(text = strings.attachPhotoLabel)
    }
  } else {
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
      Row(
        modifier = Modifier.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AsyncImage(
          model = state.attachedPhotoUri,
          contentDescription = strings.photoAttachedLabel,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
          text = strings.photoAttachedLabel,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { viewModel.updateAttachedPhoto(null) }) {
          Icon(imageVector = Icons.Filled.Close, contentDescription = strings.removePhotoLabel)
        }
      }
    }
  }
}

@Composable
private fun StepMapAndSchedule(
  state: BookingDraftState,
  viewModel: BookingFlowViewModel,
  language: AppLanguage,
  strings: AppStrings,
  isLocating: Boolean,
  isLocationTrackerActive: Boolean,
  permissionDeniedNotice: Boolean,
  onMapTouchChanged: (Boolean) -> Unit,
  onRequestCurrentLocation: (((Double, Double) -> Unit)?) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val hasMapsKey = remember(context) { hasConfiguredMapsApiKey(context) }

  val pinLatLng = LatLng(state.customerLat, state.customerLng)
  val cameraPositionState = rememberCameraPositionState {
    position = CameraPosition.fromLatLngZoom(pinLatLng, 15f)
  }
  val markerState = remember { MarkerState(position = pinLatLng) }

  LaunchedEffect(state.customerLat, state.customerLng, hasMapsKey) {
    val updated = LatLng(state.customerLat, state.customerLng)
    markerState.position = updated
    if (hasMapsKey) {
      runCatching {
        cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(updated, 15.5f))
      }
    }
  }

  val allZones = remember(state.customZones) {
    state.customZones + ParvezServiceCatalog.dhakaZones
  }
  val selectedZone = remember(state.selectedZoneId, allZones) {
    allZones.firstOrNull { it.id == state.selectedZoneId }
      ?: ParvezServiceCatalog.dhakaZones.first()
  }

  val colors = appColors()
  val activeAreaDisplay =
    if (state.isAddingCustomArea && state.customAreaInput.isNotBlank()) {
      state.customAreaInput.trim()
    } else {
      if (language == AppLanguage.BN) selectedZone.titleBn else selectedZone.titleEn
    }

  Surface(
    modifier = Modifier.fillMaxWidth().testTag("step2_location_tracker_banner"),
    shape = RoundedCornerShape(14.dp),
    color = if (isLocationTrackerActive) colors.successBg else colors.warningBg,
    border = BorderStroke(
      1.dp,
      (if (isLocationTrackerActive) colors.successFg else colors.warningFg).copy(alpha = 0.45f),
    ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (isLocating) {
        CircularProgressIndicator(
          modifier = Modifier.size(20.dp),
          strokeWidth = 2.dp,
          color = MaterialTheme.colorScheme.primary,
        )
      } else {
        Icon(
          imageVector = Icons.Filled.MyLocation,
          contentDescription = strings.locationPromptTitle,
          tint = if (isLocationTrackerActive) colors.successFg else colors.warningFg,
          modifier = Modifier.size(20.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text =
            when {
              isLocating -> strings.locatingLabel
              isLocationTrackerActive -> strings.locationTrackerActiveLabel
              else -> strings.locationTrackerOffBanner
            },
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = if (isLocationTrackerActive) colors.successFg else colors.warningFg,
        )
        Text(
          text = "${strings.pinnedCoordsLabel}: ${String.format(Locale.US, "%.4f, %.4f", state.customerLat, state.customerLng)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (!isLocationTrackerActive && !isLocating) {
        Button(
          onClick = {
            onRequestCurrentLocation { lat, lng ->
              if (hasMapsKey) {
                scope.launch {
                  runCatching {
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), 16f))
                  }
                }
              }
            }
          },
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
          modifier = Modifier.minimumInteractiveComponentSize().testTag("step2_enable_location_btn"),
        ) {
          Text(
            text = strings.okBtn,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }

  Text(
    text = strings.mapInstruction,
    style = MaterialTheme.typography.titleSmall,
    fontWeight = FontWeight.Bold,
  )

  Card(
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
  ) {
    Box(modifier = Modifier.fillMaxWidth().height(260.dp)) {
      if (hasMapsKey) {
        GoogleMap(
          modifier = Modifier.fillMaxSize().testTag("address_picker_google_map"),
          cameraPositionState = cameraPositionState,
          uiSettings = MapUiSettings(zoomControlsEnabled = true, myLocationButtonEnabled = false),
          onMapClick = { latLng ->
            scope.launch {
              val isBn = language == AppLanguage.BN
              val addr = BangladeshLocationHelper.reverseGeocodeSafe(context, latLng.latitude, latLng.longitude)
              viewModel.updateMapLocation(latLng.latitude, latLng.longitude, addr, isBengali = isBn)
            }
          },
        ) {
          Marker(
            state = markerState,
            title = strings.customerPinLabel,
            snippet = String.format(Locale.US, "%.4f, %.4f", state.customerLat, state.customerLng),
          )
        }
      } else {
        InteractiveStreetMap(
          pinLat = state.customerLat,
          pinLng = state.customerLng,
          language = language,
          interactivePicker = true,
          testTagPrefix = "address_picker_interactive_map",
          onTouchActiveChanged = onMapTouchChanged,
          onLocationPicked = { pickedLat, pickedLng ->
            val isBn = language == AppLanguage.BN
            viewModel.updateMapLocation(pickedLat, pickedLng, null, isBengali = isBn)
            scope.launch {
              val addr = BangladeshLocationHelper.reverseGeocodeSafe(context, pickedLat, pickedLng)
              if (!addr.isNullOrBlank()) {
                val latest = viewModel.state.value
                if (
                  kotlin.math.abs(latest.customerLat - pickedLat) < 0.0002 &&
                  kotlin.math.abs(latest.customerLng - pickedLng) < 0.0002
                ) {
                  viewModel.updateMapLocation(pickedLat, pickedLng, addr, isBengali = isBn)
                }
              }
            }
          },
        )
      }

      Surface(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(10.dp)
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(12.dp))
          .clickable(enabled = !isLocating) {
            onRequestCurrentLocation { lat, lng ->
              if (hasMapsKey) {
                scope.launch {
                  runCatching {
                    cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), 16f))
                  }
                }
              }
            }
          }
          .testTag("use_current_location_button"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (isLocating) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          } else {
            Icon(
              imageVector = Icons.Filled.MyLocation,
              contentDescription = strings.useCurrentLocation,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (isLocating) strings.locatingLabel else strings.useCurrentLocation,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = strings.areaLabel,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
    )
    Surface(
      shape = RoundedCornerShape(50),
      color = colors.successBg,
      border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.4f)),
      modifier = Modifier
        .semantics(mergeDescendants = true) {}
        .testTag("step2_header_area_chip"),
    ) {
      Text(
        text = activeAreaDisplay,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = colors.successFg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      )
    }
  }

  DhakaAreaQuickChipsRow(
    zones = allZones,
    selectedZoneId = state.selectedZoneId,
    isAddingCustomArea = state.isAddingCustomArea,
    language = language,
    strings = strings,
    onZoneSelected = { zone ->
      viewModel.selectServiceZone(zone, isBengali = language == AppLanguage.BN)
      if (hasMapsKey) {
        scope.launch {
          runCatching {
            cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(LatLng(zone.lat, zone.lng), 15f))
          }
        }
      }
    },
    onAddAreaClick = { viewModel.toggleAddCustomArea() },
    onRemoveCustomZone = { zone -> viewModel.removeCustomArea(zone) },
  )

  AnimatedVisibility(visible = state.isAddingCustomArea) {
    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(14.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = state.customAreaInput,
          onValueChange = viewModel::updateCustomAreaInput,
          label = { Text(strings.customAreaLabel) },
          placeholder = { Text(strings.customAreaPlaceholder) },
          modifier = Modifier.fillMaxWidth().testTag("custom_area_name_input"),
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(
            onDone = {
              val typedArea = state.customAreaInput.trim()
              if (typedArea.isNotBlank()) {
                viewModel.addAndSelectCustomArea(
                  rawName = typedArea,
                  isBengali = language == AppLanguage.BN,
                )
                scope.launch {
                  val geocoded = BangladeshLocationHelper.geocodePlaceInBangladesh(context, typedArea)
                  if (geocoded != null) {
                    viewModel.updateCustomZoneLocation(typedArea, geocoded.first, geocoded.second)
                  }
                }
              }
            }
          ),
          shape = RoundedCornerShape(12.dp),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = { viewModel.toggleAddCustomArea(false) },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Text(strings.closeBtn)
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = {
              val typedArea = state.customAreaInput.trim()
              if (typedArea.isNotBlank()) {
                viewModel.addAndSelectCustomArea(
                  rawName = typedArea,
                  isBengali = language == AppLanguage.BN,
                )
                scope.launch {
                  val geocoded = BangladeshLocationHelper.geocodePlaceInBangladesh(context, typedArea)
                  if (geocoded != null) {
                    viewModel.updateCustomZoneLocation(typedArea, geocoded.first, geocoded.second)
                  }
                }
              }
            },
            enabled = state.customAreaInput.isNotBlank(),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("add_custom_area_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Text(strings.addAreaBtnLabel)
          }
        }
      }
    }
  }

  val liveLocationLabelValue = state.liveLocationAddress.ifBlank { activeAreaDisplay }

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .semantics(mergeDescendants = true) {}
      .testTag("step2_live_location_card"),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Filled.LocationOn,
          contentDescription = strings.liveLocationLabel,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = strings.liveLocationLabel,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      Text(
        text = "${strings.areaLabel}: $activeAreaDisplay",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = colors.successFg,
      )
      if (!liveLocationLabelValue.equals(activeAreaDisplay, ignoreCase = true)) {
        Text(
          text = liveLocationLabelValue,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Text(
        text = "${strings.pinnedCoordsLabel}: ${String.format(Locale.US, "%.5f, %.5f", state.customerLat, state.customerLng)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = strings.liveLocationHint,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (state.outsideBangladeshGpsDetected) {
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag("step2_outside_bd_gps_notice"),
          shape = RoundedCornerShape(10.dp),
          color = colors.warningBg,
          border = BorderStroke(1.dp, colors.warningFg.copy(alpha = 0.45f)),
        ) {
          Text(
            text = strings.outsideBangladeshGpsNotice,
            style = MaterialTheme.typography.bodySmall,
            color = colors.warningFg,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
    }
  }

  if (permissionDeniedNotice) {
    Text(
      text = strings.locationDeniedHint,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.secondary,
    )
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = strings.customerVisitSectionTitle,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )

      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .clickable { viewModel.toggleAddCustomArea(true) }
          .testTag("step2_selected_area_banner"),
        shape = RoundedCornerShape(12.dp),
        color = colors.successBg,
        border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.35f)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.LocationOn,
            contentDescription = strings.areaLabel,
            tint = colors.successFg,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "${strings.areaLabel}: $activeAreaDisplay",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = colors.successFg,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = "+ ${strings.addAreaChipLabel}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      OutlinedTextField(
        value = state.customerName,
        onValueChange = viewModel::updateCustomerName,
        label = { Text(strings.customerNameLabel) },
        modifier = Modifier.fillMaxWidth().testTag("booking_name_input"),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
      )

      OutlinedTextField(
        value = state.phoneNumber,
        onValueChange = viewModel::updatePhone,
        label = { Text(strings.phoneLabel) },
        placeholder = { Text(strings.phonePlaceholder) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier.fillMaxWidth().testTag("booking_phone_input"),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
      )

      OutlinedTextField(
        value = state.addressLine,
        onValueChange = viewModel::updateAddressLine,
        label = { Text(strings.addressHouseLabel) },
        placeholder = { Text(strings.addressHousePlaceholder) },
        modifier = Modifier.fillMaxWidth().testTag("booking_address_input"),
        minLines = 2,
        maxLines = 3,
        shape = RoundedCornerShape(14.dp),
      )

      OutlinedTextField(
        value = state.landmarkNote,
        onValueChange = viewModel::updateLandmark,
        label = { Text(strings.landmarkLabel) },
        placeholder = { Text(strings.landmarkPlaceholder) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
      )

      val dateOptions = remember { defaultDateChoices() }
      val dateLabels = listOf(strings.todayLabel, strings.tomorrowLabel, strings.dayAfterLabel)

      Text(
        text = strings.dateLabel,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        dateOptions.forEachIndexed { idx, dateStr ->
          val selected = state.preferredDate == dateStr
          Surface(
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(12.dp))
              .clickable { viewModel.selectDate(dateStr) },
            shape = RoundedCornerShape(12.dp),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
              1.dp,
              if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
            ),
          ) {
            Column(
              modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = dateLabels.getOrElse(idx) { dateStr },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = dateStr.takeLast(5),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      Text(
        text = strings.convenientTimeLabel,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TimeSlot.entries.chunked(2).forEach { rowSlots ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowSlots.forEach { slot ->
              val selected = state.timeSlot == slot
              Surface(
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { viewModel.selectTimeSlot(slot) }
                  .testTag("slot_chip_${slot.name}"),
                shape = RoundedCornerShape(12.dp),
                color = if (selected) colors.successBg else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                  1.dp,
                  if (selected) colors.successFg else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                ),
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector = Icons.Filled.Schedule,
                      contentDescription = null,
                      tint = if (selected) colors.successFg else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = if (language == AppLanguage.BN) slot.titleBn else slot.titleEn,
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = if (selected) colors.successFg else MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Text(
                    text = if (language == AppLanguage.BN) slot.windowBn else slot.windowEn,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }

      OutlinedTextField(
        value = state.issueNotes,
        onValueChange = viewModel::updateIssueNotes,
        label = { Text(strings.issueNotesLabel) },
        placeholder = { Text(strings.issueNotesPlaceholder) },
        modifier = Modifier.fillMaxWidth().testTag("booking_step2_issue_notes_input"),
        minLines = 2,
        maxLines = 4,
        shape = RoundedCornerShape(14.dp),
      )
    }
  }
}

@Composable
private fun StepEstimateAndConfirm(
  state: BookingDraftState,
  language: AppLanguage,
  strings: AppStrings,
) {
  val colors = appColors()
  val selectedServices = ParvezServiceCatalog.services.filter { it.id in state.selectedServiceIds }
  val minBdt = selectedServices.sumOf { it.estimatedMinBdt }
  val maxBdt = selectedServices.sumOf { it.estimatedMaxBdt }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = strings.estimateSummaryTitle,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )

      HorizontalDivider()

      Text(
        text = strings.selectedServicesLabel,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      selectedServices.forEach { item ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "• ${if (language == AppLanguage.BN) item.titleBn else item.titleEn}",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = ParvezServiceCatalog.formatBdtRange(item.estimatedMinBdt, item.estimatedMaxBdt),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      HorizontalDivider()

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = strings.estimatedChargeLabel,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = ParvezServiceCatalog.formatBdtRange(minBdt, maxBdt),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.Payments,
              contentDescription = null,
              tint = colors.successFg,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = strings.paymentMethodNote,
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = strings.inspectionFeeNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      HorizontalDivider()

      Text(
        text = "${strings.fridgeBrandLabel}: ${if (state.fridgeBrand.isOther) strings.otherBrandLabel else state.fridgeBrand.displayName} • ${if (language == AppLanguage.BN) state.applianceType.titleBn else state.applianceType.titleEn}",
        style = MaterialTheme.typography.bodySmall,
      )
      Text(
        text = "${strings.dateLabel}: ${state.preferredDate} • ${if (language == AppLanguage.BN) state.timeSlot.windowBn else state.timeSlot.windowEn}",
        style = MaterialTheme.typography.bodySmall,
      )
      val allSummaryZones = state.customZones + ParvezServiceCatalog.dhakaZones
      val summaryZone = allSummaryZones.firstOrNull { it.id == state.selectedZoneId }
        ?: ParvezServiceCatalog.dhakaZones.first()
      val summaryAreaDisplay =
        if (state.isAddingCustomArea && state.customAreaInput.isNotBlank()) {
          state.customAreaInput.trim()
        } else {
          if (language == AppLanguage.BN) summaryZone.titleBn else summaryZone.titleEn
        }
      Text(
        text = "${strings.areaLabel}: $summaryAreaDisplay",
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.testTag("step3_summary_area"),
      )
      Text(
        text = "${strings.addressLabel}: ${state.addressLine}" + if (state.landmarkNote.isNotBlank()) " (${state.landmarkNote})" else "",
        style = MaterialTheme.typography.bodySmall,
      )
      val step3LiveText =
        state.liveLocationAddress.ifBlank {
          String.format(Locale.US, "%.5f, %.5f", state.customerLat, state.customerLng)
        }
      Text(
        text = "${strings.liveLocationLabel}: $step3LiveText",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = "${strings.phoneLabel}: ${state.phoneNumber}",
        style = MaterialTheme.typography.bodySmall,
      )
      if (state.issueNotes.isNotBlank()) {
        Text(
          text = "${strings.issueNotesLabel}: ${state.issueNotes.trim()}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      val (_, previewStart, previewEnd) = remember(state.preferredDate) {
        InvoiceDateHelper.computeWarrantyRange(state.preferredDate)
      }
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.successBg,
        border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.3f)),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Filled.VerifiedUser,
            contentDescription = strings.warrantySectionTitle,
            tint = colors.successFg,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "${strings.warrantySectionTitle}: $previewStart – $previewEnd",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = colors.successFg,
            )
            Text(
              text = strings.autoInvoiceHint,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      val context = LocalContext.current
      val isBengali = language == AppLanguage.BN
      val brandLabel = if (state.fridgeBrand.isOther) strings.otherBrandLabel else state.fridgeBrand.displayName
      val applianceLabel = if (isBengali) state.applianceType.titleBn else state.applianceType.titleEn
      val servicesJoined =
        selectedServices.joinToString(", ") { if (isBengali) it.titleBn else it.titleEn }
      val timeWindowLabel = if (isBengali) state.timeSlot.windowBn else state.timeSlot.windowEn
      val estimateRange = ParvezServiceCatalog.formatBdtRange(minBdt, maxBdt)

      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.successBg,
        border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.4f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Chat,
              contentDescription = strings.whatsappOrderCardTitle,
              tint = colors.successFg,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = strings.whatsappOrderCardTitle,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = colors.successFg,
            )
          }
          Text(
            text = strings.whatsappOrderCardSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "${strings.pinnedCoordsLabel}: ${String.format(Locale.US, "%.5f, %.5f", state.customerLat, state.customerLng)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
          Button(
            onClick = {
              val msg =
                buildWhatsAppOrderMessage(
                  isBengali = isBengali,
                  orderRef = null,
                  servicesLabel = servicesJoined,
                  fridgeDetails = "$brandLabel • $applianceLabel",
                  estimatedCharge = estimateRange,
                  customerName = state.customerName,
                  customerPhone = state.phoneNumber,
                  addressLine = state.addressLine,
                  landmarkNote = state.landmarkNote,
                  serviceArea = summaryAreaDisplay,
                  liveLocationAddress = state.liveLocationAddress,
                  preferredDate = state.preferredDate,
                  timeWindow = timeWindowLabel,
                  issueNotes = state.issueNotes,
                  customerLat = state.customerLat,
                  customerLng = state.customerLng,
                )
              openWhatsAppChat(context, ParvezServiceCatalog.TECHNICIAN_WHATSAPP_NUMBER, msg)
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = SuccessEmerald,
              contentColor = PureSurface,
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("confirm_via_whatsapp_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Chat,
              contentDescription = strings.confirmViaWhatsAppBtn,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = strings.confirmViaWhatsAppBtn,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

