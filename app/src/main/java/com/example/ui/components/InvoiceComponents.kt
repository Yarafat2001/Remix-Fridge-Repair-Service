package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.BookingStatus
import com.example.data.model.InvoiceDateHelper
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.BkashMagenta
import com.example.ui.theme.FrostCobalt
import com.example.ui.theme.GoogleBlue
import com.example.ui.theme.GoogleGreen
import com.example.ui.theme.GoogleRed
import com.example.ui.theme.GoogleYellow
import com.example.ui.theme.InvoiceDatePillBg
import com.example.ui.theme.InvoiceGoldBorder
import com.example.ui.theme.InvoiceInk
import com.example.ui.theme.InvoiceMutedInk
import com.example.ui.theme.InvoicePaper
import com.example.ui.theme.InvoicePaperBorder
import com.example.ui.theme.InvoiceWatermarkInk
import com.example.ui.theme.MapLime
import com.example.ui.theme.MascotCrimson
import com.example.ui.theme.NagadOrange
import com.example.ui.theme.PureSurface
import com.example.ui.theme.SuccessEmerald
import java.util.Locale

@Composable
fun CustomerInvoiceDialog(
  booking: RepairBooking,
  language: AppLanguage,
  strings: AppStrings,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val isBn = language == AppLanguage.BN
  val invoice = remember(booking, isBn) { InvoiceDateHelper.buildInvoiceData(booking, isBn) }
  val lineItems = remember(booking, isBn) { InvoiceDateHelper.resolveLineItems(booking, isBn) }
  val status = BookingStatus.fromName(booking.status)
  val totalBillText = booking.formattedDisplayBill(isBn)

  val areaLabel = remember(booking, isBn) { booking.resolvedAreaLabel(isBn) }
  val customerHeader = buildString {
    val cleanName = booking.customerName.trim()
    val cleanPhone = ParvezServiceCatalog.toLocalizedDigits(booking.phoneNumber.trim(), isBn)
    if (cleanName.isNotEmpty()) append(cleanName)
    if (cleanPhone.isNotEmpty()) {
      if (isNotEmpty()) append(" • ")
      append(cleanPhone)
    }
  }
  val baseAddress = booking.addressLine.ifBlank {
    String.format(Locale.US, "GPS: %.4f, %.4f", booking.customerLat, booking.customerLng)
  }
  val regeneratedAddress = buildString {
    append(baseAddress)
    if (booking.landmarkNote.isNotBlank()) append(", ${booking.landmarkNote}")
    if (areaLabel.isNotBlank() && !baseAddress.contains(areaLabel, ignoreCase = true)) {
      append(" • ${strings.areaLabel}: $areaLabel")
    }
  }
  val warrantyText = strings.invoiceWarrantyClauseHeader
  val brandLabel = remember(booking) { booking.resolvedFridgeBrand() }
  val applianceLabel = remember(booking, isBn) { booking.resolvedApplianceLabel(isBn) }
  val applianceSummary = listOf(brandLabel, applianceLabel).filter { it.isNotBlank() }.joinToString(" • ")
  val slotWindow = remember(booking, isBn) { booking.resolvedTimeSlotWindow(isBn) }
  val scheduleSummary = listOf(invoice.serviceDateDisplay, slotWindow).filter { it.isNotBlank() }.joinToString(" • ")
  val cleanNotes = remember(booking) { booking.resolvedUserIssueNotes() }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Card(
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .widthIn(max = 520.dp)
        .testTag("customer_invoice_dialog"),
      shape = RoundedCornerShape(14.dp),
      colors = CardDefaults.cardColors(containerColor = InvoicePaper),
      border = BorderStroke(1.dp, InvoicePaperBorder),
      elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(modifier = Modifier.fillMaxWidth()) {
          InvoiceReceiptWatermark(
            modifier = Modifier
              .matchParentSize()
              .padding(top = 86.dp, bottom = 72.dp),
          )

          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            // Top Row: Mascot Logo | Google Map Wordmark + Search Pill | -Invoice
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Image(
                painter = painterResource(id = R.drawable.brand_logo),
                contentDescription = strings.brandName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(54.dp),
              )

              GoogleMapHeaderEmblem(
                searchHint = strings.invoiceGoogleMapHint,
                onClick = { openGoogleReview(context) },
              )

              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = strings.invoiceHeaderTag,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = InvoiceInk,
                )
                Text(
                  text = invoice.invoiceNumber,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = InvoiceMutedInk,
                )
              }
            }

            // Centered Workshop Brand Header
            Text(
              text = if (isBn) ParvezServiceCatalog.SHOP_NAME_BN else ParvezServiceCatalog.SHOP_NAME_EN,
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.ExtraBold,
              color = InvoiceInk,
              textAlign = TextAlign.Center,
            )

            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              DashedReceiptDivider(modifier = Modifier.weight(1f))
              Text(
                text = " ${strings.invoiceSubBrand} ",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = InvoiceInk,
              )
              DashedReceiptDivider(modifier = Modifier.weight(1f))
            }

            // Sharp Silver-Gray Date Box with Yellow Border (matches Canva image)
            Surface(
              shape = RoundedCornerShape(2.dp),
              color = InvoiceDatePillBg,
              border = BorderStroke(2.dp, InvoiceGoldBorder),
            ) {
              Text(
                text = "${strings.invoiceDatePrefix}: ${invoice.serviceDateDisplay}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = InvoiceInk,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 5.dp),
              )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Auto-Regenerated Customer "To:" Address Section
            Text(
              text = strings.invoiceToLabel,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = InvoiceInk,
              textAlign = TextAlign.Center,
            )
            if (customerHeader.isNotBlank()) {
              Text(
                text = customerHeader,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = InvoiceInk,
                textAlign = TextAlign.Center,
              )
            }
            Text(
              text = regeneratedAddress,
              style = MaterialTheme.typography.bodyLarge,
              color = InvoiceInk,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 8.dp),
            )

            DashedReceiptDivider(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp))

            // Full Booked Appliance, Schedule & Services Details
            if (applianceSummary.isNotBlank()) {
              Text(
                text = "${strings.invoiceApplianceDetailsPrefix}: $applianceSummary",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = InvoiceMutedInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("invoice_appliance_details_text"),
              )
            }
            if (scheduleSummary.isNotBlank()) {
              Text(
                text = "${strings.invoiceSchedulePrefix}: $scheduleSummary",
                style = MaterialTheme.typography.bodySmall,
                color = InvoiceMutedInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("invoice_schedule_details_text"),
              )
            }

            // Numbered Services & Full Item Details + Price (Estimated Range or Edited Exact Price)
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              lineItems.forEach { item ->
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .testTag("invoice_line_item_${item.index}"),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "${item.indexDisplay}. ${item.title} - ${item.chargeDisplay}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = InvoiceInk,
                    textAlign = TextAlign.Center,
                  )
                  if (item.details.isNotBlank()) {
                    Text(
                      text = item.details,
                      style = MaterialTheme.typography.bodySmall,
                      color = InvoiceMutedInk,
                      textAlign = TextAlign.Center,
                    )
                  }
                }
              }
            }

            if (cleanNotes.isNotBlank()) {
              Text(
                text = "${strings.invoiceIssueNotePrefix}: $cleanNotes",
                style = MaterialTheme.typography.bodySmall,
                color = InvoiceMutedInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("invoice_issue_notes_text"),
              )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Total Bill & Payment Status
            Text(
              text = "${strings.invoiceTotalBillPrefix} – $totalBillText",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.ExtraBold,
              color = InvoiceInk,
              textAlign = TextAlign.Center,
              modifier = Modifier.testTag("invoice_total_bill_text"),
            )
            Text(
              text =
                if (status == BookingStatus.COMPLETED) {
                  "${strings.invoicePaymentStatusPrefix}: ${strings.invoicePaidStatusLabel} - $totalBillText"
                } else {
                  "${strings.invoicePaymentStatusPrefix}: ${strings.invoicePayAfterStatusLabel}"
                },
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Bold,
              color = if (status == BookingStatus.COMPLETED) SuccessEmerald else InvoiceInk,
              textAlign = TextAlign.Center,
              modifier = Modifier.testTag("invoice_payment_status_text"),
            )

            DashedReceiptDivider(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp))

            // Italic Warranty Clause directly on paper (matching Canva receipt)
            Text(
              text = warrantyText,
              style = MaterialTheme.typography.bodyMedium,
              fontStyle = FontStyle.Italic,
              color = InvoiceInk,
              textAlign = TextAlign.Center,
              modifier = Modifier
                .padding(horizontal = 6.dp)
                .testTag("invoice_warranty_text"),
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Red Alert Icon + Dashed Warranty Expiry Date Stamp
            Icon(
              imageVector = Icons.Filled.NotificationsActive,
              contentDescription = strings.warrantyEndsLabel,
              tint = MascotCrimson,
              modifier = Modifier.size(22.dp),
            )
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              DashedReceiptDivider(modifier = Modifier.weight(1f))
              Text(
                text = " ${invoice.warrantyEndDisplay} ",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = InvoiceInk,
              )
              DashedReceiptDivider(modifier = Modifier.weight(1f))
            }

            // Workshop Address & Clickable Dual Phone Numbers
            Text(
              text = "${strings.invoiceShopAddressPrefix}: ${
                if (isBn) ParvezServiceCatalog.SHOP_ADDRESS_BN else ParvezServiceCatalog.SHOP_ADDRESS_EN
              }",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color = InvoiceInk,
              textAlign = TextAlign.Center,
            )

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { dialPhoneNumber(context, ParvezServiceCatalog.TECHNICIAN_PHONE) }
                .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.PhoneInTalk,
                contentDescription = strings.callTechnician,
                tint = InvoiceInk,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "${strings.invoicePhonePrefix}: ${
                  ParvezServiceCatalog.toLocalizedDigits(ParvezServiceCatalog.SHOP_PHONES_COMBINED_DISPLAY, isBn)
                }",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = InvoiceInk,
              )
            }

            // Clean বিকাশ/bKash • সেন্ড মানি/Send money • নগদ/Nagad Emblem Row
            PaymentLogosFooterRow(isBengali = isBn, sendMoneyLabel = strings.invoiceSendMoneyLabel)

            Spacer(modifier = Modifier.height(4.dp))

            // Technician Signature
            val sigName = if (isBn) ParvezServiceCatalog.TECHNICIAN_SIGNATURE_BN else ParvezServiceCatalog.TECHNICIAN_SIGNATURE_EN
            Text(
              text = "------ $sigName ------",
              style = MaterialTheme.typography.bodyMedium,
              color = InvoiceInk,
            )
            Text(
              text = strings.invoiceTechnicianRole,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.ExtraBold,
              color = InvoiceInk,
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = { shareInvoiceReceipt(context, booking, invoice, language, strings) },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = FrostCobalt),
            border = BorderStroke(1.dp, InvoiceInk.copy(alpha = 0.35f)),
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("invoice_share_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(imageVector = Icons.Filled.Share, contentDescription = strings.shareInvoiceBtn, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = strings.shareInvoiceBtn, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
          }

          Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(
              containerColor = FrostCobalt,
              contentColor = PureSurface,
            ),
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("invoice_close_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Text(text = strings.closeBtn, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun GoogleMapHeaderEmblem(
  searchHint: String,
  onClick: () -> Unit,
) {
  Column(
    modifier = Modifier
      .clip(RoundedCornerShape(8.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 6.dp, vertical = 2.dp)
      .testTag("invoice_google_map_button"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = buildAnnotatedString {
        withStyle(SpanStyle(color = GoogleBlue, fontWeight = FontWeight.Bold)) { append("G") }
        withStyle(SpanStyle(color = GoogleRed, fontWeight = FontWeight.Bold)) { append("o") }
        withStyle(SpanStyle(color = GoogleYellow, fontWeight = FontWeight.Bold)) { append("o") }
        withStyle(SpanStyle(color = GoogleBlue, fontWeight = FontWeight.Bold)) { append("g") }
        withStyle(SpanStyle(color = GoogleGreen, fontWeight = FontWeight.Bold)) { append("l") }
        withStyle(SpanStyle(color = GoogleRed, fontWeight = FontWeight.Bold)) { append("e") }
      },
      fontSize = 15.sp,
      lineHeight = 16.sp,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = Icons.Filled.LocationOn,
        contentDescription = null,
        tint = GoogleRed,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = "Map",
        fontSize = 15.sp,
        fontWeight = FontWeight.ExtraBold,
        fontStyle = FontStyle.Italic,
        color = MapLime,
      )
    }
    Surface(
      shape = RoundedCornerShape(50),
      color = PureSurface,
      border = BorderStroke(1.dp, GoogleGreen),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = searchHint,
          fontSize = 9.sp,
          fontWeight = FontWeight.SemiBold,
          color = GoogleGreen,
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
          imageVector = Icons.Filled.Search,
          contentDescription = null,
          tint = GoogleGreen,
          modifier = Modifier.size(9.dp),
        )
      }
    }
  }
}

