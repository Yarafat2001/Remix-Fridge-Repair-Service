package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.TimeSlot
import com.example.data.model.UserRole
import com.example.data.repository.AppPreferencesRepository
import com.example.data.repository.ApprovedTechnicianRepository
import com.example.data.repository.BookingAlreadyClaimedException
import com.example.data.repository.BookingRepository
import com.example.data.repository.NewBookingRequest
import com.example.notifications.BookingAlertActionReceiver
import com.example.notifications.IncomingBookingAlertManager
import com.example.ui.i18n.AppLanguage
import com.example.ui.theme.ParvezFridgeTheme
import com.example.ui.viewmodel.TechnicianViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IncomingBookingAlertTest {

  @get:Rule
  val composeRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var notificationManager: NotificationManager

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    }
    Shadows.shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    notificationManager.cancelAll()
    runBlocking { AppPreferencesRepository(context).clearAllForTesting() }
  }

  private fun waitForVm(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
      ShadowLooper.idleMainLooper()
      if (predicate()) return
      Thread.sleep(25)
    }
    ShadowLooper.idleMainLooper()
    assertTrue("Timed out waiting for TechnicianViewModel alert condition", predicate())
  }

  @Test
  fun `primary technician receives ringing alert and system notification on new booking and stops when received`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01711112222"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val providerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "provider_primary",
    )
    val alertManager = IncomingBookingAlertManager(context)
    val techVm = TechnicianViewModel(
      bookingRepository = providerRepo,
      preferencesRepository = prefs,
      isPrimaryTechnician = true,
      providerDisplayName = ParvezServiceCatalog.TECHNICIAN_NAME_BN,
      providerContact = ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY,
      alertSink = alertManager,
    )
    techVm.setLanguage(AppLanguage.BN)

    // Initially no alerts
    assertFalse(techVm.isAlertRinging.value)
    assertNull(techVm.activeIncomingAlert.value)

    // Customer confirms booking
    val service = ParvezServiceCatalog.services.first { it.id == "not_cooling" }
    val bookingId = runBlocking {
      customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Gulshan / Banani",
          customerName = "তারেক রহমান",
          phoneNumber = "01711112222",
          addressLine = "বাড়ি ১০, গুলশান ১",
          landmarkNote = "২য় তলা",
          customerLat = 23.7809,
          customerLng = 90.4165,
          preferredDate = "2026-11-25",
          timeSlot = TimeSlot.URGENT,
          issueNotes = "Cooling stopped",
        )
      ).getOrThrow()
    }

    waitForVm {
      techVm.isAlertRinging.value && techVm.activeIncomingAlert.value?.bookingId == bookingId
    }

    val posted = Shadows.shadowOf(notificationManager).allNotifications
    assertTrue("Expected incoming booking notification to be posted", posted.isNotEmpty())

    // Technician taps Receive -> sound stops, notification cancels, booking transitions to CONFIRMED
    val incoming = techVm.activeIncomingAlert.value
    assertNotNull(incoming)
    techVm.receiveIncomingBookingAlert(
      booking = incoming!!,
      receivedMessage = "Received",
    )

    waitForVm {
      !techVm.isAlertRinging.value &&
        techVm.activeIncomingAlert.value == null &&
        runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrNull()?.status } == BookingStatus.CONFIRMED.name
    }
    assertTrue(
      "Notification should be dismissed after receiving booking",
      Shadows.shadowOf(notificationManager).allNotifications.isEmpty(),
    )
    alertManager.release()
  }

  @Test
  fun `added technician receives alert and stops automatically if muted or if another technician confirms`() {
    val prefs = AppPreferencesRepository(context)
    val approvedRepo = ApprovedTechnicianRepository(preferencesRepository = prefs)
    runBlocking {
      approvedRepo.grantTechnicianAccess(
        displayName = "Arif",
        rawContact = "01748352956",
      )
    }

    val customerId = "otp_01722223333"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val addedTechRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "otp_01748352956",
    )
    val alertManager = IncomingBookingAlertManager(context)
    val addedTechVm = TechnicianViewModel(
      bookingRepository = addedTechRepo,
      preferencesRepository = prefs,
      approvedTechnicianRepository = approvedRepo,
      isPrimaryTechnician = false,
      providerDisplayName = "Arif",
      providerContact = "01748352956",
      alertSink = alertManager,
    )
    addedTechVm.setLanguage(AppLanguage.BN)

    val service = ParvezServiceCatalog.services.first { it.id == "gas_refill" }
    val firstBookingId = runBlocking {
      customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.SINGLE_DOOR,
          fridgeBrand = "Singer",
          serviceArea = "Badda / Rampura",
          customerName = "সুমাইয়া",
          phoneNumber = "01722223333",
          addressLine = "বাড়ি ৩, বাড্ডা",
          landmarkNote = "",
          customerLat = 23.7805,
          customerLng = 90.4267,
          preferredDate = "2026-11-25",
          timeSlot = TimeSlot.MORNING,
          issueNotes = "",
        )
      ).getOrThrow()
    }

    waitForVm {
      addedTechVm.isAlertRinging.value && addedTechVm.activeIncomingAlert.value?.bookingId == firstBookingId
    }

    // Silence via notification action receiver ("Stop Sound" from notification shade)
    val receiver = BookingAlertActionReceiver()
    receiver.onReceive(
      context,
      Intent(BookingAlertActionReceiver.ACTION_STOP_BOOKING_ALERT).apply {
        putExtra(BookingAlertActionReceiver.EXTRA_BOOKING_ID, firstBookingId)
      },
    )

    waitForVm {
      !addedTechVm.isAlertRinging.value && addedTechVm.activeIncomingAlert.value == null
    }
    assertTrue(Shadows.shadowOf(notificationManager).allNotifications.isEmpty())

    // Now a second customer booking arrives -> rings for added technician, then owner confirms it -> auto-stops
    val secondBookingId = runBlocking {
      customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Samsung",
          serviceArea = "Mirpur",
          customerName = "নাবিল",
          phoneNumber = "01744445555",
          addressLine = "মিরপুর ১০",
          landmarkNote = "",
          customerLat = 23.8069,
          customerLng = 90.3687,
          preferredDate = "2026-11-25",
          timeSlot = TimeSlot.AFTERNOON,
          issueNotes = "",
        )
      ).getOrThrow()
    }

    waitForVm {
      addedTechVm.isAlertRinging.value && addedTechVm.activeIncomingAlert.value?.bookingId == secondBookingId
    }

    // Primary owner confirms the second booking remotely
    runBlocking {
      customerRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = secondBookingId,
        nextStatus = BookingStatus.CONFIRMED,
        technicianName = ParvezServiceCatalog.TECHNICIAN_NAME_EN,
        technicianPhone = ParvezServiceCatalog.TECHNICIAN_PHONE,
      )
    }

    waitForVm {
      !addedTechVm.isAlertRinging.value && addedTechVm.activeIncomingAlert.value == null
    }
    assertTrue(Shadows.shadowOf(notificationManager).allNotifications.isEmpty())
    alertManager.release()
  }

  @Test
  fun `added technician UI displays incoming booking alert banner and stops sound when Receive is tapped`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01799001122"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val service = ParvezServiceCatalog.services.first { it.id == "not_cooling" }

    val bookingId = runBlocking {
      prefs.grantTechnicianAccess(
        displayName = "Arif",
        rawContact = "01748352956",
      )
      prefs.saveOtpSession(
        name = "Arif",
        contact = "01748352956",
        phone = "01748352956",
        role = UserRole.SERVICE_PROVIDER,
      )
      customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Badda / Rampura",
          customerName = "রহিম",
          phoneNumber = "01799001122",
          addressLine = "বাড়ি ৯, বাড্ডা",
          landmarkNote = "",
          customerLat = 23.7805,
          customerLng = 90.4267,
          preferredDate = "2026-11-25",
          timeSlot = TimeSlot.URGENT,
          issueNotes = "",
        )
      ).getOrThrow()
    }

    composeRule.setContent {
      ParvezFridgeTheme {
        ParvezFridgeApp()
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("welcome_proceed_button").performScrollTo()
    composeRule.onNodeWithTag("welcome_proceed_button").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_incoming_booking_alert_card").assertExists()
        true
      }.getOrDefault(false)
    }

    composeRule.onNodeWithTag("tech_incoming_booking_alert_card").assertIsDisplayed()
    composeRule.onNode(
      hasText("রহিম", substring = true) and hasAnyAncestor(hasTestTag("tech_incoming_booking_alert_card"))
    ).assertIsDisplayed()
    composeRule.onNodeWithTag("tech_alert_receive_btn").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_alert_stop_btn").assertIsDisplayed()

    // Tap Receive -> alert stops, banner disappears, order becomes CONFIRMED with Arif assigned
    composeRule.onNodeWithTag("tech_alert_receive_btn").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_incoming_booking_alert_card").assertDoesNotExist()
        true
      }.getOrDefault(false) &&
        runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrNull()?.status } == BookingStatus.CONFIRMED.name
    }

    val updated = runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrNull() }
    assertEquals(BookingStatus.CONFIRMED.name, updated?.status)
    assertEquals("Arif", updated?.technicianName)
    assertEquals("01748352956", updated?.technicianPhone)
    assertTrue(Shadows.shadowOf(notificationManager).allNotifications.isEmpty())
  }

  @Test
  fun `when one added technician receives a booking all other added technicians lose access while claiming technician keeps full dispatch access`() {
    val prefs = AppPreferencesRepository(context)
    val approvedRepo = ApprovedTechnicianRepository(preferencesRepository = prefs)
    runBlocking {
      approvedRepo.grantTechnicianAccess(displayName = "Arif", rawContact = "01748352956")
      approvedRepo.grantTechnicianAccess(displayName = "Rafiq", rawContact = "01811223344")
    }

    val customerId = "otp_01755009988"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val arifRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "otp_01748352956",
    )
    val rafiqRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "otp_01811223344",
    )

    val arifAlertManager = IncomingBookingAlertManager(context)
    val rafiqAlertManager = IncomingBookingAlertManager(context)

    val arifVm = TechnicianViewModel(
      bookingRepository = arifRepo,
      preferencesRepository = prefs,
      approvedTechnicianRepository = approvedRepo,
      isPrimaryTechnician = false,
      providerDisplayName = "Arif",
      providerContact = "01748352956",
      alertSink = arifAlertManager,
    )
    val rafiqVm = TechnicianViewModel(
      bookingRepository = rafiqRepo,
      preferencesRepository = prefs,
      approvedTechnicianRepository = approvedRepo,
      isPrimaryTechnician = false,
      providerDisplayName = "Rafiq",
      providerContact = "01811223344",
      alertSink = rafiqAlertManager,
    )

    val service = ParvezServiceCatalog.services.first { it.id == "not_cooling" }
    val bookingId = runBlocking {
      customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Badda / Rampura",
          customerName = "সালমান",
          phoneNumber = "01755009988",
          addressLine = "বাড়ি ১৫, বাড্ডা",
          landmarkNote = "",
          customerLat = 23.7805,
          customerLng = 90.4267,
          preferredDate = "2026-11-28",
          timeSlot = TimeSlot.URGENT,
          issueNotes = "",
        )
      ).getOrThrow()
    }

    // Both added technicians receive the pending order and alert
    waitForVm {
      arifVm.isAlertRinging.value &&
        rafiqVm.isAlertRinging.value &&
        arifVm.activeIncomingAlert.value?.bookingId == bookingId &&
        rafiqVm.activeIncomingAlert.value?.bookingId == bookingId
    }

    val incomingForArif = arifVm.activeIncomingAlert.value!!
    val staleIncomingForRafiq = rafiqVm.activeIncomingAlert.value!!

    // Arif receives the order
    arifVm.receiveIncomingBookingAlert(
      booking = incomingForArif,
      receivedMessage = "Received by Arif",
      alreadyClaimedMessage = "Already claimed",
    )

    // Arif retains the claimed order in CONFIRMED state; Rafiq loses alert and dashboard visibility immediately
    waitForVm {
      val arifOrders = (arifVm.ordersState.value as? UiState.Success)?.data.orEmpty()
      val rafiqOrders = (rafiqVm.ordersState.value as? UiState.Success)?.data.orEmpty()
      !arifVm.isAlertRinging.value &&
        !rafiqVm.isAlertRinging.value &&
        rafiqVm.activeIncomingAlert.value == null &&
        arifOrders.any { it.bookingId == bookingId && it.status == BookingStatus.CONFIRMED.name } &&
        rafiqOrders.none { it.bookingId == bookingId }
    }

    // Rafiq's single-order detail observation returns null (locked)
    val rafiqSingleOrder = runBlocking {
      rafiqVm.observeSingleOrder(customerId, bookingId)
        .first { it is UiState.Success } as UiState.Success
    }
    assertNull("Rafiq must NOT be able to view customer booking detail once claimed by Arif", rafiqSingleOrder.data)

    // Even with stale booking reference, Rafiq cannot claim or update the booking
    val rafiqAttempt = runBlocking {
      rafiqRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = staleIncomingForRafiq.bookingId,
        nextStatus = BookingStatus.CONFIRMED,
        technicianName = "Rafiq",
        technicianPhone = "01811223344",
        actingTechnicianKey = "01811223344",
        isPrimaryProvider = false,
      )
    }
    assertTrue(rafiqAttempt.isFailure)
    assertTrue(rafiqAttempt.exceptionOrNull() is BookingAlreadyClaimedException)

    // Arif progresses through full dispatch lifecycle to COMPLETED and keeps access
    val arifComplete = runBlocking {
      arifRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = bookingId,
        nextStatus = BookingStatus.ON_THE_WAY,
        technicianName = "Arif",
        technicianPhone = "01748352956",
        actingTechnicianKey = "01748352956",
        isPrimaryProvider = false,
      )
      arifRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = bookingId,
        nextStatus = BookingStatus.IN_PROGRESS,
        technicianName = "Arif",
        technicianPhone = "01748352956",
        actingTechnicianKey = "01748352956",
        isPrimaryProvider = false,
      )
      arifRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = bookingId,
        nextStatus = BookingStatus.COMPLETED,
        technicianName = "Arif",
        technicianPhone = "01748352956",
        actingTechnicianKey = "01748352956",
        isPrimaryProvider = false,
      )
    }
    assertTrue(arifComplete.isSuccess)
    waitForVm {
      val arifOrders = (arifVm.ordersState.value as? UiState.Success)?.data.orEmpty()
      val rafiqOrders = (rafiqVm.ordersState.value as? UiState.Success)?.data.orEmpty()
      arifOrders.any { it.bookingId == bookingId && it.status == BookingStatus.COMPLETED.name } &&
        rafiqOrders.none { it.bookingId == bookingId }
    }

    arifAlertManager.release()
    rafiqAlertManager.release()
  }
}
