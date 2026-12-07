package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class RepairBooking(
  @DocumentId val bookingId: String = "",
  val userId: String = "",
  val serviceIds: List<String> = emptyList(),
  val serviceTitlesEn: String = "",
  val serviceTitlesBn: String = "",
  val applianceType: String = ApplianceType.DOUBLE_DOOR.name,
  val fridgeBrand: String = "",
  val serviceArea: String = "",
  val estimatedMinBdt: Long = 0L,
  val estimatedMaxBdt: Long = 0L,
  val finalBillBdt: Long = 0L,
  val serviceItemBillsBdt: Map<String, Long> = emptyMap(),
  val customerName: String = "",
  val phoneNumber: String = "",
  val addressLine: String = "",
  val landmarkNote: String = "",
  val customerLat: Double = 23.7461,
  val customerLng: Double = 90.3742,
  val preferredDate: String = "",
  val timeSlot: String = TimeSlot.MORNING.name,
  val issueNotes: String = "",
  val status: String = BookingStatus.PENDING.name,
  val technicianName: String = "Parvez Hossain",
  val technicianPhone: String = "+8801754359069",
  val technicianPhotoUrl: String = "",
  val technicianLat: Double = ParvezServiceCatalog.HUB_LAT,
  val technicianLng: Double = ParvezServiceCatalog.HUB_LNG,
  val etaMinutes: Long = 25L,
  val assignedTechnicianKey: String = "",
  val receivedAtMillis: Long = 0L,
  val completedAtMillis: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun resolvedFinalBillTotal(): Long =
    if (finalBillBdt > 0L) {
      finalBillBdt
    } else {
      serviceItemBillsBdt.values.filter { it > 0L }.sum().coerceIn(0L, 100000L)
    }

  fun hasFinalBill(): Boolean = resolvedFinalBillTotal() > 0L

  fun resolvedServiceItemBill(serviceId: String, serviceCount: Int = serviceIds.size): Long {
    val itemBill = serviceItemBillsBdt[serviceId] ?: 0L
    if (itemBill > 0L) return itemBill
    if (serviceCount == 1 && finalBillBdt > 0L) return finalBillBdt
    return 0L
  }

  fun resolvedApplianceLabel(isBengali: Boolean): String {
    val appliance = ApplianceType.entries.firstOrNull { it.name == applianceType } ?: return ""
    return if (isBengali) appliance.titleBn else appliance.titleEn
  }

  fun resolvedTimeSlotWindow(isBengali: Boolean): String {
    val slot = TimeSlot.entries.firstOrNull { it.name == timeSlot } ?: return timeSlot
    return if (isBengali) slot.windowBn else slot.windowEn
  }

  fun formattedDisplayBill(isBengali: Boolean = false): String {
    val exactTotal = resolvedFinalBillTotal()
    return if (exactTotal > 0L) {
      ParvezServiceCatalog.formatExactBdt(exactTotal, isBengali)
    } else {
      ParvezServiceCatalog.formatBdtRange(estimatedMinBdt, estimatedMaxBdt, isBengali)
    }
  }

  fun isAssignedToPrimary(): Boolean {
    val cleanKey = ParvezServiceCatalog.normalizePhoneKey(assignedTechnicianKey)
    if (cleanKey.isNotBlank()) {
      return ParvezServiceCatalog.isPrimaryProviderContact(cleanKey)
    }
    val assignedName = technicianName.trim()
    val assignedPhoneKey = ParvezServiceCatalog.normalizePhoneKey(technicianPhone)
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
    return isPrimaryName && isPrimaryPhone
  }

  fun resolvedAssignedTechnicianKey(): String {
    val cleanKey = ParvezServiceCatalog.normalizePhoneKey(assignedTechnicianKey)
    if (cleanKey.isNotBlank()) return cleanKey
    if (!isAssignedToPrimary()) {
      val phoneKey = ParvezServiceCatalog.normalizePhoneKey(technicianPhone)
      if (phoneKey.isNotBlank()) return phoneKey
    }
    return ParvezServiceCatalog.PROVIDER_EMAIL
  }

  fun isVisibleToTechnician(
    isPrimaryTechnician: Boolean,
    technicianAliases: Set<String>,
  ): Boolean {
    if (isPrimaryTechnician) return true
    val statusEnum = BookingStatus.fromName(status)
    val normalizedAliases = technicianAliases
      .map { ParvezServiceCatalog.normalizePhoneKey(it) }
      .filter { it.isNotBlank() }
      .toSet()
    val claimedKey = ParvezServiceCatalog.normalizePhoneKey(assignedTechnicianKey)
    if (statusEnum == BookingStatus.PENDING) {
      return claimedKey.isBlank() || claimedKey in normalizedAliases
    }
    if (claimedKey.isNotBlank()) {
      return claimedKey in normalizedAliases
    }
    val techPhoneKey = ParvezServiceCatalog.normalizePhoneKey(technicianPhone)
    return techPhoneKey.isNotBlank() &&
      !ParvezServiceCatalog.isPrimaryProviderContact(techPhoneKey) &&
      techPhoneKey in normalizedAliases
  }

  fun resolvedCustomerCoords(): Pair<Double, Double> =
    ParvezServiceCatalog.sanitizeCustomerLocation(
      lat = customerLat,
      lng = customerLng,
      areaHint = serviceArea.ifBlank { parseLegacyHeaderField("Area") },
    )

  fun resolvedTechnicianCoords(): Pair<Double, Double> =
    ParvezServiceCatalog.sanitizeTechnicianLocation(technicianLat, technicianLng)

  fun computeTravelProgress(
    baselineStartCoords: Pair<Double, Double>? = null,
    maxObservedDistanceKm: Double? = null,
  ): TechnicianTravelProgress {
    val customer = resolvedCustomerCoords()
    val tech = resolvedTechnicianCoords()
    val statusEnum = BookingStatus.fromName(status)
    val defaultHub = ParvezServiceCatalog.HUB_LAT to ParvezServiceCatalog.HUB_LNG
    val hubToCustomerKm = ParvezServiceCatalog.haversineKm(
      defaultHub.first,
      defaultHub.second,
      customer.first,
      customer.second,
    )
    val rawRemainingKm = ParvezServiceCatalog.haversineKm(
      tech.first,
      tech.second,
      customer.first,
      customer.second,
    )
    val explicitOrigin = baselineStartCoords?.takeIf {
      ParvezServiceCatalog.isWithinBangladesh(it.first, it.second)
    }
    val techAtHub =
      kotlin.math.abs(tech.first - defaultHub.first) < 0.0005 &&
        kotlin.math.abs(tech.second - defaultHub.second) < 0.0005
    val startCoords =
      when {
        explicitOrigin != null -> explicitOrigin
        hubToCustomerKm <= 25.0 || techAtHub -> defaultHub
        else -> tech
      }
    val originToCustomerKm = ParvezServiceCatalog.haversineKm(
      startCoords.first,
      startCoords.second,
      customer.first,
      customer.second,
    )
    val isTrackingActive =
      statusEnum == BookingStatus.CONFIRMED ||
        statusEnum == BookingStatus.ON_THE_WAY ||
        statusEnum == BookingStatus.IN_PROGRESS
    val isArrived =
      statusEnum == BookingStatus.IN_PROGRESS ||
        statusEnum == BookingStatus.COMPLETED ||
        (isTrackingActive && rawRemainingKm <= 0.15)
    val effectiveRemainingKm = if (isArrived) 0.0 else rawRemainingKm
    val displayTotalKm = maxOf(
      originToCustomerKm,
      maxObservedDistanceKm ?: 0.0,
      effectiveRemainingKm,
    )
    val denomKm = displayTotalKm.coerceAtLeast(0.1)
    val traveledKm =
      if (isArrived) {
        kotlin.math.round(displayTotalKm * 10.0) / 10.0
      } else {
        kotlin.math.round((displayTotalKm - effectiveRemainingKm).coerceAtLeast(0.0) * 10.0) / 10.0
      }
    val fraction =
      if (isArrived) 1f else (traveledKm / denomKm).toFloat().coerceIn(0f, 1f)
    val percent = kotlin.math.round(fraction * 100f).toInt().coerceIn(0, 100)
    return TechnicianTravelProgress(
      startLat = startCoords.first,
      startLng = startCoords.second,
      currentTechLat = tech.first,
      currentTechLng = tech.second,
      customerLat = customer.first,
      customerLng = customer.second,
      totalRouteKm = kotlin.math.round(displayTotalKm * 10.0) / 10.0,
      traveledKm = traveledKm,
      remainingKm = kotlin.math.round(effectiveRemainingKm * 10.0) / 10.0,
      progressFraction = fraction,
      progressPercent = percent,
      hasArrived = isArrived,
      isTrackingLive = isTrackingActive,
    )
  }

  fun resolvedAreaLabel(isBengali: Boolean): String {
    val explicit = serviceArea.trim()
    val candidate = if (explicit.isNotEmpty()) explicit else parseLegacyHeaderField("Area")
    if (candidate.isEmpty()) return ""
    val matchedZone = ParvezServiceCatalog.dhakaZones.firstOrNull { zone ->
      zone.id.equals(candidate, ignoreCase = true) ||
        zone.titleEn.equals(candidate, ignoreCase = true) ||
        zone.titleBn.equals(candidate, ignoreCase = true)
    }
    return if (matchedZone != null) {
      if (isBengali) matchedZone.titleBn else matchedZone.titleEn
    } else {
      candidate
    }
  }

  fun resolvedFridgeBrand(): String {
    val explicit = fridgeBrand.trim()
    return if (explicit.isNotEmpty()) explicit else parseLegacyHeaderField("Brand")
  }

  fun resolvedUserIssueNotes(): String {
    val raw = issueNotes.trim()
    if (raw.isEmpty()) return ""
    val lines = raw.lines()
    val firstLine = lines.first().trim()
    return if (firstLine.startsWith("Brand:", ignoreCase = true) || firstLine.startsWith("Area:", ignoreCase = true)) {
      lines.drop(1).joinToString("\n").trim()
    } else {
      raw
    }
  }

  private fun parseLegacyHeaderField(key: String): String {
    val firstLine = issueNotes.trim().lineSequence().firstOrNull()?.trim().orEmpty()
    if (firstLine.isEmpty()) return ""
    return firstLine
      .split("•")
      .map { it.trim() }
      .firstOrNull { it.startsWith("$key:", ignoreCase = true) }
      ?.substringAfter(":")
      ?.trim()
      .orEmpty()
  }
}

