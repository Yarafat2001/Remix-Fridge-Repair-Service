package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.BookingInvoiceData
import com.example.data.model.BookingStatus
import com.example.data.model.InvoiceDateHelper
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

fun shareInvoiceReceipt(
  context: Context,
  booking: RepairBooking,
  invoice: BookingInvoiceData,
  language: AppLanguage,
  strings: AppStrings,
) {
  val pngFile = runCatching {
    renderInvoiceBitmapToCache(context, booking, invoice, language, strings)
  }.getOrNull()

  if (pngFile != null && pngFile.exists()) {
    val uri = runCatching {
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
    }.getOrNull()

    if (uri != null) {
      val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "${strings.brandName} ${invoice.invoiceNumber}")
        putExtra(
          Intent.EXTRA_TEXT,
          "${strings.brandName} — ${invoice.invoiceNumber} (${invoice.warrantyStartDisplay} – ${invoice.warrantyEndDisplay})",
        )
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      val launched = runCatching {
        context.startActivity(Intent.createChooser(shareIntent, strings.shareInvoiceBtn))
      }.isSuccess
      if (launched) return
    }
  }

  shareInvoiceTextFallback(context, booking, invoice, language, strings)
}

private fun renderInvoiceBitmapToCache(
  context: Context,
  booking: RepairBooking,
  invoice: BookingInvoiceData,
  language: AppLanguage,
  strings: AppStrings,
): File {
  val isBn = language == AppLanguage.BN
  val localizedInvoice = InvoiceDateHelper.buildInvoiceData(booking, isBn)
  val width = 1080
  val padX = 76
  val contentW = width - padX * 2
  val lineItems = InvoiceDateHelper.resolveLineItems(booking, isBn)
  val status = BookingStatus.fromName(booking.status)
  val totalBillText = booking.formattedDisplayBill(isBn)
  val paymentText =
    if (status == BookingStatus.COMPLETED) {
      "${strings.invoicePaymentStatusPrefix}: ${strings.invoicePaidStatusLabel} - $totalBillText"
    } else {
      "${strings.invoicePaymentStatusPrefix}: ${strings.invoicePayAfterStatusLabel}"
    }

  val inkColor = Color.parseColor("#14171A")
  val mutedInk = Color.parseColor("#3E454D")
  val paperColor = Color.parseColor("#F8F7F2")
  val watermarkColor = Color.parseColor("#DDE0E4")

  val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    color = inkColor
    textSize = 56f
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  }
  val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    color = inkColor
    textSize = 36f
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
  }
  val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    color = inkColor
    textSize = 35f
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
  }
  val italicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    color = inkColor
    textSize = 33f
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
  }
  val smallMutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    color = mutedInk
    textSize = 27f
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
  }

  fun makeLayout(text: CharSequence, paint: TextPaint, maxW: Int = contentW, align: Layout.Alignment = Layout.Alignment.ALIGN_CENTER): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, maxW)
      .setAlignment(align)
      .setLineSpacing(6f, 1.05f)
      .build()

  val customerHeader = buildString {
    val cleanName = booking.customerName.trim()
    val cleanPhone = ParvezServiceCatalog.toLocalizedDigits(booking.phoneNumber.trim(), isBn)
    if (cleanName.isNotEmpty()) append(cleanName)
    if (cleanPhone.isNotEmpty()) {
      if (isNotEmpty()) append(" • ")
      append(cleanPhone)
    }
  }
  val areaLabel = booking.resolvedAreaLabel(isBn)
  val baseAddress = booking.addressLine.ifBlank {
    String.format(Locale.US, "GPS: %.4f, %.4f", booking.customerLat, booking.customerLng)
  }
  val customerAddressFull = buildString {
    append(baseAddress)
    if (booking.landmarkNote.isNotBlank()) append(", ${booking.landmarkNote}")
    if (areaLabel.isNotBlank() && !baseAddress.contains(areaLabel, ignoreCase = true)) {
      append(" • ${strings.areaLabel}: $areaLabel")
    }
  }

  val brandLabel = booking.resolvedFridgeBrand()
  val applianceLabel = booking.resolvedApplianceLabel(isBn)
  val applianceSummary = listOf(brandLabel, applianceLabel).filter { it.isNotBlank() }.joinToString(" • ")
  val slotWindow = booking.resolvedTimeSlotWindow(isBn)
  val scheduleSummary = listOf(localizedInvoice.serviceDateDisplay, slotWindow).filter { it.isNotBlank() }.joinToString(" • ")
  val cleanNotes = booking.resolvedUserIssueNotes()

  val subBrandLayout = makeLayout(strings.invoiceSubBrand, bodyPaint)
  val toNameLayout = if (customerHeader.isNotBlank()) makeLayout(customerHeader, boldPaint) else null
  val toAddrLayout = makeLayout(customerAddressFull, bodyPaint)
  val applianceLayout =
    if (applianceSummary.isNotBlank()) {
      makeLayout("${strings.invoiceApplianceDetailsPrefix}: $applianceSummary", smallMutedPaint)
    } else {
      null
    }
  val scheduleLayout =
    if (scheduleSummary.isNotBlank()) {
      makeLayout("${strings.invoiceSchedulePrefix}: $scheduleSummary", smallMutedPaint)
    } else {
      null
    }
  val itemLayouts = lineItems.map { item ->
    makeLayout("${item.indexDisplay}. ${item.title} - ${item.chargeDisplay}", boldPaint) to
      if (item.details.isNotBlank()) makeLayout(item.details, smallMutedPaint) else null
  }
  val notesLayout =
    if (cleanNotes.isNotBlank()) {
      makeLayout("${strings.invoiceIssueNotePrefix}: $cleanNotes", smallMutedPaint)
    } else {
      null
    }
  val totalLayout = makeLayout("${strings.invoiceTotalBillPrefix} – $totalBillText", titlePaint)
  val paymentPaint =
    if (status == BookingStatus.COMPLETED) {
      TextPaint(boldPaint).apply { color = Color.parseColor("#137333") }
    } else {
      boldPaint
    }
  val paymentLayout = makeLayout(paymentText, paymentPaint)
  val warrantyLayout = makeLayout(strings.invoiceWarrantyClauseHeader, italicPaint)
  val shopAddrText =
    "${strings.invoiceShopAddressPrefix}: ${if (isBn) ParvezServiceCatalog.SHOP_ADDRESS_BN else ParvezServiceCatalog.SHOP_ADDRESS_EN}"
  val shopAddrLayout = makeLayout(shopAddrText, bodyPaint)
  val shopPhoneDisplay = ParvezServiceCatalog.toLocalizedDigits(ParvezServiceCatalog.SHOP_PHONES_COMBINED_DISPLAY, isBn)
  val phoneLayout = makeLayout("${strings.invoicePhonePrefix}: $shopPhoneDisplay", bodyPaint)

  var totalHeight = 56
  totalHeight += 136
  totalHeight += 70
  totalHeight += subBrandLayout.height + 26
  totalHeight += 84
  totalHeight += 46
  if (toNameLayout != null) totalHeight += toNameLayout.height + 8
  totalHeight += toAddrLayout.height + 32
  totalHeight += 28
  if (applianceLayout != null) totalHeight += applianceLayout.height + 6
  if (scheduleLayout != null) totalHeight += scheduleLayout.height + 10
  totalHeight += itemLayouts.sumOf { (titleLayout, detailLayout) ->
    titleLayout.height + (detailLayout?.height?.plus(4) ?: 0) + 12
  }
  if (notesLayout != null) totalHeight += notesLayout.height + 10
  totalHeight += 12
  totalHeight += totalLayout.height + 20
  totalHeight += paymentLayout.height + 34
  totalHeight += 28
  totalHeight += warrantyLayout.height + 68
  totalHeight += 54
  totalHeight += shopAddrLayout.height + 14
  totalHeight += phoneLayout.height + 26
  totalHeight += 68
  totalHeight += 116
  totalHeight += 50

  val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(bitmap)
  canvas.drawColor(paperColor)

  drawReceiptToolsWatermark(canvas, width.toFloat(), totalHeight * 0.48f, watermarkColor, paperColor)

  var y = 48f

  // Mascot Logo left
  val logoBmp = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.brand_logo) }.getOrNull()
  if (logoBmp != null) {
    val dst = RectF(padX.toFloat(), y, padX + 120f, y + 120f)
    canvas.drawBitmap(logoBmp, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
  }

  // -Invoice right
  val tagPaint = TextPaint(boldPaint).apply { textSize = 36f; textAlign = Paint.Align.RIGHT }
  canvas.drawText(strings.invoiceHeaderTag, (width - padX).toFloat(), y + 48f, tagPaint)
  val invNoPaint = TextPaint(smallMutedPaint).apply { textAlign = Paint.Align.RIGHT }
  canvas.drawText(invoice.invoiceNumber, (width - padX).toFloat(), y + 86f, invNoPaint)

  // Colorful Google Map emblem center
  val googleSpan = SpannableStringBuilder("Google").apply {
    val colors = intArrayOf(
      Color.parseColor("#4285F4"),
      Color.parseColor("#EA4335"),
      Color.parseColor("#FBBC05"),
      Color.parseColor("#4285F4"),
      Color.parseColor("#34A853"),
      Color.parseColor("#EA4335"),
    )
    colors.forEachIndexed { idx, c ->
      setSpan(ForegroundColorSpan(c), idx, idx + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
  }
  val gPaint = TextPaint(boldPaint).apply { textSize = 36f }
  val gLayout = makeLayout(googleSpan, gPaint, 240)
  drawStaticLayout(canvas, gLayout, width / 2f - 120f, y + 4f)
  val mapPaint = TextPaint(boldPaint).apply {
    color = Color.parseColor("#84CC16")
    textSize = 38f
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
  }
  canvas.drawText("Map", width / 2f, y + 84f, mapPaint)

  y += 136f

  // Centered Brand Name
  val shopHeaderName = if (isBn) ParvezServiceCatalog.SHOP_NAME_BN else ParvezServiceCatalog.SHOP_NAME_EN
  val centeredBrandPaint = TextPaint(titlePaint).apply { textAlign = Paint.Align.CENTER }
  canvas.drawText(shopHeaderName, width / 2f, y + 48f, centeredBrandPaint)
  y += 70f

  // Dashed sub-brand line
  drawStaticLayout(canvas, subBrandLayout, padX.toFloat(), y)
  val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = inkColor
    strokeWidth = 3f
    style = Paint.Style.STROKE
    pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
  }
  canvas.drawLine(padX.toFloat(), y + subBrandLayout.height / 2f + 4f, width / 2f - 210f, y + subBrandLayout.height / 2f + 4f, dashPaint)
  canvas.drawLine(width / 2f + 210f, y + subBrandLayout.height / 2f + 4f, (width - padX).toFloat(), y + subBrandLayout.height / 2f + 4f, dashPaint)
  y += subBrandLayout.height + 26f

  // Date Box with Golden Border
  val dateStr = "${strings.invoiceDatePrefix}: ${localizedInvoice.serviceDateDisplay}"
  val pillW = 410f
  val pillH = 60f
  val pillLeft = (width - pillW) / 2f
  val pillRect = RectF(pillLeft, y, pillLeft + pillW, y + pillH)
  canvas.drawRect(pillRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E1E5EC") })
  canvas.drawRect(pillRect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.parseColor("#F4C430")
    style = Paint.Style.STROKE
    strokeWidth = 5f
  })
  val dateTextPaint = TextPaint(boldPaint).apply { textAlign = Paint.Align.CENTER }
  canvas.drawText(dateStr, width / 2f, y + 42f, dateTextPaint)
  y += pillH + 30f

  // To: Section
  val toHeaderPaint = TextPaint(boldPaint).apply { textAlign = Paint.Align.CENTER }
  canvas.drawText(strings.invoiceToLabel, width / 2f, y + 32f, toHeaderPaint)
  y += 46f
  if (toNameLayout != null) {
    drawStaticLayout(canvas, toNameLayout, padX.toFloat(), y)
    y += toNameLayout.height + 8f
  }
  drawStaticLayout(canvas, toAddrLayout, padX.toFloat(), y)
  y += toAddrLayout.height + 28f

  canvas.drawLine(padX + 40f, y, width - padX - 40f, y, dashPaint)
  y += 28f

  if (applianceLayout != null) {
    drawStaticLayout(canvas, applianceLayout, padX.toFloat(), y)
    y += applianceLayout.height + 6f
  }
  if (scheduleLayout != null) {
    drawStaticLayout(canvas, scheduleLayout, padX.toFloat(), y)
    y += scheduleLayout.height + 10f
  }

  for ((titleLayout, detailLayout) in itemLayouts) {
    drawStaticLayout(canvas, titleLayout, padX.toFloat(), y)
    y += titleLayout.height + 4f
    if (detailLayout != null) {
      drawStaticLayout(canvas, detailLayout, padX.toFloat(), y)
      y += detailLayout.height + 8f
    } else {
      y += 8f
    }
  }
  if (notesLayout != null) {
    drawStaticLayout(canvas, notesLayout, padX.toFloat(), y)
    y += notesLayout.height + 10f
  }
  y += 12f

  drawStaticLayout(canvas, totalLayout, padX.toFloat(), y)
  y += totalLayout.height + 18f

  drawStaticLayout(canvas, paymentLayout, padX.toFloat(), y)
  y += paymentLayout.height + 30f

  canvas.drawLine(padX + 40f, y, width - padX - 40f, y, dashPaint)
  y += 30f

  drawStaticLayout(canvas, warrantyLayout, padX.toFloat(), y)
  y += warrantyLayout.height + 36f

  // Red Siren / Stamp Dot + Dashed Expiry Date
  val sirenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D92D20") }
  canvas.drawCircle(width / 2f, y, 12f, sirenPaint)
  y += 24f

  val stampPaint = TextPaint(boldPaint).apply { textAlign = Paint.Align.CENTER }
  canvas.drawText(localizedInvoice.warrantyEndDisplay, width / 2f, y + 26f, stampPaint)
  canvas.drawLine(padX + 80f, y + 16f, width / 2f - 135f, y + 16f, dashPaint)
  canvas.drawLine(width / 2f + 135f, y + 16f, width - padX - 80f, y + 16f, dashPaint)
  y += 58f

  drawStaticLayout(canvas, shopAddrLayout, padX.toFloat(), y)
  y += shopAddrLayout.height + 14f
  drawStaticLayout(canvas, phoneLayout, padX.toFloat(), y)
  y += phoneLayout.height + 26f

  val bkashPaint = TextPaint(boldPaint).apply {
    color = Color.parseColor("#E2136E")
    textSize = 34f
    textAlign = Paint.Align.RIGHT
    typeface = Typeface.create(Typeface.DEFAULT, if (isBn) Typeface.BOLD else Typeface.BOLD_ITALIC)
  }
  val sendPaint = TextPaint(boldPaint).apply { color = inkColor; textSize = 30f; textAlign = Paint.Align.CENTER }
  val nagadPaint = TextPaint(boldPaint).apply { color = Color.parseColor("#F26522"); textSize = 34f; textAlign = Paint.Align.LEFT }
  canvas.drawText(if (isBn) "বিকাশ" else "bKash", width / 2f - 130f, y + 36f, bkashPaint)
  canvas.drawText(strings.invoiceSendMoneyLabel, width / 2f, y + 36f, sendPaint)
  canvas.drawText(if (isBn) "নগদ" else "Nagad", width / 2f + 130f, y + 36f, nagadPaint)
  y += 74f

  val sigName = if (isBn) ParvezServiceCatalog.TECHNICIAN_SIGNATURE_BN else ParvezServiceCatalog.TECHNICIAN_SIGNATURE_EN
  val sigPaint = TextPaint(bodyPaint).apply { textAlign = Paint.Align.CENTER }
  canvas.drawText("------ $sigName ------", width / 2f, y + 32f, sigPaint)
  y += 46f
  val rolePaint = TextPaint(boldPaint).apply { textAlign = Paint.Align.CENTER; textSize = 35f }
  canvas.drawText(strings.invoiceTechnicianRole, width / 2f, y + 32f, rolePaint)

  val outDir = File(context.cacheDir, "invoices").apply { mkdirs() }
  val outFile = File(outDir, "Parvez_Invoice_${invoice.invoiceNumber}.png")
  FileOutputStream(outFile).use { stream ->
    bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
  }
  bitmap.recycle()
  return outFile
}

private fun drawStaticLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
  canvas.save()
  canvas.translate(x, y)
  layout.draw(canvas)
  canvas.restore()
}

