package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class InvoiceLineItem(
  val index: Int,
  val title: String,
  val chargeDisplay: String,
  val serviceId: String = "",
  val details: String = "",
  val estimatedRangeDisplay: String = "",
  val finalAmountBdt: Long = 0L,
  val indexDisplay: String = index.toString(),
)

data class BookingInvoiceData(
  val invoiceNumber: String,
  val serviceDateDisplay: String,
  val warrantyStartDisplay: String,
  val warrantyEndDisplay: String,
  val finalBillBdt: Long = 0L,
  val totalBillDisplay: String = "",
  val isPaid: Boolean = false,
)

object InvoiceDateHelper {
  private const val INPUT_PATTERN = "yyyy-MM-dd"
  private const val DISPLAY_PATTERN = "dd-MM-yyyy"

  fun computeWarrantyRange(
    preferredDate: String,
    fallbackDate: Date? = null,
    isBengali: Boolean = false,
  ): Triple<String, String, String> {
    val inputFmt = SimpleDateFormat(INPUT_PATTERN, Locale.US)
    val displayFmt = SimpleDateFormat(DISPLAY_PATTERN, Locale.US)

    val parsedDate =
      runCatching {
        if (preferredDate.isNotBlank()) inputFmt.parse(preferredDate.trim()) else null
      }.getOrNull() ?: fallbackDate ?: Date()

    val baseCal = Calendar.getInstance().apply { time = parsedDate }
    val serviceDateDisplay = ParvezServiceCatalog.toLocalizedDigits(displayFmt.format(baseCal.time), isBengali)

    val startCal = (baseCal.clone() as Calendar).apply {
      add(Calendar.DAY_OF_YEAR, 1)
    }
    val endCal = (startCal.clone() as Calendar).apply {
      add(Calendar.DAY_OF_YEAR, 6)
    }

    return Triple(
      serviceDateDisplay,
      ParvezServiceCatalog.toLocalizedDigits(displayFmt.format(startCal.time), isBengali),
      ParvezServiceCatalog.toLocalizedDigits(displayFmt.format(endCal.time), isBengali),
    )
  }

  fun buildInvoiceData(
    booking: RepairBooking,
    isBengali: Boolean = false,
  ): BookingInvoiceData {
    val cleanId = booking.bookingId.filter { it.isLetterOrDigit() }.uppercase(Locale.US)
    val invoiceNo = if (cleanId.isNotEmpty()) "PR-${cleanId.take(6)}" else "PR-ORDER"
    val (serviceDisplay, startDisplay, endDisplay) =
      computeWarrantyRange(booking.preferredDate, booking.createdAt?.toDate(), isBengali)
    val status = BookingStatus.fromName(booking.status)
    return BookingInvoiceData(
      invoiceNumber = invoiceNo,
      serviceDateDisplay = serviceDisplay,
      warrantyStartDisplay = startDisplay,
      warrantyEndDisplay = endDisplay,
      finalBillBdt = booking.resolvedFinalBillTotal(),
      totalBillDisplay = booking.formattedDisplayBill(isBengali),
      isPaid = status == BookingStatus.COMPLETED,
    )
  }

  fun resolveLineItems(booking: RepairBooking, isBengali: Boolean): List<InvoiceLineItem> {
    val catalogById = ParvezServiceCatalog.services.associateBy { it.id }
    val matched = booking.serviceIds.mapNotNull { catalogById[it] }
    if (matched.isNotEmpty()) {
      return matched.mapIndexed { idx, item ->
        val title = if (isBengali) item.titleBn else item.titleEn
        val details = if (isBengali) item.symptomBn else item.symptomEn
        val rawRange =
          if (item.estimatedMinBdt == item.estimatedMaxBdt) {
            "${item.estimatedMinBdt}৳"
          } else {
            "${item.estimatedMinBdt}–${item.estimatedMaxBdt}৳"
          }
        val range = ParvezServiceCatalog.toLocalizedDigits(rawRange, isBengali)
        val exactBdt = booking.resolvedServiceItemBill(item.id, matched.size)
        val chargeDisplay =
          if (exactBdt > 0L) {
            ParvezServiceCatalog.formatExactBdt(exactBdt, isBengali)
          } else {
            range
          }
        InvoiceLineItem(
          index = idx + 1,
          title = title,
          chargeDisplay = chargeDisplay,
          serviceId = item.id,
          details = details,
          estimatedRangeDisplay = range,
          finalAmountBdt = exactBdt,
          indexDisplay = ParvezServiceCatalog.toLocalizedDigits((idx + 1).toString(), isBengali),
        )
      }
    }
    val fallbackTitle =
      (if (isBengali) booking.serviceTitlesBn else booking.serviceTitlesEn)
        .ifBlank { booking.serviceTitlesEn.ifBlank { "Fridge Repair Service" } }
    val rawFallbackRange =
      if (booking.estimatedMinBdt == booking.estimatedMaxBdt) {
        "${booking.estimatedMinBdt}৳"
      } else {
        "${booking.estimatedMinBdt}–${booking.estimatedMaxBdt}৳"
      }
    val fallbackRange = ParvezServiceCatalog.toLocalizedDigits(rawFallbackRange, isBengali)
    val fallbackExact =
      booking.serviceIds.firstOrNull()?.let { booking.resolvedServiceItemBill(it, booking.serviceIds.size) }
        ?.takeIf { it > 0L }
        ?: booking.resolvedFinalBillTotal()
    val fallbackCharge =
      if (fallbackExact > 0L) {
        ParvezServiceCatalog.formatExactBdt(fallbackExact, isBengali)
      } else {
        fallbackRange
      }
    return listOf(
      InvoiceLineItem(
        index = 1,
        title = fallbackTitle,
        chargeDisplay = fallbackCharge,
        serviceId = booking.serviceIds.firstOrNull().orEmpty(),
        details = "",
        estimatedRangeDisplay = fallbackRange,
        finalAmountBdt = fallbackExact,
        indexDisplay = ParvezServiceCatalog.toLocalizedDigits("1", isBengali),
      )
    )
  }
}
