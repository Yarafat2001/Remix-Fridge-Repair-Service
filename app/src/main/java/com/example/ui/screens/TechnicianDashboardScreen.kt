package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.InvoiceDateHelper
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.TimeSlot
import com.example.data.repository.ApprovedTechnician
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.StatusPill
import com.example.ui.components.TechnicianAvatarPhoto
import com.example.ui.components.dialPhoneNumber
import com.example.ui.components.openGoogleMapsNavigation
import com.example.ui.components.openWhatsAppChat
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.GlacierTeal
import com.example.ui.theme.PureSurface
import com.example.ui.theme.appColors
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ADMIN_FILTER_ALL = "ALL"
private const val ADMIN_FILTER_PRIMARY = "PRIMARY"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechnicianDashboardScreen(
  ordersState: UiState<List<RepairBooking>>,
  isActionBusy: Boolean,
  actionMessage: String?,
  language: AppLanguage,
  strings: AppStrings,
  onToggleLanguage: () -> Unit,
  onSelectOrder: (RepairBooking) -> Unit,
  onUpdateStatus: (RepairBooking, BookingStatus) -> Unit,
  isPrimaryTechnician: Boolean = true,
  approvedTechnicians: List<ApprovedTechnician> = emptyList(),
  activeTrackableCount: Int = 0,
  isLiveBackgroundTracking: Boolean = false,
  hasLocationPermission: Boolean = true,
  isDeviceGpsOn: Boolean = true,
  liveSyncedCoords: Pair<Double, Double>? = null,
  onRequestLocationPermission: () -> Unit = {},
  onOpenLocationSettings: () -> Unit = {},
) {
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }
  var selectedTechFilterKey by rememberSaveable { mutableStateOf(ADMIN_FILTER_ALL) }
  val colors = appColors()
  val isBn = language == AppLanguage.BN

  Column(
    modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Surface(
          shape = RoundedCornerShape(50),
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Verified,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = if (isPrimaryTechnician) strings.techAdminPortalBadge else strings.techPortalBadge,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = if (isPrimaryTechnician) strings.techAdminPortalTitle else strings.techDashboardTitle,
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = if (isPrimaryTechnician) strings.techAdminPortalSubtitle else strings.techDashboardSubtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      LanguageTogglePill(language = language, onToggle = onToggleLanguage)
    }

    if (activeTrackableCount > 0) {
      val needsPermission = !hasLocationPermission
      val needsGps = hasLocationPermission && !isDeviceGpsOn
      val bgColor = if (needsPermission || needsGps) colors.warningBg else colors.successBg
      val fgColor = if (needsPermission || needsGps) colors.warningFg else colors.successFg
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .padding(bottom = 8.dp)
          .testTag("tech_dashboard_live_tracking_banner"),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.35f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.MyLocation,
              contentDescription = null,
              tint = fgColor,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = when {
                needsPermission -> strings.techBgTrackingNeedsPermBanner
                needsGps -> strings.techBgTrackingGpsOffBanner
                else -> String.format(strings.techBgTrackingActiveBanner, activeTrackableCount)
              },
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              color = fgColor,
              modifier = Modifier.weight(1f),
            )
          }
          if (!needsPermission && !needsGps && liveSyncedCoords != null && isLiveBackgroundTracking) {
            Text(
              text = "${strings.techLiveGpsCoordsLabel}: ${String.format(Locale.US, "%.5f, %.5f", liveSyncedCoords.first, liveSyncedCoords.second)}",
              style = MaterialTheme.typography.labelSmall,
              color = fgColor,
              fontWeight = FontWeight.Medium,
            )
          }
          if (needsPermission) {
            Button(
              onClick = onRequestLocationPermission,
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(containerColor = fgColor),
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("tech_dashboard_grant_gps_btn"),
            ) {
              Text(text = strings.techGrantGpsTrackingBtn, style = MaterialTheme.typography.labelMedium)
            }
          } else if (needsGps) {
            Button(
              onClick = onOpenLocationSettings,
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(containerColor = fgColor),
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("tech_dashboard_open_gps_settings_btn"),
            ) {
              Text(text = strings.techOpenLocationSettingsBtn, style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }
    }

    if (!actionMessage.isNullOrBlank()) {
      val isWarningMsg = actionMessage == strings.techOrderAlreadyClaimedMsg
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .padding(bottom = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (isWarningMsg) colors.warningBg else colors.successBg,
      ) {
        Text(
          text = actionMessage,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.SemiBold,
          color = if (isWarningMsg) colors.warningFg else colors.successFg,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
      }
    }

    when (ordersState) {
      is UiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
      is UiState.Error -> {
        Box(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = ordersState.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.tertiary,
            textAlign = TextAlign.Center,
          )
        }
      }
      is UiState.Success -> {
        val all = ordersState.data
        val activeFilter = if (isPrimaryTechnician) selectedTechFilterKey else ADMIN_FILTER_ALL
        val pendingList = all.filter { it.status == BookingStatus.PENDING.name }
        val activeList = all.filter {
          (it.status == BookingStatus.CONFIRMED.name ||
            it.status == BookingStatus.ON_THE_WAY.name ||
            it.status == BookingStatus.IN_PROGRESS.name) &&
            it.matchesAdminTechFilter(activeFilter, approvedTechnicians)
        }
        val completedList = all.filter {
          (it.status == BookingStatus.COMPLETED.name || it.status == BookingStatus.CANCELLED.name) &&
            it.matchesAdminTechFilter(activeFilter, approvedTechnicians)
        }
        val showAdminOversight =
          isPrimaryTechnician &&
            (approvedTechnicians.isNotEmpty() ||
              all.any { it.status != BookingStatus.PENDING.name && !it.isAssignedToPrimary() })

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          StatSummaryChip(
            label = strings.techTabPending,
            count = pendingList.size,
            bgColor = colors.warningBg,
            fgColor = colors.warningFg,
            modifier = Modifier.weight(1f),
          )
          StatSummaryChip(
            label = strings.techTabActive,
            count = activeList.size,
            bgColor = MaterialTheme.colorScheme.primaryContainer,
            fgColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f),
          )
          StatSummaryChip(
            label = strings.techTabCompleted,
            count = completedList.size,
            bgColor = colors.successBg,
            fgColor = colors.successFg,
            modifier = Modifier.weight(1f),
          )
        }

        SecondaryTabRow(selectedTabIndex = selectedTab) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("${strings.techTabPending} (${pendingList.size})") },
            modifier = Modifier.testTag("tech_tab_pending"),
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("${strings.techTabActive} (${activeList.size})") },
            modifier = Modifier.testTag("tech_tab_active"),
          )
          Tab(
            selected = selectedTab == 2,
            onClick = { selectedTab = 2 },
            text = { Text("${strings.techTabCompleted} (${completedList.size})") },
            modifier = Modifier.testTag("tech_tab_completed"),
          )
        }

        val displayList =
          when (selectedTab) {
            0 -> pendingList
            1 -> activeList
            else -> completedList
          }

        if (displayList.isEmpty() && !showAdminOversight) {
          TechEmptyState(selectedTab = selectedTab, strings = strings)
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("tech_orders_lazy_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (showAdminOversight) {
              item(key = "tech_admin_oversight_card") {
                AdminTechnicianOversightCard(
                  allBookings = all,
                  approvedTechnicians = approvedTechnicians,
                  selectedFilterKey = activeFilter,
                  isBn = isBn,
                  strings = strings,
                  onSelectFilter = { newKey ->
                    selectedTechFilterKey = newKey
                    if (newKey != ADMIN_FILTER_ALL && selectedTab == 0) {
                      val techActiveCount = all.count {
                        (it.status == BookingStatus.CONFIRMED.name ||
                          it.status == BookingStatus.ON_THE_WAY.name ||
                          it.status == BookingStatus.IN_PROGRESS.name) &&
                          it.matchesAdminTechFilter(newKey, approvedTechnicians)
                      }
                      val techDoneCount = all.count {
                        (it.status == BookingStatus.COMPLETED.name ||
                          it.status == BookingStatus.CANCELLED.name) &&
                          it.matchesAdminTechFilter(newKey, approvedTechnicians)
                      }
                      selectedTab = if (techActiveCount > 0 || techDoneCount == 0) 1 else 2
                    }
                  },
                )
              }
            }

            if (displayList.isEmpty()) {
              item(key = "tech_empty_filtered") {
                Box(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  TechEmptyState(
                    selectedTab = selectedTab,
                    strings = strings,
                    fillHeight = false,
                  )
                }
              }
            } else {
              items(displayList, key = { "${it.userId}_${it.bookingId}" }) { booking ->
                TechnicianOrderCard(
                  booking = booking,
                  isActionBusy = isActionBusy,
                  isPrimaryTechnician = isPrimaryTechnician,
                  language = language,
                  strings = strings,
                  onClick = { onSelectOrder(booking) },
                  onUpdateStatus = { nextStatus -> onUpdateStatus(booking, nextStatus) },
                )
              }
            }
          }
        }
      }
    }
  }
}