private fun drawReceiptToolsWatermark(
  canvas: Canvas,
  width: Float,
  centerY: Float,
  tintColor: Int,
  paperColor: Int,
) {
  val cx = width / 2f
  val span = 340f
  val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tintColor }
  val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paperColor }

  // Wrench (-42 degrees)
  canvas.save()
  canvas.rotate(-42f, cx, centerY)
  canvas.drawRoundRect(RectF(cx - span * 0.72f, centerY - 26f, cx + span * 0.72f, centerY + 26f), 26f, 26f, fillPaint)
  canvas.drawCircle(cx + span * 0.72f, centerY, 72f, fillPaint)
  canvas.drawCircle(cx + span * 0.72f + 22f, centerY, 32f, erasePaint)
  canvas.drawCircle(cx - span * 0.72f, centerY, 64f, fillPaint)
  canvas.drawCircle(cx - span * 0.72f - 20f, centerY, 28f, erasePaint)
  canvas.restore()

  // Screwdriver (+42 degrees)
  canvas.save()
  canvas.rotate(42f, cx, centerY)
  canvas.drawRoundRect(RectF(cx - span * 0.80f, centerY - 12f, cx + span * 0.25f, centerY + 12f), 10f, 10f, fillPaint)
  canvas.drawRoundRect(RectF(cx + span * 0.12f, centerY - 40f, cx + span * 0.72f, centerY + 40f), 36f, 36f, fillPaint)
  val path = Path()
  path.moveTo(cx - span * 0.85f, centerY - 20f)
  path.lineTo(cx - span * 0.76f, centerY)
  path.lineTo(cx - span * 0.85f, centerY + 20f)
  path.close()
  canvas.drawPath(path, fillPaint)
  canvas.restore()
}

