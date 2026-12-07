package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.TimeSlot
import com.example.data.repository.AppPreferencesRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.NewBookingRequest
import com.example.data.repository.UserProfileRepository
import com.example.location.BangladeshGpsResult
import com.example.location.BangladeshLocationHelper
import com.example.ui.components.StreetMapProjection
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.BookingFlowScreen
import com.example.ui.screens.BookingTrackingScreen
import com.example.ui.screens.TechnicianDashboardScreen
import com.example.ui.screens.TechnicianOrderDetailScreen
import com.example.ui.theme.ParvezFridgeTheme
import com.example.ui.viewmodel.BookingFlowViewModel
import com.example.ui.viewmodel.BookingsViewModel
import com.example.ui.viewmodel.TechnicianViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BangladeshLocationTrackerTest {

  @get:Rule
  val composeRule = createComposeRule()

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    }
    runBlocking { AppPreferencesRepository(context).clearAllForTesting() }
  }

  @Test
  fun `BangladeshLocationHelper classifies California GPS outside Bangladesh and Dhaka GPS inside Bangladesh`() {
    val outside = BangladeshLocationHelper.classifyCoordinate(39.18, -123.18)
    assertTrue(outside is BangladeshGpsResult.OutsideBangladesh)

    val inside = BangladeshLocationHelper.classifyCoordinate(23.8041, 90.3667)
    assertTrue(inside is BangladeshGpsResult.InsideBangladesh)
    assertEquals(23.8041, (inside as BangladeshGpsResult.InsideBangladesh).lat, 0.0001)
    assertEquals(90.3667, inside.lng, 0.0001)
  }

  @Test
  fun `customer BookingFlowViewModel rejects foreign GPS and preserves Bangladesh pin while accepting BD live GPS`() {
    val prefs = AppPreferencesRepository(context)
    val userId = "otp_01712340000"
    val repo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { userId },
      preferencesRepository = prefs,
      localUserId = userId,
    )
    val vm = BookingFlowViewModel(repo, prefs)

    val baddaZone = ParvezServiceCatalog.dhakaZones.first { it.id == "badda_rampura" }
    vm.selectServiceZone(baddaZone, isBengali = true)

    // Foreign emulator GPS (Lake Mendocino, California) must be rejected
    val acceptedForeign = vm.updateMapLocation(
      lat = 39.18,
      lng = -123.18,
      isLiveGps = true,
      isBengali = true,
    )
    assertFalse(acceptedForeign)
    assertTrue(vm.state.value.outsideBangladeshGpsDetected)
    assertFalse(vm.state.value.hasLiveGpsFix)
    assertEquals(baddaZone.lat, vm.state.value.customerLat, 0.0001)
    assertEquals(baddaZone.lng, vm.state.value.customerLng, 0.0001)

    // Real Bangladesh GPS (Mirpur 10) must be accepted and auto-match Mirpur zone
    val acceptedBd = vm.updateMapLocation(
      lat = 23.8041,
      lng = 90.3667,
      geocodedAddress = "Mirpur 10, Dhaka",
      isLiveGps = true,
      isBengali = true,
    )
    assertTrue(acceptedBd)
    assertFalse(vm.state.value.outsideBangladeshGpsDetected)
    assertTrue(vm.state.value.hasLiveGpsFix)
    assertEquals(23.8041, vm.state.value.customerLat, 0.0001)
    assertEquals(90.3667, vm.state.value.customerLng, 0.0001)
    assertEquals("mirpur", vm.state.value.selectedZoneId)
    assertEquals("Mirpur 10, Dhaka", vm.state.value.liveLocationAddress)
  }

  @Test
  fun `TechnicianViewModel rejects foreign GPS and syncs live Bangladesh technician location and ETA`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01744556677"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val service = ParvezServiceCatalog.services.first { it.id == "not_cooling" }
    val bookingId = runBlocking {
      customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Badda / Rampura",
          customerName = "Rafiq",
          phoneNumber = "01744556677",
          addressLine = "House 12, Badda",
          landmarkNote = "",
          customerLat = 23.7805,
          customerLng = 90.4267,
          preferredDate = "2026-11-25",
          timeSlot = TimeSlot.MORNING,
          issueNotes = "",
        )
      ).getOrThrow()
    }

    val providerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "provider_parvez",
    )
    val techVm = TechnicianViewModel(providerRepo, prefs)

    val initialBooking = runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrThrow()!! }

    // Foreign GPS rejected without overwriting Badda hub coordinates
    techVm.updateLiveTechnicianLocation(initialBooking, 39.18, -123.18)
    assertTrue(techVm.outsideBangladeshGps.value)
    val afterForeign = runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrThrow()!! }
    assertEquals(ParvezServiceCatalog.HUB_LAT, afterForeign.technicianLat, 0.0001)
    assertEquals(ParvezServiceCatalog.HUB_LNG, afterForeign.technicianLng, 0.0001)

    fun waitForCondition(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
      val deadline = System.currentTimeMillis() + timeoutMs
      while (System.currentTimeMillis() < deadline) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        if (predicate()) return
        Thread.sleep(25)
      }
      org.robolectric.shadows.ShadowLooper.idleMainLooper()
      assertTrue("Timed out waiting for TechnicianViewModel update", predicate())
    }

    // Confirm order first so live tracker updates are active
    techVm.updateOrderStatus(initialBooking, BookingStatus.CONFIRMED, "Confirmed")
    waitForCondition {
      runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrNull()?.status } ==
        BookingStatus.CONFIRMED.name
    }
    val confirmedBooking = runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrThrow()!! }

    // Real Bangladesh technician GPS (Gulshan 2: 23.7925, 90.4078) updates coordinates & ETA
    techVm.updateLiveTechnicianLocation(
      booking = confirmedBooking,
      lat = 23.7925,
      lng = 90.4078,
      successMessage = "Updated",
    )
    waitForCondition {
      val updated = runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrNull() }
      updated != null && kotlin.math.abs(updated.technicianLat - 23.7925) < 0.0001
    }
    assertFalse(techVm.outsideBangladeshGps.value)
    val afterLiveBd = runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrThrow()!! }
    assertEquals(23.7925, afterLiveBd.technicianLat, 0.0001)
    assertEquals(90.4078, afterLiveBd.technicianLng, 0.0001)
    assertTrue(afterLiveBd.etaMinutes in 5L..40L)

    // Moving to IN_PROGRESS sets ETA to 0
    techVm.updateOrderStatus(afterLiveBd, BookingStatus.IN_PROGRESS, "Started")
    waitForCondition {
      runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrNull()?.status } ==
        BookingStatus.IN_PROGRESS.name
    }
    val inProgress = runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrThrow()!! }
    assertEquals(0L, inProgress.etaMinutes)
  }

  @Test
  fun `BookingFlowScreen Step 2 displays outside Bangladesh GPS warning and preserves Dhaka coords`() {
    val prefs = AppPreferencesRepository(context)
    val userId = "otp_01799001122"
    val repo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { userId },
      preferencesRepository = prefs,
      localUserId = userId,
    )
    val bookingVm = BookingFlowViewModel(repo, prefs)
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme(darkTheme = true) {
        BookingFlowScreen(
          viewModel = bookingVm,
          language = AppLanguage.BN,
          strings = strings,
          onBookingCreated = {},
          onNavigateBack = {},
        )
      }
    }
    composeRule.waitForIdle()

    // Go to Step 2 and dismiss auto-location dialog
    composeRule.onNodeWithTag("booking_next_step_button").performClick()
    composeRule.waitForIdle()
    composeRule.waitUntil(timeoutMillis = 2_000L) {
      runCatching {
        composeRule.onNodeWithTag("enable_location_dialog_later").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("enable_location_dialog_later").performClick()
    composeRule.waitForIdle()

    // Simulate receiving foreign emulator GPS (39.18, -123.18)
    bookingVm.updateMapLocation(39.18, -123.18, isLiveGps = true, isBengali = true)
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("step2_live_location_card").performScrollTo()
    composeRule.onNodeWithTag("step2_outside_bd_gps_notice", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("step2_live_location_card")
      .assertTextContains(strings.outsideBangladeshGpsNotice, substring = true)
    // Coordinates displayed stay in Dhaka (23.7925, 90.4078), never California
    composeRule.onNodeWithText("39.18", substring = true).assertDoesNotExist()

    // Interactive street map is displayed with zoom controls and allows panning to move pin inside Bangladesh
    composeRule.onNodeWithTag("address_picker_interactive_map").performScrollTo()
    composeRule.onNodeWithTag("address_picker_interactive_map").assertIsDisplayed()
    composeRule.onNodeWithTag("address_picker_interactive_map_zoom_in").performClick()
    composeRule.onNodeWithTag("address_picker_interactive_map_zoom_out").performClick()

    val beforeLat = bookingVm.state.value.customerLat
    val beforeLng = bookingVm.state.value.customerLng
    composeRule.onNodeWithTag("address_picker_interactive_map").performTouchInput {
      swipeLeft()
      swipeUp()
    }
    composeRule.waitForIdle()
    val afterLat = bookingVm.state.value.customerLat
    val afterLng = bookingVm.state.value.customerLng
    assertTrue("Dragging map should move pinned coordinates", afterLat != beforeLat || afterLng != beforeLng)
    assertTrue("Dragged pin must remain inside Bangladesh", ParvezServiceCatalog.isWithinBangladesh(afterLat, afterLng))
  }

  @Test
  fun `StreetMapProjection pans and converts screen taps inside Bangladesh accurately`() {
    val (panLat, panLng) = StreetMapProjection.panByScreenDelta(
      centerLat = 23.7925,
      centerLng = 90.4078,
      deltaX = -120f,
      deltaY = 120f,
      zoom = 15f,
      tileDisplayPx = 512f,
    )
    assertTrue("Panning left shifts center east", panLng > 90.4078)
    assertTrue("Panning down shifts center north", panLat > 23.7925)
    assertTrue(ParvezServiceCatalog.isWithinBangladesh(panLat, panLng))

    val (clampedLat, clampedLng) = StreetMapProjection.clampToBangladesh(39.18, -123.18)
    assertTrue(ParvezServiceCatalog.isWithinBangladesh(clampedLat, clampedLng))
  }

  @Test
  fun `BookingTrackingScreen clamps legacy California booking coords to Dhaka distance and Bangladesh route`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01788776655"
    val nowTs = Timestamp(1700000000L, 0)
    val legacyForeignBooking = RepairBooking(
      bookingId = "bk_legacy_ca_1",
      userId = customerId,
      serviceIds = listOf("not_cooling"),
      serviceTitlesEn = "Cooling Issue Diagnosis & Fix",
      serviceTitlesBn = "ফ্রিজ ঠাণ্ডা না হওয়া সমাধান",
      applianceType = ApplianceType.DOUBLE_DOOR.name,
      fridgeBrand = "Walton",
      serviceArea = "Badda / Rampura",
      estimatedMinBdt = 1000,
      estimatedMaxBdt = 1500,
      customerName = "Arif",
      phoneNumber = "01788776655",
      addressLine = "বাড্ডা লিংক রোড, ঢাকা",
      customerLat = 39.18,
      customerLng = -123.18,
      technicianLat = 39.18,
      technicianLng = -123.18,
      etaMinutes = 15L,
      preferredDate = "2026-11-25",
      timeSlot = TimeSlot.MORNING.name,
      status = BookingStatus.CONFIRMED.name,
      createdAt = nowTs,
      updatedAt = nowTs,
    )
    runBlocking { prefs.addLocalBooking(legacyForeignBooking) }

    val bookingRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val profileRepo = UserProfileRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val bookingsVm = BookingsViewModel(bookingRepo, profileRepo, currentUserId = customerId)
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme(darkTheme = true) {
        BookingTrackingScreen(
          bookingId = "bk_legacy_ca_1",
          viewModel = bookingsVm,
          language = AppLanguage.BN,
          strings = strings,
          onNavigateBack = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tracking_live_location_directions_card").assertExists()
        true
      }.getOrDefault(false)
    }

    // Must never render 12192.0 km or California coordinates
    composeRule.onNodeWithText("12192", substring = true).assertDoesNotExist()
    composeRule.onNodeWithText("39.18", substring = true).assertDoesNotExist()
    composeRule.onAllNodesWithText("0.5 কি.মি.", substring = true).onFirst().assertIsDisplayed()
    composeRule.onNodeWithTag("tracking_travel_progress_card").performScrollTo()
    composeRule.onNodeWithTag("tracking_travel_progress_card").assertIsDisplayed()

    // Clicking live location route card opens Google Maps strictly inside Bangladesh
    composeRule.onNodeWithTag("tracking_live_location_directions_card").performScrollTo()
    composeRule.onNodeWithTag("tracking_live_location_directions_card").performClick()
    composeRule.waitForIdle()

    val launched = Shadows.shadowOf(context as Application).nextStartedActivity
    assertNotNull(launched)
    assertEquals(Intent.ACTION_VIEW, launched.action)
    val url = launched.data?.toString().orEmpty()
    assertTrue("Expected Badda hub origin in Bangladesh, got $url", url.contains("23.779500,90.422000"))
    assertTrue("Expected Badda customer dest in Bangladesh, got $url", url.contains("23.780500,90.426700"))
    assertFalse("Must never contain California coords: $url", url.contains("39.18"))
  }

  @Test
  fun `TechnicianOrderDetailScreen renders live tracker controls, outside BD warning, and Dhaka route intent`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01766554433"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val service = ParvezServiceCatalog.services.first { it.id == "gas_refill" }
    val bookingId = runBlocking {
      val id = customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Samsung",
          serviceArea = "Gulshan / Banani",
          customerName = "Karim",
          phoneNumber = "01766554433",
          addressLine = "Gulshan 2, Dhaka",
          landmarkNote = "",
          customerLat = 23.7925,
          customerLng = 90.4078,
          preferredDate = "2026-11-25",
          timeSlot = TimeSlot.AFTERNOON,
          issueNotes = "",
        )
      ).getOrThrow()
      customerRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = id,
        nextStatus = BookingStatus.CONFIRMED,
        technicianName = ParvezServiceCatalog.TECHNICIAN_NAME_EN,
        technicianPhone = ParvezServiceCatalog.TECHNICIAN_PHONE,
      )
      id
    }

    val providerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "provider_parvez",
    )
    val techVm = TechnicianViewModel(providerRepo, prefs)
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme(darkTheme = true) {
        TechnicianOrderDetailScreen(
          ownerUserId = customerId,
          bookingId = bookingId,
          viewModel = techVm,
          language = AppLanguage.BN,
          strings = strings,
          onNavigateBack = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_live_tracker_card").assertExists()
        true
      }.getOrDefault(false)
    }

    composeRule.onNodeWithTag("tech_detail_live_tracker_card").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_live_tracker_card").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_detail_update_live_gps_btn").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_update_live_gps_btn").assertIsDisplayed()

    // Trigger outside-Bangladesh GPS warning on technician screen
    techVm.reportOutsideBangladeshGps()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("tech_detail_outside_bd_gps_notice").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_outside_bd_gps_notice").assertIsDisplayed()

    // Tap primary Open in Google Maps button and confirm route URI uses Dhaka origin & customer dest (never foreign GPS)
    composeRule.onNodeWithTag("tech_detail_interactive_map").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_interactive_map").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_detail_open_maps_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_open_maps_button").performClick()
    composeRule.waitForIdle()

    val openMapsIntent = Shadows.shadowOf(context as Application).nextStartedActivity
    assertNotNull(openMapsIntent)
    val openMapsUrl = openMapsIntent.data?.toString().orEmpty()
    assertTrue("Expected Badda hub origin in openMapsUrl, got $openMapsUrl", openMapsUrl.contains("origin=23.779500,90.422000"))
    assertTrue("Expected Gulshan customer dest in openMapsUrl, got $openMapsUrl", openMapsUrl.contains("destination=23.792500,90.407800"))
    assertFalse("Must never use origin-less google.navigation URI: $openMapsUrl", openMapsUrl.startsWith("google.navigation:"))

    // Tap Bangladesh route button and confirm Google Maps route URI stays inside Dhaka
    composeRule.onNodeWithTag("tech_detail_view_bd_route_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_view_bd_route_button").performClick()
    composeRule.waitForIdle()

    val routeIntent = Shadows.shadowOf(context as Application).nextStartedActivity
    assertNotNull(routeIntent)
    val url = routeIntent.data?.toString().orEmpty()
    assertTrue("Expected Badda hub origin, got $url", url.contains("23.779500,90.422000"))
    assertTrue("Expected Gulshan customer dest, got $url", url.contains("23.792500,90.407800"))
  }

  @Test
  fun `ParvezServiceCatalog resolves out-of-Dhaka Bangladesh districts accurately`() {
    val cumilla = ParvezServiceCatalog.findBangladeshLocationByHint("কুমিল্লা")
    assertNotNull(cumilla)
    assertEquals(23.4607, cumilla!!.first, 0.01)
    assertEquals(91.1809, cumilla.second, 0.01)
    assertTrue(ParvezServiceCatalog.isWithinBangladesh(cumilla.first, cumilla.second))

    val cumillaSadar = ParvezServiceCatalog.findBangladeshLocationByHint("কুমিল্লা সদর")
    assertNotNull(cumillaSadar)
    assertEquals(cumilla.first, cumillaSadar!!.first, 0.001)

    val sylhet = ParvezServiceCatalog.findBangladeshLocationByHint("সিলেট")
    assertNotNull(sylhet)
    assertEquals(24.8949, sylhet!!.first, 0.01)
    assertEquals(91.8687, sylhet.second, 0.01)
    assertTrue(ParvezServiceCatalog.isWithinBangladesh(sylhet.first, sylhet.second))

    val ctg = ParvezServiceCatalog.findBangladeshLocationByHint("Chattogram")
    assertNotNull(ctg)
    assertEquals(22.3569, ctg!!.first, 0.01)
    assertEquals(91.7832, ctg.second, 0.01)
    assertTrue(ParvezServiceCatalog.isWithinBangladesh(ctg.first, ctg.second))

    val coxs = ParvezServiceCatalog.findBangladeshLocationByHint("Cox's Bazar")
    assertNotNull(coxs)
    assertEquals(21.4272, coxs!!.first, 0.01)
    assertEquals(92.0058, coxs.second, 0.01)
    assertTrue(ParvezServiceCatalog.isWithinBangladesh(coxs.first, coxs.second))
  }

  @Test
  fun `BookingFlowViewModel addAndSelectCustomArea moves pin from Dhaka to selected out-of-Dhaka district`() {
    val prefs = AppPreferencesRepository(context)
    val userId = "otp_01711223344"
    val repo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { userId },
      preferencesRepository = prefs,
      localUserId = userId,
    )
    val vm = BookingFlowViewModel(repo, prefs)

    // Starts in Gulshan / Banani, Dhaka
    assertEquals(23.7925, vm.state.value.customerLat, 0.001)
    assertEquals(90.4078, vm.state.value.customerLng, 0.001)

    vm.addAndSelectCustomArea("সিলেট", isBengali = true)

    assertEquals("custom_সিলেট", vm.state.value.selectedZoneId)
    assertEquals("সিলেট", vm.state.value.liveLocationAddress)
    assertEquals(24.8949, vm.state.value.customerLat, 0.001)
    assertEquals(91.8687, vm.state.value.customerLng, 0.001)
    assertTrue(vm.state.value.hasPickedMapPin)
    assertFalse(vm.state.value.outsideBangladeshGpsDetected)
  }

  @Test
  fun `BookingFlowScreen Step 2 custom district input moves map pin to Cumilla and displays Cumilla`() {
    val prefs = AppPreferencesRepository(context)
    val userId = "otp_01722334455"
    val repo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { userId },
      preferencesRepository = prefs,
      localUserId = userId,
    )
    val bookingVm = BookingFlowViewModel(repo, prefs)
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme(darkTheme = true) {
        BookingFlowScreen(
          viewModel = bookingVm,
          language = AppLanguage.BN,
          strings = strings,
          onBookingCreated = {},
          onNavigateBack = {},
        )
      }
    }
    composeRule.waitForIdle()

    // Go to Step 2 and dismiss auto-location dialog
    composeRule.onNodeWithTag("booking_next_step_button").performClick()
    composeRule.waitForIdle()
    composeRule.waitUntil(timeoutMillis = 2_000L) {
      runCatching {
        composeRule.onNodeWithTag("enable_location_dialog_later").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("enable_location_dialog_later").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("step2_live_location_card").performScrollTo()
    composeRule.onNodeWithTag("add_area_chip").performScrollTo()
    composeRule.onNodeWithTag("add_area_chip").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("custom_area_name_input").performScrollTo()
    composeRule.onNodeWithTag("custom_area_name_input").performTextInput("কুমিল্লা")
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("add_custom_area_button").performScrollTo()
    composeRule.onNodeWithTag("add_custom_area_button").performClick()
    composeRule.waitForIdle()

    assertEquals("custom_কুমিল্লা", bookingVm.state.value.selectedZoneId)
    assertEquals(23.4607, bookingVm.state.value.customerLat, 0.001)
    assertEquals(91.1809, bookingVm.state.value.customerLng, 0.001)

    composeRule.onNodeWithTag("step2_header_area_chip").performScrollTo()
    composeRule.onNodeWithTag("step2_header_area_chip").assertTextContains("কুমিল্লা", substring = true)
    composeRule.onNodeWithTag("step2_live_location_card").performScrollTo()
    composeRule.onNodeWithTag("step2_live_location_card").assertTextContains("কুমিল্লা", substring = true)
    composeRule.onNodeWithTag("step2_live_location_card").assertTextContains("23.4607", substring = true)
  }

  @Test
  fun `RepairBooking computeTravelProgress tracks traveled distance percentage and arrival toward customer`() {
    val hubLat = ParvezServiceCatalog.HUB_LAT // 23.7795
    val hubLng = ParvezServiceCatalog.HUB_LNG // 90.4220
    val gulshanLat = 23.7925
    val gulshanLng = 90.4078
    val confirmedAtHub = RepairBooking(
      bookingId = "bk_prog_1",
      userId = "otp_01799887766",
      serviceArea = "Gulshan / Banani",
      customerLat = gulshanLat,
      customerLng = gulshanLng,
      technicianLat = hubLat,
      technicianLng = hubLng,
      status = BookingStatus.CONFIRMED.name,
    )

    val startProgress = confirmedAtHub.computeTravelProgress()
    assertTrue(startProgress.isTrackingLive)
    assertFalse(startProgress.hasArrived)
    assertEquals(2.0, startProgress.totalRouteKm, 0.2)
    assertEquals(0.0, startProgress.traveledKm, 0.05)
    assertEquals(2.0, startProgress.remainingKm, 0.2)
    assertEquals(0, startProgress.progressPercent)

    // Move technician halfway along Dhaka route (23.7860, 90.4149)
    val halfway = confirmedAtHub.copy(
      status = BookingStatus.ON_THE_WAY.name,
      technicianLat = 23.7860,
      technicianLng = 90.4149,
    )
    val midProgress = halfway.computeTravelProgress()
    assertTrue(midProgress.isTrackingLive)
    assertFalse(midProgress.hasArrived)
    assertEquals(1.0, midProgress.traveledKm, 0.2)
    assertEquals(1.0, midProgress.remainingKm, 0.2)
    assertTrue("Expected ~50% progress, got ${midProgress.progressPercent}", midProgress.progressPercent in 40..60)

    // Technician arrives near customer (< 0.15 km)
    val arrivedNearCustomer = halfway.copy(
      technicianLat = 23.7924,
      technicianLng = 90.4079,
    )
    val arrivedProgress = arrivedNearCustomer.computeTravelProgress()
    assertTrue(arrivedProgress.hasArrived)
    assertEquals(0.0, arrivedProgress.remainingKm, 0.01)
    assertEquals(100, arrivedProgress.progressPercent)
  }

  @Test
  fun `Confirmed booking shows live travel progress on Provider and Customer screens and updates as technician moves`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01755443322"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val service = ParvezServiceCatalog.services.first { it.id == "not_cooling" }
    val bookingId = runBlocking {
      val id = customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Gulshan / Banani",
          customerName = "Rafi",
          phoneNumber = "01755443322",
          addressLine = "Gulshan 2 Circle, Dhaka",
          landmarkNote = "",
          customerLat = 23.7925,
          customerLng = 90.4078,
          preferredDate = "2026-11-27",
          timeSlot = TimeSlot.AFTERNOON,
          issueNotes = "",
        )
      ).getOrThrow()
      customerRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = id,
        nextStatus = BookingStatus.CONFIRMED,
        technicianName = ParvezServiceCatalog.TECHNICIAN_NAME_EN,
        technicianPhone = ParvezServiceCatalog.TECHNICIAN_PHONE,
        technicianLat = ParvezServiceCatalog.HUB_LAT,
        technicianLng = ParvezServiceCatalog.HUB_LNG,
        etaMinutes = 12L,
      )
      id
    }

    val providerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "provider_parvez",
    )
    val techVm = TechnicianViewModel(providerRepo, prefs)
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme(darkTheme = true) {
        TechnicianOrderDetailScreen(
          ownerUserId = customerId,
          bookingId = bookingId,
          viewModel = techVm,
          language = AppLanguage.BN,
          strings = strings,
          onNavigateBack = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_travel_progress_bar").assertExists()
        true
      }.getOrDefault(false)
    }

    composeRule.onNodeWithTag("tech_detail_travel_progress_bar").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_travel_progress_bar").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_detail_travel_progress_stats").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_travel_progress_stats").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_detail_travel_progress_stats").assertTextContains("0.0", substring = true)

    // Move technician halfway to customer (23.7860, 90.4149) and verify travel distance updates
    val currentOrder = runBlocking {
      kotlinx.coroutines.withTimeout(2_000L) {
        providerRepo.observeBookingForProvider(customerId, bookingId).first { it != null }
      }
    }
    assertNotNull(currentOrder)

    techVm.updateLiveTechnicianLocation(
      booking = currentOrder!!,
      lat = 23.7860,
      lng = 90.4149,
    )
    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_travel_progress_stats")
          .assertTextContains("1.0", substring = true)
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("tech_detail_travel_progress_percent")
      .performScrollTo()
    composeRule.onNodeWithTag("tech_detail_travel_progress_percent")
      .assertTextContains("50%", substring = true)

    // Verify customer BookingsViewModel sees updated halfway progress too
    val profileRepo = UserProfileRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val bookingsVm = BookingsViewModel(customerRepo, profileRepo, currentUserId = customerId)
    val updatedState = runBlocking {
      kotlinx.coroutines.withTimeout(2_000L) {
        bookingsVm.observeSingleBooking(bookingId).first {
          it is UiState.Success && it.data != null
        }
      }
    }
    val updatedForCustomer = (updatedState as? UiState.Success)?.data
    assertNotNull(updatedForCustomer)
    val customerProgress = updatedForCustomer!!.computeTravelProgress()
    assertTrue("Customer must see ~50% progress, got ${customerProgress.progressPercent}", customerProgress.progressPercent in 40..60)
    assertEquals(1.0, customerProgress.traveledKm, 0.2)
  }

  @Test
  fun `TechnicianDashboardScreen renders live tracking summary card only after booking confirmation`() {
    val strings = stringsFor(AppLanguage.BN)
    val nowTs = Timestamp(1700000000L, 0)
    val pending = RepairBooking(
      bookingId = "dash_pending",
      userId = "otp_u1",
      customerName = "Hasan",
      serviceArea = "Gulshan / Banani",
      customerLat = 23.7925,
      customerLng = 90.4078,
      technicianLat = ParvezServiceCatalog.HUB_LAT,
      technicianLng = ParvezServiceCatalog.HUB_LNG,
      status = BookingStatus.PENDING.name,
      createdAt = nowTs,
      updatedAt = nowTs,
    )
    val confirmed = pending.copy(
      bookingId = "dash_confirmed",
      status = BookingStatus.CONFIRMED.name,
      technicianLat = 23.7860,
      technicianLng = 90.4149,
      etaMinutes = 6L,
    )

    composeRule.setContent {
      ParvezFridgeTheme(darkTheme = true) {
        TechnicianDashboardScreen(
          ordersState = UiState.Success(listOf(pending, confirmed)),
          isActionBusy = false,
          actionMessage = null,
          language = AppLanguage.BN,
          strings = strings,
          onToggleLanguage = {},
          onSelectOrder = {},
          onUpdateStatus = { _, _ -> },
        )
      }
    }
    composeRule.waitForIdle()

    // Pending order does not show live tracking card yet
    composeRule.onNodeWithTag("tech_order_live_tracking_dash_pending").assertDoesNotExist()

    // Switch to Active tab -> Confirmed order shows live travel tracking summary card with 50%
    composeRule.onNodeWithTag("tech_tab_active").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("tech_order_live_tracking_dash_confirmed").performScrollTo()
    composeRule.onNodeWithTag("tech_order_live_tracking_dash_confirmed").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_order_live_tracking_dash_confirmed")
      .assertTextContains("50%", substring = true)
  }

  @Test
  fun `Pending booking hides live technician map pin ETA and travel tracker until confirmed`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01799112233"
    val nowTs = Timestamp(1700000000L, 0)
    val pendingBooking = RepairBooking(
      bookingId = "bk_pending_hide_1",
      userId = customerId,
      serviceIds = listOf("not_cooling"),
      serviceTitlesEn = "Cooling Issue Diagnosis & Fix",
      serviceTitlesBn = "ফ্রিজ ঠাণ্ডা না হওয়া সমাধান",
      applianceType = ApplianceType.DOUBLE_DOOR.name,
      fridgeBrand = "Walton",
      serviceArea = "Badda / Rampura",
      estimatedMinBdt = 1000,
      estimatedMaxBdt = 1500,
      customerName = "Mehedi",
      phoneNumber = "01799112233",
      addressLine = "বাড্ডা, ঢাকা",
      customerLat = 23.7805,
      customerLng = 90.4267,
      technicianLat = ParvezServiceCatalog.HUB_LAT,
      technicianLng = ParvezServiceCatalog.HUB_LNG,
      etaMinutes = 10L,
      preferredDate = "2026-11-27",
      timeSlot = TimeSlot.MORNING.name,
      status = BookingStatus.PENDING.name,
      createdAt = nowTs,
      updatedAt = nowTs,
    )
    runBlocking { prefs.addLocalBooking(pendingBooking) }

    val bookingRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val profileRepo = UserProfileRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val bookingsVm = BookingsViewModel(bookingRepo, profileRepo, currentUserId = customerId)
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme(darkTheme = true) {
        BookingTrackingScreen(
          bookingId = "bk_pending_hide_1",
          viewModel = bookingsVm,
          language = AppLanguage.BN,
          strings = strings,
          onNavigateBack = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tracking_pending_notice_card").assertExists()
        true
      }.getOrDefault(false)
    }

    composeRule.onNodeWithTag("tracking_pending_map_badge").assertIsDisplayed()
    composeRule.onNodeWithTag("tracking_pending_notice_card").assertIsDisplayed()
    composeRule.onNodeWithText(strings.pendingTrackingMapNotice, substring = true).assertIsDisplayed()

    // Live technician pin label, ETA overlay, travel progress, and directions card MUST NOT exist while PENDING
    composeRule.onNodeWithTag("tracking_travel_progress_card").assertDoesNotExist()
    composeRule.onNodeWithTag("tracking_live_location_directions_card").assertDoesNotExist()
    composeRule.onNodeWithText("সার্ভিস টেকনিশিয়ান (", substring = true).assertDoesNotExist()
    composeRule.onNodeWithText(strings.etaPrefix, substring = true).assertDoesNotExist()
  }

  @Test
  fun `Technician logo marker drawable decodes with transparent background and no bottom text`() {
    val bmp = android.graphics.BitmapFactory.decodeResource(
      context.resources,
      com.example.R.drawable.ic_technician_logo_marker,
    )
    assertNotNull(bmp)
    assertTrue("Expected non-zero logo dimensions", bmp.width >= 128 && bmp.height >= 128)
    val topLeftAlpha = (bmp.getPixel(0, 0) ushr 24) and 0xFF
    val bottomCenterAlpha = (bmp.getPixel(bmp.width / 2, bmp.height - 1) ushr 24) and 0xFF
    assertEquals("Outer top-left should be transparent", 0, topLeftAlpha)
    assertEquals("Bottom border where text used to be should be transparent", 0, bottomCenterAlpha)
  }
}