private fun RepairBooking.matchesAdminTechFilter(
  filterKey: String,
  approvedTechnicians: List<ApprovedTechnician>,
): Boolean {
  if (filterKey == ADMIN_FILTER_ALL) return true
  if (filterKey == ADMIN_FILTER_PRIMARY) return isAssignedToPrimary()
  val normalizedTarget = ParvezServiceCatalog.normalizePhoneKey(filterKey)
  val matchedTech = approvedTechnicians.firstOrNull {
    ParvezServiceCatalog.normalizePhoneKey(it.contactKey) == normalizedTarget
  }
  val aliases = buildSet {
    if (normalizedTarget.isNotBlank()) add(normalizedTarget)
    if (matchedTech != null) {
      add(ParvezServiceCatalog.normalizePhoneKey(matchedTech.contactKey))
      add(ParvezServiceCatalog.normalizePhoneKey(matchedTech.rawContact))
      add(ParvezServiceCatalog.normalizePhoneKey(matchedTech.resolvedPhoneNumber()))
    }
  }.filter { it.isNotBlank() }.toSet()
  val claimedKey = ParvezServiceCatalog.normalizePhoneKey(assignedTechnicianKey)
  val techPhoneKey = ParvezServiceCatalog.normalizePhoneKey(technicianPhone)
  return claimedKey in aliases || (!isAssignedToPrimary() && techPhoneKey in aliases)
}