@Composable
private fun PaymentLogosFooterRow(isBengali: Boolean, sendMoneyLabel: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = if (isBengali) "বিকাশ" else "bKash",
        style = MaterialTheme.typography.titleSmall,
        fontStyle = if (isBengali) FontStyle.Normal else FontStyle.Italic,
        fontWeight = FontWeight.Bold,
        color = BkashMagenta,
      )
      Spacer(modifier = Modifier.width(3.dp))
      Canvas(modifier = Modifier.size(16.dp)) {
        val path = Path().apply {
          moveTo(0f, size.height * 0.25f)
          lineTo(size.width, size.height * 0.45f)
          lineTo(size.width * 0.45f, size.height)
          close()
        }
        drawPath(path = path, color = BkashMagenta)
      }
    }

    Text(
      text = sendMoneyLabel,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      color = InvoiceInk,
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
      Canvas(modifier = Modifier.size(16.dp)) {
        drawCircle(color = NagadOrange, radius = size.minDimension * 0.44f)
        drawCircle(color = PureSurface, radius = size.minDimension * 0.16f)
      }
      Spacer(modifier = Modifier.width(3.dp))
      Text(
        text = if (isBengali) "নগদ" else "Nagad",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.ExtraBold,
        color = NagadOrange,
      )
    }
  }
}

