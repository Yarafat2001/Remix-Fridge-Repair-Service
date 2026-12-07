package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.ServiceCatalogItem
import com.example.data.model.ServiceCategory
import com.example.data.repository.ApprovedTechnician
import com.example.ui.components.HeroBookingBanner
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.StatusPill
import com.example.ui.components.TechnicianProfileCard
import com.example.ui.components.dialPhoneNumber
import com.example.ui.components.openGoogleReview
import com.example.ui.components.openWhatsAppChat
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.GlacierTeal
import com.example.ui.theme.PureSurface

@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeServicesScreen(
  userDisplayName: String,
  language: AppLanguage,
  strings: AppStrings,
  activeBooking: RepairBooking?,
  approvedTechnicians: List<ApprovedTechnician> = emptyList(),
  onToggleLanguage: () -> Unit,
  onStartBooking: (Set<String>) -> Unit,
  onTrackBooking: (String) -> Unit,
) {
  val context = LocalContext.current
  var selectedCategory by remember { mutableStateOf(ServiceCategory.ALL) }
  var selectedIds by remember { mutableStateOf(setOf<String>()) }

  val filteredServices = remember(selectedCategory) {
    if (selectedCategory == ServiceCategory.ALL) {
      ParvezServiceCatalog.services
    } else {
      ParvezServiceCatalog.services.filter { it.category == selectedCategory }
    }
  }

  val selectedItems = remember(selectedIds) {
    ParvezServiceCatalog.services.filter { it.id in selectedIds }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp)
        .align(Alignment.TopCenter)
        .testTag("home_services_list"),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 12.dp,
        bottom = if (selectedItems.isNotEmpty()) 104.dp else 24.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
              modifier = Modifier.size(46.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.brand_logo),
                contentDescription = strings.brandName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(4.dp),
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "${strings.greetingPrefix} ${userDisplayName.ifBlank { "Guest" }}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = strings.brandName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = strings.brandTagline,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
              )
            }
          }
          Spacer(modifier = Modifier.width(8.dp))
          LanguageTogglePill(language = language, onToggle = onToggleLanguage)
        }
      }

      if (activeBooking != null) {
        item {
          ActiveBookingQuickBanner(
            booking = activeBooking,
            language = language,
            strings = strings,
            onTrackClick = { onTrackBooking(activeBooking.bookingId) },
          )
        }
      }

      item {
        HeroBookingBanner(
          strings = strings,
          onBookNow = {
            val initial = selectedIds.ifEmpty { setOf("checkup_diagnosis") }
            onStartBooking(initial)
          },
          onReviewClick = { openGoogleReview(context) },
        )
      }

      item {
        TechnicianProfileCard(
          language = language,
          strings = strings,
          onCallClick = { dialPhoneNumber(context, ParvezServiceCatalog.TECHNICIAN_PHONE) },
          onWhatsAppClick = {
            openWhatsAppChat(
              context = context,
              phone = ParvezServiceCatalog.TECHNICIAN_WHATSAPP_NUMBER,
              message = strings.whatsappGreeting,
            )
          },
          onBookClick = {
            val initial = selectedIds.ifEmpty { setOf("checkup_diagnosis") }
            onStartBooking(initial)
          },
        )
      }

      item {
        Column {
          Text(
            text = strings.servicesSectionTitle,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = strings.servicesSectionSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      item {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(ServiceCategory.entries) { category ->
            val selected = selectedCategory == category
            FilterChip(
              selected = selected,
              onClick = { selectedCategory = category },
              label = {
                Text(
                  text = if (language == AppLanguage.BN) category.titleBn else category.titleEn,
                  style = MaterialTheme.typography.labelMedium,
                )
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("category_chip_${category.name}"),
            )
          }
        }
      }

      items(filteredServices, key = { it.id }) { service ->
        val isSelected = service.id in selectedIds
        ServiceCatalogCard(
          item = service,
          language = language,
          strings = strings,
          isSelected = isSelected,
          onToggleSelect = {
            selectedIds =
              if (isSelected) selectedIds - service.id
              else if (selectedIds.size < 10) selectedIds + service.id
              else selectedIds
          },
        )
      }
    }

    AnimatedVisibility(
      visible = selectedItems.isNotEmpty(),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .widthIn(max = 680.dp),
    ) {
      val minSum = selectedItems.sumOf { it.estimatedMinBdt }
      val maxSum = selectedItems.sumOf { it.estimatedMaxBdt }
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "${selectedItems.size} ${strings.selectedLabel}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
            )
            Text(
              text = ParvezServiceCatalog.formatBdtRange(minSum, maxSum),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }
          Button(
            onClick = { onStartBooking(selectedIds) },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.surface,
              contentColor = MaterialTheme.colorScheme.primary,
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.minimumInteractiveComponentSize().testTag("proceed_booking_fab"),
          ) {
            Text(
              text = strings.proceedWithCount,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ActiveBookingQuickBanner(
  booking: RepairBooking,
  language: AppLanguage,
  strings: AppStrings,
  onTrackClick: () -> Unit,
) {
  val status = BookingStatus.fromName(booking.status)
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onTrackClick)
      .testTag("active_booking_quick_banner"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(42.dp)
          .clip(CircleShape)
          .background(GlacierTeal),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.LocalShipping,
          contentDescription = null,
          tint = PureSurface,
          modifier = Modifier.size(22.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = strings.activeBookingBannerTitle,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSecondaryContainer,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = if (language == AppLanguage.BN) booking.serviceTitlesBn else booking.serviceTitlesEn,
          style = MaterialTheme.typography.bodySmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        StatusPill(status = status, language = language)
      }
      Spacer(modifier = Modifier.width(8.dp))
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Text(
          text = strings.trackNow,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
      }
    }
  }
}

@Composable
private fun ServiceCatalogCard(
  item: ServiceCatalogItem,
  language: AppLanguage,
  strings: AppStrings,
  isSelected: Boolean,
  onToggleSelect: () -> Unit,
) {
  val icon: ImageVector =
    when {
      item.id == "checkup_diagnosis" -> Icons.Filled.Search
      item.category == ServiceCategory.COOLING -> Icons.Filled.AcUnit
      item.category == ServiceCategory.COMPRESSOR -> Icons.Filled.Build
      item.category == ServiceCategory.ELECTRICAL -> Icons.Filled.ElectricBolt
      else -> Icons.Filled.Kitchen
    }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onToggleSelect)
      .testTag("service_card_${item.id}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(
      containerColor =
        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
    ),
    elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 1.dp),
    border = BorderStroke(
      width = if (isSelected) 1.5.dp else 1.dp,
      color =
        if (isSelected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(
            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            else MaterialTheme.colorScheme.surfaceVariant
          ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (language == AppLanguage.BN) item.titleBn else item.titleEn,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = if (language == AppLanguage.BN) item.symptomBn else item.symptomEn,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))

        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = ParvezServiceCatalog.formatBdtRange(item.estimatedMinBdt, item.estimatedMaxBdt),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }

          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.CenterVertically)) {
            Icon(
              imageVector = Icons.Filled.Schedule,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
              text = if (language == AppLanguage.BN) item.durationLabelBn else item.durationLabelEn,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.CenterVertically)) {
            Icon(
              imageVector = Icons.Filled.Shield,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
              tint = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
              text = if (language == AppLanguage.BN) item.warrantyLabelBn else item.warrantyLabelEn,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
          }
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      Icon(
        imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
        contentDescription = if (isSelected) strings.selectedLabel else strings.selectForBooking,
        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        modifier = Modifier.size(26.dp),
      )
    }
  }
}
