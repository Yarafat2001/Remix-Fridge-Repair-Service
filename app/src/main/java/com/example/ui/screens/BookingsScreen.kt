package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.InvoiceDateHelper
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.TimeSlot
import com.example.ui.components.GoogleReviewPromptCard
import com.example.ui.components.StatusPill
import com.example.ui.components.openGoogleReview
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.appColors
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingsScreen(
  bookingsState: UiState<List<RepairBooking>>,
  language: AppLanguage,
  strings: AppStrings,
  onSelectBooking: (String) -> Unit,
  onStartNewBooking: () -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) }

  Column(
    modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
  ) {
    Text(
      text = strings.bookingsTitle,
      style = MaterialTheme.typography.headlineSmall,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )

    SecondaryTabRow(selectedTabIndex = selectedTab) {
      Tab(
        selected = selectedTab == 0,
        onClick = { selectedTab = 0 },
        text = { Text(strings.activeTab) },
        modifier = Modifier.testTag("tab_active_bookings"),
      )
      Tab(
        selected = selectedTab == 1,
        onClick = { selectedTab = 1 },
        text = { Text(strings.historyTab) },
        modifier = Modifier.testTag("tab_history_bookings"),
      )
    }

    when (bookingsState) {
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
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = bookingsState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.tertiary,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
      is UiState.Success -> {
        val all = bookingsState.data
        val activeList = all.filter {
          it.status != BookingStatus.COMPLETED.name && it.status != BookingStatus.CANCELLED.name
        }
        val historyList = all.filter {
          it.status == BookingStatus.COMPLETED.name || it.status == BookingStatus.CANCELLED.name
        }
        val displayList = if (selectedTab == 0) activeList else historyList

        if (displayList.isEmpty()) {
          EmptyBookingsState(
            isActiveTab = selectedTab == 0,
            strings = strings,
            onBookNow = onStartNewBooking,
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(displayList, key = { it.bookingId }) { booking ->
              BookingSummaryCard(
                booking = booking,
                language = language,
                strings = strings,
                onClick = { onSelectBooking(booking.bookingId) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BookingSummaryCard(
  booking: RepairBooking,
  language: AppLanguage,
  strings: AppStrings,
  onClick: () -> Unit,
) {
  val context = LocalContext.current
  val colors = appColors()
  val isBn = language == AppLanguage.BN
  val status = BookingStatus.fromName(booking.status)
  val appliance = ApplianceType.entries.firstOrNull { it.name == booking.applianceType }
  val slot = TimeSlot.entries.firstOrNull { it.name == booking.timeSlot }
  val areaLabel = remember(booking, isBn) { booking.resolvedAreaLabel(isBn) }
  val brandLabel = remember(booking) { booking.resolvedFridgeBrand() }
  val invoiceData = remember(booking, isBn) { InvoiceDateHelper.buildInvoiceData(booking, isBn) }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("booking_card_${booking.bookingId}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StatusPill(status = status, language = language)
          if (status == BookingStatus.COMPLETED) {
            Surface(
              shape = RoundedCornerShape(50),
              color = colors.successBg,
            ) {
              Text(
                text = strings.invoicePaidStatusLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.successFg,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
        }
        Text(
          text = booking.formattedDisplayBill(isBn),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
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
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.secondary,
          fontWeight = FontWeight.SemiBold,
        )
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

      if (status != BookingStatus.CANCELLED) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.VerifiedUser,
            contentDescription = strings.warrantySectionTitle,
            modifier = Modifier.size(16.dp),
            tint = colors.successFg,
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "${invoiceData.invoiceNumber} • ${invoiceData.warrantyStartDisplay} – ${invoiceData.warrantyEndDisplay}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.successFg,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (areaLabel.isNotBlank()) {
        Text(
          text = "${strings.areaLabel}: $areaLabel",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.testTag("booking_card_area_${booking.bookingId}"),
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.LocationOn,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = booking.addressLine,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = strings.trackNow,
          tint = MaterialTheme.colorScheme.primary,
        )
      }

      if (status == BookingStatus.COMPLETED) {
        Spacer(modifier = Modifier.height(4.dp))
        GoogleReviewPromptCard(
          strings = strings,
          onReviewClick = { openGoogleReview(context) },
          testTag = "history_completed_review_card_${booking.bookingId}",
          title = strings.workCompletedReviewTitle,
          subtitle = strings.workCompletedReviewSubtitle,
          reviewUrl = ParvezServiceCatalog.GOOGLE_REVIEW_URL,
        )
      }
    }
  }
}

@Composable
private fun EmptyBookingsState(
  isActiveTab: Boolean,
  strings: AppStrings,
  onBookNow: () -> Unit,
) {
  Box(
    modifier = Modifier.fillMaxSize().padding(32.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        modifier = Modifier.size(72.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = if (isActiveTab) Icons.Filled.EventAvailable else Icons.Filled.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(34.dp),
          )
        }
      }
      Text(
        text = if (isActiveTab) strings.emptyActiveTitle else strings.emptyHistoryTitle,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = if (isActiveTab) strings.emptyActiveSubtitle else strings.emptyHistorySubtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (isActiveTab) {
        Spacer(modifier = Modifier.height(4.dp))
        Button(
          onClick = onBookNow,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("empty_bookings_cta"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(imageVector = Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = strings.bookRepairCta, style = MaterialTheme.typography.labelLarge)
        }
      }
    }
  }
}
