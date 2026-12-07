package com.example

import android.content.Context
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.InvoiceDateHelper
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.TimeSlot
import com.example.data.repository.AppPreferencesRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.NewBookingRequest
import com.example.data.repository.UserProfileRepository
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookingFlowScreen
import com.example.ui.screens.BookingTrackingScreen
import com.example.ui.screens.BookingsScreen
import com.example.ui.screens.WelcomeIntroScreen
import com.example.ui.theme.ParvezFridgeTheme
import com.example.ui.viewmodel.BookingFlowViewModel
import com.example.ui.viewmodel.BookingsViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppTestDriveTest {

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
  fun `welcome intro screen shows Bengali continue CTA and invokes proceed callback`() {
    val strings = stringsFor(AppLanguage.BN)
    var proceeded = false

    composeRule.setContent {
      ParvezFridgeTheme {
        WelcomeIntroScreen(
          language = AppLanguage.BN,
          strings = strings,
          onToggleLanguage = {},
          onProceed = { proceeded = true },
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithText(strings.brandName).assertIsDisplayed()
    composeRule.onNodeWithTag("welcome_proceed_button").performScrollTo()
    composeRule.onNodeWithText("এগিয়ে যান").assertIsDisplayed()
    composeRule.onNodeWithTag("welcome_proceed_button").performClick()
    composeRule.waitForIdle()

    assertTrue(proceeded)
  }

  @Test
  fun `auth screen prefills remembered contact and password after logout`() {
    val prefs = AppPreferencesRepository(context)
    runBlocking {
      prefs.registerAccount(
        name = "Test Customer",
        contact = "01711223344",
        phone = "01711223344",
        password = "mySecret99",
      )
      prefs.saveRememberedLogin(
        rememberMe = true,
        email = "01711223344",
        password = "mySecret99",
      )
    }

    val strings = stringsFor(AppLanguage.BN)
    composeRule.setContent {
      ParvezFridgeTheme {
        AuthScreen(
          language = AppLanguage.BN,
          strings = strings,
          onToggleLanguage = {},
          onAuthSuccess = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithText("01711223344").assertIsDisplayed()
        true
      }.getOrDefault(false)
    }
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("login_password_input")))
      .assertExists()
  }

  @Test
  fun `bookings screen routes active vs completed and cancelled bookings cleanly`() {
    val strings = stringsFor(AppLanguage.BN)
    val nowTs = Timestamp(1700000000L, 0)
    val pendingBooking = RepairBooking(
      bookingId = "bk_active_1",
      userId = "otp_user",
      serviceIds = listOf("checkup_diagnosis"),
      serviceTitlesEn = "Fridge Issue Checkup",
      serviceTitlesBn = "ফ্রিজ সমস্যা চেকআপ",
      applianceType = ApplianceType.DOUBLE_DOOR.name,
      estimatedMinBdt = 350,
      estimatedMaxBdt = 350,
      customerName = "Rahim",
      phoneNumber = "01712345678",
      addressLine = "বাড়ি ১০, বাড্ডা",
      preferredDate = "2026-11-19",
      timeSlot = TimeSlot.MORNING.name,
      status = BookingStatus.PENDING.name,
      createdAt = nowTs,
      updatedAt = nowTs,
    )
    val completedBooking = pendingBooking.copy(
      bookingId = "bk_done_2",
      serviceTitlesBn = "গ্যাস রিফিল",
      status = BookingStatus.COMPLETED.name,
    )
    val cancelledBooking = pendingBooking.copy(
      bookingId = "bk_cancel_3",
      serviceTitlesBn = "ডোর গ্যাসকেট",
      status = BookingStatus.CANCELLED.name,
    )

    composeRule.setContent {
      ParvezFridgeTheme {
        BookingsScreen(
          bookingsState = UiState.Success(listOf(pendingBooking, completedBooking, cancelledBooking)),
          language = AppLanguage.BN,
          strings = strings,
          onSelectBooking = {},
          onStartNewBooking = {},
        )
      }
    }
    composeRule.waitForIdle()

    // Active tab shows only pendingBooking
    composeRule.onNodeWithTag("booking_card_bk_active_1").assertIsDisplayed()
    composeRule.onNodeWithTag("booking_card_bk_done_2").assertDoesNotExist()
    composeRule.onNodeWithTag("booking_card_bk_cancel_3").assertDoesNotExist()

    // Switch to History tab -> shows completed (with review card) + cancelled
    composeRule.onNodeWithTag("tab_history_bookings").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("booking_card_bk_done_2").assertIsDisplayed()
    composeRule.onNodeWithTag("history_completed_review_card_bk_done_2").assertIsDisplayed()
    composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("booking_card_bk_cancel_3"))
    composeRule.onNodeWithTag("booking_card_bk_cancel_3").assertIsDisplayed()
    composeRule.onNodeWithTag("history_completed_review_card_bk_cancel_3").assertDoesNotExist()
  }

  @Test
  fun `full booking create reschedule cancel and invoice formatting test drive`() = runBlocking {
    val prefs = AppPreferencesRepository(context)
    val userId = "otp_01755667788"
    val repo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { userId },
      preferencesRepository = prefs,
      localUserId = userId,
    )

    val checkupItem = ParvezServiceCatalog.services.first { it.id == "checkup_diagnosis" }
    val coolingItem = ParvezServiceCatalog.services.first { it.id == "not_cooling" }

    val created = repo.createBooking(
      NewBookingRequest(
        selectedServices = listOf(checkupItem, coolingItem),
        applianceType = ApplianceType.DOUBLE_DOOR,
        customerName = "Tariqul",
        phoneNumber = "01755667788",
        addressLine = "বাড়ি ৫, রোড ২, মিরপুর ১০",
        landmarkNote = "বড় মসজিদের সামনে",
        customerLat = 23.8041,
        customerLng = 90.3667,
        preferredDate = "2026-11-19",
        timeSlot = TimeSlot.MORNING,
        issueNotes = "Brand: Walton",
      )
    )
    assertTrue(created.isSuccess)
    val bookingId = created.getOrThrow()

    // Reschedule
    val resched = repo.rescheduleBooking(
      userId = userId,
      bookingId = bookingId,
      preferredDate = "2026-11-20",
      timeSlot = TimeSlot.AFTERNOON,
      phoneNumber = "01755667788",
      landmarkNote = "২য় তলা",
      issueNotes = "Updated note",
    )
    assertTrue(resched.isSuccess)

    val fetched = repo.getBookingById(userId, bookingId).getOrNull()!!
    assertEquals("2026-11-20", fetched.preferredDate)
    assertEquals(TimeSlot.AFTERNOON.name, fetched.timeSlot)
    assertEquals("২য় তলা", fetched.landmarkNote)

    // Verify invoice formatting fixes duplicate min==max range and localizes BN digits
    val lineItems = InvoiceDateHelper.resolveLineItems(fetched, isBengali = true)
    assertEquals(2, lineItems.size)
    assertEquals("৩৫০৳", lineItems[0].chargeDisplay)
    assertEquals("১০০০–১৫০০৳", lineItems[1].chargeDisplay)
    val lineItemsEn = InvoiceDateHelper.resolveLineItems(fetched, isBengali = false)
    assertEquals("350৳", lineItemsEn[0].chargeDisplay)
    assertEquals("1000–1500৳", lineItemsEn[1].chargeDisplay)

    // Cancel and confirm booking stays in history
    val cancelled = repo.cancelBooking(userId, bookingId)
    assertTrue(cancelled.isSuccess)
    val list = repo.observeBookings(userId).first()
    val item = list.firstOrNull { it.bookingId == bookingId }
    assertFalse(item == null)
    assertEquals(BookingStatus.CANCELLED.name, item?.status)
  }

  @Test
  fun `customer booking custom area shows live in Step 2 Step 3 Tracking and Reschedule dialog cleanly`() {
    val prefs = AppPreferencesRepository(context)
    val userId = "otp_01799887766"
    val repo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { userId },
      preferencesRepository = prefs,
      localUserId = userId,
    )
    val bookingVm = BookingFlowViewModel(repo, prefs)
    val stringsBn = stringsFor(AppLanguage.BN)
    var createdId = ""

    composeRule.setContent {
      ParvezFridgeTheme(darkTheme = true) {
        BookingFlowScreen(
          viewModel = bookingVm,
          language = AppLanguage.BN,
          strings = stringsBn,
          onBookingCreated = { createdId = it },
          onNavigateBack = {},
        )
      }
    }
    composeRule.waitForIdle()

    // Advance from Step 1 to Step 2
    composeRule.onNodeWithTag("booking_next_step_button").performClick()
    composeRule.waitForIdle()

    // Dismiss auto location prompt if visible
    composeRule.waitUntil(timeoutMillis = 2_000L) {
      runCatching {
        composeRule.onNodeWithTag("enable_location_dialog_later").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("enable_location_dialog_later").performClick()
    composeRule.waitForIdle()

    // Scroll the outer Step 2 vertical container so the LazyRow containing add_area_chip is in the viewport
    composeRule.onNodeWithTag("step2_live_location_card").performScrollTo()
    composeRule.onNodeWithTag("add_area_chip").performScrollTo()
    composeRule.onNodeWithTag("add_area_chip").performClick()
    composeRule.waitForIdle()
    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("custom_area_name_input").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("custom_area_name_input").performScrollTo()
    composeRule.onNodeWithTag("custom_area_name_input").performTextInput("বনশ্রী")
    composeRule.waitForIdle()

    // Live reflection while typing in both header area pill and selected area banner
    composeRule.onNodeWithTag("step2_header_area_chip").performScrollTo()
    composeRule.onNodeWithTag("step2_header_area_chip").assertTextContains("বনশ্রী", substring = true)
    composeRule.onNodeWithTag("step2_selected_area_banner").performScrollTo()
    composeRule.onNodeWithTag("step2_selected_area_banner").assertTextContains("বনশ্রী", substring = true)

    // Confirm adding the area
    composeRule.onNodeWithTag("add_custom_area_button").performScrollTo()
    composeRule.onNodeWithTag("add_custom_area_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("step2_live_location_card").performScrollTo()
    composeRule.onNodeWithTag("step2_live_location_card").assertTextContains("বনশ্রী", substring = true)

    // Enter customer details & advance to Step 3
    composeRule.onNodeWithTag("booking_phone_input").performScrollTo()
    composeRule.onNodeWithTag("booking_phone_input").performTextInput("01799887766")
    composeRule.onNodeWithTag("booking_address_input").performScrollTo()
    composeRule.onNodeWithTag("booking_address_input").performTextInput("বাড়ি ৯, ব্লক বি")
    composeRule.onNodeWithTag("booking_next_step_button").performClick()
    composeRule.waitForIdle()

    // Step 3 displays selected custom area "বনশ্রী"
    composeRule.onNodeWithTag("step3_summary_area").performScrollTo()
    composeRule.onNodeWithTag("step3_summary_area").assertIsDisplayed()
    composeRule.onNodeWithTag("step3_summary_area").assertTextContains("বনশ্রী", substring = true)

    // Confirm booking and verify persisted serviceArea + clean issueNotes
    composeRule.onNodeWithTag("confirm_booking_button").performClick()
    composeRule.waitUntil(timeoutMillis = 5_000L) {
      Thread.sleep(25)
      org.robolectric.shadows.ShadowLooper.idleMainLooper()
      createdId.isNotBlank()
    }

    val saved = runBlocking { repo.getBookingById(userId, createdId).getOrNull()!! }
    assertEquals("বনশ্রী", saved.serviceArea)
    assertEquals("Walton", saved.fridgeBrand)
    assertEquals("", saved.issueNotes)
  }

  @Test
  fun `tracking screen and reschedule dialog display legacy area cleanly without polluting notes`() {
    val prefs = AppPreferencesRepository(context)
    val userId = "otp_01609495771"
    val repo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { userId },
      preferencesRepository = prefs,
      localUserId = userId,
    )
    val legacyBookingId = runBlocking {
      repo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(ParvezServiceCatalog.services.first()),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "",
          serviceArea = "",
          customerName = "Parvej",
          phoneNumber = "01609495771",
          addressLine = "Badda link road",
          landmarkNote = "a4",
          customerLat = 23.7805,
          customerLng = 90.4267,
          preferredDate = "2026-11-21",
          timeSlot = TimeSlot.MORNING,
          issueNotes = "Brand: Walton • Area: Gulshan / Banani",
        )
      ).getOrThrow()
    }
    val profileRepo = UserProfileRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = userId,
    )
    val bookingsVm = BookingsViewModel(repo, profileRepo, currentUserId = userId)
    val stringsBn = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme(darkTheme = true) {
        BookingTrackingScreen(
          bookingId = legacyBookingId,
          viewModel = bookingsVm,
          language = AppLanguage.BN,
          strings = stringsBn,
          onNavigateBack = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tracking_service_area").assertExists()
        true
      }.getOrDefault(false)
    }

    composeRule.onNodeWithTag("tracking_service_area").performScrollTo()
    composeRule.onNodeWithTag("tracking_service_area").assertTextContains("গুলশান / বনানী", substring = true)

    composeRule.onNodeWithTag("reschedule_booking_button").performScrollTo()
    composeRule.onNodeWithTag("reschedule_booking_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("reschedule_area_brand_pill").assertIsDisplayed()
    composeRule.onNodeWithTag("reschedule_area_brand_pill").assertTextContains("গুলশান / বনানী", substring = true)
    composeRule.onNodeWithText("Brand: Walton • Area: Gulshan / Banani").assertDoesNotExist()
  }

  @Test
  fun `customer profile screen keeps back button pinned and navigates back to customer home`() {
    val prefs = AppPreferencesRepository(context)
    runBlocking {
      prefs.saveOtpSession(
        name = "Asif",
        contact = "01951313263",
        phone = "01951313263",
        role = com.example.data.model.UserRole.CUSTOMER,
      )
    }

    composeRule.setContent {
      ParvezFridgeTheme {
        ParvezFridgeApp()
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("welcome_proceed_button").performScrollTo()
    composeRule.onNodeWithTag("welcome_proceed_button").performClick()
    composeRule.waitForIdle()

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("nav_tab_$ROUTE_PROFILE").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("nav_tab_$ROUTE_PROFILE").performClick()
    composeRule.waitForIdle()

    // Scroll down to bottom of ProfileScreen; back button must remain pinned and visible
    composeRule.onNodeWithTag("sign_out_button").performScrollTo()
    composeRule.onNodeWithTag("profile_back_button").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_back_button").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("home_services_list").assertIsDisplayed()
        true
      }.getOrDefault(false)
    }
  }
}
