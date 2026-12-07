package com.example

import com.example.data.model.InvoiceDateHelper
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.ui.components.buildGoogleMapsDirectionUrl
import com.example.ui.components.buildWhatsAppOrderMessage
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLogicTest {

  @Test
  fun `bilingual strings match latest brand tagline and address labels`() {
    val bn = stringsFor(AppLanguage.BN)
    val en = stringsFor(AppLanguage.EN)

    assertEquals("প্রধান (সার্ভিস টেকনিশিয়ান)", bn.verifiedTechnicianHeader)
    assertEquals("সার্ভিস টেকনিশিয়ান", bn.serviceTechnicianRole)
    assertEquals("Primary (Service Technician)", en.verifiedTechnicianHeader)
    assertEquals("Service Technician", en.serviceTechnicianRole)
    assertEquals("01609495771 / 01754359069", ParvezServiceCatalog.SHOP_PHONES_COMBINED_DISPLAY)
    assertTrue(ParvezServiceCatalog.isAuthorizedProviderEmail(ParvezServiceCatalog.PROVIDER_EMAIL))
    org.junit.Assert.assertFalse(ParvezServiceCatalog.isAuthorizedProviderEmail("anyuser@gmail.com"))
    assertEquals("অভিজ্ঞ এবং বিশ্বস্ত ফ্রিজ রিপেয়ার সার্ভিস", bn.brandTagline)
    assertEquals("বাসার ঠিকানা", bn.addressLabel)
    assertEquals("বাসার ঠিকানা", bn.addressHouseLabel)
    assertEquals("লাইভ লোকেশন", bn.liveLocationLabel)
    assertEquals("কাজ সম্পূর্ণ • রিভিউ দিন", bn.workCompletedReviewTitle)
    assertEquals("ওকে", bn.okBtn)
    assertEquals("এগিয়ে যান", bn.welcomeProceedBtn)
    assertEquals("Continue", en.welcomeProceedBtn)
    assertEquals("Home Address", en.addressHouseLabel)
    assertEquals("Live Location", en.liveLocationLabel)
  }

  @Test
  fun `warranty starts day after booking and spans one week`() {
    val (serviceDate, warrantyStart, warrantyEnd) = InvoiceDateHelper.computeWarrantyRange("2026-11-18")
    assertEquals("18-11-2026", serviceDate)
    assertEquals("19-11-2026", warrantyStart)
    assertEquals("25-11-2026", warrantyEnd)
  }

  @Test
  fun `whatsapp message keeps customer address separate from live location and directions`() {
    val lat = 23.7805
    val lng = 90.4267
    val dirUrl = buildGoogleMapsDirectionUrl(lat, lng)
    assertEquals("https://www.google.com/maps/dir/?api=1&destination=23.780500,90.426700", dirUrl)

    val msg = buildWhatsAppOrderMessage(
      isBengali = true,
      orderRef = "PR-123456",
      servicesLabel = "ফ্রিজ সমস্যা চেকআপ",
      fridgeDetails = "Walton • ডাবল ডোর / নন-ফ্রস্ট",
      estimatedCharge = "৳350",
      customerName = "করিম",
      customerPhone = "01712345678",
      addressLine = "বাড়ি ১২, রোড ৪, বাড্ডা",
      landmarkNote = "মসজিদের পাশে",
      liveLocationAddress = "বাড্ডা লিংক রোড, ঢাকা",
      preferredDate = "2026-11-18",
      timeWindow = "সকাল ৯:০০ - দুপুর ১২:০০",
      customerLat = lat,
      customerLng = lng,
    )

    assertTrue(msg.contains("বাসার ঠিকানা: বাড়ি ১২, রোড ৪, বাড্ডা (মসজিদের পাশে)"))
    assertTrue(msg.contains("লাইভ লোকেশন: বাড্ডা লিংক রোড, ঢাকা"))
    assertTrue(msg.contains(dirUrl))
    assertEquals("https://g.page/r/CXAfdG37CSlsEBE/review", ParvezServiceCatalog.GOOGLE_REVIEW_URL)

    val invoiceData = InvoiceDateHelper.buildInvoiceData(RepairBooking(bookingId = "bk999999", preferredDate = "2026-11-18"))
    assertEquals("PR-BK9999", invoiceData.invoiceNumber)
  }

  @Test
  fun `repair booking resolves custom area, preset area localization, brand, and clean user notes`() {
    val customBooking = RepairBooking(
      bookingId = "bk_custom",
      fridgeBrand = "Walton",
      serviceArea = "বনশ্রী",
      issueNotes = "ডিপ ফ্রিজে বরফ জমে",
    )
    assertEquals("বনশ্রী", customBooking.resolvedAreaLabel(isBengali = true))
    assertEquals("বনশ্রী", customBooking.resolvedAreaLabel(isBengali = false))
    assertEquals("Walton", customBooking.resolvedFridgeBrand())
    assertEquals("ডিপ ফ্রিজে বরফ জমে", customBooking.resolvedUserIssueNotes())

    val presetBooking = RepairBooking(
      bookingId = "bk_preset",
      fridgeBrand = "Samsung",
      serviceArea = "Gulshan / Banani",
      issueNotes = "",
    )
    assertEquals("গুলশান / বনানী", presetBooking.resolvedAreaLabel(isBengali = true))
    assertEquals("Gulshan / Banani", presetBooking.resolvedAreaLabel(isBengali = false))

    val legacyBooking = RepairBooking(
      bookingId = "bk_legacy",
      fridgeBrand = "",
      serviceArea = "",
      issueNotes = "Brand: Walton • Area: Gulshan / Banani\nপানি পড়ছে",
    )
    assertEquals("গুলশান / বনানী", legacyBooking.resolvedAreaLabel(isBengali = true))
    assertEquals("Walton", legacyBooking.resolvedFridgeBrand())
    assertEquals("পানি পড়ছে", legacyBooking.resolvedUserIssueNotes())

    val legacyHeaderOnly = RepairBooking(
      bookingId = "bk_legacy_only",
      issueNotes = "Brand: Walton • Area: Gulshan / Banani",
    )
    assertEquals("", legacyHeaderOnly.resolvedUserIssueNotes())

    val waWithArea = buildWhatsAppOrderMessage(
      isBengali = true,
      orderRef = "PR-123",
      servicesLabel = "ফ্রিজ সমস্যা চেকআপ",
      fridgeDetails = "Walton • ডাবল ডোর",
      estimatedCharge = "৳350",
      customerName = "রহিম",
      customerPhone = "01712345678",
      addressLine = "বাড়ি ৪, ব্লক সি",
      landmarkNote = "",
      serviceArea = "বনশ্রী",
      preferredDate = "2026-11-21",
      timeWindow = "সকাল ৯:০০ - দুপুর ১২:০০",
      customerLat = 23.7623,
      customerLng = 90.4351,
    )
    assertTrue(waWithArea.contains("• এলাকা: বনশ্রী"))
  }

  @Test
  fun `bangladesh geographic bounds accept BD cities and sanitize foreign Lake Mendocino coords`() {
    assertTrue(ParvezServiceCatalog.isWithinBangladesh(23.7795, 90.4220)) // Badda workshop
    assertTrue(ParvezServiceCatalog.isWithinBangladesh(23.8041, 90.3667)) // Mirpur
    assertTrue(ParvezServiceCatalog.isWithinBangladesh(22.3569, 91.7832)) // Chattogram
    assertTrue(ParvezServiceCatalog.isWithinBangladesh(24.8949, 91.8687)) // Sylhet

    org.junit.Assert.assertFalse(ParvezServiceCatalog.isWithinBangladesh(39.18, -123.18)) // Lake Mendocino, CA
    org.junit.Assert.assertFalse(ParvezServiceCatalog.isWithinBangladesh(0.0, 0.0))
    org.junit.Assert.assertFalse(ParvezServiceCatalog.isWithinBangladesh(Double.NaN, 90.42))
    org.junit.Assert.assertFalse(ParvezServiceCatalog.isWithinBangladesh(51.5074, -0.1278)) // London

    // Foreign customer coordinates with area hint clamp to the matching Dhaka zone
    val baddaClamped = ParvezServiceCatalog.sanitizeCustomerLocation(39.18, -123.18, "Badda / Rampura")
    assertEquals(23.7805, baddaClamped.first, 0.0001)
    assertEquals(90.4267, baddaClamped.second, 0.0001)

    // Foreign customer coordinates without known hint clamp to Dhaka default instead of USA
    val defaultClamped = ParvezServiceCatalog.sanitizeCustomerLocation(39.18, -123.18, "")
    assertTrue(ParvezServiceCatalog.isWithinBangladesh(defaultClamped.first, defaultClamped.second))

    // Foreign technician coordinates clamp to Badda workshop hub
    val techClamped = ParvezServiceCatalog.sanitizeTechnicianLocation(39.18, -123.18)
    assertEquals(ParvezServiceCatalog.HUB_LAT, techClamped.first, 0.0001)
    assertEquals(ParvezServiceCatalog.HUB_LNG, techClamped.second, 0.0001)

    // Valid Bangladesh technician coordinates stay verbatim
    val techCtg = ParvezServiceCatalog.sanitizeTechnicianLocation(22.3569, 91.7832)
    assertEquals(22.3569, techCtg.first, 0.0001)
    assertEquals(91.7832, techCtg.second, 0.0001)

    // Google Maps direction link never emits foreign California coordinates
    val safeUrl = buildGoogleMapsDirectionUrl(39.18, -123.18)
    org.junit.Assert.assertFalse(safeUrl.contains("39.18"))
    org.junit.Assert.assertFalse(safeUrl.contains("-123.18"))
    assertTrue(safeUrl.contains("23.746100,90.374200"))

    // Legacy RepairBooking with California coords resolves to Dhaka with realistic < 5 km distance
    val legacyForeignBooking = RepairBooking(
      bookingId = "bk_legacy_ca",
      serviceArea = "Gulshan / Banani",
      customerLat = 39.18,
      customerLng = -123.18,
      technicianLat = 39.18,
      technicianLng = -123.18,
    )
    val safeCustomer = legacyForeignBooking.resolvedCustomerCoords()
    val safeTech = legacyForeignBooking.resolvedTechnicianCoords()
    val distanceKm = ParvezServiceCatalog.haversineKm(
      safeCustomer.first,
      safeCustomer.second,
      safeTech.first,
      safeTech.second,
    )
    assertTrue("Expected Dhaka distance < 10 km, got $distanceKm", distanceKm < 10.0)
    val eta = ParvezServiceCatalog.estimateDhakaTravelMinutes(distanceKm)
    assertTrue("Expected realistic Dhaka ETA in 5..60 mins, got $eta", eta in 5L..60L)
  }

  @Test
  fun `exact finalBillBdt formats with space after taka symbol and falls back to range when unset`() {
    val estimatedOnly = RepairBooking(
      bookingId = "bk_est",
      estimatedMinBdt = 3000L,
      estimatedMaxBdt = 5000L,
      finalBillBdt = 0L,
      status = com.example.data.model.BookingStatus.IN_PROGRESS.name,
      preferredDate = "2026-11-28",
    )
    assertFalse(estimatedOnly.hasFinalBill())
    assertEquals("৳3000–৳5000", estimatedOnly.formattedDisplayBill())
    val estInvoice = InvoiceDateHelper.buildInvoiceData(estimatedOnly)
    assertEquals("৳3000–৳5000", estInvoice.totalBillDisplay)
    assertFalse(estInvoice.isPaid)

    val withFinalBill = estimatedOnly.copy(
      finalBillBdt = 2500L,
      status = com.example.data.model.BookingStatus.COMPLETED.name,
    )
    assertTrue(withFinalBill.hasFinalBill())
    assertEquals("৳ 2500", withFinalBill.formattedDisplayBill())
    val paidInvoice = InvoiceDateHelper.buildInvoiceData(withFinalBill)
    assertEquals(2500L, paidInvoice.finalBillBdt)
    assertEquals("৳ 2500", paidInvoice.totalBillDisplay)
    assertTrue(paidInvoice.isPaid)
  }

  @Test
  fun `itemized serviceItemBillsBdt overrides individual service charge while keeping estimated fallback and full details`() {
    val bookingEst = RepairBooking(
      bookingId = "bk_door_1",
      serviceIds = listOf("door_gasket"),
      serviceTitlesBn = "ডোর রাবার (গ্যাসকেট) পরিবর্তন",
      serviceTitlesEn = "Door Gasket Replacement",
      applianceType = com.example.data.model.ApplianceType.DOUBLE_DOOR.name,
      fridgeBrand = "Walton",
      preferredDate = "2026-12-03",
      timeSlot = com.example.data.model.TimeSlot.MORNING.name,
      estimatedMinBdt = 3000L,
      estimatedMaxBdt = 5000L,
      issueNotes = "দরজা ভালোভাবে বন্ধ হয় না",
      status = com.example.data.model.BookingStatus.IN_PROGRESS.name,
    )

    val estItems = InvoiceDateHelper.resolveLineItems(bookingEst, isBengali = true)
    assertEquals(1, estItems.size)
    assertEquals("door_gasket", estItems[0].serviceId)
    assertEquals("১", estItems[0].indexDisplay)
    assertEquals("ডোর রাবার (গ্যাসকেট) পরিবর্তন", estItems[0].title)
    assertEquals("৩০০০–৫০০০৳", estItems[0].chargeDisplay)
    assertEquals("৩০০০–৫০০০৳", estItems[0].estimatedRangeDisplay)
    assertEquals(0L, estItems[0].finalAmountBdt)
    assertTrue(estItems[0].details.contains("দরজা ঠিকমতো বন্ধ না হওয়া"))
    assertEquals("ডাবল ডোর / নন-ফ্রস্ট", bookingEst.resolvedApplianceLabel(isBengali = true))
    assertEquals("সকাল ৯:০০ - দুপুর ১২:০০", bookingEst.resolvedTimeSlotWindow(isBengali = true))

    val estItemsEn = InvoiceDateHelper.resolveLineItems(bookingEst, isBengali = false)
    assertEquals("1", estItemsEn[0].indexDisplay)
    assertEquals("3000–5000৳", estItemsEn[0].chargeDisplay)

    // Primary technician sets ৳ 3500 specifically for door_gasket
    val bookingEdited = bookingEst.copy(
      finalBillBdt = 3500L,
      serviceItemBillsBdt = mapOf("door_gasket" to 3500L),
      status = com.example.data.model.BookingStatus.COMPLETED.name,
    )
    val editedItems = InvoiceDateHelper.resolveLineItems(bookingEdited, isBengali = true)
    assertEquals("৳ ৩৫০০", editedItems[0].chargeDisplay)
    assertEquals(3500L, editedItems[0].finalAmountBdt)
    assertEquals("৩০০০–৫০০০৳", editedItems[0].estimatedRangeDisplay)

    val paidInvoiceEn = InvoiceDateHelper.buildInvoiceData(bookingEdited, isBengali = false)
    assertEquals("৳ 3500", paidInvoiceEn.totalBillDisplay)
    assertTrue(paidInvoiceEn.isPaid)

    val paidInvoiceBn = InvoiceDateHelper.buildInvoiceData(bookingEdited, isBengali = true)
    assertEquals("৳ ৩৫০০", paidInvoiceBn.totalBillDisplay)
    assertEquals("০৩-১২-২০২৬", paidInvoiceBn.serviceDateDisplay)
    assertTrue(paidInvoiceBn.isPaid)

    // Multi-service booking resolves each item independently and sums into total
    val multiBooking = bookingEst.copy(
      serviceIds = listOf("door_gasket", "checkup_diagnosis"),
      finalBillBdt = 0L,
      serviceItemBillsBdt = mapOf("door_gasket" to 3500L, "checkup_diagnosis" to 350L),
    )
    assertEquals(3850L, multiBooking.resolvedFinalBillTotal())
    assertEquals("৳ 3850", multiBooking.formattedDisplayBill(isBengali = false))
    assertEquals("৳ ৩৮৫০", multiBooking.formattedDisplayBill(isBengali = true))
    val multiItems = InvoiceDateHelper.resolveLineItems(multiBooking, isBengali = true)
    assertEquals(2, multiItems.size)
    assertEquals("৳ ৩৫০০", multiItems[0].chargeDisplay)
    assertEquals("৳ ৩৫০", multiItems[1].chargeDisplay)
    assertEquals("০১৭৫৪৩৫৯০৬৯", ParvezServiceCatalog.toLocalizedDigits("01754359069", isBengali = true))
  }
}
