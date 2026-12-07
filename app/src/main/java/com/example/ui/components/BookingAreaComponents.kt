package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ServiceZone
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.DarkFrostSurface
import com.example.ui.theme.DarkIceBackground
import com.example.ui.theme.FrostCobalt
import com.example.ui.theme.GlacierTeal
import com.example.ui.theme.PureSurface
import com.example.ui.theme.SuccessEmerald

@Composable
fun ServiceZoneCoverageRadarCard(
  selectedZone: ServiceZone,
  language: AppLanguage,
  modifier: Modifier = Modifier,
) {
  val isBn = language == AppLanguage.BN
  val zoneTitle = if (isBn) selectedZone.titleBn else selectedZone.titleEn
  val zoneEta = if (isBn) selectedZone.etaBn else selectedZone.etaEn

  val zoneOffsetFraction = when (selectedZone.id) {
    "gulshan_banani" -> Offset(0.62f, 0.36f)
    "badda_rampura" -> Offset(0.73f, 0.44f)
    "bashundhara_baridhara" -> Offset(0.76f, 0.28f)
    "khilgaon_malibagh" -> Offset(0.70f, 0.56f)
    "mirpur" -> Offset(0.32f, 0.34f)
    "uttara" -> Offset(0.54f, 0.20f)
    "dhanmondi" -> Offset(0.42f, 0.62f)
    "mohammadpur" -> Offset(0.34f, 0.56f)
    "farmgate_tejgaon" -> Offset(0.48f, 0.48f)
    "motijheel_paltan" -> Offset(0.60f, 0.66f)
    "old_dhaka_wari" -> Offset(0.56f, 0.76f)
    "jatrabari_demra" -> Offset(0.74f, 0.74f)
    "savar_ashulia" -> Offset(0.18f, 0.30f)
    "gazipur_tongi" -> Offset(0.56f, 0.14f)
    "narayanganj" -> Offset(0.84f, 0.82f)
    "keraniganj" -> Offset(0.36f, 0.80f)
    else -> Offset(0.50f, 0.48f)
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(colors = listOf(DarkIceBackground, DarkFrostSurface)),
      )
      .testTag("address_picker_fallback_card"),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cols = 6
      val rows = 4
      val gridColor = GlacierTeal.copy(alpha = 0.16f)
      for (c in 1 until cols) {
        val x = size.width * c / cols
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.2f)
      }
      for (r in 1 until rows) {
        val y = size.height * r / rows
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2f)
      }

      // Passive area dots
      val dots = listOf(
        Offset(0.22f, 0.25f),
        Offset(0.38f, 0.42f),
        Offset(0.78f, 0.30f),
        Offset(0.66f, 0.68f),
        Offset(0.26f, 0.72f),
      )
      dots.forEach { frac ->
        drawCircle(
          color = FrostCobalt.copy(alpha = 0.55f),
          radius = 5f,
          center = Offset(size.width * frac.x, size.height * frac.y),
        )
      }

      // Workshop Hub -> Active Customer Zone dashed path
      val hub = Offset(size.width * 0.72f, size.height * 0.48f)
      val pin = Offset(size.width * zoneOffsetFraction.x, size.height * zoneOffsetFraction.y)
      drawLine(
        color = SuccessEmerald.copy(alpha = 0.65f),
        start = pin,
        end = hub,
        strokeWidth = 3f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
      )

      // Glowing Active Zone Pin
      drawCircle(color = SuccessEmerald.copy(alpha = 0.25f), radius = 34f, center = pin)
      drawCircle(color = SuccessEmerald.copy(alpha = 0.45f), radius = 18f, center = pin)
      drawCircle(color = SuccessEmerald, radius = 9f, center = pin)
    }

    // Bottom-left active zone ETA pill
    Surface(
      modifier = Modifier
        .align(Alignment.BottomStart)
        .padding(12.dp),
      shape = RoundedCornerShape(50),
      color = DarkIceBackground.copy(alpha = 0.90f),
      border = BorderStroke(1.dp, SuccessEmerald.copy(alpha = 0.45f)),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(SuccessEmerald),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "$zoneTitle • $zoneEta",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = PureSurface,
        )
      }
    }
  }
}

@Composable
fun DhakaAreaQuickChipsRow(
  zones: List<ServiceZone>,
  selectedZoneId: String,
  isAddingCustomArea: Boolean,
  language: AppLanguage,
  strings: AppStrings,
  onZoneSelected: (ServiceZone) -> Unit,
  onAddAreaClick: () -> Unit,
  onRemoveCustomZone: (ServiceZone) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isBn = language == AppLanguage.BN
  val listState = rememberLazyListState()
  val firstZone = zones.firstOrNull()
  LaunchedEffect(firstZone?.id, selectedZoneId) {
    if (firstZone?.isCustom == true && firstZone.id == selectedZoneId) {
      listState.animateScrollToItem(0)
    }
  }
  LazyRow(
    state = listState,
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    contentPadding = PaddingValues(vertical = 2.dp),
  ) {
    item(key = "add_custom_area_chip") {
      Surface(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(50))
          .clickable { onAddAreaClick() }
          .testTag("add_area_chip"),
        shape = RoundedCornerShape(50),
        color =
          if (isAddingCustomArea) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(
          1.dp,
          MaterialTheme.colorScheme.primary.copy(alpha = if (isAddingCustomArea) 1f else 0.5f),
        ),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.AddLocationAlt,
            contentDescription = strings.addAreaChipLabel,
            tint =
              if (isAddingCustomArea) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "+ ${strings.addAreaChipLabel}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color =
              if (isAddingCustomArea) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }
    }

    items(zones, key = { it.id }) { zone ->
      val selected = !isAddingCustomArea && zone.id == selectedZoneId
      Surface(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(50))
          .clickable { onZoneSelected(zone) }
          .testTag("zone_chip_${zone.id}"),
        shape = RoundedCornerShape(50),
        color = if (selected) SuccessEmerald else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
          1.dp,
          if (selected) SuccessEmerald else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
      ) {
        Row(
          modifier = Modifier.padding(
            start = 14.dp,
            end = if (zone.isCustom) 6.dp else 14.dp,
            top = 6.dp,
            bottom = 6.dp,
          ),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.LocationOn,
            contentDescription = null,
            tint = if (selected) PureSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (isBn) zone.titleBn else zone.titleEn,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) PureSurface else MaterialTheme.colorScheme.onSurface,
          )
          if (zone.isCustom) {
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
              onClick = { onRemoveCustomZone(zone) },
              modifier = Modifier.size(24.dp).testTag("remove_zone_${zone.id}"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = strings.removeAreaDesc,
                tint = if (selected) PureSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }
      }
    }
  }
}
