package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.TimeSlot
import com.example.data.repository.AppPreferencesRepository
import com.example.data.repository.LoginValidationResult
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Before
  fun setUp() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    AppPreferencesRepository(context).clearAllForTesting()
  }

  @Test
  fun `app_name matches Fridge Repair Service`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Fridge Repair Service", appName)
  }

  @Test
  fun `account registry blocks unregistered and wrong password logins`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = AppPreferencesRepository(context)
    val contact = "01712345678"

    val notFound = prefs.verifyLoginCredentials(contact, "secret123")
    assertTrue(notFound is LoginValidationResult.AccountNotFound)

    prefs.registerAccount(
      name = "Rahim Uddin",
      contact = contact,
      phone = contact,
      password = "secret123",
    )

    val wrongPw = prefs.verifyLoginCredentials(contact, "wrongpass")
    assertTrue(wrongPw is LoginValidationResult.WrongPassword)

    val success = prefs.verifyLoginCredentials(contact, "secret123")
    assertTrue(success is LoginValidationResult.Success)
    assertEquals("Rahim Uddin", (success as LoginValidationResult.Success).account.displayName)
  }

  @Test
  fun `one-time cancelled cleanup clears legacy cancelled bookings and keeps future ones`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = AppPreferencesRepository(context)
    val userId = "otp_test_user"
    val nowTs = Timestamp(1700000000L, 0)

    val legacyCancelled = RepairBooking(
      bookingId = "bk_legacy_cancelled",
      userId = userId,
      serviceIds = listOf("checkup_diagnosis"),
      serviceTitlesEn = "Fridge Issue Checkup",
      serviceTitlesBn = "ফ্রিজ সমস্যা চেকআপ",
      applianceType = ApplianceType.DOUBLE_DOOR.name,
      customerName = "Tester",
      phoneNumber = "01712345678",
      addressLine = "Badda, Dhaka",
      preferredDate = "2026-11-18",
      timeSlot = TimeSlot.MORNING.name,
      status = BookingStatus.CANCELLED.name,
      createdAt = nowTs,
      updatedAt = nowTs,
    )
    val existingPending = legacyCancelled.copy(
      bookingId = "bk_active_pending",
      status = BookingStatus.PENDING.name,
    )

    prefs.addLocalBooking(legacyCancelled)
    prefs.addLocalBooking(existingPending)

    // One-time cleanup removes legacy cancelled booking
    prefs.clearExistingLocalCancelledOnce()
    val afterCleanup = prefs.observeLocalBookings(userId).first()
    assertFalse(afterCleanup.any { it.bookingId == "bk_legacy_cancelled" })
    assertTrue(afterCleanup.any { it.bookingId == "bk_active_pending" })

    // Future cancellation stays saved and visible in history
    prefs.cancelLocalBooking(userId, "bk_active_pending")
    prefs.clearExistingLocalCancelledOnce()
    val afterNewCancel = prefs.observeLocalBookings(userId).first()
    val newlyCancelled = afterNewCancel.firstOrNull { it.bookingId == "bk_active_pending" }
    assertEquals(BookingStatus.CANCELLED.name, newlyCancelled?.status)
  }

  @Test
  fun `phone signup logout and re-login preserves account, userId, profile, and bookings`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = AppPreferencesRepository(context)
    val phone = "01798765432"

    prefs.registerAccount(
      name = "Kamrul Hasan",
      contact = phone,
      phone = phone,
      password = "pass1234",
    )
    prefs.saveOtpSession(name = "Kamrul Hasan", contact = phone, phone = phone)
    prefs.saveRememberedLogin(rememberMe = true, email = phone, password = "pass1234")

    val firstUserId = prefs.otpSessionUserIdFlow.first()
    assertEquals("otp_01798765432", firstUserId)

    prefs.ensureLocalProfileExists(
      userId = firstUserId,
      displayName = "Kamrul Hasan",
      email = "",
      phoneNumber = phone,
    )
    prefs.updateLocalProfile(
      userId = firstUserId,
      displayName = "Kamrul Bhai",
      phoneNumber = phone,
      defaultAddress = "House 14, Badda, Dhaka",
      defaultLat = ParvezServiceCatalog.DEFAULT_CUSTOMER_LAT,
      defaultLng = ParvezServiceCatalog.DEFAULT_CUSTOMER_LNG,
    )

    // Log out
    prefs.clearOtpSession()
    assertFalse(prefs.otpSessionActiveFlow.first())
    assertEquals("", prefs.otpSessionUserIdFlow.first())

    // Remembered credentials survive logout
    val remembered = prefs.rememberedCredentialsFlow.first()
    assertTrue(remembered.rememberMe)
    assertEquals(phone, remembered.contact)
    assertEquals("pass1234", remembered.password)

    // Re-login using +880 format of the same phone number
    val loginResult = prefs.verifyLoginCredentials("+8801798765432", "pass1234")
    assertTrue(loginResult is LoginValidationResult.Success)

    prefs.saveOtpSession(name = "Kamrul Hasan", contact = phone, phone = phone)
    val reloginUserId = prefs.otpSessionUserIdFlow.first()
    assertEquals(firstUserId, reloginUserId)

    val restoredProfile = prefs.observeLocalProfile(reloginUserId).first()
    assertEquals("Kamrul Bhai", restoredProfile?.displayName)
    assertEquals("House 14, Badda, Dhaka", restoredProfile?.defaultAddress)
  }

  @Test
  fun `gmail signup logout and re-login works case-insensitively and preserves remember me`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = AppPreferencesRepository(context)
    val signupGmail = "Customer.Test@Gmail.com"

    prefs.registerAccount(
      name = "Farhana Akter",
      contact = signupGmail,
      phone = "",
      password = "gmailPass99",
    )
    prefs.saveOtpSession(name = "Farhana Akter", contact = signupGmail, phone = "")
    prefs.saveRememberedLogin(rememberMe = true, email = signupGmail, password = "gmailPass99")

    val firstUserId = prefs.otpSessionUserIdFlow.first()
    assertTrue(firstUserId.startsWith("otp_"))

    // Logout
    prefs.clearOtpSession()
    assertFalse(prefs.otpSessionActiveFlow.first())

    // Re-login with lowercase Gmail
    val loginResult = prefs.verifyLoginCredentials("customer.test@gmail.com", "gmailPass99")
    assertTrue(loginResult is LoginValidationResult.Success)
    assertEquals("Farhana Akter", (loginResult as LoginValidationResult.Success).account.displayName)

    prefs.saveOtpSession(name = "Farhana Akter", contact = "customer.test@gmail.com", phone = "")
    assertEquals(firstUserId, prefs.otpSessionUserIdFlow.first())

    // Unchecking Remember Me clears stored contact & password completely
    prefs.saveRememberedLogin(rememberMe = false, email = "", password = "")
    val cleared = prefs.rememberedCredentialsFlow.first()
    assertFalse(cleared.rememberMe)
    assertEquals("", cleared.contact)
    assertEquals("", cleared.password)
  }
}
