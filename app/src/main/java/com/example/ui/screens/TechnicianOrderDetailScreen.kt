package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.InvoiceDateHelper
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.ServiceCatalogItem
import com.example.data.model.TimeSlot
import com.example.location.BangladeshGpsResult
import com.example.location.BangladeshLocationHelper
import com.example.location.TechnicianLocationServiceState
import com.example.ui.components.CustomerInvoiceDialog
import com.example.ui.components.InteractiveStreetMap
import com.example.ui.components.StatusPill
import com.example.ui.components.TechnicianAvatarPhoto
import com.example.ui.components.createTechnicianLogoMarkerDescriptor
import com.example.ui.components.dialPhoneNumber
import com.example.ui.components.hasConfiguredMapsApiKey
import com.example.ui.components.openExternalMapsRoute
import com.example.ui.components.openGoogleMapsNavigation
import com.example.ui.components.openWhatsAppChat
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.GlacierTeal
import com.example.ui.theme.PureSurface
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.appColors
import com.example.ui.viewmodel.TechnicianViewModel
import com.example.ui.viewmodel.UiState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun TechnicianOrderDetailScreen(
  ownerUserId: String,
  bookingId: String,
  viewModel: TechnicianViewModel,
  language: AppLanguage,
  strings: AppStrings,
  onNavigateBack: () -> Unit,
  isPrimaryTechnician: Boolean = true,
) {
  BackHandler(onBack = onNavigateBack)

  val orderFlow = remember(ownerUserId, bookingId) {
    viewModel.observeSingleOrder(ownerUserId, bookingId)
  }
  val orderState by orderFlow.collectAsStateWithLifecycle(initialValue = UiState.Loading)
  val isBusy by viewModel.isActionBusy.collectAsStateWithLifecycle()
  val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
  val outsideBangladeshGps by viewModel.outsideBangladeshGps.collectAsStateWithLifecycle()
  val approvedTechnicians by viewModel.approvedTechnicians.collectAsStateWithLifecycle()

  Column(
    modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onNavigateBack,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("tech_detail_back_button"),
      ) {
        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
      }
      Text(
        text = strings.techOrderDetailTitle,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    }

    val colors = appColors()
    if (!actionMessage.isNullOrBlank()) {
      val isWarningMsg =
        actionMessage == strings.techOrderAlreadyClaimedMsg ||
          actionMessage == strings.techFinalBillInvalidError ||
          actionMessage == strings.techVisitDateInvalidError
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .padding(bottom = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (isWarningMsg) colors.warningBg else colors.successBg,
      ) {
        Text(
          text = actionMessage!!,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.SemiBold,
          color = if (isWarningMsg) colors.warningFg else colors.successFg,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
      }
    }

    when (val state = orderState) {
      is UiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
      is UiState.Error -> {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Text(text = state.message, color = MaterialTheme.colorScheme.tertiary)
        }
      }
      is UiState.Success -> {
        val booking = state.data
        if (booking == null) {
          Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Card(
              modifier = Modifier.fillMaxWidth().testTag("tech_detail_locked_card"),
              shape = MaterialTheme.shapes.large,
              colors = CardDefaults.cardColors(containerColor = colors.warningBg),
              border = BorderStroke(1.dp, colors.warningFg.copy(alpha = 0.4f)),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Lock,
                  contentDescription = strings.techOrderClaimedByAnotherTitle,
                  tint = colors.warningFg,
                  modifier = Modifier.size(36.dp),
                )
                Text(
                  text = strings.techOrderClaimedByAnotherTitle,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = colors.warningFg,
                  textAlign = TextAlign.Center,
                )
                Text(
                  text = strings.techOrderClaimedByAnotherBody,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  textAlign = TextAlign.Center,
                )
                Button(
                  onClick = onNavigateBack,
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("tech_detail_locked_back_btn"),
                ) {
                  Text(text = strings.backBtn, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        } else {
          val isAssignedToCurrentUser = remember(booking, approvedTechnicians, isPrimaryTechnician) {
            viewModel.isCurrentTechnicianAssignedTo(booking)
          }
          TechnicianOrderDetailContent(
            booking = booking,
            isBusy = isBusy,
            isPrimaryTechnician = isPrimaryTechnician,
            isAssignedToCurrentUser = isAssignedToCurrentUser,
            outsideBangladeshGps = outsideBangladeshGps,
            language = language,
            strings = strings,
            onUpdateLiveGps = { lat, lng, showMsg ->
              viewModel.updateLiveTechnicianLocation(
                booking = booking,
                lat = lat,
                lng = lng,
                successMessage = if (showMsg) strings.techLiveLocationUpdatedMsg else "",
              )
            },
            onReportOutsideBangladeshGps = { viewModel.reportOutsideBangladeshGps() },
            onUpdateStatus = { nextStatus, techLat, techLng ->
              viewModel.updateOrderStatus(
                booking = booking,
                nextStatus = nextStatus,
                successMessage = strings.techStatusUpdatedMsg,
                currentTechLat = techLat,
                currentTechLng = techLng,
                alreadyClaimedMessage = strings.techOrderAlreadyClaimedMsg,
              )
            },
            onUpdateFinalBill = { amountBdt, serviceItemsMap ->
              viewModel.updateBookingFinalBill(
                booking = booking,
                finalBillBdt = amountBdt,
                serviceItemBillsBdt = serviceItemsMap,
                successMessage = strings.techFinalBillUpdatedMsg,
                invalidAmountMessage = strings.techFinalBillInvalidError,
              )
            },
            onUpdateBookedServices = { selectedServices ->
              viewModel.updateBookingServices(
                booking = booking,
                selectedServices = selectedServices,
                successMessage = strings.techServicesUpdatedMsg,
              )
            },
            onUpdateVisitSchedule = { preferredDate, timeSlot ->
              viewModel.updateBookingVisitSchedule(
                booking = booking,
                preferredDate = preferredDate,
                timeSlot = timeSlot,
                successMessage = strings.techVisitScheduleUpdatedMsg,
                invalidDateMessage = strings.techVisitDateInvalidError,
              )
            },
          )
        }
      }
    }
  }
}

@SuppressLint("MissingPermission")
@Composable
private fun TechnicianOrderDetailContent(
  booking: RepairBooking,
  isBusy: Boolean,
  isPrimaryTechnician: Boolean,
  isAssignedToCurrentUser: Boolean,
  outsideBangladeshGps: Boolean,
  language: AppLanguage,
  strings: AppStrings,
  onUpdateLiveGps: (Double, Double, Boolean) -> Unit,
  onReportOutsideBangladeshGps: () -> Unit,
  onUpdateStatus: (BookingStatus, Double?, Double?) -> Unit,
  onUpdateFinalBill: (Long, Map<String, Long>) -> Unit,
  onUpdateBookedServices: (List<ServiceCatalogItem>) -> Unit = {},
  onUpdateVisitSchedule: (String, TimeSlot) -> Unit = { _, _ -> },
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val colors = appColors()
  val isBn = language == AppLanguage.BN
  val areaLabel = remember(booking, isBn) { booking.resolvedAreaLabel(isBn) }
  val brandLabel = remember(booking) { booking.resolvedFridgeBrand() }
  val cleanNotes = remember(booking) { booking.resolvedUserIssueNotes() }
  val hasMapsKey = remember(context) { hasConfiguredMapsApiKey(context) }
  val status = BookingStatus.fromName(booking.status)
  val invoiceData = remember(booking, isBn) { InvoiceDateHelper.buildInvoiceData(booking, isBn) }
  var showInvoiceDialog by remember { mutableStateOf(false) }

  val safeCustomerCoords = remember(booking) { booking.resolvedCustomerCoords() }
  val safeTechCoords = remember(booking) { booking.resolvedTechnicianCoords() }
  val customerLatLng = LatLng(safeCustomerCoords.first, safeCustomerCoords.second)
  val techLatLng = LatLng(safeTechCoords.first, safeTechCoords.second)
  val rawDistanceKm = remember(customerLatLng, techLatLng) {
    ParvezServiceCatalog.haversineKm(
      techLatLng.latitude,
      techLatLng.longitude,
      customerLatLng.latitude,
      customerLatLng.longitude,
    )
  }
  var maxObservedDistanceKm by rememberSaveable(booking.bookingId) { mutableDoubleStateOf(0.0) }
  LaunchedEffect(booking.bookingId, rawDistanceKm) {
    if (rawDistanceKm > maxObservedDistanceKm) {
      maxObservedDistanceKm = rawDistanceKm
    }
  }
  val travelProgress = remember(booking, maxObservedDistanceKm) {
    booking.computeTravelProgress(maxObservedDistanceKm = maxObservedDistanceKm)
  }
  val distanceKm = travelProgress.remainingKm

  val fusedClient = remember(context) { LocationServices.getFusedLocationProviderClient(context) }
  var isLocatingTech by remember { mutableStateOf(false) }
  var latestLiveTechCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
  var hasLocationPerm by remember {
    mutableStateOf(BangladeshLocationHelper.hasLocationPermission(context))
  }
  val isBgServiceTracking by TechnicianLocationServiceState.isServiceTracking.collectAsStateWithLifecycle()
  val bgSyncedCoords by TechnicianLocationServiceState.lastSyncedCoords.collectAsStateWithLifecycle()
  LaunchedEffect(bgSyncedCoords) {
    if (bgSyncedCoords != null) {
      latestLiveTechCoords = bgSyncedCoords
    }
  }

  fun fetchAndSyncTechnicianLocation(showSuccessMessage: Boolean) {
    if (!BangladeshLocationHelper.hasLocationPermission(context)) {
      hasLocationPerm = false
      return
    }
    hasLocationPerm = true
    isLocatingTech = true
    BangladeshLocationHelper.fetchCurrentDeviceLocation(context, fusedClient) { result ->
      isLocatingTech = false
      when (result) {
        is BangladeshGpsResult.InsideBangladesh -> {
          latestLiveTechCoords = result.lat to result.lng
          onUpdateLiveGps(result.lat, result.lng, showSuccessMessage)
        }
        is BangladeshGpsResult.OutsideBangladesh -> {
          onReportOutsideBangladeshGps()
        }
        BangladeshGpsResult.Unavailable -> Unit
      }
    }
  }

  val techLocationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
      val granted =
        grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
          grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      hasLocationPerm = granted
      if (granted) {
        fetchAndSyncTechnicianLocation(showSuccessMessage = true)
      }
    }

  LaunchedEffect(booking.bookingId, status, hasLocationPerm, isAssignedToCurrentUser, isBgServiceTracking) {
    val isActiveTracking = status == BookingStatus.CONFIRMED || status == BookingStatus.ON_THE_WAY
    if (
      !isBgServiceTracking &&
      isAssignedToCurrentUser &&
      isActiveTracking &&
      BangladeshLocationHelper.hasLocationPermission(context) &&
      BangladeshLocationHelper.isDeviceLocationEnabled(context)
    ) {
      fetchAndSyncTechnicianLocation(showSuccessMessage = false)
      BangladeshLocationHelper.observeDeviceLocationUpdates(
        context = context,
        fusedClient = fusedClient,
        intervalMs = 5_000L,
        minDistanceMeters = 10f,
      ).collect { result ->
        when (result) {
          is BangladeshGpsResult.InsideBangladesh -> {
            latestLiveTechCoords = result.lat to result.lng
            onUpdateLiveGps(result.lat, result.lng, false)
          }
          is BangladeshGpsResult.OutsideBangladesh -> {
            onReportOutsideBangladeshGps()
          }
          BangladeshGpsResult.Unavailable -> Unit
        }
      }
    }
  }

  val isConfirmedForMaps =
    status == BookingStatus.CONFIRMED ||
      status == BookingStatus.ON_THE_WAY ||
      status == BookingStatus.IN_PROGRESS
  val techMarkerIcon = remember(context, hasMapsKey) {
    if (hasMapsKey) createTechnicianLogoMarkerDescriptor(context) else null
  }

  val cameraPositionState = rememberCameraPositionState {
    position = CameraPosition.fromLatLngZoom(customerLatLng, 14f)
  }

  LaunchedEffect(hasMapsKey, isConfirmedForMaps, customerLatLng, techLatLng) {
    if (!hasMapsKey) return@LaunchedEffect
    if (!isConfirmedForMaps) {
      runCatching {
        cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(customerLatLng, 15f))
      }
      return@LaunchedEffect
    }
    runCatching {
      val bounds = LatLngBounds.builder().include(customerLatLng).include(techLatLng).build()
      cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(bounds, 100))
    }
  }

  val scrollState = rememberScrollState()
  var isMapTouching by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(scrollState, enabled = !isMapTouching)
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Card(
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
      Box(modifier = Modifier.fillMaxWidth().height(230.dp)) {
        if (hasMapsKey) {
          GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(zoomControlsEnabled = true),
          ) {
            Marker(
              state = remember(customerLatLng) { MarkerState(position = customerLatLng) },
              title = booking.customerName,
              snippet = booking.addressLine,
              icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED),
            )
            if (isConfirmedForMaps) {
              Marker(
                state = remember(techLatLng) { MarkerState(position = techLatLng) },
                title = strings.technicianPinLabel,
                icon = techMarkerIcon ?: BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE),
              )
              Polyline(
                points = listOf(LatLng(travelProgress.startLat, travelProgress.startLng), techLatLng),
                color = SuccessEmerald,
                width = 10f,
              )
              Polyline(
                points = listOf(techLatLng, customerLatLng),
                color = GlacierTeal,
                width = 10f,
              )
            }
          }
        } else {
          InteractiveStreetMap(
            pinLat = customerLatLng.latitude,
            pinLng = customerLatLng.longitude,
            secondaryPinLatLng = if (isConfirmedForMaps) techLatLng.latitude to techLatLng.longitude else null,
            originLatLng = if (isConfirmedForMaps) travelProgress.startLat to travelProgress.startLng else null,
            language = language,
            interactivePicker = false,
            pinLabel = strings.customerPinLabel,
            secondaryPinLabel =
              if (isConfirmedForMaps) {
                "${strings.technicianPinLabel} (${String.format(Locale.US, "%.1f", distanceKm)} ${strings.kmUnit})"
              } else {
                ""
              },
            testTagPrefix = "tech_detail_interactive_map",
            onTouchActiveChanged = { isMapTouching = it },
          )
        }
      }
    }

    if (isPrimaryTechnician && status != BookingStatus.PENDING && status != BookingStatus.CANCELLED) {
      val assignedIsPrimary = remember(booking) { booking.isAssignedToPrimary() }
      val assignedName =
        if (assignedIsPrimary) {
          if (isBn) ParvezServiceCatalog.TECHNICIAN_NAME_BN else ParvezServiceCatalog.TECHNICIAN_NAME_EN
        } else {
          booking.technicianName.ifBlank { booking.assignedTechnicianKey }
        }
      val assignedPhone =
        if (assignedIsPrimary) {
          ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY
        } else {
          booking.technicianPhone.ifBlank { booking.assignedTechnicianKey }
        }
      val receivedTimeLabel = remember(booking.receivedAtMillis) {
        if (booking.receivedAtMillis > 0L) {
          SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(booking.receivedAtMillis))
        } else {
          ""
        }
      }
      Card(
        modifier = Modifier.fillMaxWidth().testTag("tech_detail_assigned_tech_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = strings.techAdminReceivedByLabel,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Surface(
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text = if (assignedIsPrimary) strings.techAdminPrimaryOwnerLabel else strings.techAdminAddedTechLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (assignedIsPrimary) {
              Image(
                painter = painterResource(id = R.drawable.technician_parvez),
                contentDescription = assignedName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(CircleShape),
              )
            } else {
              TechnicianAvatarPhoto(
                photoUrl = booking.technicianPhotoUrl,
                contentDescription = assignedName,
                size = 48.dp,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = assignedName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = assignedPhone,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
              )
              if (receivedTimeLabel.isNotBlank()) {
                Text(
                  text = receivedTimeLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          Text(
            text = "${strings.techAdminCurrentLocationLabel}: ${String.format(Locale.US, "%.5f, %.5f", techLatLng.latitude, techLatLng.longitude)} • ${String.format(Locale.US, "%.1f", distanceKm)} ${strings.kmUnit} (${travelProgress.progressPercent}%)",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.successFg,
          )

          if (!assignedIsPrimary && assignedPhone.count { it.isDigit() } >= 6) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = { dialPhoneNumber(context, assignedPhone) },
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("tech_detail_call_tech_btn"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(imageVector = Icons.Filled.Call, contentDescription = strings.techAdminCallTechLabel, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = strings.techAdminCallTechLabel, style = MaterialTheme.typography.labelMedium)
              }
              OutlinedButton(
                onClick = { openWhatsAppChat(context, assignedPhone) },
                colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = colors.successBg,
                  contentColor = colors.successFg,
                ),
                border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.4f)),
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("tech_detail_whatsapp_tech_btn"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Chat, contentDescription = strings.whatsappLabel, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = strings.whatsappLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }

    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = strings.techLocationSectionTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        if (areaLabel.isNotBlank()) {
          Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
              .semantics(mergeDescendants = true) {}
              .testTag("tech_detail_service_area"),
          ) {
            Icon(
              imageVector = Icons.Filled.LocationOn,
              contentDescription = strings.areaLabel,
              tint = colors.infoChipFg,
              modifier = Modifier.size(18.dp).padding(top = 2.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = strings.areaLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = areaLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = colors.infoChipFg,
              )
            }
          }
        }
        Row(verticalAlignment = Alignment.Top) {
          Icon(
            imageVector = Icons.Filled.Home,
            contentDescription = strings.addressLabel,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp).padding(top = 2.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = strings.addressLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = booking.addressLine + if (booking.landmarkNote.isNotBlank()) "\n(${booking.landmarkNote})" else "",
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.LocationOn,
            contentDescription = strings.liveLocationLabel,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = strings.liveLocationLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = String.format(Locale.US, "%.5f, %.5f", customerLatLng.latitude, customerLatLng.longitude),
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.secondary,
            )
          }
        }
        if (isConfirmedForMaps) {
          Surface(
            modifier = Modifier.fillMaxWidth().testTag("tech_detail_live_tracker_card"),
            shape = RoundedCornerShape(12.dp),
            color = colors.successBg,
            border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.35f)),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                  Icon(
                    imageVector = Icons.Filled.MyLocation,
                    contentDescription = strings.techLiveLocationActiveLabel,
                    tint = colors.successFg,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = if (travelProgress.hasArrived) strings.technicianArrivedLabel else strings.techLiveLocationActiveLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.successFg,
                  )
                }
                Surface(
                  shape = RoundedCornerShape(50),
                  color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                ) {
                  Text(
                    text = "${travelProgress.progressPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.successFg,
                    modifier = Modifier
                      .padding(horizontal = 8.dp, vertical = 3.dp)
                      .testTag("tech_detail_travel_progress_percent"),
                  )
                }
              }

              Text(
                text = strings.techAutoTrackingActiveHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              LinearProgressIndicator(
                progress = { travelProgress.progressFraction },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(8.dp)
                  .clip(RoundedCornerShape(50))
                  .testTag("tech_detail_travel_progress_bar"),
                color = colors.successFg,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
              )

              Text(
                text = "${strings.traveledDistanceLabel}: ${String.format(Locale.US, "%.1f", travelProgress.traveledKm)} ${strings.kmUnit} • " +
                  "${strings.remainingDistanceLabel}: ${String.format(Locale.US, "%.1f", travelProgress.remainingKm)} ${strings.kmUnit} • " +
                  "${strings.totalDistanceLabel}: ${String.format(Locale.US, "%.1f", travelProgress.totalRouteKm)} ${strings.kmUnit}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.successFg,
                modifier = Modifier.testTag("tech_detail_travel_progress_stats"),
              )

              Text(
                text = "${strings.techLiveGpsCoordsLabel}: ${String.format(Locale.US, "%.5f, %.5f", techLatLng.latitude, techLatLng.longitude)} • ${String.format(Locale.US, "%.1f", distanceKm)} ${strings.kmUnit} (${booking.etaMinutes} ${strings.minsUnit})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
              )
              if (outsideBangladeshGps) {
                Text(
                  text = strings.outsideBangladeshGpsNotice,
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.warningFg,
                  modifier = Modifier.testTag("tech_detail_outside_bd_gps_notice"),
                )
              }
              if (isAssignedToCurrentUser) {
                OutlinedButton(
                  onClick = {
                    if (BangladeshLocationHelper.hasLocationPermission(context)) {
                      fetchAndSyncTechnicianLocation(showSuccessMessage = true)
                    } else {
                      techLocationPermissionLauncher.launch(
                        arrayOf(
                          Manifest.permission.ACCESS_FINE_LOCATION,
                          Manifest.permission.ACCESS_COARSE_LOCATION,
                        )
                      )
                    }
                  },
                  enabled = !isBusy && !isLocatingTech,
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("tech_detail_update_live_gps_btn"),
                ) {
                  if (isLocatingTech) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(
                      imageVector = Icons.Filled.MyLocation,
                      contentDescription = strings.techUpdateLiveLocationBtn,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = when {
                      isLocatingTech -> strings.locatingLabel
                      !hasLocationPerm -> strings.techGrantGpsTrackingBtn
                      else -> strings.techUpdateLiveLocationBtn
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }

          Button(
            onClick = {
              openGoogleMapsNavigation(
                context = context,
                lat = customerLatLng.latitude,
                lng = customerLatLng.longitude,
                originLat = latestLiveTechCoords?.first ?: techLatLng.latitude,
                originLng = latestLiveTechCoords?.second ?: techLatLng.longitude,
                areaHint = booking.serviceArea,
              )
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = GlacierTeal,
              contentColor = PureSurface,
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_detail_open_maps_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Directions,
              contentDescription = strings.openInGoogleMapsBtn,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = strings.openInGoogleMapsBtn,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }

          OutlinedButton(
            onClick = {
              openExternalMapsRoute(
                context = context,
                originLat = latestLiveTechCoords?.first ?: techLatLng.latitude,
                originLng = latestLiveTechCoords?.second ?: techLatLng.longitude,
                destLat = customerLatLng.latitude,
                destLng = customerLatLng.longitude,
                areaHint = booking.serviceArea,
              )
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_detail_view_bd_route_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Directions,
              contentDescription = strings.viewRouteInMapsBtn,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = strings.viewRouteInMapsBtn,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }

    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = strings.techCustomerInfoTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "${booking.customerName.ifBlank { "Customer" }} • ${booking.phoneNumber}",
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = { dialPhoneNumber(context, booking.phoneNumber) },
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("tech_detail_call_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(imageVector = Icons.Filled.Call, contentDescription = strings.techCallCustomer, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = strings.techCallCustomer, style = MaterialTheme.typography.labelMedium)
          }
          OutlinedButton(
            onClick = { openWhatsAppChat(context, booking.phoneNumber) },
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = colors.successBg,
              contentColor = colors.successFg,
            ),
            border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.4f)),
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("tech_detail_whatsapp_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(imageVector = Icons.AutoMirrored.Filled.Chat, contentDescription = strings.whatsappLabel, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = strings.whatsappLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = strings.techStatusControlTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          StatusPill(status = status, language = language)
        }

        if (status != BookingStatus.CANCELLED) {
          val steps = listOf(
            BookingStatus.PENDING,
            BookingStatus.CONFIRMED,
            BookingStatus.ON_THE_WAY,
            BookingStatus.IN_PROGRESS,
            BookingStatus.COMPLETED,
          )
          steps.forEach { step ->
            val reached = status.stepIndex >= step.stepIndex
            val canTapAdvance =
              !isBusy &&
                step.stepIndex > status.stepIndex &&
                isStepTransitionAllowed(status, step)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = canTapAdvance) {
                  onUpdateStatus(step, latestLiveTechCoords?.first, latestLiveTechCoords?.second)
                }
                .padding(vertical = 4.dp, horizontal = 4.dp)
                .testTag("tech_detail_step_${step.name}"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .size(26.dp)
                  .clip(CircleShape)
                  .background(if (reached) SuccessEmerald else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
              ) {
                if (reached) {
                  Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = PureSurface,
                    modifier = Modifier.size(15.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = if (language == AppLanguage.BN) step.titleBn else step.titleEn,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (step == status) FontWeight.Bold else FontWeight.Normal,
                color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        val nextAction: Pair<BookingStatus, String>? =
          when (status) {
            BookingStatus.PENDING -> BookingStatus.CONFIRMED to strings.techActionConfirmOrder
            BookingStatus.CONFIRMED -> BookingStatus.ON_THE_WAY to strings.techActionStartRoute
            BookingStatus.ON_THE_WAY -> BookingStatus.IN_PROGRESS to strings.techActionStartRepair
            BookingStatus.IN_PROGRESS -> BookingStatus.COMPLETED to strings.techActionCompleteRepair
            BookingStatus.COMPLETED, BookingStatus.CANCELLED -> null
          }

        if (nextAction != null) {
          Button(
            onClick = {
              onUpdateStatus(nextAction.first, latestLiveTechCoords?.first, latestLiveTechCoords?.second)
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_detail_next_status_button"),
          ) {
            Text(
              text = nextAction.second,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        if (status == BookingStatus.PENDING || status == BookingStatus.CONFIRMED) {
          OutlinedButton(
            onClick = { onUpdateStatus(BookingStatus.CANCELLED, null, null) },
            enabled = !isBusy,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerFg),
            border = BorderStroke(1.dp, colors.dangerFg.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_detail_cancel_button"),
          ) {
            Text(text = strings.techActionCancelOrder, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    if (isPrimaryTechnician && status != BookingStatus.CANCELLED) {
      val bookedLineItems = remember(booking, isBn) { InvoiceDateHelper.resolveLineItems(booking, isBn) }
      var itemBillInputs by remember(booking.bookingId) {
        mutableStateOf(
          bookedLineItems.associate { item ->
            item.serviceId to if (item.finalAmountBdt > 0L) item.finalAmountBdt.toString() else ""
          }
        )
      }
      var billInputText by rememberSaveable(booking.bookingId) {
        mutableStateOf(
          if (booking.resolvedFinalBillTotal() > 0L) booking.resolvedFinalBillTotal().toString() else ""
        )
      }
      var billInputError by remember(booking.bookingId) { mutableStateOf<String?>(null) }
      LaunchedEffect(booking.bookingId, booking.finalBillBdt, booking.serviceItemBillsBdt, bookedLineItems) {
        itemBillInputs = bookedLineItems.associate { item ->
          item.serviceId to if (item.finalAmountBdt > 0L) item.finalAmountBdt.toString() else ""
        }
        val resolvedTotal = booking.resolvedFinalBillTotal()
        billInputText = if (resolvedTotal > 0L) resolvedTotal.toString() else ""
        billInputError = null
      }

      Card(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("tech_detail_final_bill_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = strings.techFinalBillTitle,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = strings.techFinalBillTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            if (booking.hasFinalBill()) {
              Surface(
                shape = RoundedCornerShape(50),
                color = colors.successBg,
                modifier = Modifier
                  .semantics(mergeDescendants = true) {}
                  .testTag("tech_detail_final_bill_current_badge"),
              ) {
                Text(
                  text = "${strings.techFinalBillCurrentLabel}: ${ParvezServiceCatalog.formatExactBdt(booking.resolvedFinalBillTotal(), isBn)}",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = colors.successFg,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }
          }

          Text(
            text = strings.techFinalBillSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Text(
            text = strings.techServiceItemBillSectionLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )

          bookedLineItems.forEachIndexed { idx, lineItem ->
            val fieldKey = lineItem.serviceId.ifBlank { idx.toString() }
            val currentVal = itemBillInputs[lineItem.serviceId].orEmpty()
            OutlinedTextField(
              value = currentVal,
              onValueChange = { raw ->
                val digits = normalizeToAsciiDigits(raw).filter { ch -> ch in '0'..'9' }.take(6)
                val updatedMap = itemBillInputs.toMutableMap().apply {
                  put(lineItem.serviceId, digits)
                }
                itemBillInputs = updatedMap
                val itemSum = updatedMap.values.mapNotNull { it.toLongOrNull() }.filter { it > 0L }.sum()
                if (itemSum > 0L) {
                  billInputText = itemSum.coerceIn(1L, 100000L).toString()
                }
                if (billInputError != null) billInputError = null
              },
              label = {
                Text("${lineItem.indexDisplay}. ${lineItem.title} (${strings.techServiceItemEstPrefix}: ${lineItem.estimatedRangeDisplay})")
              },
              placeholder = { Text("3500") },
              prefix = { Text("৳ ") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("tech_detail_service_bill_input_$fieldKey"),
            )
          }

          OutlinedTextField(
            value = billInputText,
            onValueChange = { raw ->
              val digits = normalizeToAsciiDigits(raw).filter { ch -> ch in '0'..'9' }.take(6)
              billInputText = digits
              if (bookedLineItems.size == 1) {
                val singleId = bookedLineItems.first().serviceId
                itemBillInputs = mapOf(singleId to digits)
              }
              if (billInputError != null) billInputError = null
            },
            label = { Text(strings.techFinalBillInputLabel) },
            placeholder = { Text("3500") },
            prefix = { Text("৳ ") },
            singleLine = true,
            isError = billInputError != null,
            supportingText = billInputError?.let { err ->
              { Text(text = err, color = MaterialTheme.colorScheme.error) }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("tech_detail_final_bill_input"),
          )

          Button(
            onClick = {
              val parsedItemsMap = mutableMapOf<String, Long>()
              var hasInvalidItem = false
              bookedLineItems.forEach { item ->
                val rawItem = itemBillInputs[item.serviceId]?.trim().orEmpty()
                if (rawItem.isNotEmpty()) {
                  val parsedItem = rawItem.toLongOrNull()
                  if (parsedItem == null || parsedItem !in 1L..100000L) {
                    hasInvalidItem = true
                  } else if (item.serviceId.isNotBlank()) {
                    parsedItemsMap[item.serviceId] = parsedItem
                  }
                }
              }
              val parsed =
                billInputText.trim().toLongOrNull()
                  ?: if (parsedItemsMap.isNotEmpty()) parsedItemsMap.values.sum() else null
              if (hasInvalidItem || parsed == null || parsed !in 1L..100000L) {
                billInputError = strings.techFinalBillInvalidError
              } else {
                billInputError = null
                focusManager.clearFocus()
                onUpdateFinalBill(parsed, parsedItemsMap)
              }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_detail_final_bill_save_btn"),
          ) {
            Icon(
              imageVector = Icons.Filled.Check,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (booking.hasFinalBill()) strings.techFinalBillEditBtn else strings.techFinalBillSaveBtn,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }

          Text(
            text = strings.techFinalBillAutoPaidNote,
            style = MaterialTheme.typography.labelSmall,
            color = colors.successFg,
          )
        }
      }

      var selectedServiceIds by remember(booking.bookingId) {
        mutableStateOf(booking.serviceIds.toSet())
      }
      var visitDateInput by rememberSaveable(booking.bookingId) {
        mutableStateOf(booking.preferredDate)
      }
      var selectedTimeSlot by rememberSaveable(booking.bookingId) {
        mutableStateOf(TimeSlot.entries.firstOrNull { it.name == booking.timeSlot } ?: TimeSlot.MORNING)
      }
      var visitDateError by remember(booking.bookingId) { mutableStateOf<String?>(null) }

      LaunchedEffect(booking.bookingId, booking.serviceIds) {
        selectedServiceIds = booking.serviceIds.toSet()
      }
      LaunchedEffect(booking.bookingId, booking.preferredDate, booking.timeSlot) {
        visitDateInput = booking.preferredDate
        selectedTimeSlot = TimeSlot.entries.firstOrNull { it.name == booking.timeSlot } ?: TimeSlot.MORNING
        visitDateError = null
      }

      Card(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("tech_detail_edit_order_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Edit,
              contentDescription = strings.techEditBookingOrderTitle,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = strings.techEditBookingOrderTitle,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
          Text(
            text = strings.techEditBookingOrderSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Text(
            text = strings.techSelectActualServicesLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary,
          )

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ParvezServiceCatalog.services.forEach { service ->
              val isSelected = service.id in selectedServiceIds
              val rangeLabel = ParvezServiceCatalog.formatBdtRange(
                minBdt = service.estimatedMinBdt,
                maxBdt = service.estimatedMaxBdt,
                isBengali = isBn,
              )
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable(enabled = !isBusy) {
                    selectedServiceIds =
                      if (isSelected) {
                        selectedServiceIds - service.id
                      } else {
                        (selectedServiceIds + service.id).take(10).toSet()
                      }
                  }
                  .testTag("tech_detail_edit_service_${service.id}"),
                shape = RoundedCornerShape(10.dp),
                color =
                  if (isSelected) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                  } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                  },
                border = BorderStroke(
                  width = 1.dp,
                  color =
                    if (isSelected) {
                      MaterialTheme.colorScheme.secondary
                    } else {
                      MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    },
                ),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(22.dp)
                      .clip(RoundedCornerShape(6.dp))
                      .background(
                        if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface
                      ),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (isSelected) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = PureSurface,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = if (isBn) service.titleBn else service.titleEn,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                    Text(
                      text = rangeLabel,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }
              }
            }
          }

          val chosenServices = remember(selectedServiceIds) {
            ParvezServiceCatalog.services.filter { it.id in selectedServiceIds }
          }
          Button(
            onClick = {
              focusManager.clearFocus()
              onUpdateBookedServices(chosenServices)
            },
            enabled = !isBusy && chosenServices.isNotEmpty(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_detail_save_services_btn"),
          ) {
            Icon(
              imageVector = Icons.Filled.Check,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = strings.techSaveServicesBtn,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }

          HorizontalDivider()

          Text(
            text = strings.techVisitScheduleTitle,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary,
          )

          OutlinedTextField(
            value = visitDateInput,
            onValueChange = { raw ->
              visitDateInput = normalizeToAsciiDigits(raw).take(10)
              if (visitDateError != null) visitDateError = null
            },
            label = { Text(strings.techVisitDateInputLabel) },
            placeholder = { Text("2026-12-03") },
            singleLine = true,
            isError = visitDateError != null,
            supportingText = visitDateError?.let { err ->
              { Text(text = err, color = MaterialTheme.colorScheme.error) }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("tech_detail_visit_date_input"),
          )

          Text(
            text = strings.techVisitTimeSlotLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeSlot.entries.chunked(2).forEach { rowSlots ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                rowSlots.forEach { slotItem ->
                  val isSlotSelected = selectedTimeSlot == slotItem
                  Surface(
                    modifier = Modifier
                      .weight(1f)
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(10.dp))
                      .clickable(enabled = !isBusy) { selectedTimeSlot = slotItem }
                      .testTag("tech_detail_visit_slot_${slotItem.name}"),
                    shape = RoundedCornerShape(10.dp),
                    color =
                      if (isSlotSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                      } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                      },
                    border = BorderStroke(
                      width = 1.dp,
                      color =
                        if (isSlotSelected) {
                          MaterialTheme.colorScheme.primary
                        } else {
                          MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        },
                    ),
                  ) {
                    Column(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                      verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                      Text(
                        text = if (isBn) slotItem.titleBn else slotItem.titleEn,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color =
                          if (isSlotSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                          } else {
                            MaterialTheme.colorScheme.onSurface
                          },
                      )
                      Text(
                        text = if (isBn) slotItem.windowBn else slotItem.windowEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }
            }
          }

          OutlinedButton(
            onClick = {
              val cleanDate = normalizeToAsciiDigits(visitDateInput).trim()
              val isValidIsoDate = Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate) &&
                runCatching {
                  SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    isLenient = false
                  }.parse(cleanDate) != null
                }.getOrDefault(false)
              if (!isValidIsoDate) {
                visitDateError = strings.techVisitDateInvalidError
              } else {
                visitDateError = null
                focusManager.clearFocus()
                onUpdateVisitSchedule(cleanDate, selectedTimeSlot)
              }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_detail_save_schedule_btn"),
          ) {
            Icon(
              imageVector = Icons.Filled.Check,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = strings.techSaveVisitScheduleBtn,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }

    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = if (isBn) booking.serviceTitlesBn else booking.serviceTitlesEn,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        val appliance = ApplianceType.entries.firstOrNull { it.name == booking.applianceType }
        val slot = TimeSlot.entries.firstOrNull { it.name == booking.timeSlot }
        val applianceLabel = appliance?.let { if (isBn) it.titleBn else it.titleEn }.orEmpty()
        val applianceSummary = listOf(brandLabel, applianceLabel).filter { it.isNotBlank() }.joinToString(" • ")
        if (applianceSummary.isNotBlank()) {
          Text(
            text = applianceSummary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.SemiBold,
          )
        }
        val preferredDateDisplay = ParvezServiceCatalog.toLocalizedDigits(booking.preferredDate, isBn)
        Text(
          text = "$preferredDateDisplay • ${
            if (slot != null) {
              if (isBn) slot.windowBn else slot.windowEn
            } else {
              booking.timeSlot
            }
          }",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val chargeLabel = if (booking.hasFinalBill()) strings.finalBillLabel else strings.estimatedChargeLabel
        Text(
          text = "$chargeLabel: ${booking.formattedDisplayBill(isBn)}",
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.testTag("tech_detail_charge_text"),
        )
        if (cleanNotes.isNotBlank()) {
          HorizontalDivider()
          Text(
            text = cleanNotes,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (status != BookingStatus.CANCELLED) {
          OutlinedButton(
            onClick = { showInvoiceDialog = true },
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("tech_detail_invoice_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
              contentDescription = strings.viewInvoiceBtn,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "${strings.viewInvoiceBtn} (${invoiceData.invoiceNumber})")
          }
        }
      }
    }

    if (status == BookingStatus.COMPLETED) {
      val completedByIsPrimary = remember(booking) { booking.isAssignedToPrimary() }
      val completedByName =
        if (completedByIsPrimary) {
          if (isBn) ParvezServiceCatalog.TECHNICIAN_NAME_BN else ParvezServiceCatalog.TECHNICIAN_NAME_EN
        } else {
          booking.technicianName.ifBlank { booking.assignedTechnicianKey }
        }
      val completedByPhone =
        if (completedByIsPrimary) {
          ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY
        } else {
          booking.technicianPhone.ifBlank { booking.assignedTechnicianKey }
        }
      val completedAtDisplay = remember(booking.completedAtMillis) {
        if (booking.completedAtMillis > 0L) {
          SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(booking.completedAtMillis))
        } else {
          ""
        }
      }
      val appliance = ApplianceType.entries.firstOrNull { it.name == booking.applianceType }
      val applianceLabel = appliance?.let { if (isBn) it.titleBn else it.titleEn }.orEmpty()
      val fullDeviceInfo = listOf(brandLabel, applianceLabel).filter { it.isNotBlank() }.joinToString(" • ")

      Card(
        modifier = Modifier.fillMaxWidth().testTag("tech_detail_completion_report_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.successBg.copy(alpha = 0.85f)),
        border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.4f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = strings.techAdminCompletedReportTitle,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = colors.successFg,
            )
            Text(
              text = invoiceData.invoiceNumber,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = colors.successFg,
            )
          }
          HorizontalDivider(color = colors.successFg.copy(alpha = 0.25f))
          Text(
            text = "${strings.techAdminReceivedByLabel}: $completedByName ($completedByPhone)",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "${strings.customerSectionLabel}: ${booking.customerName.ifBlank { "Customer" }} • ${booking.phoneNumber}",
            style = MaterialTheme.typography.bodySmall,
          )
          Text(
            text = "${strings.areaLabel}: ${areaLabel.ifBlank { "-" }} • ${strings.addressLabel}: ${booking.addressLine}",
            style = MaterialTheme.typography.bodySmall,
          )
          if (fullDeviceInfo.isNotBlank()) {
            Text(
              text = "$fullDeviceInfo — ${if (isBn) booking.serviceTitlesBn else booking.serviceTitlesEn}",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
            )
          }
          val completionChargeLabel = if (booking.hasFinalBill()) strings.finalBillLabel else strings.estimatedChargeLabel
          Text(
            text = "$completionChargeLabel: ${booking.formattedDisplayBill(isBn)} (${strings.invoicePaidStatusLabel} • ${strings.paymentMethodNote})",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "${strings.warrantySectionTitle}: ${invoiceData.warrantyStartDisplay} – ${invoiceData.warrantyEndDisplay}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (completedAtDisplay.isNotBlank()) {
            Text(
              text = "${strings.techAdminCompletedAtLabel}: $completedAtDisplay",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(16.dp))
  }

  if (showInvoiceDialog) {
    CustomerInvoiceDialog(
      booking = booking,
      language = language,
      strings = strings,
      onDismiss = { showInvoiceDialog = false },
    )
  }
}

private fun isStepTransitionAllowed(current: BookingStatus, next: BookingStatus): Boolean =
  when (current) {
    BookingStatus.PENDING -> next == BookingStatus.CONFIRMED
    BookingStatus.CONFIRMED -> next == BookingStatus.ON_THE_WAY || next == BookingStatus.IN_PROGRESS
    BookingStatus.ON_THE_WAY -> next == BookingStatus.IN_PROGRESS || next == BookingStatus.COMPLETED
    BookingStatus.IN_PROGRESS -> next == BookingStatus.COMPLETED
    BookingStatus.COMPLETED, BookingStatus.CANCELLED -> false
  }

private fun normalizeToAsciiDigits(raw: String): String =
  buildString(raw.length) {
    raw.forEach { ch ->
      if (ch in '০'..'৯') append(('0'.code + (ch - '০')).toChar()) else append(ch)
    }
  }