fun shareInvoiceTextFallback(
  context: Context,
  booking: RepairBooking,
  invoice: BookingInvoiceData,
  language: AppLanguage,
  strings: AppStrings,
) {
  val isBn = language == AppLanguage.BN
  val localizedInvoice = InvoiceDateHelper.buildInvoiceData(booking, isBn)
  val techName = ParvezServiceCatalog.resolveTechnicianName(booking.technicianName, isBn)
  val servicesLines = InvoiceDateHelper.resolveLineItems(booking, isBn)
    .joinToString("\n") { item ->
      if (item.details.isNotBlank()) {
        "${item.indexDisplay}. ${item.title} - ${item.chargeDisplay}\n   (${item.details})"
      } else {
        "${item.indexDisplay}. ${item.title} - ${item.chargeDisplay}"
      }
    }
  val brandLabel = booking.resolvedFridgeBrand()
  val applianceLabel = booking.resolvedApplianceLabel(isBn)
  val applianceSummary = listOf(brandLabel, applianceLabel).filter { it.isNotBlank() }.joinToString(" • ")
  val slotWindow = booking.resolvedTimeSlotWindow(isBn)
  val scheduleSummary = listOf(localizedInvoice.serviceDateDisplay, slotWindow).filter { it.isNotBlank() }.joinToString(" • ")
  val cleanNotes = booking.resolvedUserIssueNotes()
  val chargeText = booking.formattedDisplayBill(isBn)
  val status = BookingStatus.fromName(booking.status)
  val paymentText =
    if (status == BookingStatus.COMPLETED) {
      "${strings.invoicePaymentStatusPrefix}: ${strings.invoicePaidStatusLabel} - $chargeText"
    } else {
      "${strings.invoicePaymentStatusPrefix}: ${strings.invoicePayAfterStatusLabel}"
    }
  val shopName = if (isBn) ParvezServiceCatalog.SHOP_NAME_BN else ParvezServiceCatalog.SHOP_NAME_EN
  val shopAddr = if (isBn) ParvezServiceCatalog.SHOP_ADDRESS_BN else ParvezServiceCatalog.SHOP_ADDRESS_EN
  val customerPhoneDisplay = ParvezServiceCatalog.toLocalizedDigits(booking.phoneNumber, isBn)
  val shopPhoneDisplay = ParvezServiceCatalog.toLocalizedDigits(ParvezServiceCatalog.SHOP_PHONES_COMBINED_DISPLAY, isBn)

  val areaLabel = booking.resolvedAreaLabel(isBn)
  val body = buildString {
    appendLine("$shopName (${strings.invoiceSubBrand})")
    appendLine("${strings.invoiceNoLabel}: ${localizedInvoice.invoiceNumber} | ${strings.invoiceDatePrefix}: ${localizedInvoice.serviceDateDisplay}")
    appendLine("${strings.invoiceToLabel} ${booking.customerName} ($customerPhoneDisplay)")
    if (areaLabel.isNotBlank()) {
      appendLine("${strings.areaLabel}: $areaLabel")
    }
    appendLine(booking.addressLine)
    if (applianceSummary.isNotBlank()) {
      appendLine("${strings.invoiceApplianceDetailsPrefix}: $applianceSummary")
    }
    if (scheduleSummary.isNotBlank()) {
      appendLine("${strings.invoiceSchedulePrefix}: $scheduleSummary")
    }
    appendLine("---")
    appendLine(servicesLines)
    if (cleanNotes.isNotBlank()) {
      appendLine("${strings.invoiceIssueNotePrefix}: $cleanNotes")
    }
    appendLine("${strings.invoiceTotalBillPrefix}: $chargeText")
    appendLine(paymentText)
    appendLine(strings.invoiceWarrantyClauseHeader)
    appendLine("${strings.warrantyEndsLabel}: ${localizedInvoice.warrantyEndDisplay}")
    appendLine("---")
    appendLine("${strings.invoiceShopAddressPrefix}: $shopAddr")
    appendLine("${strings.invoicePhonePrefix}: $shopPhoneDisplay")
    appendLine("${strings.invoiceTechnicianRole}: $techName")
  }

  val intent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, "${strings.brandName} ${invoice.invoiceNumber}")
    putExtra(Intent.EXTRA_TEXT, body)
  }
  runCatching {
    context.startActivity(Intent.createChooser(intent, strings.shareInvoiceBtn))
  }.onFailure {
    Toast.makeText(context, invoice.invoiceNumber, Toast.LENGTH_SHORT).show()
  }
}
