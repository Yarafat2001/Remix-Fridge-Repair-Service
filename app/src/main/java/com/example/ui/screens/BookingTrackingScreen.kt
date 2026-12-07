package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.InvoiceDateHelper
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.TimeSlot
import com.example.data.repository.ApprovedTechnician
import com.example.ui.components.AddedTechniciansSection
import com.example.ui.components.CustomerInvoiceDialog
import com.example.ui.components.GoogleReviewPromptCard
import com.example.ui.components.InteractiveStreetMap
import com.example.ui.components.StatusPill
import com.example.ui.components.buildGoogleMapsDirectionUrl
import com.example.ui.components.buildWhatsAppOrderMessage
import com.example.ui.components.createTechnicianLogoMarkerDescriptor
import com.example.ui.components.dialPhoneNumber
import com.example.ui.components.hasConfiguredMapsApiKey
import com.example.ui.components.openExternalMapsRoute
import com.example.ui.components.openGoogleMapsDirections
import com.example.ui.components.openGoogleReview
import com.example.ui.components.openWhatsAppChat
import com.example.ui.components.resolveConfirmedAddedTechnicians
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.GlacierTeal
import com.example.ui.theme.MascotCrimson
import com.example.ui.theme.PureSurface
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.appColors
import com.example.ui.viewmodel.BookingsViewModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.defaultDateChoices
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
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.launch

@Composable
fun BookingTrackingScreen(
  bookingId: String,
  viewModel: BookingsViewModel,
  language: AppLanguage,
  strings: AppStrings,
  showInvoiceOnLaunch: Boolean = false,
  onNavigateBack: () -> Unit,
) {
  BackHandler(onBack = onNavigateBack)

  val bookingFlow = remember(bookingId) { viewModel.observeSingleBooking(bookingId) }
  val bookingState by bookingFlow.collectAsStateWithLifecycle(initialValue = UiState.Loading)
  val approvedTechnicians by viewModel.approvedTechnicians.collectAsStateWithLifecycle()
  val isBusy by viewModel.isActionBusy.collectAsStateWithLifecycle()

  Column(
    modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onNavigateBack,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("tracking_back_button"),
      ) {
        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
      }
      Column {
        Text(
          text = strings.trackingTitle,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = strings.liveTrackingSubtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    when (val state = bookingState) {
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
          Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(text = strings.emptyActiveTitle)
          }
        } else {
          TrackingContent(
            booking = booking,
            approvedTechnicians = approvedTechnicians,
            isBusy = isBusy,
            language = language,
            strings = strings,
            showInvoiceOnLaunch = showInvoiceOnLaunch,
            onCancel = {
              viewModel.cancelBooking(booking.bookingId) {
                onNavigateBack()
              }
            },
            onReschedule = { date, slot, phone, landmark, notes, done ->
              viewModel.rescheduleBooking(
                bookingId = booking.bookingId,
                preferredDate = date,
                timeSlot = slot,
                phoneNumber = phone,
                landmarkNote = landmark,
                issueNotes = notes,
                onSuccess = done,
              )
            },
          )
        }
      }
    }
  }
}