@Composable
private fun DashedReceiptDivider(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.height(2.dp)) {
    drawLine(
      color = InvoiceInk.copy(alpha = 0.7f),
      start = Offset(0f, size.height / 2f),
      end = Offset(size.width, size.height / 2f),
      strokeWidth = 2.5f,
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
    )
  }
}

@Composable
private fun InvoiceReceiptWatermark(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val span = (minOf(size.width, size.height) * 0.46f).coerceAtLeast(80f)
    val tint = InvoiceWatermarkInk.copy(alpha = 0.24f)

    // Diagonal Wrench (bottom-left to top-right, -42 deg)
    rotate(degrees = -42f, pivot = Offset(cx, cy)) {
      val shaftW = span * 1.45f
      val shaftH = span * 0.14f
      drawRoundRect(
        color = tint,
        topLeft = Offset(cx - shaftW / 2f, cy - shaftH / 2f),
        size = Size(shaftW, shaftH),
        cornerRadius = CornerRadius(shaftH / 2f, shaftH / 2f),
      )
      // Open wrench jaws at both ends
      drawCircle(color = tint, radius = span * 0.21f, center = Offset(cx + shaftW / 2f, cy))
      drawCircle(color = InvoicePaper, radius = span * 0.09f, center = Offset(cx + shaftW / 2f + span * 0.06f, cy))
      drawCircle(color = tint, radius = span * 0.19f, center = Offset(cx - shaftW / 2f, cy))
      drawCircle(color = InvoicePaper, radius = span * 0.08f, center = Offset(cx - shaftW / 2f - span * 0.06f, cy))
    }

    // Diagonal Screwdriver (top-left to bottom-right, +42 deg)
    rotate(degrees = 42f, pivot = Offset(cx, cy)) {
      val bladeLen = span * 1.55f
      val bladeH = span * 0.065f
      drawLine(
        color = tint,
        start = Offset(cx - bladeLen * 0.52f, cy),
        end = Offset(cx + bladeLen * 0.25f, cy),
        strokeWidth = bladeH,
        cap = StrokeCap.Round,
      )
      // Screwdriver handle on bottom-right half
      val handleW = span * 0.58f
      val handleH = span * 0.22f
      drawRoundRect(
        color = tint,
        topLeft = Offset(cx + bladeLen * 0.08f, cy - handleH / 2f),
        size = Size(handleW, handleH),
        cornerRadius = CornerRadius(handleH / 2f, handleH / 2f),
      )
    }
  }
}