enum class ApplianceType(val titleEn: String, val titleBn: String) {
  SINGLE_DOOR("Single Door Fridge", "সিঙ্গেল ডোর ফ্রিজ"),
  DOUBLE_DOOR("Double Door / Frost-Free", "ডাবল ডোর / নন-ফ্রস্ট"),
  SIDE_BY_SIDE("Side-by-Side / Inverter", "সাইড-বাই-সাইড / ইনভার্টার"),
  DEEP_FREEZER("Deep / Chest Freezer", "ডিপ ফ্রিজার"),
  COMMERCIAL("Commercial Chiller", "কমার্শিয়াল চিলার"),
}

enum class TimeSlot(val titleEn: String, val titleBn: String, val windowEn: String, val windowBn: String) {
  MORNING("Morning", "সকাল", "9:00 AM - 12:00 PM", "সকাল ৯:০০ - দুপুর ১২:০০"),
  AFTERNOON("Afternoon", "দুপুর", "12:00 PM - 4:00 PM", "দুপুর ১২:০০ - বিকাল ৪:০০"),
  EVENING("Evening", "সন্ধ্যা", "4:00 PM - 8:00 PM", "বিকাল ৪:০০ - রাত ৮:০০"),
  URGENT("Urgent Visit", "জরুরি ভিজিট", "Within 90 mins", "৯০ মিনিটের মধ্যে"),
}

enum class BookingStatus(val titleEn: String, val titleBn: String, val stepIndex: Int) {
  PENDING("Pending Review", "অপেক্ষমান", 0),
  CONFIRMED("Confirmed", "নিশ্চিত হয়েছে", 1),
  ON_THE_WAY("Technician On The Way", "টেকনিশিয়ান পথে আছেন", 2),
  IN_PROGRESS("Repair In Progress", "মেরামতের কাজ চলছে", 3),
  COMPLETED("Completed", "কাজ সম্পন্ন", 4),
  CANCELLED("Cancelled", "বাতিল করা হয়েছে", -1);

  companion object {
    fun fromName(name: String): BookingStatus =
      entries.firstOrNull { it.name == name } ?: PENDING
  }
}

data class TechnicianTravelProgress(
  val startLat: Double,
  val startLng: Double,
  val currentTechLat: Double,
  val currentTechLng: Double,
  val customerLat: Double,
  val customerLng: Double,
  val totalRouteKm: Double,
  val traveledKm: Double,
  val remainingKm: Double,
  val progressFraction: Float,
  val progressPercent: Int,
  val hasArrived: Boolean,
  val isTrackingLive: Boolean,
)