@Composable
private fun TrackingContent(
  booking: RepairBooking,
  approvedTechnicians: List<ApprovedTechnician>,
  isBusy: Boolean,
  language: AppLanguage,
  strings: AppStrings,
  showInvoiceOnLaunch: Boolean,
  onCancel: () -> Unit,
  onReschedule: (String, TimeSlot, String, String, String, () -> Unit) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val colors = appColors()
  val isBn = language == AppLanguage.BN
  val areaLabel = remember(booking, isBn) { booking.resolvedAreaLabel(isBn) }
  val brandLabel = remember(booking) { booking.resolvedFridgeBrand() }
  val cleanNotes = remember(booking) { booking.resolvedUserIssueNotes() }
  val applianceObj = remember(booking.applianceType) {
    ApplianceType.entries.firstOrNull { it.name == booking.applianceType }
  }
  val hasMapsKey = remember(context) { hasConfiguredMapsApiKey(context) }
  val status = BookingStatus.fromName(booking.status)

  val safeCustomerCoords = remember(booking) { booking.resolvedCustomerCoords() }
  val safeTechCoords = remember(booking) { booking.resolvedTechnicianCoords() }
  val customerLatLng = LatLng(safeCustomerCoords.first, safeCustomerCoords.second)
  val techLatLng = LatLng(safeTechCoords.first, safeTechCoords.second)
  val rawDistanceKm = remember(customerLatLng, techLatLng) {
    ParvezServiceCatalog.haversineKm(
      customerLatLng.latitude,
      customerLatLng.longitude,
      techLatLng.latitude,
      techLatLng.longitude,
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
  val showLiveTechnicianMap =
    status == BookingStatus.CONFIRMED ||
      status == BookingStatus.ON_THE_WAY ||
      status == BookingStatus.IN_PROGRESS ||
      status == BookingStatus.COMPLETED
  val techMarkerIcon = remember(context, hasMapsKey) {
    if (hasMapsKey) createTechnicianLogoMarkerDescriptor(context) else null
  }

  val cameraPositionState = rememberCameraPositionState {
    position = CameraPosition.fromLatLngZoom(customerLatLng, 14f)
  }
  val customerMarkerState = remember(customerLatLng) { MarkerState(position = customerLatLng) }
  val techMarkerState = remember(techLatLng) { MarkerState(position = techLatLng) }

  LaunchedEffect(hasMapsKey, showLiveTechnicianMap, customerLatLng, techLatLng) {
    if (!hasMapsKey) return@LaunchedEffect
    if (!showLiveTechnicianMap) {
      runCatching {
        cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(customerLatLng, 15f))
      }
      return@LaunchedEffect
    }
    runCatching {
      val bounds = LatLngBounds.builder().include(customerLatLng).include(techLatLng).build()
      cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(bounds, 120))
    }.onFailure {
      runCatching {
        cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(customerLatLng, 14f))
      }
    }
  }

  var showCancelDialog by remember { mutableStateOf(false) }
  var showRescheduleDialog by remember { mutableStateOf(false) }
  var autoInvoiceDisplayed by rememberSaveable(booking.bookingId) { mutableStateOf(false) }
  var showInvoiceDialog by remember { mutableStateOf(false) }
  val invoiceData = remember(booking, isBn) { InvoiceDateHelper.buildInvoiceData(booking, isBn) }

  LaunchedEffect(booking.bookingId, showInvoiceOnLaunch) {
    if (showInvoiceOnLaunch && !autoInvoiceDisplayed) {
      showInvoiceDialog = true
      autoInvoiceDisplayed = true
    }
  }

  val scrollState = rememberScrollState()
  var isMapTouching by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(scrollState, enabled = !isMapTouching)
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Card(
      shape = MaterialTheme.shapes.large,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
      elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
      Column {
        Box(modifier = Modifier.fillMaxWidth().height(245.dp)) {
          if (hasMapsKey) {
            GoogleMap(
              modifier = Modifier.fillMaxSize().testTag("tracking_google_map"),
              cameraPositionState = cameraPositionState,
              uiSettings = MapUiSettings(zoomControlsEnabled = true),
            ) {
              Marker(
                state = customerMarkerState,
                title = strings.customerPinLabel,
                snippet = booking.addressLine,
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED),
              )
              if (showLiveTechnicianMap) {
                Marker(
                  state = techMarkerState,
                  title = strings.technicianPinLabel,
                  snippet = "${booking.etaMinutes} ${strings.minsUnit}",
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
              secondaryPinLatLng = if (showLiveTechnicianMap) techLatLng.latitude to techLatLng.longitude else null,
              originLatLng = if (showLiveTechnicianMap) travelProgress.startLat to travelProgress.startLng else null,
              language = language,
              interactivePicker = false,
              pinLabel = strings.customerPinLabel,
              secondaryPinLabel =
                if (showLiveTechnicianMap) {
                  "${strings.technicianPinLabel} (${String.format(Locale.US, "%.1f", distanceKm)} ${strings.kmUnit})"
                } else {
                  ""
                },
              testTagPrefix = "tracking_interactive_map",
              onTouchActiveChanged = { isMapTouching = it },
            )
          }

          if (showLiveTechnicianMap) {
            Surface(
              modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
              shadowElevation = 4.dp,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(
                    text = strings.etaPrefix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "${booking.etaMinutes} ${strings.minsUnit}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Column {
                  Text(
                    text = strings.distanceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "${String.format(Locale.US, "%.1f", distanceKm)} ${strings.kmUnit}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                  )
                }
              }
            }
          } else if (status == BookingStatus.PENDING) {
            Surface(
              modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .testTag("tracking_pending_map_badge"),
              shape = RoundedCornerShape(50),
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
              shadowElevation = 3.dp,
            ) {
              Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                StatusPill(status = status, language = language)
              }
            }
          }

          if (hasMapsKey) {
            IconButton(
              onClick = {
                scope.launch {
                  runCatching {
                    if (showLiveTechnicianMap) {
                      val bounds = LatLngBounds.builder().include(customerLatLng).include(techLatLng).build()
                      cameraPositionState.animate(CameraUpdateFactory.newLatLngBounds(bounds, 120))
                    } else {
                      cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(customerLatLng, 15f))
                    }
                  }
                }
              },
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .background(MaterialTheme.colorScheme.surface, CircleShape)
                .minimumInteractiveComponentSize(),
            ) {
              Icon(
                imageVector = Icons.Filled.MyLocation,
                contentDescription = "Recenter Map",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }

        if (showLiveTechnicianMap) {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("tracking_travel_progress_card"),
            shape = RoundedCornerShape(12.dp),
            color = colors.successBg.copy(alpha = 0.72f),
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
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Filled.MyLocation,
                    contentDescription = strings.liveTravelProgressTitle,
                    tint = colors.successFg,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text =
                      when {
                        travelProgress.hasArrived -> strings.technicianArrivedLabel
                        status == BookingStatus.ON_THE_WAY -> strings.technicianOnTheWayBanner
                        else -> strings.technicianConfirmedTrackingBanner
                      },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.successFg,
                  )
                }
                Surface(
                  shape = RoundedCornerShape(50),
                  color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                  modifier = Modifier.testTag("tracking_travel_progress_percent"),
                ) {
                  Text(
                    text = "${travelProgress.progressPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.successFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }

              LinearProgressIndicator(
                progress = { travelProgress.progressFraction },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(8.dp)
                  .clip(RoundedCornerShape(50))
                  .testTag("tracking_travel_progress_bar"),
                color = colors.successFg,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column {
                  Text(
                    text = strings.traveledDistanceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "${String.format(Locale.US, "%.1f", travelProgress.traveledKm)} ${strings.kmUnit}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.successFg,
                  )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Text(
                    text = strings.remainingDistanceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "${String.format(Locale.US, "%.1f", travelProgress.remainingKm)} ${strings.kmUnit}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = strings.totalDistanceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "${String.format(Locale.US, "%.1f", travelProgress.totalRouteKm)} ${strings.kmUnit}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }

              if (
                !hasMapsKey && (
                  status == BookingStatus.CONFIRMED ||
                    status == BookingStatus.ON_THE_WAY ||
                    status == BookingStatus.IN_PROGRESS
                  )
              ) {
                OutlinedButton(
                  onClick = {
                    openExternalMapsRoute(
                      context = context,
                      originLat = techLatLng.latitude,
                      originLng = techLatLng.longitude,
                      destLat = customerLatLng.latitude,
                      destLng = customerLatLng.longitude,
                    )
                  },
                  modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("tracking_open_maps_route_button"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Icon(imageVector = Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(text = strings.viewRouteInMapsBtn, style = MaterialTheme.typography.labelLarge)
                }
              }
            }
          }
        } else if (status == BookingStatus.PENDING) {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("tracking_pending_notice_card"),
            shape = RoundedCornerShape(12.dp),
            color = colors.warningBg.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, colors.warningFg.copy(alpha = 0.35f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.MyLocation,
                contentDescription = strings.pendingTrackingMapNotice,
                tint = colors.warningFg,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = strings.pendingTrackingMapNotice,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.warningFg,
              )
            }
          }
        }
      }
    }

    val primaryTechName =
      if (isBn) ParvezServiceCatalog.TECHNICIAN_NAME_BN else ParvezServiceCatalog.TECHNICIAN_NAME_EN
    val primaryTechPhone = ParvezServiceCatalog.TECHNICIAN_PHONE
    val primaryTechDisplayPhone = ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY
    fun buildTrackingWhatsAppMsg(techName: String? = null): String {
      val serviceLabel = if (isBn) booking.serviceTitlesBn else booking.serviceTitlesEn
      val slotObj = TimeSlot.entries.firstOrNull { it.name == booking.timeSlot } ?: TimeSlot.MORNING
      val fridgeSummary = buildString {
        if (brandLabel.isNotBlank()) append("$brandLabel • ")
        append(if (applianceObj != null) (if (isBn) applianceObj.titleBn else applianceObj.titleEn) else booking.applianceType)
      }
      return buildWhatsAppOrderMessage(
        isBengali = isBn,
        orderRef = invoiceData.invoiceNumber,
        servicesLabel = serviceLabel,
        fridgeDetails = fridgeSummary,
        estimatedCharge = booking.formattedDisplayBill(isBn),
        customerName = booking.customerName,
        customerPhone = booking.phoneNumber,
        addressLine = booking.addressLine,
        landmarkNote = booking.landmarkNote,
        serviceArea = areaLabel,
        preferredDate = booking.preferredDate,
        timeWindow = if (isBn) slotObj.windowBn else slotObj.windowEn,
        issueNotes = cleanNotes,
        customerLat = customerLatLng.latitude,
        customerLng = customerLatLng.longitude,
        technicianGreetingName = techName,
      )
    }

    Card(
      modifier = Modifier.fillMaxWidth().testTag("tracking_primary_technician_card"),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Image(
            painter = painterResource(id = R.drawable.technician_parvez),
            contentDescription = primaryTechName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(52.dp).clip(CircleShape),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = strings.verifiedTechnicianHeader,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = primaryTechName,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "${strings.contactLabel}: $primaryTechDisplayPhone",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Medium,
            )
            Text(
              text = "${strings.workshopAddressLabel}: ${
                if (isBn) ParvezServiceCatalog.SHOP_ADDRESS_BN else ParvezServiceCatalog.SHOP_ADDRESS_EN
              }",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = { dialPhoneNumber(context, primaryTechPhone) },
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("tracking_call_tech_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(imageVector = Icons.Filled.Call, contentDescription = strings.callTechnician, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = strings.callTechnician, style = MaterialTheme.typography.labelMedium)
          }

          OutlinedButton(
            onClick = {
              openWhatsAppChat(context, primaryTechPhone, buildTrackingWhatsAppMsg(null))
            },
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = colors.successBg,
              contentColor = colors.successFg,
            ),
            border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.4f)),
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("tracking_whatsapp_tech_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(imageVector = Icons.AutoMirrored.Filled.Chat, contentDescription = strings.whatsappLabel, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = strings.whatsappLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          }
        }

        Button(
          onClick = {
            openWhatsAppChat(context, primaryTechPhone, buildTrackingWhatsAppMsg(null))
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = SuccessEmerald,
            contentColor = PureSurface,
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("tracking_whatsapp_order_confirm_button"),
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

    val confirmedAddedTechnicians = remember(approvedTechnicians, booking) {
      resolveConfirmedAddedTechnicians(approvedTechnicians, booking)
    }
    if (confirmedAddedTechnicians.isNotEmpty()) {
      AddedTechniciansSection(
        technicians = confirmedAddedTechnicians,
        strings = strings,
        sectionTestTag = "tracking_added_technicians_section",
        cardTestTagPrefix = "tracking_added_tech_card",
        photoTestTagPrefix = "tracking_added_tech_photo",
        callTestTagPrefix = "tracking_added_tech_call",
        whatsappTestTagPrefix = "tracking_added_tech_whatsapp",
        onWhatsAppClick = { tech, phone ->
          val techName = tech.displayName.ifBlank { tech.rawContact }
          openWhatsAppChat(
            context = context,
            phone = phone,
            message = buildTrackingWhatsAppMsg(techName),
          )
        },
      )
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
            text = strings.statusTimelineTitle,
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
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier = Modifier
                  .size(26.dp)
                  .clip(CircleShape)
                  .background(
                    if (reached) SuccessEmerald else MaterialTheme.colorScheme.surfaceVariant
                  ),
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
              )
            }
          }

          if (status == BookingStatus.COMPLETED) {
            Spacer(modifier = Modifier.height(4.dp))
            GoogleReviewPromptCard(
              strings = strings,
              onReviewClick = { openGoogleReview(context) },
              testTag = "completed_work_google_review_card",
              title = strings.workCompletedReviewTitle,
              subtitle = strings.workCompletedReviewSubtitle,
              reviewUrl = ParvezServiceCatalog.GOOGLE_REVIEW_URL,
            )
          }
        }

        HorizontalDivider()

        Text(
          text = if (language == AppLanguage.BN) booking.serviceTitlesBn else booking.serviceTitlesEn,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        val isPaid = status == BookingStatus.COMPLETED
        val paymentSuffix = if (isPaid) strings.invoicePaidStatusLabel else strings.payOnCompletionChip
        val applianceLabel = applianceObj?.let { if (isBn) it.titleBn else it.titleEn }.orEmpty()
        val applianceSummary = listOf(brandLabel, applianceLabel).filter { it.isNotBlank() }.joinToString(" • ")
        if (applianceSummary.isNotBlank()) {
          Text(
            text = applianceSummary,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.SemiBold,
          )
        }
        val trackingChargeLabel = if (booking.hasFinalBill()) strings.finalBillLabel else strings.estimatedChargeLabel
        Text(
          text = "$trackingChargeLabel: ${booking.formattedDisplayBill(isBn)} ($paymentSuffix)",
          style = MaterialTheme.typography.bodySmall,
          color = if (isPaid) colors.successFg else MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
        if (booking.phoneNumber.isNotBlank()) {
          Text(
            text = "${strings.customerContactLabel}: ${booking.customerName.ifBlank { "Customer" }} • ${booking.phoneNumber}",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("tracking_customer_contact"),
          )
        }
        if (areaLabel.isNotBlank()) {
          Text(
            text = "${strings.areaLabel}: $areaLabel",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("tracking_service_area"),
          )
        }
        Text(
          text = "${strings.addressLabel}: ${booking.addressLine}" + if (booking.landmarkNote.isNotBlank()) " (${booking.landmarkNote})" else "",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (cleanNotes.isNotBlank()) {
          Text(
            text = "${strings.issueNotesLabel}: $cleanNotes",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        val isTechnicianConfirmed =
          status == BookingStatus.CONFIRMED ||
            status == BookingStatus.ON_THE_WAY ||
            status == BookingStatus.IN_PROGRESS
        if (isTechnicianConfirmed) {
          val liveDirectionUrl = remember(customerLatLng) {
            buildGoogleMapsDirectionUrl(customerLatLng.latitude, customerLatLng.longitude)
          }
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(12.dp))
              .clickable {
                openExternalMapsRoute(
                  context = context,
                  originLat = techLatLng.latitude,
                  originLng = techLatLng.longitude,
                  destLat = customerLatLng.latitude,
                  destLng = customerLatLng.longitude,
                )
              }
              .testTag("tracking_live_location_directions_card"),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.Directions,
                contentDescription = strings.openDirectionsInMapsBtn,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${strings.liveLocationLabel}: ${String.format(Locale.US, "%.5f, %.5f", customerLatLng.latitude, customerLatLng.longitude)}",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "${strings.techLiveGpsCoordsLabel}: ${String.format(Locale.US, "%.5f, %.5f", techLatLng.latitude, techLatLng.longitude)} • ${strings.openDirectionsInMapsBtn}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else if (status == BookingStatus.PENDING) {
          Text(
            text = "${strings.liveLocationLabel}: ${strings.liveLocationHint}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (status != BookingStatus.CANCELLED) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = colors.successBg,
            border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.3f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = strings.warrantySectionTitle,
                tint = colors.successFg,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${strings.warrantySectionTitle} (${invoiceData.invoiceNumber})",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = colors.successFg,
                )
                Text(
                  text = "${invoiceData.warrantyStartDisplay} – ${invoiceData.warrantyEndDisplay}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              OutlinedButton(
                onClick = { showInvoiceDialog = true },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("tracking_view_invoice_button"),
                border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.successFg),
                shape = RoundedCornerShape(10.dp),
              ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = strings.viewInvoiceBtn, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = strings.viewInvoiceBtn, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }

    if (status == BookingStatus.PENDING || status == BookingStatus.CONFIRMED) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (status == BookingStatus.PENDING) {
          OutlinedButton(
            onClick = { showRescheduleDialog = true },
            enabled = !isBusy,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("reschedule_booking_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(imageVector = Icons.Filled.EditCalendar, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = strings.rescheduleBtn, style = MaterialTheme.typography.labelLarge)
          }
        }
        Button(
          onClick = { showCancelDialog = true },
          enabled = !isBusy,
          colors = ButtonDefaults.buttonColors(
            containerColor = colors.dangerBg,
            contentColor = colors.dangerFg,
          ),
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("cancel_booking_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Text(text = strings.cancelBookingBtn, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
      }
    }

    Spacer(modifier = Modifier.height(16.dp))
  }

  if (showCancelDialog) {
    AlertDialog(
      onDismissRequest = { showCancelDialog = false },
      title = { Text(strings.cancelDialogTitle) },
      text = { Text(strings.cancelDialogBody) },
      confirmButton = {
        Button(
          onClick = {
            showCancelDialog = false
            onCancel()
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = MascotCrimson,
            contentColor = PureSurface,
          ),
        ) {
          Text(strings.confirmCancelBtn)
        }
      },
      dismissButton = {
        TextButton(onClick = { showCancelDialog = false }) {
          Text(strings.keepBookingBtn)
        }
      },
    )
  }

  if (showInvoiceDialog) {
    CustomerInvoiceDialog(
      booking = booking,
      language = language,
      strings = strings,
      onDismiss = { showInvoiceDialog = false },
    )
  }

  if (showRescheduleDialog) {
    RescheduleBookingDialog(
      booking = booking,
      language = language,
      strings = strings,
      onDismiss = { showRescheduleDialog = false },
      onSave = { date, slot, phone, landmark, notes ->
        onReschedule(date, slot, phone, landmark, notes) {
          showRescheduleDialog = false
        }
      },
    )
  }
}

@Composable
private fun RescheduleBookingDialog(
  booking: RepairBooking,
  language: AppLanguage,
  strings: AppStrings,
  onDismiss: () -> Unit,
  onSave: (String, TimeSlot, String, String, String) -> Unit,
) {
  val dateChoices = remember { defaultDateChoices() }
  val isBn = language == AppLanguage.BN
  val areaLabel = remember(booking, isBn) { booking.resolvedAreaLabel(isBn) }
  val brandLabel = remember(booking) { booking.resolvedFridgeBrand() }
  var selectedDate by remember { mutableStateOf(booking.preferredDate.ifBlank { dateChoices.first() }) }
  var selectedSlot by remember {
    mutableStateOf(TimeSlot.entries.firstOrNull { it.name == booking.timeSlot } ?: TimeSlot.MORNING)
  }
  var phone by remember { mutableStateOf(booking.phoneNumber) }
  var landmark by remember { mutableStateOf(booking.landmarkNote) }
  var notes by remember { mutableStateOf(booking.resolvedUserIssueNotes()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.rescheduleDialogTitle) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val headerMeta = listOfNotNull(
          brandLabel.takeIf { it.isNotBlank() },
          areaLabel.takeIf { it.isNotBlank() }?.let { "${strings.areaLabel}: $it" },
        ).joinToString(" • ")
        if (headerMeta.isNotBlank()) {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .semantics(mergeDescendants = true) {}
              .testTag("reschedule_area_brand_pill"),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = headerMeta,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          dateChoices.forEach { dateStr ->
            val active = selectedDate == dateStr
            Surface(
              modifier = Modifier.weight(1f).clickable { selectedDate = dateStr },
              shape = RoundedCornerShape(10.dp),
              color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Box(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = dateStr.takeLast(5),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                  color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        TimeSlot.entries.forEach { slot ->
          val active = selectedSlot == slot
          Surface(
            modifier = Modifier.fillMaxWidth().clickable { selectedSlot = slot },
            shape = RoundedCornerShape(10.dp),
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
          ) {
            Text(
              text = if (isBn) "${slot.titleBn} (${slot.windowBn})" else "${slot.titleEn} (${slot.windowEn})",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
              color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it.take(30) },
          label = { Text(strings.phoneLabel) },
          placeholder = { Text(strings.phonePlaceholder) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
        )
        OutlinedTextField(
          value = landmark,
          onValueChange = { landmark = it.take(250) },
          label = { Text(strings.landmarkLabel) },
          singleLine = true,
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it.take(500) },
          label = { Text(strings.issueNotesLabel) },
          maxLines = 3,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(selectedDate, selectedSlot, phone, landmark, notes) },
        enabled = phone.trim().length >= 6,
      ) {
        Text(strings.saveChangesBtn)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(strings.backBtn)
      }
    },
  )
}