@Composable
private fun AdminTechnicianOversightCard(
  allBookings: List<RepairBooking>,
  approvedTechnicians: List<ApprovedTechnician>,
  selectedFilterKey: String,
  isBn: Boolean,
  strings: AppStrings,
  onSelectFilter: (String) -> Unit,
) {
  val context = LocalContext.current
  val colors = appColors()
  val nonPendingOrders = remember(allBookings) {
    allBookings.filter { it.status != BookingStatus.PENDING.name }
  }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("tech_admin_oversight_card"),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
    ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = strings.techAdminOverviewTitle,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )

      LazyRow(
        modifier = Modifier.testTag("tech_admin_filters_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        item(key = "filter_all") {
          FilterChip(
            selected = selectedFilterKey == ADMIN_FILTER_ALL,
            onClick = { onSelectFilter(ADMIN_FILTER_ALL) },
            label = { Text("${strings.techAdminAllFilter} (${nonPendingOrders.size})") },
            modifier = Modifier.testTag("tech_admin_filter_all"),
          )
        }
        item(key = "filter_primary") {
          val primaryCount = nonPendingOrders.count { it.isAssignedToPrimary() }
          FilterChip(
            selected = selectedFilterKey == ADMIN_FILTER_PRIMARY,
            onClick = { onSelectFilter(ADMIN_FILTER_PRIMARY) },
            label = { Text("${strings.techAdminPrimaryOwnerLabel} ($primaryCount)") },
            modifier = Modifier.testTag("tech_admin_filter_primary"),
          )
        }
        items(approvedTechnicians, key = { it.contactKey }) { tech ->
          val techCount = nonPendingOrders.count {
            it.matchesAdminTechFilter(tech.contactKey, approvedTechnicians)
          }
          val techName = tech.displayName.ifBlank { tech.rawContact }
          FilterChip(
            selected = ParvezServiceCatalog.normalizePhoneKey(selectedFilterKey) ==
              ParvezServiceCatalog.normalizePhoneKey(tech.contactKey),
            onClick = { onSelectFilter(tech.contactKey) },
            label = { Text("$techName ($techCount)") },
            modifier = Modifier.testTag("tech_admin_filter_${tech.contactKey}"),
          )
        }
      }

      if (approvedTechnicians.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          approvedTechnicians.forEach { tech ->
            val techName = tech.displayName.ifBlank { tech.rawContact }
            val techActive = allBookings.filter {
              (it.status == BookingStatus.CONFIRMED.name ||
                it.status == BookingStatus.ON_THE_WAY.name ||
                it.status == BookingStatus.IN_PROGRESS.name) &&
                it.matchesAdminTechFilter(tech.contactKey, approvedTechnicians)
            }
            val techCompleted = allBookings.filter {
              it.status == BookingStatus.COMPLETED.name &&
                it.matchesAdminTechFilter(tech.contactKey, approvedTechnicians)
            }
            val latestActive = techActive.firstOrNull()
            val phoneToCall = tech.resolvedPhoneNumber()

            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectFilter(tech.contactKey) }
                .testTag("tech_admin_tech_summary_${tech.contactKey}"),
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(
                1.dp,
                if (ParvezServiceCatalog.normalizePhoneKey(selectedFilterKey) ==
                  ParvezServiceCatalog.normalizePhoneKey(tech.contactKey)
                ) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                },
              ),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                TechnicianAvatarPhoto(
                  photoUrl = tech.photoUrl,
                  contentDescription = techName,
                  size = 38.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "$techName • ${strings.techAdminActiveCountLabel}: ${techActive.size} • ${strings.techAdminCompletedCountLabel}: ${techCompleted.size}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val statusDetail =
                    when {
                      latestActive != null -> {
                        val coords = latestActive.resolvedTechnicianCoords()
                        val area = latestActive.resolvedAreaLabel(isBn).ifBlank { latestActive.addressLine }
                        "${latestActive.customerName.ifBlank { "Customer" }} ($area) • ${String.format(Locale.US, "%.4f, %.4f", coords.first, coords.second)}"
                      }
                      techCompleted.isNotEmpty() -> {
                        val lastDone = techCompleted.first()
                        "${strings.techAdminCompletedCountLabel}: ${techCompleted.size} (${lastDone.resolvedAreaLabel(isBn).ifBlank { lastDone.customerName }})"
                      }
                      else -> strings.techAdminNoAssignedJobsMsg
                    }
                  Text(
                    text = statusDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (latestActive != null) colors.successFg else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (phoneToCall.isNotBlank()) {
                  IconButton(
                    onClick = { dialPhoneNumber(context, phoneToCall) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("tech_admin_call_${tech.contactKey}"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Call,
                      contentDescription = "${strings.techAdminCallTechLabel}: $techName",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StatSummaryChip(
  label: String,
  count: Int,
  bgColor: androidx.compose.ui.graphics.Color,
  fgColor: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    color = bgColor.copy(alpha = 0.85f),
    border = BorderStroke(1.dp, fgColor.copy(alpha = 0.25f)),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = count.toString(),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = fgColor,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = fgColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun TechnicianOrderCard(
  booking: RepairBooking,
  isActionBusy: Boolean,
  isPrimaryTechnician: Boolean,
  language: AppLanguage,
  strings: AppStrings,
  onClick: () -> Unit,
  onUpdateStatus: (BookingStatus) -> Unit,
) {
  val context = LocalContext.current
  val colors = appColors()
  val isBn = language == AppLanguage.BN
  val status = BookingStatus.fromName(booking.status)
  val appliance = ApplianceType.entries.firstOrNull { it.name == booking.applianceType }
  val slot = TimeSlot.entries.firstOrNull { it.name == booking.timeSlot }
  val areaLabel = remember(booking, isBn) { booking.resolvedAreaLabel(isBn) }
  val brandLabel = remember(booking) { booking.resolvedFridgeBrand() }
  val cleanNotes = remember(booking) { booking.resolvedUserIssueNotes() }
  val isConfirmedForMaps =
    status == BookingStatus.CONFIRMED ||
      status == BookingStatus.ON_THE_WAY ||
      status == BookingStatus.IN_PROGRESS

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("tech_order_card_${booking.bookingId}"),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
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
        StatusPill(status = status, language = language)
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = booking.formattedDisplayBill(isBn),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = strings.techOrderDetailTitle,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Text(
        text = if (isBn) booking.serviceTitlesBn else booking.serviceTitlesEn,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      val applianceLabel = appliance?.let { if (isBn) it.titleBn else it.titleEn }.orEmpty()
      val applianceSummary = listOf(brandLabel, applianceLabel).filter { it.isNotBlank() }.joinToString(" • ")
      if (applianceSummary.isNotBlank()) {
        Text(
          text = applianceSummary,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.secondary,
          fontWeight = FontWeight.SemiBold,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = booking.customerName.ifBlank { "Customer" },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = booking.phoneNumber,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(
            onClick = { dialPhoneNumber(context, booking.phoneNumber) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("tech_call_${booking.bookingId}"),
          ) {
            Icon(
              imageVector = Icons.Filled.Call,
              contentDescription = strings.techCallCustomer,
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          IconButton(
            onClick = { openWhatsAppChat(context, booking.phoneNumber) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("tech_whatsapp_${booking.bookingId}"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Chat,
              contentDescription = strings.whatsappLabel,
              tint = colors.successFg,
            )
          }
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.Schedule,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "${booking.preferredDate} • ${
            if (slot != null) {
              if (isBn) slot.windowBn else slot.windowEn
            } else {
              booking.timeSlot
            }
          }",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (areaLabel.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = colors.infoChipBg,
          border = BorderStroke(1.dp, colors.infoChipFg.copy(alpha = 0.28f)),
          modifier = Modifier
            .semantics(mergeDescendants = true) {}
            .testTag("tech_order_area_${booking.bookingId}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.LocationOn,
              contentDescription = strings.areaLabel,
              tint = colors.infoChipFg,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "${strings.areaLabel}: $areaLabel",
              style = MaterialTheme.typography.labelLarge,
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
          modifier = Modifier.size(16.dp).padding(top = 2.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "${strings.addressLabel}: ${booking.addressLine}" +
            if (booking.landmarkNote.isNotBlank()) " (${booking.landmarkNote})" else "",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      if (cleanNotes.isNotBlank()) {
        Text(
          text = "${strings.issueNotesLabel}: $cleanNotes",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      val safeCustomerCoords = remember(booking) { booking.resolvedCustomerCoords() }
      val safeTechCoords = remember(booking) { booking.resolvedTechnicianCoords() }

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
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("tech_order_assigned_tech_${booking.bookingId}"),
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (assignedIsPrimary) {
              Image(
                painter = painterResource(id = R.drawable.technician_parvez),
                contentDescription = assignedName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(36.dp).clip(CircleShape),
              )
            } else {
              TechnicianAvatarPhoto(
                photoUrl = booking.technicianPhotoUrl,
                contentDescription = assignedName,
                size = 36.dp,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${strings.techAdminReceivedByLabel}: $assignedName",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "${if (assignedIsPrimary) strings.techAdminPrimaryOwnerLabel else strings.techAdminAddedTechLabel} • $assignedPhone",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (status != BookingStatus.COMPLETED) {
                Text(
                  text = "${strings.techAdminCurrentLocationLabel}: ${String.format(Locale.US, "%.5f, %.5f", safeTechCoords.first, safeTechCoords.second)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.successFg,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
            if (!assignedIsPrimary && assignedPhone.count { it.isDigit() } >= 6) {
              IconButton(
                onClick = { dialPhoneNumber(context, assignedPhone) },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("tech_order_call_tech_${booking.bookingId}"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Call,
                  contentDescription = strings.techAdminCallTechLabel,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }

      if (isPrimaryTechnician && status == BookingStatus.COMPLETED) {
        val invoiceData = remember(booking, isBn) { InvoiceDateHelper.buildInvoiceData(booking, isBn) }
        val completedByName =
          if (booking.isAssignedToPrimary()) {
            if (isBn) ParvezServiceCatalog.TECHNICIAN_NAME_BN else ParvezServiceCatalog.TECHNICIAN_NAME_EN
          } else {
            booking.technicianName.ifBlank { booking.assignedTechnicianKey }
          }
        val completedDateText = remember(booking.completedAtMillis) {
          if (booking.completedAtMillis > 0L) {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(booking.completedAtMillis))
          } else {
            ""
          }
        }
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("tech_order_completed_report_${booking.bookingId}"),
          shape = RoundedCornerShape(12.dp),
          color = colors.successBg.copy(alpha = 0.75f),
          border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.35f)),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                  contentDescription = null,
                  tint = colors.successFg,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = strings.techAdminCompletedReportTitle,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = colors.successFg,
                )
              }
              Text(
                text = invoiceData.invoiceNumber,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.successFg,
              )
            }
            HorizontalDivider(color = colors.successFg.copy(alpha = 0.2f))
            Text(
              text = "${strings.techAdminReceivedByLabel}: $completedByName",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "${strings.customerSectionLabel}: ${booking.customerName.ifBlank { "Customer" }} (${booking.phoneNumber}) • ${areaLabel.ifBlank { booking.addressLine }}",
              style = MaterialTheme.typography.bodySmall,
            )
            val adminChargeLabel = if (booking.hasFinalBill()) strings.finalBillLabel else strings.estimatedChargeLabel
            Text(
              text = "$adminChargeLabel: ${booking.formattedDisplayBill(isBn)} • ${strings.invoicePaidStatusLabel}",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "${strings.warrantySectionTitle}: ${invoiceData.warrantyStartDisplay} – ${invoiceData.warrantyEndDisplay}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (completedDateText.isNotBlank()) {
              Text(
                text = "${strings.techAdminCompletedAtLabel}: $completedDateText",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = strings.techAdminViewFullReportBtn,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.LocationOn,
          contentDescription = strings.liveLocationLabel,
          modifier = Modifier.size(16.dp),
          tint = MaterialTheme.colorScheme.secondary,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "${strings.liveLocationLabel}: ${String.format(Locale.US, "%.5f, %.5f", safeCustomerCoords.first, safeCustomerCoords.second)}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.secondary,
          fontWeight = FontWeight.Medium,
        )
      }

      if (isConfirmedForMaps) {
        val travelProgress = remember(booking) { booking.computeTravelProgress() }
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("tech_order_live_tracking_${booking.bookingId}"),
          shape = RoundedCornerShape(12.dp),
          color = colors.successBg,
          border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.35f)),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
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
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (travelProgress.hasArrived) strings.technicianArrivedLabel else strings.technicianConfirmedTrackingBanner,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = colors.successFg,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = "${travelProgress.progressPercent}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.successFg,
              )
            }
            LinearProgressIndicator(
              progress = { travelProgress.progressFraction },
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
              color = colors.successFg,
              trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
              text = "${strings.traveledDistanceLabel}: ${String.format(Locale.US, "%.1f", travelProgress.traveledKm)} ${strings.kmUnit} • " +
                "${strings.remainingDistanceLabel}: ${String.format(Locale.US, "%.1f", travelProgress.remainingKm)} ${strings.kmUnit} (${booking.etaMinutes} ${strings.minsUnit})",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.Medium,
            )
            Text(
              text = strings.techViewLiveMapBtn,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        Button(
          onClick = {
            openGoogleMapsNavigation(
              context = context,
              lat = safeCustomerCoords.first,
              lng = safeCustomerCoords.second,
              originLat = safeTechCoords.first,
              originLng = safeTechCoords.second,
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
            .testTag("tech_open_maps_${booking.bookingId}"),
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
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = { onUpdateStatus(nextAction.first) },
            enabled = !isActionBusy,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("tech_action_next_${booking.bookingId}"),
          ) {
            Text(
              text = nextAction.second,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (status == BookingStatus.PENDING) {
            OutlinedButton(
              onClick = { onUpdateStatus(BookingStatus.CANCELLED) },
              enabled = !isActionBusy,
              colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerFg),
              border = BorderStroke(1.dp, colors.dangerFg.copy(alpha = 0.5f)),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("tech_action_cancel_${booking.bookingId}"),
            ) {
              Text(
                text = strings.techActionCancelOrder,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TechEmptyState(
  selectedTab: Int,
  strings: AppStrings,
  fillHeight: Boolean = true,
) {
  val (icon, title, subtitle) =
    when (selectedTab) {
      0 -> Triple(Icons.Filled.HourglassTop, strings.techEmptyPendingTitle, strings.techEmptyPendingSubtitle)
      1 -> Triple(Icons.Filled.Build, strings.techEmptyActiveTitle, strings.techEmptyActiveSubtitle)
      else -> Triple(Icons.Filled.CheckCircle, strings.techEmptyCompletedTitle, strings.techEmptyCompletedSubtitle)
    }

  Box(
    modifier = (if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()).padding(32.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        modifier = Modifier.size(68.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp),
          )
        }
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}
