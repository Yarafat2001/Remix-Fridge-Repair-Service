package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.PureSurface
import com.example.ui.theme.appColors

@Composable
fun IncomingBookingAlertBanner(
  booking: RepairBooking?,
  isRinging: Boolean,
  isActionBusy: Boolean,
  language: AppLanguage,
  strings: AppStrings,
  onReceiveOrder: (RepairBooking) -> Unit,
  onStopSound: (RepairBooking) -> Unit,
  onViewDetails: (RepairBooking) -> Unit,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = booking != null,
    enter = fadeIn(tween(200)) + expandVertically(tween(240)),
    exit = fadeOut(tween(180)) + shrinkVertically(tween(200)),
    modifier = modifier,
  ) {
    val activeBooking = booking ?: return@AnimatedVisibility
    val colors = appColors()
    val isBn = language == AppLanguage.BN
    val areaLabel = remember(activeBooking, isBn) { activeBooking.resolvedAreaLabel(isBn) }
    val serviceTitle = if (isBn) activeBooking.serviceTitlesBn else activeBooking.serviceTitlesEn
    val chargeText = ParvezServiceCatalog.formatBdtRange(
      activeBooking.estimatedMinBdt,
      activeBooking.estimatedMaxBdt,
    )

    val pulseTransition = rememberInfiniteTransition(label = "incoming_ring_pulse")
    val pulseScale by pulseTransition.animateFloat(
      initialValue = 1.0f,
      targetValue = if (isRinging) 1.14f else 1.0f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 520),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "ring_scale",
    )

    Card(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp)
        .testTag("tech_incoming_booking_alert_card"),
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.5.dp, colors.dangerFg.copy(alpha = 0.7f)),
      elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(
            Brush.linearGradient(
              colors = listOf(
                colors.dangerBg.copy(alpha = 0.85f),
                colors.warningBg.copy(alpha = 0.75f),
              )
            )
          )
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier = Modifier
              .size(46.dp)
              .scale(pulseScale)
              .clip(CircleShape)
              .background(colors.dangerFg),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isRinging) Icons.Filled.PhoneInTalk else Icons.Filled.NotificationsActive,
              contentDescription = strings.techIncomingAlertBannerTitle,
              tint = PureSurface,
              modifier = Modifier.size(24.dp),
            )
          }

          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Surface(
              shape = RoundedCornerShape(50),
              color = colors.dangerFg.copy(alpha = 0.16f),
            ) {
              Text(
                text = strings.techIncomingAlertBannerBadge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.dangerFg,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = strings.techIncomingAlertBannerTitle,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          TextButton(
            onClick = { onViewDetails(activeBooking) },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("tech_alert_view_btn"),
          ) {
            Text(
              text = strings.techIncomingAlertViewBtn,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = "${activeBooking.customerName.ifBlank { "Customer" }} • ${activeBooking.phoneNumber}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (serviceTitle.isNotBlank()) {
            Text(
              text = "$serviceTitle ($chargeText)",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (areaLabel.isNotBlank()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = strings.areaLabel,
                tint = colors.infoChipFg,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = "$areaLabel • ${activeBooking.addressLine}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Button(
            onClick = { onReceiveOrder(activeBooking) },
            enabled = !isActionBusy,
            colors = ButtonDefaults.buttonColors(
              containerColor = colors.successFg,
              contentColor = PureSurface,
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("tech_alert_receive_btn"),
          ) {
            Icon(
              imageVector = Icons.Filled.Call,
              contentDescription = strings.techIncomingAlertReceiveBtn,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = strings.techIncomingAlertReceiveBtn,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          OutlinedButton(
            onClick = { onStopSound(activeBooking) },
            colors = ButtonDefaults.outlinedButtonColors(
              contentColor = colors.dangerFg,
            ),
            border = BorderStroke(1.dp, colors.dangerFg.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("tech_alert_stop_btn"),
          ) {
            Icon(
              imageVector = Icons.Filled.NotificationsOff,
              contentDescription = strings.techIncomingAlertStopSoundBtn,
              modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = strings.techIncomingAlertStopSoundBtn,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}
