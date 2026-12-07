package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.TimeSlot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingRepositoryRuleTest : FirestoreEmulatorTestBase() {

  private fun sampleRequest() =
    NewBookingRequest(
      selectedServices = listOf(ParvezServiceCatalog.services.first()),
      applianceType = ApplianceType.DOUBLE_DOOR,
      customerName = "Karim Ahmed",
      phoneNumber = "01711223344",
      addressLine = "House 14, Road 7, Dhanmondi, Dhaka",
      landmarkNote = "Opposite Mosque, 2nd Floor",
      customerLat = 23.7461,
      customerLng = 90.3742,
      preferredDate = "2026-11-17",
      timeSlot = TimeSlot.MORNING,
      issueNotes = "Freezer not cooling since last night",
    )

  @Test
  fun createAndObserveBooking_authenticatedOwner_succeeds() = runBlocking {
    val aliceUid = signInTestUser(ALICE_EMAIL)
    val profileRepo = UserProfileRepository(firestore)
    val bookingRepo = BookingRepository(firestore, userIdProvider = { auth.currentUser?.uid })

    val profileResult =
      withTimeout(DEFAULT_TIMEOUT_MS) {
        profileRepo.ensureProfileExists(aliceUid, "Alice", ALICE_EMAIL)
      }
    assertTrue(profileResult.isSuccess)

    val createResult = withTimeout(DEFAULT_TIMEOUT_MS) { bookingRepo.createBooking(sampleRequest()) }
    assertTrue(createResult.isSuccess)
    val bookingId = createResult.getOrThrow()
    assertTrue(bookingId.isNotBlank())

    val observed =
      withTimeout(FLOW_TIMEOUT_MS) {
        bookingRepo.observeBookings(aliceUid).first { list -> list.any { it.bookingId == bookingId } }
      }
    val created = observed.first { it.bookingId == bookingId }
    assertEquals(BookingStatus.PENDING.name, created.status)
    assertEquals("Karim Ahmed", created.customerName)
  }

  @Test
  fun rescheduleAndCancelBooking_authenticatedOwner_succeedsAndLocksAfterCancel() = runBlocking {
    val aliceUid = signInTestUser(ALICE_EMAIL)
    val bookingRepo = BookingRepository(firestore, userIdProvider = { auth.currentUser?.uid })
    val bookingId =
      withTimeout(DEFAULT_TIMEOUT_MS) { bookingRepo.createBooking(sampleRequest()).getOrThrow() }

    val rescheduleResult =
      withTimeout(DEFAULT_TIMEOUT_MS) {
        bookingRepo.rescheduleBooking(
          userId = aliceUid,
          bookingId = bookingId,
          preferredDate = "2026-11-18",
          timeSlot = TimeSlot.EVENING,
          phoneNumber = "01799887766",
          landmarkNote = "3rd Floor",
          issueNotes = "Updated note",
        )
      }
    assertTrue(rescheduleResult.isSuccess)

    val cancelResult =
      withTimeout(DEFAULT_TIMEOUT_MS) { bookingRepo.cancelBooking(aliceUid, bookingId) }
    assertTrue(cancelResult.isSuccess)

    val secondUpdate =
      withTimeout(DEFAULT_TIMEOUT_MS) {
        bookingRepo.rescheduleBooking(
          userId = aliceUid,
          bookingId = bookingId,
          preferredDate = "2026-11-19",
          timeSlot = TimeSlot.AFTERNOON,
          phoneNumber = "01799887766",
          landmarkNote = "3rd Floor",
          issueNotes = "Should fail after cancel",
        )
      }
    assertTrue(secondUpdate.isFailure)
    val firestoreErr = secondUpdate.exceptionOrNull()?.unwrapFirestoreException()
    assertNotNull(firestoreErr)
    assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreErr?.code)
  }

  @Test
  fun crossUserBookingAccess_failsWithPermissionDenied() = runBlocking {
    val aliceUid = signInTestUser(ALICE_EMAIL)
    val aliceRepo = BookingRepository(firestore, userIdProvider = { auth.currentUser?.uid })
    val bookingId =
      withTimeout(DEFAULT_TIMEOUT_MS) { aliceRepo.createBooking(sampleRequest()).getOrThrow() }

    signInTestUser(BOB_EMAIL)
    val bobRepo = BookingRepository(firestore, userIdProvider = { auth.currentUser?.uid })
    val getResult =
      withTimeout(DEFAULT_TIMEOUT_MS) { bobRepo.getBookingById(aliceUid, bookingId) }
    assertTrue(getResult.isFailure)
    val firestoreErr = getResult.exceptionOrNull()?.unwrapFirestoreException()
    assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreErr?.code)
  }

  @Test
  fun observeBookings_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
    val aliceUid = signInTestUser(ALICE_EMAIL)
    auth.signOut()
    val repo = BookingRepository(firestore, userIdProvider = { auth.currentUser?.uid })

    var caught: Exception? = null
    try {
      withTimeout(FLOW_TIMEOUT_MS) { repo.observeBookings(aliceUid).first() }
    } catch (e: Exception) {
      caught = e
    }
    assertNotNull(caught)
    val firestoreErr = caught!!.unwrapFirestoreException()
    assertNotNull(firestoreErr)
    assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreErr?.code)
  }

  private companion object {
    const val ALICE_EMAIL = "alice_fridge@test.com"
    const val BOB_EMAIL = "bob_fridge@test.com"
    const val DEFAULT_TIMEOUT_MS = 5000L
    const val FLOW_TIMEOUT_MS = 3000L
  }
}
