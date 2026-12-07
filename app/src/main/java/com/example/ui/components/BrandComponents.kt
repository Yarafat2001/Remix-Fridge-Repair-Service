package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import coil.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.repository.ApprovedTechnician
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.FrostCobalt
import com.example.ui.theme.GlacierTeal
import com.example.ui.theme.PureSurface
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.theme.appColors

@Composable
fun LanguageTogglePill(
  language: AppLanguage,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(50))
      .clickable(onClick = onToggle)
      .testTag("language_toggle_pill"),
    shape = RoundedCornerShape(50),
    color = MaterialTheme.colorScheme.primaryContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Filled.Translate,
        contentDescription = "Switch Language",
        modifier = Modifier.size(16.dp),
        tint = MaterialTheme.colorScheme.primary,
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = if (language == AppLanguage.BN) "বাংলা / EN" else "EN / বাংলা",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
  }
}

@Composable
fun StatusPill(
  status: BookingStatus,
  language: AppLanguage,
  modifier: Modifier = Modifier,
) {
  val colors = appColors()
  val (bgColor, fgColor) =
    when (status) {
      BookingStatus.PENDING -> colors.warningBg to colors.warningFg
      BookingStatus.CONFIRMED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
      BookingStatus.ON_THE_WAY -> colors.infoChipBg to colors.infoChipFg
      BookingStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
      BookingStatus.COMPLETED -> colors.successBg to colors.successFg
      BookingStatus.CANCELLED -> colors.dangerBg to colors.dangerFg
    }
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = bgColor,
  ) {
    Text(
      text = if (language == AppLanguage.BN) status.titleBn else status.titleEn,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
      color = fgColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun TechnicianProfileCard(
  language: AppLanguage,
  strings: AppStrings,
  onCallClick: () -> Unit,
  onWhatsAppClick: () -> Unit,
  onBookClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth().testTag("primary_technician_card"),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(modifier = Modifier.size(64.dp)) {
          Image(
            painter = painterResource(id = R.drawable.technician_parvez),
            contentDescription = strings.leadTechnicianTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(64.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.surfaceVariant),
          )
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.align(Alignment.BottomEnd).size(22.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Verified,
              contentDescription = "Verified Technician",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(2.dp),
            )
          }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings.verifiedTechnicianHeader,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text =
              if (language == AppLanguage.BN) {
                ParvezServiceCatalog.TECHNICIAN_NAME_BN
              } else {
                ParvezServiceCatalog.TECHNICIAN_NAME_EN
              },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = strings.techExperienceBadge,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "${ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY} • ${strings.whatsappLabel}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = Modifier
          .fillMaxWidth()
          .semantics(mergeDescendants = true) {}
          .testTag("home_technician_contact_address"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.Call,
              contentDescription = strings.contactLabel,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "${strings.contactLabel}: ${ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY}",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Row(verticalAlignment = Alignment.Top) {
            Icon(
              imageVector = Icons.Filled.LocationOn,
              contentDescription = strings.workshopAddressLabel,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(15.dp).padding(top = 2.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "${strings.workshopAddressLabel}: ${
                if (language == AppLanguage.BN) ParvezServiceCatalog.SHOP_ADDRESS_BN else ParvezServiceCatalog.SHOP_ADDRESS_EN
              }",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onCallClick)
            .testTag("call_technician_button"),
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Filled.Call,
              contentDescription = strings.callTechnician,
              modifier = Modifier.size(16.dp),
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = strings.callTechnician,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        val colors = appColors()
        Surface(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onWhatsAppClick)
            .testTag("whatsapp_technician_button"),
          shape = RoundedCornerShape(10.dp),
          color = colors.successBg,
          border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.35f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Chat,
              contentDescription = strings.whatsappLabel,
              modifier = Modifier.size(16.dp),
              tint = colors.successFg,
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = strings.whatsappLabel,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = colors.successFg,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Button(
          onClick = onBookClick,
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .testTag("technician_book_button"),
          shape = RoundedCornerShape(10.dp),
          contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        ) {
          Text(
            text = strings.bookRepairCta,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

fun resolveConfirmedAddedTechnicians(
  approvedTechnicians: List<ApprovedTechnician>,
  booking: RepairBooking?,
): List<ApprovedTechnician> {
  if (booking == null) return emptyList()
  val status = BookingStatus.fromName(booking.status)
  if (
    status != BookingStatus.CONFIRMED &&
    status != BookingStatus.ON_THE_WAY &&
    status != BookingStatus.IN_PROGRESS
  ) {
    return emptyList()
  }

  val assignedName = booking.technicianName.trim()
  val assignedPhone = booking.technicianPhone.trim()
  val assignedPhoneKey = ParvezServiceCatalog.normalizePhoneKey(assignedPhone)

  val isPrimaryName =
    assignedName.isBlank() ||
      assignedName.equals(ParvezServiceCatalog.TECHNICIAN_NAME_EN, ignoreCase = true) ||
      assignedName == ParvezServiceCatalog.TECHNICIAN_NAME_BN ||
      assignedName.equals("Parvez Ahmed", ignoreCase = true) ||
      assignedName.equals("Md. Parvez Ahmed", ignoreCase = true) ||
      assignedName == "মোঃ পারভেজ আহমেদ"
  val isPrimaryPhone =
    assignedPhoneKey.isBlank() ||
      ParvezServiceCatalog.isPrimaryProviderContact(assignedPhoneKey)

  if (isPrimaryName && isPrimaryPhone) {
    return emptyList()
  }

  val nonPrimaryApproved = approvedTechnicians.filter {
    it.active && !ParvezServiceCatalog.isPrimaryProviderContact(it.contactKey)
  }
  val matched =
    if (!isPrimaryPhone) {
      nonPrimaryApproved.firstOrNull {
        it.contactKey == assignedPhoneKey ||
          ParvezServiceCatalog.normalizePhoneKey(it.resolvedPhoneNumber()) == assignedPhoneKey
      }
    } else {
      null
    } ?: nonPrimaryApproved.firstOrNull {
      assignedName.isNotBlank() && it.displayName.trim().equals(assignedName, ignoreCase = true)
    }

  val effectivePhone =
    if (!isPrimaryPhone) {
      assignedPhone.ifBlank { matched?.resolvedPhoneNumber().orEmpty() }
    } else {
      matched?.resolvedPhoneNumber().orEmpty()
    }
  val effectivePhoto =
    booking.technicianPhotoUrl.trim().ifBlank { matched?.photoUrl.orEmpty().trim() }
  val effectiveKey =
    matched?.contactKey?.takeIf { it.isNotBlank() }
      ?: assignedPhoneKey.takeIf { !isPrimaryPhone && it.isNotBlank() }
      ?: assignedName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "added_tech" }
  val effectiveName =
    assignedName.ifBlank { matched?.displayName.orEmpty() }.ifBlank { effectivePhone }
  val effectiveRawContact =
    matched?.rawContact.orEmpty().ifBlank { effectivePhone.ifBlank { effectiveName } }

  return listOf(
    ApprovedTechnician(
      contactKey = effectiveKey,
      displayName = effectiveName,
      rawContact = effectiveRawContact,
      phoneNumber = effectivePhone,
      photoUrl = effectivePhoto,
      active = true,
    )
  )
}

@Composable
fun TechnicianAvatarPhoto(
  photoUrl: String,
  contentDescription: String,
  size: Dp = 52.dp,
  modifier: Modifier = Modifier,
) {
  val trimmed = photoUrl.trim()
  val decodedBitmap = remember(trimmed) { decodeTechnicianPhotoDataUrl(trimmed) }
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.primaryContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
    modifier = modifier.size(size),
  ) {
    when {
      decodedBitmap != null -> {
        Image(
          bitmap = decodedBitmap,
          contentDescription = contentDescription,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().clip(CircleShape),
        )
      }
      trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("content://", ignoreCase = true) -> {
        AsyncImage(
          model = trimmed,
          contentDescription = contentDescription,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().clip(CircleShape),
        )
      }
      else -> {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(size * 0.54f),
          )
        }
      }
    }
  }
}

@Composable
fun AddedTechniciansSection(
  technicians: List<ApprovedTechnician>,
  strings: AppStrings,
  onWhatsAppClick: (ApprovedTechnician, String) -> Unit,
  modifier: Modifier = Modifier,
  sectionTestTag: String = "added_technicians_section",
  cardTestTagPrefix: String = "added_tech_card",
  photoTestTagPrefix: String = "added_tech_photo",
  callTestTagPrefix: String = "added_tech_call",
  whatsappTestTagPrefix: String = "added_tech_whatsapp",
) {
  if (technicians.isEmpty()) return
  val context = androidx.compose.ui.platform.LocalContext.current
  val colors = appColors()

  Column(
    modifier = modifier.fillMaxWidth().testTag(sectionTestTag),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.size(30.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.PersonAdd,
            contentDescription = strings.addedTechniciansSectionTitle,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(16.dp),
          )
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = strings.addedTechniciansSectionTitle,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = strings.addedTechniciansSectionSubtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    technicians.forEach { tech ->
      val name = tech.displayName.ifBlank { tech.rawContact.ifBlank { tech.contactKey } }
      val phone = tech.resolvedPhoneNumber()
      val contactDisplay = phone.ifBlank { tech.rawContact.ifBlank { tech.contactKey } }
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("${cardTestTagPrefix}_${tech.contactKey}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            TechnicianAvatarPhoto(
              photoUrl = tech.photoUrl,
              contentDescription = name,
              size = 54.dp,
              modifier = Modifier.testTag("${photoTestTagPrefix}_${tech.contactKey}"),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
              ) {
                Text(
                  text = strings.addedTechnicianRoleBadge,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${strings.contactLabel}: $contactDisplay",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }

          if (phone.isNotBlank()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { dialPhoneNumber(context, phone) }
                  .testTag("${callTestTagPrefix}_${tech.contactKey}"),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.Center,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = strings.callTechnician,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                  Spacer(modifier = Modifier.width(5.dp))
                  Text(
                    text = strings.callTechnician,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              Surface(
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { onWhatsAppClick(tech, phone) }
                  .testTag("${whatsappTestTagPrefix}_${tech.contactKey}"),
                shape = RoundedCornerShape(10.dp),
                color = colors.successBg,
                border = BorderStroke(1.dp, colors.successFg.copy(alpha = 0.35f)),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.Center,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = strings.whatsappLabel,
                    modifier = Modifier.size(16.dp),
                    tint = colors.successFg,
                  )
                  Spacer(modifier = Modifier.width(5.dp))
                  Text(
                    text = strings.whatsappLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.successFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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

@Composable
fun HeroBookingBanner(
  strings: AppStrings,
  onBookNow: () -> Unit,
  onReviewClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.linearGradient(
            colors = listOf(FrostCobalt, GlacierTeal)
          )
        )
        .padding(18.dp)
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Surface(
              shape = RoundedCornerShape(50),
              color = PureSurface.copy(alpha = 0.18f),
            ) {
              Text(
                text = strings.payOnCompletionChip,
                style = MaterialTheme.typography.labelSmall,
                color = PureSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = strings.emergencyBannerTitle,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = PureSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = strings.emergencyBannerSubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = PureSurface.copy(alpha = 0.9f),
            )
          }

          Spacer(modifier = Modifier.width(10.dp))

          Surface(
            shape = RoundedCornerShape(18.dp),
            color = PureSurface,
            border = BorderStroke(1.dp, PureSurface.copy(alpha = 0.28f)),
            modifier = Modifier.size(112.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.img_app_front),
              contentDescription = strings.emergencyBannerTitle,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxWidth().height(112.dp),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Button(
            onClick = onBookNow,
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.surface,
              contentColor = MaterialTheme.colorScheme.primary,
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("hero_book_now_button"),
          ) {
            Text(
              text = strings.bookRepairCta,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Surface(
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(12.dp))
              .clickable(onClick = onReviewClick)
              .testTag("hero_google_review_button"),
            shape = RoundedCornerShape(12.dp),
            color = PureSurface.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, PureSurface.copy(alpha = 0.55f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = strings.postReviewCta,
                tint = WarningContainer,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = strings.postReviewCta,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = PureSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun GoogleReviewPromptCard(
  strings: AppStrings,
  onReviewClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String = "map_pin_google_review_card",
  title: String = strings.postReviewCta,
  subtitle: String = strings.postReviewSubtitle,
  reviewUrl: String? = null,
) {
  val colors = appColors()
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onReviewClick)
      .testTag(testTag),
    shape = RoundedCornerShape(14.dp),
    color = colors.warningBg.copy(alpha = 0.75f),
    border = BorderStroke(1.dp, colors.warningFg.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.size(34.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = title,
            tint = WarningAmber,
            modifier = Modifier.size(18.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (!reviewUrl.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = reviewUrl,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      Icon(
        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
        contentDescription = title,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

fun dialPhoneNumber(context: Context, phone: String) {
  val resolvedPhone = ParvezServiceCatalog.resolveTechnicianPhone(phone)
  val intent = Intent(Intent.ACTION_DIAL).apply {
    data = Uri.parse("tel:$resolvedPhone")
  }
  runCatching { context.startActivity(intent) }
    .onFailure {
      Toast.makeText(context, resolvedPhone, Toast.LENGTH_SHORT).show()
    }
}

fun openWhatsAppChat(context: Context, phone: String, message: String = "") {
  val digits = ParvezServiceCatalog.toWhatsAppDigits(phone)
  val url =
    if (message.isNotBlank()) {
      "https://wa.me/$digits?text=${Uri.encode(message)}"
    } else {
      "https://wa.me/$digits"
    }
  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
  runCatching { context.startActivity(intent) }
    .onFailure {
      Toast.makeText(context, "WhatsApp: ${ParvezServiceCatalog.TECHNICIAN_PHONE_DISPLAY}", Toast.LENGTH_SHORT).show()
    }
}

fun buildGoogleMapsDirectionUrl(lat: Double, lng: Double): String {
  val safe = ParvezServiceCatalog.sanitizeCustomerLocation(lat, lng)
  return String.format(java.util.Locale.US, "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f", safe.first, safe.second)
}

fun openGoogleMapsDirections(
  context: Context,
  lat: Double,
  lng: Double,
  originLat: Double = ParvezServiceCatalog.HUB_LAT,
  originLng: Double = ParvezServiceCatalog.HUB_LNG,
  areaHint: String = "",
) {
  openExternalMapsRoute(
    context = context,
    originLat = originLat,
    originLng = originLng,
    destLat = lat,
    destLng = lng,
    areaHint = areaHint,
  )
}

fun openGoogleMapsNavigation(
  context: Context,
  lat: Double,
  lng: Double,
  originLat: Double = ParvezServiceCatalog.HUB_LAT,
  originLng: Double = ParvezServiceCatalog.HUB_LNG,
  areaHint: String = "",
) {
  val safeOrigin = ParvezServiceCatalog.sanitizeTechnicianLocation(originLat, originLng)
  val safeDest = ParvezServiceCatalog.sanitizeCustomerLocation(lat, lng, areaHint)
  val routeUri = Uri.parse(
    String.format(
      java.util.Locale.US,
      "https://www.google.com/maps/dir/?api=1&origin=%.6f,%.6f&destination=%.6f,%.6f&travelmode=driving",
      safeOrigin.first,
      safeOrigin.second,
      safeDest.first,
      safeDest.second,
    )
  )
  val mapsPackageIntent = Intent(Intent.ACTION_VIEW, routeUri).apply {
    setPackage("com.google.android.apps.maps")
  }
  val launched =
    runCatching {
      context.startActivity(mapsPackageIntent)
      true
    }.getOrElse {
      val genericRouteIntent = Intent(Intent.ACTION_VIEW, routeUri)
      runCatching {
        context.startActivity(genericRouteIntent)
        true
      }.getOrDefault(false)
    }
  if (!launched) {
    openExternalMapsRoute(
      context = context,
      originLat = safeOrigin.first,
      originLng = safeOrigin.second,
      destLat = safeDest.first,
      destLng = safeDest.second,
      areaHint = areaHint,
    )
  }
}

fun buildWhatsAppOrderMessage(
  isBengali: Boolean,
  orderRef: String? = null,
  servicesLabel: String,
  fridgeDetails: String,
  estimatedCharge: String,
  customerName: String,
  customerPhone: String,
  serviceArea: String = "",
  addressLine: String,
  landmarkNote: String = "",
  liveLocationAddress: String = "",
  preferredDate: String,
  timeWindow: String,
  issueNotes: String = "",
  customerLat: Double,
  customerLng: Double,
  technicianGreetingName: String? = null,
): String {
  val safe = ParvezServiceCatalog.sanitizeCustomerLocation(customerLat, customerLng, serviceArea)
  val mapsLink = buildGoogleMapsDirectionUrl(safe.first, safe.second)
  val fullAddress =
    if (landmarkNote.isNotBlank()) "$addressLine ($landmarkNote)" else addressLine
  return buildString {
    if (isBengali) {
      val greetingTarget = technicianGreetingName?.trim()?.takeIf { it.isNotBlank() } ?: "পারভেজ ভাই"
      appendLine("আসসালামু আলাইকুম $greetingTarget, নতুন ফ্রিজ রিপেয়ার অর্ডার কনফার্ম করছি:")
      if (!orderRef.isNullOrBlank()) appendLine("• অর্ডার / ইনভয়েস নং: $orderRef")
      appendLine("• সার্ভিস: $servicesLabel")
      if (fridgeDetails.isNotBlank()) appendLine("• ফ্রিজ: $fridgeDetails")
      appendLine("• আনুমানিক বিল: $estimatedCharge")
      appendLine("• তারিখ ও সময়: $preferredDate ($timeWindow)")
      appendLine("• গ্রাহক: ${customerName.ifBlank { "Customer" }}")
      appendLine("• মোবাইল: $customerPhone")
      if (serviceArea.isNotBlank()) appendLine("• এলাকা: $serviceArea")
      appendLine("• বাসার ঠিকানা: $fullAddress")
      if (liveLocationAddress.isNotBlank()) appendLine("• লাইভ লোকেশন: $liveLocationAddress")
      if (issueNotes.isNotBlank()) appendLine("• নোট: ${issueNotes.trim()}")
      appendLine("• লাইভ লোকেশন (Google Maps ডিরেকশন):")
      append(mapsLink)
    } else {
      val greetingTarget = technicianGreetingName?.trim()?.takeIf { it.isNotBlank() } ?: "Parvez"
      appendLine("Hello $greetingTarget, confirming my fridge repair booking:")
      if (!orderRef.isNullOrBlank()) appendLine("• Order / Invoice No: $orderRef")
      appendLine("• Service: $servicesLabel")
      if (fridgeDetails.isNotBlank()) appendLine("• Fridge: $fridgeDetails")
      appendLine("• Est. Bill: $estimatedCharge")
      appendLine("• Schedule: $preferredDate ($timeWindow)")
      appendLine("• Customer: ${customerName.ifBlank { "Customer" }}")
      appendLine("• Phone: $customerPhone")
      if (serviceArea.isNotBlank()) appendLine("• Area: $serviceArea")
      appendLine("• Home Address: $fullAddress")
      if (liveLocationAddress.isNotBlank()) appendLine("• Live Location: $liveLocationAddress")
      if (issueNotes.isNotBlank()) appendLine("• Notes: ${issueNotes.trim()}")
      appendLine("• Live Location (Google Maps Directions):")
      append(mapsLink)
    }
  }
}

fun openGoogleReview(context: Context) {
  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(ParvezServiceCatalog.GOOGLE_REVIEW_URL))
  runCatching { context.startActivity(intent) }
    .onFailure {
      Toast.makeText(context, ParvezServiceCatalog.GOOGLE_REVIEW_URL, Toast.LENGTH_SHORT).show()
    }
}

fun hasConfiguredMapsApiKey(context: Context): Boolean {
  return runCatching {
    val appInfo =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getApplicationInfo(
          context.packageName,
          PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
        )
      } else {
        @Suppress("DEPRECATION")
        context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
      }
    val key = appInfo.metaData?.getString("com.google.android.geo.API_KEY")?.trim().orEmpty()
    key.startsWith("AIza") && key.length >= 30 && key.none { it.isWhitespace() }
  }.getOrDefault(false)
}

fun openExternalMapsRoute(
  context: Context,
  originLat: Double,
  originLng: Double,
  destLat: Double,
  destLng: Double,
  areaHint: String = "",
) {
  val safeOrigin = ParvezServiceCatalog.sanitizeTechnicianLocation(originLat, originLng)
  val safeDest = ParvezServiceCatalog.sanitizeCustomerLocation(destLat, destLng, areaHint)
  val url = String.format(
    java.util.Locale.US,
    "https://www.google.com/maps/dir/?api=1&origin=%.6f,%.6f&destination=%.6f,%.6f",
    safeOrigin.first,
    safeOrigin.second,
    safeDest.first,
    safeDest.second,
  )
  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
  runCatching { context.startActivity(intent) }
    .onFailure {
      Toast.makeText(context, "${safeDest.first}, ${safeDest.second}", Toast.LENGTH_SHORT).show()
    }
}

fun createTechnicianLogoMarkerDescriptor(
  context: Context,
): com.google.android.gms.maps.model.BitmapDescriptor? {
  return runCatching {
    val raw = android.graphics.BitmapFactory.decodeResource(
      context.resources,
      com.example.R.drawable.ic_technician_logo_marker,
    ) ?: return null
    val sizePx = (30f * context.resources.displayMetrics.density).toInt().coerceIn(64, 112)
    val out = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val radius = sizePx * 0.44f

    val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      style = android.graphics.Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, radius, bgPaint)

    val ringPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.parseColor("#0077B6")
      style = android.graphics.Paint.Style.STROKE
      strokeWidth = sizePx * 0.055f
    }
    canvas.drawCircle(cx, cy, radius, ringPaint)

    val inset = (sizePx * 0.11f).toInt()
    val dest = android.graphics.Rect(inset, inset, sizePx - inset, sizePx - inset)
    canvas.drawBitmap(raw, null, dest, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))

    com.google.android.gms.maps.model.BitmapDescriptorFactory.fromBitmap(out)
  }.getOrNull()
}
