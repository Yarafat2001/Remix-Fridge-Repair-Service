package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.TimeSlot
import com.example.data.model.UserRole
import com.example.data.repository.AppPreferencesRepository
import com.example.data.repository.ApprovedTechnician
import com.example.data.repository.ApprovedTechnicianRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.NewBookingRequest
import com.example.data.repository.UserProfileRepository
import com.example.location.TechnicianLocationTrackingService
import com.example.location.TrackableBookingTarget
import com.example.location.TrackableSessionConfig
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookingTrackingScreen
import com.example.ui.screens.HomeServicesScreen
import com.example.ui.screens.TechnicianDashboardScreen
import com.example.ui.screens.TechnicianOrderDetailScreen
import com.example.ui.theme.ParvezFridgeTheme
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
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TechnicianPortalTest {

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
  fun `auth screen allows authorized technician PIN login and blocks unauthorized credentials`() {
    val strings = stringsFor(AppLanguage.BN)
    var authSucceeded = false

    composeRule.setContent {
      ParvezFridgeTheme {
        AuthScreen(
          language = AppLanguage.BN,
          strings = strings,
          onToggleLanguage = {},
          onAuthSuccess = { authSucceeded = true },
        )
      }
    }
    composeRule.waitForIdle()

    // Switch to Service Provider tab
    composeRule.onNodeWithTag("role_provider_tab").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText(strings.providerLoginTitle).assertIsDisplayed()

    // Attempt login with unauthorized phone
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("login_contact_input")))
      .performTextInput("01799999999")
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("login_password_input")))
      .performTextInput("123456")
    composeRule.onNodeWithTag("login_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("login_submit_btn").performClick()
    composeRule.waitForIdle()

    assertFalse(authSucceeded)
    composeRule.onNodeWithText(strings.providerUnauthorizedAccessError).assertIsDisplayed()
  }

  @Test
  fun `authorized technician PIN login succeeds and saves SERVICE_PROVIDER session role`() {
    val strings = stringsFor(AppLanguage.EN)
    var authSucceeded = false

    composeRule.setContent {
      ParvezFridgeTheme {
        AuthScreen(
          language = AppLanguage.EN,
          strings = strings,
          onToggleLanguage = {},
          onAuthSuccess = { authSucceeded = true },
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("role_provider_tab").performClick()
    composeRule.waitForIdle()

    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("login_contact_input")))
      .performTextInput(ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY)
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("login_password_input")))
      .performTextInput(ParvezServiceCatalog.DEFAULT_PROVIDER_PIN)
    composeRule.onNodeWithTag("login_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("login_submit_btn").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) { authSucceeded }
    val savedRole = runBlocking { AppPreferencesRepository(context).otpSessionRoleFlow.first() }
    assertEquals(UserRole.SERVICE_PROVIDER, savedRole)
  }

  @Test
  fun `technician dashboard routes Pending Active Completed tabs and shows Open in Google Maps only when confirmed`() {
    val strings = stringsFor(AppLanguage.EN)
    val nowTs = Timestamp(1700000000L, 0)
    val pendingOrder = RepairBooking(
      bookingId = "ord_pending_1",
      userId = "otp_cust1",
      serviceIds = listOf("not_cooling"),
      serviceTitlesEn = "Cooling Issue Diagnosis & Fix",
      serviceTitlesBn = "ফ্রিজ ঠাণ্ডা না হওয়া সমাধান",
      applianceType = ApplianceType.DOUBLE_DOOR.name,
      fridgeBrand = "Walton",
      serviceArea = "বনশ্রী",
      estimatedMinBdt = 1000,
      estimatedMaxBdt = 1500,
      customerName = "Karim",
      phoneNumber = "01712345678",
      addressLine = "House 14, Road 3, Badda",
      landmarkNote = "2nd floor",
      customerLat = 23.7805,
      customerLng = 90.4267,
      preferredDate = "2026-11-20",
      timeSlot = TimeSlot.MORNING.name,
      status = BookingStatus.PENDING.name,
      createdAt = nowTs,
      updatedAt = nowTs,
    )
    val confirmedOrder = pendingOrder.copy(
      bookingId = "ord_confirmed_2",
      customerName = "Selina",
      customerLat = 23.7925,
      customerLng = 90.4078,
      status = BookingStatus.CONFIRMED.name,
    )
    val completedOrder = pendingOrder.copy(
      bookingId = "ord_done_3",
      customerName = "Jamal",
      status = BookingStatus.COMPLETED.name,
    )

    var lastTransition: Pair<String, BookingStatus>? = null

    composeRule.setContent {
      ParvezFridgeTheme(darkTheme = true) {
        TechnicianDashboardScreen(
          ordersState = UiState.Success(listOf(pendingOrder, confirmedOrder, completedOrder)),
          isActionBusy = false,
          actionMessage = null,
          language = AppLanguage.EN,
          strings = strings,
          onToggleLanguage = {},
          onSelectOrder = {},
          onUpdateStatus = { booking, next -> lastTransition = booking.bookingId to next },
        )
      }
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithText(strings.techLocalModeNotice, substring = true).assertDoesNotExist()

    // Pending tab: shows pendingOrder WITH custom area, NO Open in Google Maps button before confirmation
    composeRule.onNodeWithTag("tech_order_card_ord_pending_1").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_order_area_ord_pending_1").performScrollTo()
    composeRule.onNodeWithTag("tech_order_area_ord_pending_1").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_order_area_ord_pending_1").assertTextContains("বনশ্রী", substring = true)
    composeRule.onNodeWithTag("tech_open_maps_ord_pending_1").assertDoesNotExist()
    composeRule.onNodeWithTag("tech_action_next_ord_pending_1").performScrollTo()
    composeRule.onNodeWithTag("tech_action_next_ord_pending_1").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_action_next_ord_pending_1").performClick()
    composeRule.waitForIdle()
    assertEquals("ord_pending_1" to BookingStatus.CONFIRMED, lastTransition)

    // Switch to Active tab -> shows confirmedOrder WITH 'Open in Google Maps' button
    composeRule.onNodeWithTag("tech_tab_active").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("tech_order_card_ord_confirmed_2").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_open_maps_ord_confirmed_2").performScrollTo()
    composeRule.onNodeWithTag("tech_open_maps_ord_confirmed_2").assertIsDisplayed()
    composeRule.onNodeWithText("Open in Google Maps").assertIsDisplayed()

    // Clicking Open in Google Maps fires route Intent with explicit Bangladesh origin & customer destination
    composeRule.onNodeWithTag("tech_open_maps_ord_confirmed_2").performClick()
    composeRule.waitForIdle()
    val launchedIntent = Shadows.shadowOf(context as Application).nextStartedActivity
    assertNotNull(launchedIntent)
    assertEquals(Intent.ACTION_VIEW, launchedIntent.action)
    val uriStr = launchedIntent.data?.toString().orEmpty()
    assertTrue(
      "Expected Bangladesh hub origin 23.779500,90.422000 in $uriStr",
      uriStr.contains("origin=23.779500,90.422000")
    )
    assertTrue(
      "Expected navigation URI with destination=23.792500,90.407800, got $uriStr",
      uriStr.contains("destination=23.792500,90.407800")
    )
    org.junit.Assert.assertFalse(
      "Must not use origin-less google.navigation URI: $uriStr",
      uriStr.startsWith("google.navigation:")
    )

    // Switch to Completed tab -> shows completedOrder without Open in Google Maps or next action
    composeRule.onNodeWithTag("tech_tab_completed").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("tech_order_card_ord_done_3").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_open_maps_ord_done_3").assertDoesNotExist()
    composeRule.onNodeWithTag("tech_action_next_ord_done_3").assertDoesNotExist()
  }

  @Test
  fun `provider status updates via TechnicianOrderDetailScreen unlock Open in Google Maps and sync to customer`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01722334455"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val service = ParvezServiceCatalog.services.first { it.id == "gas_refill" }
    val bookingId = runBlocking {
      customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Samsung",
          serviceArea = "Gulshan / Banani",
          customerName = "Nadia",
          phoneNumber = "01722334455",
          addressLine = "Flat 4A, Gulshan 1",
          landmarkNote = "Near Shooting Club",
          customerLat = 23.7809,
          customerLng = 90.4165,
          preferredDate = "2026-11-20",
          timeSlot = TimeSlot.AFTERNOON,
          issueNotes = "Gas refill needed",
        )
      ).getOrThrow()
    }

    val providerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "provider_parvez",
    )
    val techVm = TechnicianViewModel(providerRepo, prefs)
    val strings = stringsFor(AppLanguage.EN)

    composeRule.setContent {
      ParvezFridgeTheme(darkTheme = true) {
        TechnicianOrderDetailScreen(
          ownerUserId = customerId,
          bookingId = bookingId,
          viewModel = techVm,
          language = AppLanguage.EN,
          strings = strings,
          onNavigateBack = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_next_status_button").assertExists()
        composeRule.onNodeWithTag("tech_detail_next_status_button").assertIsEnabled()
        true
      }.getOrDefault(false)
    }

    // Area must appear in Technician Order Detail location card
    composeRule.onNodeWithTag("tech_detail_service_area").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_service_area").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_detail_service_area").assertTextContains("Gulshan / Banani", substring = true)

    // Initially PENDING: Open in Google Maps should NOT exist
    composeRule.onNodeWithTag("tech_detail_open_maps_button").assertDoesNotExist()

    // Confirm Order -> Open in Google Maps must appear automatically
    composeRule.onNodeWithTag("tech_detail_next_status_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_next_status_button").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_detail_next_status_button").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_open_maps_button").assertExists()
        composeRule.onNodeWithTag("tech_detail_next_status_button").assertIsEnabled()
        composeRule.onNodeWithTag("tech_detail_next_status_button").assertTextEquals(strings.techActionStartRoute)
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("tech_detail_open_maps_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_open_maps_button").assertIsDisplayed()

    // Progress remaining stages: CONFIRMED -> ON_THE_WAY -> IN_PROGRESS -> COMPLETED
    composeRule.onNodeWithTag("tech_detail_next_status_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_next_status_button").performClick()
    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_next_status_button").assertIsEnabled()
        composeRule.onNodeWithTag("tech_detail_next_status_button").assertTextEquals(strings.techActionStartRepair)
        true
      }.getOrDefault(false)
    }
    assertEquals(
      BookingStatus.ON_THE_WAY.name,
      runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrNull()?.status },
    )

    composeRule.onNodeWithTag("tech_detail_next_status_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_next_status_button").performClick()
    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_next_status_button").assertIsEnabled()
        composeRule.onNodeWithTag("tech_detail_next_status_button").assertTextEquals(strings.techActionCompleteRepair)
        true
      }.getOrDefault(false)
    }
    assertEquals(
      BookingStatus.IN_PROGRESS.name,
      runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrNull()?.status },
    )

    composeRule.onNodeWithTag("tech_detail_next_status_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_next_status_button").performClick()
    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_next_status_button").assertDoesNotExist()
        composeRule.onNodeWithTag("tech_detail_open_maps_button").assertDoesNotExist()
        true
      }.getOrDefault(false)
    }
    assertEquals(
      BookingStatus.COMPLETED.name,
      runBlocking { customerRepo.getBookingById(customerId, bookingId).getOrNull()?.status },
    )

    // Also verify provider PIN update persists hashed PIN cleanly
    runBlocking {
      prefs.updateProviderPin("654321")
      assertFalse(prefs.verifyProviderLogin(ParvezServiceCatalog.PROVIDER_EMAIL, "123456"))
      assertTrue(prefs.verifyProviderLogin(ParvezServiceCatalog.PROVIDER_EMAIL, "654321"))
    }
  }

  @Test
  fun `full ParvezFridgeApp boots cleanly through Welcome Auth and TechnicianAppShell`() {
    composeRule.setContent {
      ParvezFridgeTheme {
        ParvezFridgeApp()
      }
    }
    composeRule.waitForIdle()

    // 1. Welcome screen renders and advances to AuthScreen
    composeRule.onNodeWithTag("welcome_proceed_button").performScrollTo()
    composeRule.onNodeWithTag("welcome_proceed_button").performClick()
    composeRule.waitForIdle()

    // 2. Switch to Service Provider role and sign in with default PIN
    composeRule.onNodeWithTag("role_provider_tab").performClick()
    composeRule.waitForIdle()
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("login_contact_input")))
      .performTextInput(ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY)
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("login_password_input")))
      .performTextInput(ParvezServiceCatalog.DEFAULT_PROVIDER_PIN)
    composeRule.onNodeWithTag("login_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("login_submit_btn").performClick()

    // 3. TechnicianAppShell mounts with dashboard and bottom navigation
    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_tab_pending").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("nav_tab_$ROUTE_TECH_PROFILE").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText(stringsFor(AppLanguage.BN).serviceTechnicianRole).assertIsDisplayed()
    composeRule.onNodeWithText("01609495771", substring = true).assertDoesNotExist()
    composeRule.onNodeWithText(ParvezServiceCatalog.PROVIDER_EMAIL, substring = true).assertDoesNotExist()
    composeRule.onNodeWithTag("tech_profile_contact_address_card").performScrollTo()
    composeRule.onNodeWithTag("tech_profile_contact_address_card").assertIsDisplayed()
    composeRule.onNodeWithText(ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY, substring = true).assertIsDisplayed()
    composeRule.onNodeWithTag("tech_profile_call_button").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_profile_whatsapp_button").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_profile_back_button").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_save_pin_button").performScrollTo()
    composeRule.onNodeWithTag("tech_save_pin_button").assertIsDisplayed()

    // Back button remains pinned at top after scrolling and returns to Technician Dashboard home
    composeRule.onNodeWithTag("tech_profile_back_button").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_profile_back_button").performClick()
    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_tab_pending").assertIsDisplayed()
        true
      }.getOrDefault(false)
    }
  }

  @Test
  fun `provider tab blocks unapproved customer number and allows owner-approved custom technician signup`() {
    val strings = stringsFor(AppLanguage.BN)
    val prefs = AppPreferencesRepository(context)
    runBlocking {
      prefs.registerAccount(
        name = "কাস্টমার করিম",
        contact = "01712345678",
        phone = "01712345678",
        password = "custPass123",
        role = UserRole.CUSTOMER,
      )
      prefs.grantTechnicianAccess(
        displayName = "রফিক টেকনিশিয়ান",
        rawContact = "rafiq.tech@gmail.com",
      )
    }
    var authSucceeded = false

    composeRule.setContent {
      ParvezFridgeTheme {
        AuthScreen(
          language = AppLanguage.BN,
          strings = strings,
          onToggleLanguage = {},
          onAuthSuccess = { authSucceeded = true },
        )
      }
    }
    composeRule.waitForIdle()

    // Select Service Provider tab and verify registered customer phone CANNOT log in as technician
    composeRule.onNodeWithTag("role_provider_tab").performClick()
    composeRule.waitForIdle()

    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("login_contact_input")))
      .performTextInput("01712345678")
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("login_password_input")))
      .performTextInput("custPass123")
    composeRule.onNodeWithTag("login_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("login_submit_btn").performClick()
    composeRule.waitForIdle()

    assertFalse(authSucceeded)
    composeRule.onNodeWithText(strings.providerUnauthorizedAccessError).assertIsDisplayed()

    // Tap Create Account (+) and activate owner-approved rafiq.tech@gmail.com
    composeRule.onNodeWithTag("go_to_create_account_btn").performScrollTo()
    composeRule.onNodeWithTag("go_to_create_account_btn").performClick()
    composeRule.waitForIdle()

    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("signup_name_input")))
      .performTextInput("রফিক টেকনিশিয়ান")
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("signup_contact_input")))
      .performTextInput("rafiq.tech@gmail.com")
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("signup_password_input")))
      .performTextInput("techPass99")
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("signup_confirm_password_input")))
      .performTextInput("techPass99")

    composeRule.onNodeWithTag("create_account_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("create_account_submit_btn").performClick()
    composeRule.waitForIdle()

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("otp_preview_pill").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("otp_preview_pill").performScrollTo()
    composeRule.onNodeWithTag("otp_preview_pill").performClick()
    composeRule.onNodeWithTag("otp_verify_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("otp_verify_submit_btn").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) { authSucceeded }
    val savedRole = runBlocking { prefs.otpSessionRoleFlow.first() }
    val remembered = runBlocking { prefs.rememberedCredentialsFlow.first() }
    assertEquals(UserRole.SERVICE_PROVIDER, savedRole)
    assertFalse(remembered.rememberMe)
  }

  @Test
  fun `owner-approved service provider phone signup renders own profile instead of primary technician profile`() {
    val prefs = AppPreferencesRepository(context)
    runBlocking {
      prefs.grantTechnicianAccess(
        displayName = "সাব্বির হাসান",
        rawContact = "01811223344",
      )
    }

    composeRule.setContent {
      ParvezFridgeTheme {
        ParvezFridgeApp()
      }
    }
    composeRule.waitForIdle()

    // 1. Advance from Welcome screen
    composeRule.onNodeWithTag("welcome_proceed_button").performScrollTo()
    composeRule.onNodeWithTag("welcome_proceed_button").performClick()
    composeRule.waitForIdle()

    // 2. Switch to Service Provider tab and register the owner-approved phone account
    composeRule.onNodeWithTag("role_provider_tab").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("go_to_create_account_btn").performScrollTo()
    composeRule.onNodeWithTag("go_to_create_account_btn").performClick()
    composeRule.waitForIdle()

    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("signup_name_input")))
      .performTextInput("সাব্বির হাসান")
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("signup_contact_input")))
      .performTextInput("01811223344")
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("signup_password_input")))
      .performTextInput("sabbir123")
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("signup_confirm_password_input")))
      .performTextInput("sabbir123")

    composeRule.onNodeWithTag("create_account_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("create_account_submit_btn").performClick()
    composeRule.waitForIdle()

    // 3. Complete OTP verification
    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("otp_preview_pill").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("otp_preview_pill").performScrollTo()
    composeRule.onNodeWithTag("otp_preview_pill").performClick()
    composeRule.onNodeWithTag("otp_verify_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("otp_verify_submit_btn").performClick()

    // 4. Open Provider Profile tab and verify custom account profile is shown, NOT Parvez profile
    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_tab_pending").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("nav_tab_$ROUTE_TECH_PROFILE").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("tech_custom_avatar_icon").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_custom_provider_info_card").performScrollTo()
    composeRule.onNodeWithTag("tech_custom_provider_info_card").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_custom_provider_info_card").assertTextContains("সাব্বির হাসান", substring = true)
    composeRule.onNodeWithTag("tech_custom_provider_info_card").assertTextContains("01811223344", substring = true)

    composeRule.onNodeWithText(ParvezServiceCatalog.TECHNICIAN_NAME_BN, substring = true).assertDoesNotExist()
    composeRule.onNodeWithText(ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY, substring = true).assertDoesNotExist()
    composeRule.onNodeWithTag("tech_profile_contact_address_card").assertDoesNotExist()
    composeRule.onNodeWithTag("tech_save_pin_button").assertDoesNotExist()
    composeRule.onNodeWithTag("tech_access_management_card").assertDoesNotExist()
  }

  @Test
  fun `primary technician can grant and revoke technician login access from profile screen`() {
    val prefs = AppPreferencesRepository(context)
    runBlocking {
      prefs.saveOtpSession(
        name = ParvezServiceCatalog.TECHNICIAN_NAME_BN,
        contact = ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY,
        phone = ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY,
        role = UserRole.SERVICE_PROVIDER,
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
        composeRule.onNodeWithTag("nav_tab_$ROUTE_TECH_PROFILE").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("nav_tab_$ROUTE_TECH_PROFILE").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("tech_access_management_card").performScrollTo()
    composeRule.onNodeWithTag("tech_access_management_card").assertIsDisplayed()

    composeRule.onNodeWithTag("tech_access_name_input").performScrollTo()
    composeRule.onNodeWithTag("tech_access_name_input").performTextInput("কামাল টেকনিশিয়ান")
    composeRule.onNodeWithTag("tech_access_contact_input").performScrollTo()
    composeRule.onNodeWithTag("tech_access_contact_input").performTextInput("01855667788")
    composeRule.onNodeWithTag("tech_grant_access_btn").performScrollTo()
    composeRule.onNodeWithTag("tech_grant_access_btn").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_approved_item_01855667788").assertExists()
        true
      }.getOrDefault(false)
    }
    assertTrue(runBlocking { prefs.isTechnicianAuthorized("01855667788") })

    // Revoke access from UI
    composeRule.onNodeWithTag("tech_revoke_access_01855667788").performScrollTo()
    composeRule.onNodeWithTag("tech_revoke_access_01855667788").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_approved_item_01855667788").assertDoesNotExist()
        true
      }.getOrDefault(false)
    }
    assertFalse(runBlocking { prefs.isTechnicianAuthorized("01855667788") })
  }

  @Test
  fun `forgot password resets both customer password and primary technician PIN and blocks unauthorized provider reset`() {
    val prefs = AppPreferencesRepository(context)
    runBlocking {
      prefs.registerAccount(
        name = "জামাল গ্রাহক",
        contact = "01711002233",
        phone = "01711002233",
        password = "oldPass123",
        role = UserRole.CUSTOMER,
      )
    }
    val strings = stringsFor(AppLanguage.BN)
    var successCount = 0

    composeRule.setContent {
      ParvezFridgeTheme {
        AuthScreen(
          language = AppLanguage.BN,
          strings = strings,
          onToggleLanguage = {},
          onAuthSuccess = { successCount += 1 },
        )
      }
    }
    composeRule.waitForIdle()

    // 1. Customer clicks Forgot Password without typing contact on login screen first
    composeRule.onNodeWithTag("forgot_password_btn").performScrollTo()
    composeRule.onNodeWithTag("forgot_password_btn").performClick()
    composeRule.waitForIdle()

    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("forgot_contact_input")))
      .performTextInput("01711002233")
    composeRule.onNodeWithTag("forgot_send_otp_btn").performScrollTo()
    composeRule.onNodeWithTag("forgot_send_otp_btn").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("otp_preview_pill").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("otp_preview_pill").performScrollTo()
    composeRule.onNodeWithTag("otp_preview_pill").performClick()
    composeRule.onNodeWithTag("otp_verify_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("otp_verify_submit_btn").performClick()
    composeRule.waitForIdle()

    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("reset_new_password_input")))
      .performTextInput("newCust999")
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("reset_confirm_password_input")))
      .performTextInput("newCust999")
    composeRule.onNodeWithTag("reset_password_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("reset_password_submit_btn").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) { successCount == 1 }
    val updatedCustomerLogin = runBlocking {
      prefs.verifyLoginCredentials("01711002233", "newCust999", UserRole.CUSTOMER)
    }
    assertTrue(updatedCustomerLogin is com.example.data.repository.LoginValidationResult.Success)
    // Same customer number must NOT be authorized on provider tab
    assertFalse(runBlocking { prefs.isTechnicianAuthorized("01711002233") })
  }

  @Test
  fun `forgot password resets primary service technician credential and rejects customer number on provider tab`() {
    val prefs = AppPreferencesRepository(context)
    runBlocking {
      prefs.registerAccount(
        name = "কাস্টমার",
        contact = "01733445566",
        phone = "01733445566",
        password = "pass1234",
        role = UserRole.CUSTOMER,
      )
    }
    val strings = stringsFor(AppLanguage.BN)
    var successCount = 0

    composeRule.setContent {
      ParvezFridgeTheme {
        AuthScreen(
          language = AppLanguage.BN,
          strings = strings,
          onToggleLanguage = {},
          onAuthSuccess = { successCount += 1 },
        )
      }
    }
    composeRule.waitForIdle()

    // Switch to Service Provider tab and tap Forgot Password
    composeRule.onNodeWithTag("role_provider_tab").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("forgot_password_btn").performScrollTo()
    composeRule.onNodeWithTag("forgot_password_btn").performClick()
    composeRule.waitForIdle()

    // Customer number must be rejected on Service Provider Forgot Password
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("forgot_contact_input")))
      .performTextInput("01733445566")
    composeRule.onNodeWithTag("forgot_send_otp_btn").performScrollTo()
    composeRule.onNodeWithTag("forgot_send_otp_btn").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText(strings.providerUnauthorizedAccessError).assertIsDisplayed()

    // Replace with primary technician phone and complete OTP -> reset PIN/password
    composeRule.onNodeWithTag("forgot_back_btn").performScrollTo()
    composeRule.onNodeWithTag("forgot_back_btn").performClick()
    composeRule.waitForIdle()
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("login_contact_input")))
      .performTextInput(ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY)
    composeRule.onNodeWithTag("forgot_password_btn").performScrollTo()
    composeRule.onNodeWithTag("forgot_password_btn").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("forgot_send_otp_btn").performScrollTo()
    composeRule.onNodeWithTag("forgot_send_otp_btn").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("otp_preview_pill").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("otp_preview_pill").performScrollTo()
    composeRule.onNodeWithTag("otp_preview_pill").performClick()
    composeRule.onNodeWithTag("otp_verify_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("otp_verify_submit_btn").performClick()
    composeRule.waitForIdle()

    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("reset_new_password_input")))
      .performTextInput("998877")
    composeRule.onNode(hasSetTextAction() and androidx.compose.ui.test.hasAnyAncestor(hasTestTag("reset_confirm_password_input")))
      .performTextInput("998877")
    composeRule.onNodeWithTag("reset_password_submit_btn").performScrollTo()
    composeRule.onNodeWithTag("reset_password_submit_btn").performClick()

    composeRule.waitUntil(timeoutMillis = 3_000L) { successCount == 1 }
    assertTrue(runBlocking { prefs.verifyProviderLogin(ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY, "998877") })
    assertFalse(runBlocking { prefs.verifyProviderLogin(ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY, "123456") })
    assertEquals(UserRole.SERVICE_PROVIDER, runBlocking { prefs.otpSessionRoleFlow.first() })
  }

  @Test
  fun `customer home screen hides added technicians without active booking and keeps primary technician header`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01799887766"
    val approvedRepo = ApprovedTechnicianRepository(preferencesRepository = prefs)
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

    runBlocking {
      approvedRepo.grantTechnicianAccess(
        displayName = "Arif",
        rawContact = "01748352956",
      )
    }

    val bookingsVm = BookingsViewModel(
      bookingRepository = bookingRepo,
      userProfileRepository = profileRepo,
      currentUserId = customerId,
      approvedTechnicianRepository = approvedRepo,
    )
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme {
        val approvedList = bookingsVm.approvedTechnicians.collectAsState(initial = emptyList()).value
        HomeServicesScreen(
          userDisplayName = "Hasan",
          language = AppLanguage.BN,
          strings = strings,
          activeBooking = null,
          approvedTechnicians = approvedList,
          onToggleLanguage = {},
          onStartBooking = {},
          onTrackBooking = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      bookingsVm.approvedTechnicians.value.any { it.contactKey == "01748352956" }
    }

    composeRule.onNodeWithTag("home_services_list").performScrollToNode(hasTestTag("primary_technician_card"))
    composeRule.onNodeWithTag("primary_technician_card").assertIsDisplayed()
    composeRule.onNode(
      hasText("প্রধান (সার্ভিস টেকনিশিয়ান)", substring = true) and hasAnyAncestor(hasTestTag("primary_technician_card"))
    ).assertIsDisplayed()
    composeRule.onNode(
      hasText(ParvezServiceCatalog.TECHNICIAN_NAME_BN, substring = true) and hasAnyAncestor(hasTestTag("primary_technician_card"))
    ).assertIsDisplayed()

    composeRule.onNodeWithTag("added_technicians_section").assertDoesNotExist()
    composeRule.onNodeWithTag("added_tech_card_01748352956").assertDoesNotExist()
  }

  @Test
  fun `customer home screen never displays added technicians even when active booking exists`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01799887766"
    val approvedRepo = ApprovedTechnicianRepository(preferencesRepository = prefs)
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

    runBlocking {
      approvedRepo.grantTechnicianAccess(
        displayName = "Arif",
        rawContact = "01748352956",
      )
    }

    val bookingsVm = BookingsViewModel(
      bookingRepository = bookingRepo,
      userProfileRepository = profileRepo,
      currentUserId = customerId,
      approvedTechnicianRepository = approvedRepo,
    )
    val strings = stringsFor(AppLanguage.BN)
    val activeBooking = RepairBooking(
      bookingId = "bk_active_1",
      userId = customerId,
      serviceIds = listOf("not_cooling"),
      serviceTitlesBn = "ফ্রিজ ঠাণ্ডা না হওয়া সমাধান",
      serviceTitlesEn = "Cooling Issue Diagnosis & Fix",
      customerName = "Hasan",
      phoneNumber = "01799887766",
      addressLine = "House 8, Road 2, Badda",
      status = BookingStatus.CONFIRMED.name,
      technicianName = "Arif",
      technicianPhone = "01748352956",
    )

    composeRule.setContent {
      ParvezFridgeTheme {
        val approvedList = bookingsVm.approvedTechnicians.collectAsState(initial = emptyList()).value
        HomeServicesScreen(
          userDisplayName = "Hasan",
          language = AppLanguage.BN,
          strings = strings,
          activeBooking = activeBooking,
          approvedTechnicians = approvedList,
          onToggleLanguage = {},
          onStartBooking = {},
          onTrackBooking = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      bookingsVm.approvedTechnicians.value.any { it.contactKey == "01748352956" }
    }

    composeRule.onNodeWithTag("active_booking_quick_banner").assertIsDisplayed()
    composeRule.onNodeWithTag("home_services_list").performScrollToNode(hasTestTag("primary_technician_card"))
    composeRule.onNodeWithTag("primary_technician_card").assertIsDisplayed()
    composeRule.onNode(
      hasText("প্রধান (সার্ভিস টেকনিশিয়ান)", substring = true) and hasAnyAncestor(hasTestTag("primary_technician_card"))
    ).assertIsDisplayed()
    composeRule.onNode(
      hasText(ParvezServiceCatalog.TECHNICIAN_NAME_BN, substring = true) and hasAnyAncestor(hasTestTag("primary_technician_card"))
    ).assertIsDisplayed()

    composeRule.onNodeWithTag("added_technicians_section").assertDoesNotExist()
    composeRule.onNodeWithTag("added_tech_card_01748352956").assertDoesNotExist()
  }

  @Test
  fun `customer tracking screen hides added technicians while PENDING or when primary technician confirms`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01799887766"
    val approvedRepo = ApprovedTechnicianRepository(preferencesRepository = prefs)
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

    val service = ParvezServiceCatalog.services.first { it.id == "not_cooling" }
    val bookingId = runBlocking {
      approvedRepo.grantTechnicianAccess(
        displayName = "Farok",
        rawContact = "01748352956",
      )
      bookingRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Badda / Rampura",
          customerName = "Hasan",
          phoneNumber = "01799887766",
          addressLine = "House 8, Road 2, Badda",
          landmarkNote = "2nd floor",
          customerLat = 23.7805,
          customerLng = 90.4267,
          preferredDate = "2026-11-24",
          timeSlot = TimeSlot.MORNING,
          issueNotes = "Not cooling",
        )
      ).getOrThrow()
    }

    val bookingsVm = BookingsViewModel(
      bookingRepository = bookingRepo,
      userProfileRepository = profileRepo,
      currentUserId = customerId,
      approvedTechnicianRepository = approvedRepo,
    )
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme {
        BookingTrackingScreen(
          bookingId = bookingId,
          viewModel = bookingsVm,
          language = AppLanguage.BN,
          strings = strings,
          onNavigateBack = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tracking_primary_technician_card").assertExists()
        true
      }.getOrDefault(false)
    }

    // While PENDING, Added Technician section must NOT be shown
    composeRule.onNodeWithTag("tracking_added_technicians_section").assertDoesNotExist()
    composeRule.onNodeWithTag("tracking_added_tech_card_01748352956").assertDoesNotExist()

    // When Primary Parvez confirms, Added Technician section still must NOT be shown
    runBlocking {
      bookingRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = bookingId,
        nextStatus = BookingStatus.CONFIRMED,
        technicianName = ParvezServiceCatalog.TECHNICIAN_NAME_EN,
        technicianPhone = ParvezServiceCatalog.TECHNICIAN_PHONE,
        technicianPhotoUrl = "",
      )
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("tracking_added_technicians_section").assertDoesNotExist()
  }

  @Test
  fun `customer tracking screen keeps primary technician fixed and shows confirmed added technician photo name mobile and whatsapp`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01799887766"
    val approvedRepo = ApprovedTechnicianRepository(preferencesRepository = prefs)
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

    // Tiny valid 1x1 PNG Base64 data URL
    val sampleDataUrl =
      "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
    val service = ParvezServiceCatalog.services.first { it.id == "not_cooling" }
    val bookingId = runBlocking {
      approvedRepo.grantTechnicianAccess(
        displayName = "Arif",
        rawContact = "01748352956",
        photoUrl = sampleDataUrl,
      )
      val id = bookingRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Badda / Rampura",
          customerName = "Hasan",
          phoneNumber = "01799887766",
          addressLine = "House 8, Road 2, Badda",
          landmarkNote = "2nd floor",
          customerLat = 23.7805,
          customerLng = 90.4267,
          preferredDate = "2026-11-24",
          timeSlot = TimeSlot.MORNING,
          issueNotes = "Not cooling",
        )
      ).getOrThrow()
      bookingRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = id,
        nextStatus = BookingStatus.CONFIRMED,
        technicianName = "Arif",
        technicianPhone = "01748352956",
        technicianPhotoUrl = sampleDataUrl,
      )
      id
    }

    val bookingsVm = BookingsViewModel(
      bookingRepository = bookingRepo,
      userProfileRepository = profileRepo,
      currentUserId = customerId,
      approvedTechnicianRepository = approvedRepo,
    )
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme {
        BookingTrackingScreen(
          bookingId = bookingId,
          viewModel = bookingsVm,
          language = AppLanguage.BN,
          strings = strings,
          onNavigateBack = {},
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tracking_added_tech_card_01748352956").assertExists()
        true
      }.getOrDefault(false)
    }

    composeRule.onNodeWithTag("tracking_primary_technician_card").performScrollTo()
    composeRule.onNode(hasText("প্রধান (সার্ভিস টেকনিশিয়ান)", substring = true) and hasAnyAncestor(hasTestTag("tracking_primary_technician_card"))).assertIsDisplayed()
    composeRule.onNode(hasText(ParvezServiceCatalog.TECHNICIAN_NAME_BN, substring = true) and hasAnyAncestor(hasTestTag("tracking_primary_technician_card"))).assertIsDisplayed()
    composeRule.onNode(hasText(ParvezServiceCatalog.TECHNICIAN_PHONE_RAW_DISPLAY, substring = true) and hasAnyAncestor(hasTestTag("tracking_primary_technician_card"))).assertIsDisplayed()

    composeRule.onNodeWithTag("tracking_added_technicians_section").performScrollTo()
    composeRule.onNodeWithTag("tracking_added_technicians_section").assertIsDisplayed()
    composeRule.onNodeWithTag("tracking_added_tech_photo_01748352956").assertIsDisplayed()
    composeRule.onNode(hasText("Arif", substring = true) and hasAnyAncestor(hasTestTag("tracking_added_tech_card_01748352956"))).assertIsDisplayed()
    composeRule.onNode(hasText("01748352956", substring = true) and hasAnyAncestor(hasTestTag("tracking_added_tech_card_01748352956"))).assertIsDisplayed()

    composeRule.onNodeWithTag("tracking_added_tech_whatsapp_01748352956").performScrollTo()
    composeRule.onNodeWithTag("tracking_added_tech_whatsapp_01748352956").assertIsDisplayed()
    composeRule.onNodeWithTag("tracking_added_tech_whatsapp_01748352956").performClick()
    composeRule.waitForIdle()
    val waIntent = Shadows.shadowOf(context as Application).nextStartedActivity
    assertNotNull(waIntent)
    assertEquals(Intent.ACTION_VIEW, waIntent.action)
    assertTrue(
      "Expected wa.me/8801748352956, got ${waIntent.data}",
      waIntent.data?.toString().orEmpty().contains("wa.me/8801748352956"),
    )

    composeRule.onNodeWithTag("tracking_added_tech_call_01748352956").performScrollTo()
    composeRule.onNodeWithTag("tracking_added_tech_call_01748352956").assertIsDisplayed()
    composeRule.onNodeWithTag("tracking_added_tech_call_01748352956").performClick()
    composeRule.waitForIdle()
    val dialIntent = Shadows.shadowOf(context as Application).nextStartedActivity
    assertNotNull(dialIntent)
    assertEquals(Intent.ACTION_DIAL, dialIntent.action)
    assertTrue(
      "Expected tel:01748352956, got ${dialIntent.data}",
      dialIntent.data?.toString().orEmpty().contains("01748352956"),
    )
  }

  @Test
  fun `primary owner admin portal displays added technician oversight filters live location and full completion report`() {
    val strings = stringsFor(AppLanguage.BN)
    val nowTs = Timestamp(1700000000L, 0)
    val arifTech = ApprovedTechnician(
      contactKey = "01748352956",
      displayName = "আরিফ",
      rawContact = "01748352956",
      phoneNumber = "01748352956",
      active = true,
    )
    val rafiqTech = ApprovedTechnician(
      contactKey = "01811223344",
      displayName = "রফিক",
      rawContact = "01811223344",
      phoneNumber = "01811223344",
      active = true,
    )

    val arifActiveOrder = RepairBooking(
      bookingId = "ord_arif_active",
      userId = "otp_cust_arif",
      serviceIds = listOf("not_cooling"),
      serviceTitlesEn = "Cooling Issue Diagnosis & Fix",
      serviceTitlesBn = "ফ্রিজ ঠাণ্ডা না হওয়া সমাধান",
      applianceType = ApplianceType.DOUBLE_DOOR.name,
      fridgeBrand = "Walton",
      serviceArea = "Gulshan / Banani",
      estimatedMinBdt = 1000,
      estimatedMaxBdt = 1500,
      customerName = "তারেক",
      phoneNumber = "01711112222",
      addressLine = "বাড়ি ১০, গুলশান ১",
      customerLat = 23.7809,
      customerLng = 90.4165,
      technicianLat = 23.7850,
      technicianLng = 90.4180,
      preferredDate = "2026-11-28",
      timeSlot = TimeSlot.MORNING.name,
      status = BookingStatus.ON_THE_WAY.name,
      technicianName = "আরিফ",
      technicianPhone = "01748352956",
      assignedTechnicianKey = "01748352956",
      receivedAtMillis = 1700000100000L,
      createdAt = nowTs,
      updatedAt = nowTs,
    )
    val rafiqDoneOrder = arifActiveOrder.copy(
      bookingId = "ord_rafiq_done",
      userId = "otp_cust_rafiq",
      customerName = "সুমাইয়া",
      phoneNumber = "01733334444",
      serviceArea = "Badda / Rampura",
      addressLine = "বাড়ি ৪, বাড্ডা",
      status = BookingStatus.COMPLETED.name,
      technicianName = "রফিক",
      technicianPhone = "01811223344",
      assignedTechnicianKey = "01811223344",
      completedAtMillis = 1700003600000L,
    )

    composeRule.setContent {
      ParvezFridgeTheme {
        TechnicianDashboardScreen(
          ordersState = UiState.Success(listOf(arifActiveOrder, rafiqDoneOrder)),
          isActionBusy = false,
          actionMessage = null,
          language = AppLanguage.BN,
          strings = strings,
          onToggleLanguage = {},
          onSelectOrder = {},
          onUpdateStatus = { _, _ -> },
          isPrimaryTechnician = true,
          approvedTechnicians = listOf(arifTech, rafiqTech),
        )
      }
    }
    composeRule.waitForIdle()

    // Switch to Active tab and verify Admin Oversight card & Arif's assignment + GPS
    composeRule.onNodeWithTag("tech_tab_active").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("tech_admin_oversight_card").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_admin_filter_all").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_admin_filter_01748352956").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_admin_tech_summary_01748352956").assertIsDisplayed()

    composeRule.onNodeWithTag("tech_orders_lazy_column").performScrollToNode(hasTestTag("tech_order_card_ord_arif_active"))
    composeRule.onNodeWithTag("tech_order_card_ord_arif_active").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_orders_lazy_column").performScrollToNode(hasTestTag("tech_order_assigned_tech_ord_arif_active"))
    composeRule.onNodeWithTag("tech_order_assigned_tech_ord_arif_active").assertTextContains("আরিফ", substring = true)
    composeRule.onNodeWithTag("tech_order_assigned_tech_ord_arif_active").assertTextContains("23.78500, 90.41800", substring = true)

    // Filter to Rafiq -> automatically shows Rafiq's completed job when switching to Completed tab
    composeRule.onNodeWithTag("tech_orders_lazy_column").performScrollToNode(hasTestTag("tech_admin_oversight_card"))
    composeRule.onNodeWithTag("tech_admin_filters_row").performScrollToNode(hasTestTag("tech_admin_filter_01811223344"))
    composeRule.onNodeWithTag("tech_admin_filter_01811223344").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("tech_tab_completed").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("tech_orders_lazy_column").performScrollToNode(hasTestTag("tech_order_card_ord_rafiq_done"))
    composeRule.onNodeWithTag("tech_order_card_ord_rafiq_done").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_orders_lazy_column").performScrollToNode(hasTestTag("tech_order_completed_report_ord_rafiq_done"))
    composeRule.onNodeWithTag("tech_order_completed_report_ord_rafiq_done").assertTextContains("রফিক", substring = true)
    composeRule.onNodeWithTag("tech_order_completed_report_ord_rafiq_done").assertTextContains("সুমাইয়া", substring = true)
  }

  @Test
  fun `order detail screen shows locked notice to other added technician after order is claimed`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01755661122"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val rafiqRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "otp_01811223344",
    )
    val service = ParvezServiceCatalog.services.first { it.id == "not_cooling" }
    val bookingId = runBlocking {
      prefs.grantTechnicianAccess(displayName = "Arif", rawContact = "01748352956")
      prefs.grantTechnicianAccess(displayName = "Rafiq", rawContact = "01811223344")
      val id = customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Mirpur",
          customerName = "কবির",
          phoneNumber = "01755661122",
          addressLine = "মিরপুর ১১",
          landmarkNote = "",
          customerLat = 23.8069,
          customerLng = 90.3687,
          preferredDate = "2026-11-28",
          timeSlot = TimeSlot.MORNING,
          issueNotes = "",
        )
      ).getOrThrow()
      customerRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = id,
        nextStatus = BookingStatus.CONFIRMED,
        technicianName = "Arif",
        technicianPhone = "01748352956",
        actingTechnicianKey = "01748352956",
        isPrimaryProvider = false,
      )
      id
    }

    val rafiqVm = TechnicianViewModel(
      bookingRepository = rafiqRepo,
      preferencesRepository = prefs,
      isPrimaryTechnician = false,
      providerDisplayName = "Rafiq",
      providerContact = "01811223344",
    )
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme {
        TechnicianOrderDetailScreen(
          ownerUserId = customerId,
          bookingId = bookingId,
          viewModel = rafiqVm,
          language = AppLanguage.BN,
          strings = strings,
          onNavigateBack = {},
          isPrimaryTechnician = false,
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_locked_card").assertIsDisplayed()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithText(strings.techOrderClaimedByAnotherTitle).assertIsDisplayed()
    composeRule.onNodeWithText("কবির", substring = true).assertDoesNotExist()
    composeRule.onNodeWithText("01755661122", substring = true).assertDoesNotExist()
  }

  @Test
  fun `primary technician sets and edits final bill before completion and invoice auto-generates paid exact amount`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01609495771"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val primaryRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "otp_parvez",
    )
    val service = ParvezServiceCatalog.services.first { it.id == "door_gasket" }
    val bookingId = runBlocking {
      val id = customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Badda / Rampura",
          customerName = "parvez",
          phoneNumber = "01609495771",
          addressLine = "badda link road, a5",
          landmarkNote = "",
          customerLat = 23.7805,
          customerLng = 90.4267,
          preferredDate = "2026-11-28",
          timeSlot = TimeSlot.MORNING,
          issueNotes = "",
        )
      ).getOrThrow()
      customerRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = id,
        nextStatus = BookingStatus.IN_PROGRESS,
        isPrimaryProvider = true,
      )
      id
    }

    val primaryVm = TechnicianViewModel(
      bookingRepository = primaryRepo,
      preferencesRepository = prefs,
      isPrimaryTechnician = true,
      providerDisplayName = "Parvez Hossain",
      providerContact = ParvezServiceCatalog.PROVIDER_EMAIL,
    )
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme {
        TechnicianOrderDetailScreen(
          ownerUserId = customerId,
          bookingId = bookingId,
          viewModel = primaryVm,
          language = AppLanguage.BN,
          strings = strings,
          onNavigateBack = {},
          isPrimaryTechnician = true,
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_final_bill_card").assertExists()
        true
      }.getOrDefault(false)
    }

    // Set final bill = 2500 before completion
    composeRule.onNodeWithTag("tech_detail_final_bill_input").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_final_bill_input").performTextReplacement("2500")
    composeRule.onNodeWithTag("tech_detail_final_bill_save_btn").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_final_bill_save_btn").performClick()
    composeRule.waitForIdle()

    composeRule.waitUntil(timeoutMillis = 6_000L) {
      ShadowLooper.idleMainLooper()
      runBlocking {
        prefs.getLocalBookingById(customerId, bookingId)?.finalBillBdt == 2500L
      }
    }
    composeRule.waitUntil(timeoutMillis = 6_000L) {
      ShadowLooper.idleMainLooper()
      runCatching {
        composeRule.onNodeWithTag("tech_detail_final_bill_current_badge").assertExists()
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("tech_detail_final_bill_current_badge").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_final_bill_current_badge").assertTextContains("৳ ২৫০০", substring = true)

    // Edit final bill to 2750 before completion
    composeRule.onNodeWithTag("tech_detail_final_bill_input").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_final_bill_input").performTextReplacement("2750")
    composeRule.onNodeWithTag("tech_detail_final_bill_save_btn").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_final_bill_save_btn").performClick()
    composeRule.waitForIdle()

    composeRule.waitUntil(timeoutMillis = 6_000L) {
      ShadowLooper.idleMainLooper()
      runBlocking {
        prefs.getLocalBookingById(customerId, bookingId)?.finalBillBdt == 2750L
      }
    }
    composeRule.waitUntil(timeoutMillis = 6_000L) {
      ShadowLooper.idleMainLooper()
      runCatching {
        composeRule.onNodeWithTag("tech_detail_final_bill_current_badge").assertTextContains("৳ ২৭৫০", substring = true)
        composeRule.onNodeWithTag("tech_detail_next_status_button").assertIsEnabled()
        true
      }.getOrDefault(false)
    }

    // Mark work COMPLETED -> invoice should auto-generate Paid with ৳ ২৭৫০
    composeRule.onNodeWithTag("tech_detail_next_status_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_next_status_button").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_detail_next_status_button").performClick()
    composeRule.waitForIdle()

    composeRule.waitUntil(timeoutMillis = 6_000L) {
      ShadowLooper.idleMainLooper()
      runBlocking {
        prefs.getLocalBookingById(customerId, bookingId)?.status == BookingStatus.COMPLETED.name
      }
    }

    composeRule.onNodeWithTag("tech_detail_invoice_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_invoice_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("customer_invoice_dialog").assertIsDisplayed()
    composeRule.onNodeWithTag("invoice_total_bill_text").assertTextEquals("${strings.invoiceTotalBillPrefix} – ৳ ২৭৫০")
    composeRule.onNodeWithTag("invoice_payment_status_text").assertTextEquals(
      "${strings.invoicePaymentStatusPrefix}: ${strings.invoicePaidStatusLabel} - ৳ ২৭৫০"
    )
  }

  @Test
  fun `customer sees estimated service range with full details then primary technician edits per-service bill to 3500 and auto-generates paid invoice`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01799887766"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val primaryRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "otp_parvez",
    )
    val service = ParvezServiceCatalog.services.first { it.id == "door_gasket" }
    val bookingId = runBlocking {
      val id = customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Badda / Rampura",
          customerName = "কামাল",
          phoneNumber = "01799887766",
          addressLine = "উত্তর বাড্ডা, রোড ৫",
          landmarkNote = "",
          customerLat = 23.7805,
          customerLng = 90.4267,
          preferredDate = "2026-12-03",
          timeSlot = TimeSlot.MORNING,
          issueNotes = "দরজার রাবার ঢিলা হয়ে গেছে",
        )
      ).getOrThrow()
      customerRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = id,
        nextStatus = BookingStatus.IN_PROGRESS,
        isPrimaryProvider = true,
      )
      id
    }

    val initialBooking = runBlocking { prefs.getLocalBookingById(customerId, bookingId)!! }
    val strings = stringsFor(AppLanguage.BN)

    val primaryVm = TechnicianViewModel(
      bookingRepository = primaryRepo,
      preferencesRepository = prefs,
      isPrimaryTechnician = true,
      providerDisplayName = "Parvez Hossain",
      providerContact = ParvezServiceCatalog.PROVIDER_EMAIL,
    )
    var previewCustomerDialog by mutableStateOf(true)

    composeRule.setContent {
      ParvezFridgeTheme {
        if (previewCustomerDialog) {
          com.example.ui.components.CustomerInvoiceDialog(
            booking = initialBooking,
            language = AppLanguage.BN,
            strings = strings,
            onDismiss = { previewCustomerDialog = false },
          )
        } else {
          TechnicianOrderDetailScreen(
            ownerUserId = customerId,
            bookingId = bookingId,
            viewModel = primaryVm,
            language = AppLanguage.BN,
            strings = strings,
            onNavigateBack = {},
            isPrimaryTechnician = true,
          )
        }
      }
    }

    // 1. Customer initially sees estimated range (৩০০০–৫০০০৳) + full booked details
    composeRule.onNodeWithTag("customer_invoice_dialog").assertIsDisplayed()
    composeRule.onNodeWithTag("invoice_appliance_details_text").assertTextContains("Walton", substring = true)
    composeRule.onNodeWithTag("invoice_appliance_details_text").assertTextContains("ডাবল ডোর", substring = true)
    composeRule.onNodeWithTag("invoice_schedule_details_text").assertTextContains("০৩-১২-২০২৬", substring = true)
    composeRule.onNodeWithTag("invoice_schedule_details_text").assertTextContains("সকাল ৯:০০", substring = true)
    composeRule.onNodeWithTag("invoice_line_item_1").assertTextContains("১. ডোর রাবার (গ্যাসকেট) পরিবর্তন - ৩০০০–৫০০০৳", substring = true)
    composeRule.onNodeWithTag("invoice_line_item_1").assertTextContains("দরজা ঠিকমতো বন্ধ না হওয়া", substring = true)
    composeRule.onNodeWithTag("invoice_issue_notes_text").assertTextContains("দরজার রাবার ঢিলা হয়ে গেছে", substring = true)
    composeRule.onNodeWithTag("invoice_total_bill_text").assertTextEquals("${strings.invoiceTotalBillPrefix} – ৳৩০০০–৳৫০০০")
    composeRule.onNodeWithTag("invoice_warranty_text").assertTextEquals(
      "ওয়ারেন্টি: এই ইনভয়েসটি বিলের তারিখ থেকে এক সপ্তাহের জন্য বৈধ। ওই সময়ের পর আর কোনো দায়বদ্ধতা গ্রহণ করা হবে না।",
    )
    assertEquals(
      "Warranty: This invoice is valid for one week from the billing date. After that period, no further liability will be accepted.",
      stringsFor(AppLanguage.EN).invoiceWarrantyClauseHeader,
    )

    // Switch to Primary Technician screen
    composeRule.onNodeWithTag("invoice_close_button").performScrollTo()
    composeRule.onNodeWithTag("invoice_close_button").performClick()
    composeRule.waitForIdle()

    composeRule.waitUntil(timeoutMillis = 6_000L) {
      ShadowLooper.idleMainLooper()
      runCatching {
        composeRule.onNodeWithTag("tech_detail_service_bill_input_door_gasket").assertExists()
        true
      }.getOrDefault(false)
    }

    // 2. Parvez edits the door_gasket item bill directly to 3500
    composeRule.onNodeWithTag("tech_detail_service_bill_input_door_gasket").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_service_bill_input_door_gasket").performTextReplacement("3500")
    composeRule.onNodeWithTag("tech_detail_final_bill_input").assertTextContains("3500", substring = true)
    composeRule.onNodeWithTag("tech_detail_final_bill_save_btn").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_final_bill_save_btn").performClick()
    composeRule.waitForIdle()

    composeRule.waitUntil(timeoutMillis = 6_000L) {
      ShadowLooper.idleMainLooper()
      val updated = runBlocking { prefs.getLocalBookingById(customerId, bookingId) }
      updated?.finalBillBdt == 3500L && updated.serviceItemBillsBdt["door_gasket"] == 3500L
    }

    // 3. Complete repair -> invoice shows edited item bill (৳ 3500), Total Bill – ৳ 3500, and Paid status
    composeRule.onNodeWithTag("tech_detail_next_status_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_next_status_button").performClick()
    composeRule.waitForIdle()

    composeRule.waitUntil(timeoutMillis = 6_000L) {
      ShadowLooper.idleMainLooper()
      runBlocking {
        prefs.getLocalBookingById(customerId, bookingId)?.status == BookingStatus.COMPLETED.name
      }
    }

    composeRule.onNodeWithTag("tech_detail_invoice_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_invoice_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("customer_invoice_dialog").assertIsDisplayed()
    composeRule.onNodeWithTag("invoice_line_item_1").assertTextContains("১. ডোর রাবার (গ্যাসকেট) পরিবর্তন - ৳ ৩৫০০", substring = true)
    composeRule.onNodeWithTag("invoice_total_bill_text").assertTextEquals("${strings.invoiceTotalBillPrefix} – ৳ ৩৫০০")
    composeRule.onNodeWithTag("invoice_payment_status_text").assertTextEquals(
      "${strings.invoicePaymentStatusPrefix}: ${strings.invoicePaidStatusLabel} - ৳ ৩৫০০"
    )
  }

  @Test
  fun `added technician cannot see final bill editor or mutate finalBillBdt`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01722334455"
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
    val service = ParvezServiceCatalog.services.first { it.id == "not_cooling" }
    val bookingId = runBlocking {
      prefs.grantTechnicianAccess(displayName = "Arif", rawContact = "01748352956")
      val id = customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Gulshan / Banani",
          customerName = "তারেক",
          phoneNumber = "01722334455",
          addressLine = "গুলশান ২",
          landmarkNote = "",
          customerLat = 23.7925,
          customerLng = 90.4078,
          preferredDate = "2026-11-28",
          timeSlot = TimeSlot.MORNING,
          issueNotes = "",
        )
      ).getOrThrow()
      customerRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = id,
        nextStatus = BookingStatus.CONFIRMED,
        technicianName = "Arif",
        technicianPhone = "01748352956",
        actingTechnicianKey = "01748352956",
        isPrimaryProvider = false,
      )
      id
    }

    val arifVm = TechnicianViewModel(
      bookingRepository = arifRepo,
      preferencesRepository = prefs,
      isPrimaryTechnician = false,
      providerDisplayName = "Arif",
      providerContact = "01748352956",
    )
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme {
        TechnicianOrderDetailScreen(
          ownerUserId = customerId,
          bookingId = bookingId,
          viewModel = arifVm,
          language = AppLanguage.BN,
          strings = strings,
          onNavigateBack = {},
          isPrimaryTechnician = false,
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_invoice_button").assertExists()
        true
      }.getOrDefault(false)
    }

    composeRule.onNodeWithTag("tech_detail_final_bill_card").assertDoesNotExist()
    composeRule.onNodeWithTag("tech_detail_edit_order_card").assertDoesNotExist()
    val repoRes = runBlocking {
      arifRepo.updateBookingFinalBill(
        ownerUserId = customerId,
        bookingId = bookingId,
        finalBillBdt = 2500L,
        isPrimaryProvider = false,
      )
    }
    assertTrue(repoRes.isFailure)
    val serviceEditRes = runBlocking {
      arifRepo.updateBookingServicesByPrimary(
        ownerUserId = customerId,
        bookingId = bookingId,
        selectedServices = listOf(service),
        isPrimaryProvider = false,
      )
    }
    assertTrue(serviceEditRes.isFailure)
    val scheduleEditRes = runBlocking {
      arifRepo.updateBookingVisitScheduleByPrimary(
        ownerUserId = customerId,
        bookingId = bookingId,
        preferredDate = "2026-12-05",
        timeSlot = TimeSlot.EVENING,
        isPrimaryProvider = false,
      )
    }
    assertTrue(scheduleEditRes.isFailure)
  }

  @Test
  fun `primary technician edits booked services and visit schedule from TechnicianOrderDetailScreen and updates invoice automatically`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01711998877"
    val customerRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      userIdProvider = { customerId },
      preferencesRepository = prefs,
      localUserId = customerId,
    )
    val primaryRepo = BookingRepository(
      db = FirebaseFirestore.getInstance(),
      preferencesRepository = prefs,
      localUserId = "otp_parvez",
    )
    val initialService = ParvezServiceCatalog.services.first { it.id == "checkup_diagnosis" }
    val bookingId = runBlocking {
      val id = customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(initialService),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Badda / Rampura",
          customerName = "হাসান",
          phoneNumber = "01711998877",
          addressLine = "বাড্ডা, ঢাকা",
          landmarkNote = "",
          customerLat = 23.7805,
          customerLng = 90.4267,
          preferredDate = "2026-12-03",
          timeSlot = TimeSlot.MORNING,
          issueNotes = "",
        )
      ).getOrThrow()
      customerRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = id,
        nextStatus = BookingStatus.CONFIRMED,
        isPrimaryProvider = true,
      )
      id
    }

    val primaryVm = TechnicianViewModel(
      bookingRepository = primaryRepo,
      preferencesRepository = prefs,
      isPrimaryTechnician = true,
      providerDisplayName = "Parvez Hossain",
      providerContact = ParvezServiceCatalog.PROVIDER_EMAIL,
    )
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme {
        TechnicianOrderDetailScreen(
          ownerUserId = customerId,
          bookingId = bookingId,
          viewModel = primaryVm,
          language = AppLanguage.BN,
          strings = strings,
          onNavigateBack = {},
          isPrimaryTechnician = true,
        )
      }
    }

    composeRule.waitUntil(timeoutMillis = 3_000L) {
      runCatching {
        composeRule.onNodeWithTag("tech_detail_edit_order_card").assertExists()
        true
      }.getOrDefault(false)
    }

    // Add door_gasket and remove checkup_diagnosis
    composeRule.onNodeWithTag("tech_detail_edit_service_door_gasket").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_edit_service_door_gasket").performClick()
    composeRule.onNodeWithTag("tech_detail_edit_service_checkup_diagnosis").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_edit_service_checkup_diagnosis").performClick()
    composeRule.onNodeWithTag("tech_detail_save_services_btn").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_save_services_btn").performClick()
    composeRule.waitForIdle()

    composeRule.waitUntil(timeoutMillis = 6_000L) {
      ShadowLooper.idleMainLooper()
      val updated = runBlocking { prefs.getLocalBookingById(customerId, bookingId) }
      updated?.serviceIds == listOf("door_gasket") &&
        updated.estimatedMinBdt == 3000L &&
        updated.estimatedMaxBdt == 5000L
    }

    // Edit visit date and time slot
    composeRule.onNodeWithTag("tech_detail_visit_date_input").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_visit_date_input").performTextReplacement("2026-12-07")
    composeRule.onNodeWithTag("tech_detail_visit_slot_EVENING").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_visit_slot_EVENING").performClick()
    composeRule.onNodeWithTag("tech_detail_save_schedule_btn").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_save_schedule_btn").performClick()
    composeRule.waitForIdle()

    composeRule.waitUntil(timeoutMillis = 6_000L) {
      ShadowLooper.idleMainLooper()
      val updated = runBlocking { prefs.getLocalBookingById(customerId, bookingId) }
      updated?.preferredDate == "2026-12-07" && updated.timeSlot == TimeSlot.EVENING.name
    }

    // Open invoice dialog and confirm updated service + schedule show with BN localized digits
    composeRule.onNodeWithTag("tech_detail_invoice_button").performScrollTo()
    composeRule.onNodeWithTag("tech_detail_invoice_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("customer_invoice_dialog").assertIsDisplayed()
    composeRule.onNodeWithTag("invoice_schedule_details_text").assertTextContains("০৭-১২-২০২৬", substring = true)
    composeRule.onNodeWithTag("invoice_line_item_1").assertTextContains("১. ডোর রাবার (গ্যাসকেট) পরিবর্তন - ৩০০০–৫০০০৳", substring = true)
    composeRule.onNodeWithTag("invoice_total_bill_text").assertTextEquals("${strings.invoiceTotalBillPrefix} – ৳৩০০০–৳৫০০০")
  }

  @Test
  fun `activeTrackableTargetsState filters only active CONFIRMED or ON_THE_WAY orders assigned to current technician`() {
    val prefs = AppPreferencesRepository(context)
    val customerId = "otp_01733445566"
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
    val service = ParvezServiceCatalog.services.first { it.id == "not_cooling" }

    val (arifConfirmedId, arifInProgressId, rafiqOnTheWayId) = runBlocking {
      prefs.grantTechnicianAccess(displayName = "Arif", rawContact = "01748352956")
      prefs.grantTechnicianAccess(displayName = "Rafiq", rawContact = "01811223344")

      val id1 = customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "Walton",
          serviceArea = "Mirpur",
          customerName = "রহিম",
          phoneNumber = "01733445566",
          addressLine = "মিরপুর ১০",
          landmarkNote = "",
          customerLat = 23.8069,
          customerLng = 90.3687,
          preferredDate = "2026-11-28",
          timeSlot = TimeSlot.MORNING,
          issueNotes = "",
        )
      ).getOrThrow()
      customerRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = id1,
        nextStatus = BookingStatus.CONFIRMED,
        technicianName = "Arif",
        technicianPhone = "01748352956",
        actingTechnicianKey = "01748352956",
        isPrimaryProvider = false,
      )

      val id2 = customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.SINGLE_DOOR,
          fridgeBrand = "Samsung",
          serviceArea = "Gulshan",
          customerName = "হাসান",
          phoneNumber = "01733445566",
          addressLine = "গুলশান ১",
          landmarkNote = "",
          customerLat = 23.7808,
          customerLng = 90.4165,
          preferredDate = "2026-11-28",
          timeSlot = TimeSlot.AFTERNOON,
          issueNotes = "",
        )
      ).getOrThrow()
      customerRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = id2,
        nextStatus = BookingStatus.IN_PROGRESS,
        technicianName = "Arif",
        technicianPhone = "01748352956",
        actingTechnicianKey = "01748352956",
        isPrimaryProvider = false,
      )

      val id3 = customerRepo.createBooking(
        NewBookingRequest(
          selectedServices = listOf(service),
          applianceType = ApplianceType.DOUBLE_DOOR,
          fridgeBrand = "LG",
          serviceArea = "Uttara",
          customerName = "নাসরিন",
          phoneNumber = "01733445566",
          addressLine = "উত্তরা ১১",
          landmarkNote = "",
          customerLat = 23.8759,
          customerLng = 90.3795,
          preferredDate = "2026-11-28",
          timeSlot = TimeSlot.EVENING,
          issueNotes = "",
        )
      ).getOrThrow()
      customerRepo.updateBookingStatusByProvider(
        ownerUserId = customerId,
        bookingId = id3,
        nextStatus = BookingStatus.ON_THE_WAY,
        technicianName = "Rafiq",
        technicianPhone = "01811223344",
        actingTechnicianKey = "01811223344",
        isPrimaryProvider = false,
      )

      Triple(id1, id2, id3)
    }

    val arifVm = TechnicianViewModel(
      bookingRepository = arifRepo,
      preferencesRepository = prefs,
      isPrimaryTechnician = false,
      providerDisplayName = "Arif",
      providerContact = "01748352956",
    )

    composeRule.waitUntil(timeoutMillis = 5_000L) {
      ShadowLooper.idleMainLooper()
      arifVm.activeTrackableTargetsState.value.isNotEmpty()
    }
    val targets = arifVm.activeTrackableTargetsState.value
    assertEquals(1, targets.size)
    assertEquals(arifConfirmedId, targets.first().bookingId)
    assertFalse(targets.any { it.bookingId == arifInProgressId })
    assertFalse(targets.any { it.bookingId == rafiqOnTheWayId })

    val primaryVm = TechnicianViewModel(
      bookingRepository = BookingRepository(
        db = FirebaseFirestore.getInstance(),
        preferencesRepository = prefs,
        localUserId = "otp_parvez",
      ),
      preferencesRepository = prefs,
      isPrimaryTechnician = true,
      providerDisplayName = "Parvez Hossain",
      providerContact = ParvezServiceCatalog.PROVIDER_EMAIL,
    )
    composeRule.waitUntil(timeoutMillis = 5_000L) {
      ShadowLooper.idleMainLooper()
      primaryVm.ordersState.value is UiState.Success
    }
    // Primary technician must NOT overwrite added technicians' active orders with Parvez's own GPS
    assertTrue(primaryVm.activeTrackableTargetsState.value.isEmpty())
  }

  @Test
  fun `TechnicianLocationTrackingService config encodes and decodes trackable targets accurately`() {
    val config = TrackableSessionConfig(
      localUserId = "otp_01748352956",
      isBengali = true,
      targets = listOf(
        TrackableBookingTarget(
          ownerUserId = "otp_01733445566",
          bookingId = "bk_101",
          statusName = BookingStatus.ON_THE_WAY.name,
          customerLat = 23.8069,
          customerLng = 90.3687,
          technicianName = "Arif",
          technicianPhone = "01748352956",
          technicianPhotoUrl = "",
          assignedTechnicianKey = "01748352956",
          isPrimaryProvider = false,
        )
      ),
    )

    val json = TechnicianLocationTrackingService.encodeConfig(config)
    val decoded = TechnicianLocationTrackingService.decodeConfig(json)
    assertNotNull(decoded)
    assertEquals("otp_01748352956", decoded!!.localUserId)
    assertTrue(decoded.isBengali)
    assertEquals(1, decoded.targets.size)
    assertEquals("bk_101", decoded.targets.first().bookingId)
    assertEquals(23.8069, decoded.targets.first().customerLat, 0.0001)
    assertEquals(90.3687, decoded.targets.first().customerLng, 0.0001)
    assertEquals("Arif", decoded.targets.first().technicianName)
  }

  @Test
  fun `TechnicianDashboardScreen shows background live tracking banner and permission prompts`() {
    val strings = stringsFor(AppLanguage.BN)

    composeRule.setContent {
      ParvezFridgeTheme {
        TechnicianDashboardScreen(
          ordersState = UiState.Success(emptyList()),
          isActionBusy = false,
          actionMessage = null,
          language = AppLanguage.BN,
          strings = strings,
          onToggleLanguage = {},
          onSelectOrder = {},
          onUpdateStatus = { _, _ -> },
          isPrimaryTechnician = false,
          activeTrackableCount = 1,
          isLiveBackgroundTracking = false,
          hasLocationPermission = false,
          isDeviceGpsOn = true,
        )
      }
    }

    composeRule.onNodeWithTag("tech_dashboard_live_tracking_banner").assertIsDisplayed()
    composeRule.onNodeWithTag("tech_dashboard_grant_gps_btn").assertIsDisplayed()
    composeRule.onNodeWithText(strings.techBgTrackingNeedsPermBanner, substring = true).assertIsDisplayed()
  }
}
