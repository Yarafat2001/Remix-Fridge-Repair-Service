package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ApplianceType
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.ServiceCatalogItem
import com.example.data.model.TimeSlot
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BookingAlreadyClaimedException(
  message: String = "This booking has already been received by another technician.",
) : IllegalStateException(message)

data class NewBookingRequest(
  val selectedServices: List<ServiceCatalogItem>,
  val applianceType: ApplianceType,
  val fridgeBrand: String = "",
  val serviceArea: String = "",
  val customerName: String,
  val phoneNumber: String,
  val addressLine: String,
  val landmarkNote: String,
  val customerLat: Double,
  val customerLng: Double,
  val preferredDate: String,
  val timeSlot: TimeSlot,
  val issueNotes: String,
  val etaMinutes: Long? = null,
)

class BookingRepository(
  private val db: FirebaseFirestore,
  private val userIdProvider: (() -> String?)? = null,
  private val preferencesRepository: AppPreferencesRepository? = null,
  private val localUserId: String? = null,
) {

  constructor(context: Context) : this(
    db = FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    ),
    preferencesRepository = AppPreferencesRepository(context.applicationContext),
  )

  private fun requireUserId(): String {
    val uid = Firebase.auth.currentUser?.uid ?: userIdProvider?.invoke() ?: localUserId
    return uid ?: throw IllegalStateException("User must be signed in before accessing bookings.")
  }

  private fun useLocalStore(userId: String): Boolean =
    preferencesRepository != null && localUserId == userId && Firebase.auth.currentUser == null

  private fun bookingsCollection(userId: String) =
    db.collection("users").document(userId).collection("bookings")

  private fun dispatchOrdersCollection() =
    db.collection(COLLECTION_DISPATCH_ORDERS)

  fun observeBookings(userId: String): Flow<List<RepairBooking>> {
    if (useLocalStore(userId)) {
      val prefsRepo = preferencesRepository!!
      return flow {
        prefsRepo.clearExistingLocalCancelledOnce()
        emitAll(prefsRepo.observeLocalBookings(userId))
      }
    }
    val colRef = bookingsCollection(userId)
    val cloudFlow = colRef
      .snapshots()
      .map { snapshot ->
        val items = snapshot
          .toObjects(RepairBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        preferencesRepository?.captureExistingCloudCancelledOnce(items)
        items
      }
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        val activeUid = userIdProvider?.invoke() ?: Firebase.auth.currentUser?.uid
        if (exceptionToLog != null && activeUid == userId) {
          handleFirestoreError(exceptionToLog, OperationType.LIST, colRef.path)
        }
        throw error
      }
    val prefsRepo = preferencesRepository ?: return cloudFlow
    return combine(cloudFlow, prefsRepo.hiddenCloudCancelledIdsFlow) { items, hiddenIds ->
      if (hiddenIds.isEmpty()) {
        items
      } else {
        items.filterNot { it.bookingId in hiddenIds && it.status == BookingStatus.CANCELLED.name }
      }
    }
  }

  fun observeBooking(userId: String, bookingId: String): Flow<RepairBooking?> {
    if (useLocalStore(userId)) {
      return preferencesRepository!!.observeLocalBookings(userId).map { list ->
        list.firstOrNull { it.bookingId == bookingId }
      }
    }
    val docRef = bookingsCollection(userId).document(bookingId)
    return docRef
      .snapshots()
      .map { snapshot ->
        if (snapshot.exists()) {
          snapshot.toObject(RepairBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }
      }
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        val activeUid = userIdProvider?.invoke() ?: Firebase.auth.currentUser?.uid
        if (exceptionToLog != null && activeUid == userId) {
          handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
        }
        throw error
      }
  }

  suspend fun getBookingById(userId: String, bookingId: String): Result<RepairBooking?> {
    if (useLocalStore(userId)) {
      return runCatching {
        preferencesRepository!!.getLocalBookingById(userId, bookingId)
      }
    }
    val docRef = bookingsCollection(userId).document(bookingId)
    return try {
      val snapshot = docRef.get().await()
      val booking =
        if (snapshot.exists()) {
          snapshot.toObject(RepairBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }
      Result.success(booking)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun createBooking(request: NewBookingRequest): Result<String> {
    val uid = requireUserId()
    require(request.selectedServices.isNotEmpty()) { "At least one service must be selected." }

    val minTotal = request.selectedServices.sumOf { it.estimatedMinBdt }.coerceIn(0L, 100000L)
    val maxTotal = request.selectedServices.sumOf { it.estimatedMaxBdt }.coerceIn(minTotal, 100000L)
    val serviceIds = request.selectedServices.map { it.id }.take(10)
    val titlesEn = request.selectedServices.joinToString(", ") { it.titleEn }.take(300)
    val titlesBn = request.selectedServices.joinToString(", ") { it.titleBn }.take(400)
    val safeName = request.customerName.trim().ifBlank { "Customer" }.take(100)
    val cleanPhone = request.phoneNumber.trim().take(30)
    val cleanAddress = request.addressLine.trim().take(300)
    val cleanLandmark = request.landmarkNote.trim().take(250)
    val cleanDate = request.preferredDate.trim().take(40)
    val cleanNotes = request.issueNotes.trim().take(500)
    val cleanArea = request.serviceArea.trim().take(120)
    val cleanBrand = request.fridgeBrand.trim().take(60)
    val safeCustomerCoords = ParvezServiceCatalog.sanitizeCustomerLocation(
      lat = request.customerLat,
      lng = request.customerLng,
      areaHint = cleanArea,
    )
    val computedEta = (request.etaMinutes ?: if (request.timeSlot == TimeSlot.URGENT) 25L else 45L).coerceIn(5L, 600L)

    if (useLocalStore(uid)) {
      val bookingId = "bk_${UUID.randomUUID().toString().replace("-", "").take(12)}"
      val nowMillis = System.currentTimeMillis()
      val nowTs = Timestamp(nowMillis / 1000L, ((nowMillis % 1000L) * 1_000_000L).toInt())
      val booking = RepairBooking(
        bookingId = bookingId,
        userId = uid,
        serviceIds = serviceIds,
        serviceTitlesEn = titlesEn,
        serviceTitlesBn = titlesBn,
        applianceType = request.applianceType.name,
        fridgeBrand = cleanBrand,
        serviceArea = cleanArea,
        estimatedMinBdt = minTotal,
        estimatedMaxBdt = maxTotal,
        finalBillBdt = 0L,
        customerName = safeName,
        phoneNumber = cleanPhone,
        addressLine = cleanAddress,
        landmarkNote = cleanLandmark,
        customerLat = safeCustomerCoords.first,
        customerLng = safeCustomerCoords.second,
        preferredDate = cleanDate,
        timeSlot = request.timeSlot.name,
        issueNotes = cleanNotes,
        status = BookingStatus.PENDING.name,
        technicianName = ParvezServiceCatalog.TECHNICIAN_NAME_EN,
        technicianPhone = ParvezServiceCatalog.TECHNICIAN_PHONE,
        technicianLat = ParvezServiceCatalog.HUB_LAT,
        technicianLng = ParvezServiceCatalog.HUB_LNG,
        etaMinutes = computedEta,
        assignedTechnicianKey = "",
        receivedAtMillis = 0L,
        completedAtMillis = 0L,
        createdAt = nowTs,
        updatedAt = nowTs,
      )
      return runCatching {
        preferencesRepository!!.addLocalBooking(booking)
        bookingId
      }
    }

    val docRef = bookingsCollection(uid).document()
    val dispatchRef = dispatchOrdersCollection().document(docRef.id)
    val payload = mapOf(
      "userId" to uid,
      "serviceIds" to serviceIds,
      "serviceTitlesEn" to titlesEn,
      "serviceTitlesBn" to titlesBn,
      "applianceType" to request.applianceType.name,
      "fridgeBrand" to cleanBrand,
      "serviceArea" to cleanArea,
      "estimatedMinBdt" to minTotal,
      "estimatedMaxBdt" to maxTotal,
      "finalBillBdt" to 0L,
      "customerName" to safeName,
      "phoneNumber" to cleanPhone,
      "addressLine" to cleanAddress,
      "landmarkNote" to cleanLandmark,
      "customerLat" to safeCustomerCoords.first,
      "customerLng" to safeCustomerCoords.second,
      "preferredDate" to cleanDate,
      "timeSlot" to request.timeSlot.name,
      "issueNotes" to cleanNotes,
      "status" to BookingStatus.PENDING.name,
      "technicianName" to ParvezServiceCatalog.TECHNICIAN_NAME_EN,
      "technicianPhone" to ParvezServiceCatalog.TECHNICIAN_PHONE,
      "technicianLat" to ParvezServiceCatalog.HUB_LAT,
      "technicianLng" to ParvezServiceCatalog.HUB_LNG,
      "etaMinutes" to computedEta,
      "assignedTechnicianKey" to "",
      "receivedAtMillis" to 0L,
      "completedAtMillis" to 0L,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )

    return try {
      db.batch().apply {
        set(docRef, payload)
        set(dispatchRef, payload)
      }.commit().await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun cancelBooking(userId: String, bookingId: String): Result<Unit> {
    requireUserId()
    if (useLocalStore(userId)) {
      return runCatching {
        preferencesRepository!!.clearExistingLocalCancelledOnce()
        preferencesRepository.cancelLocalBooking(userId, bookingId)
      }
    }
    val docRef = bookingsCollection(userId).document(bookingId)
    val dispatchRef = dispatchOrdersCollection().document(bookingId)
    val updates = mapOf(
      "status" to BookingStatus.CANCELLED.name,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    return try {
      db.runTransaction { tx ->
        val dispatchSnap = tx.get(dispatchRef)
        tx.update(docRef, updates)
        if (dispatchSnap.exists()) {
          tx.update(dispatchRef, updates)
        }
        null
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateBookingServicesByPrimary(
    ownerUserId: String,
    bookingId: String,
    selectedServices: List<ServiceCatalogItem>,
    isPrimaryProvider: Boolean,
  ): Result<Unit> {
    if (!isPrimaryProvider) {
      return Result.failure(SecurityException("Only primary technician Parvez Hossain can edit booked services."))
    }
    val uniqueServices = selectedServices.distinctBy { it.id }.take(10)
    if (uniqueServices.isEmpty()) {
      return Result.failure(IllegalArgumentException("At least one service must be selected."))
    }
    val newServiceIds = uniqueServices.map { it.id }
    val newTitlesEn = uniqueServices.joinToString(", ") { it.titleEn }.take(300)
    val newTitlesBn = uniqueServices.joinToString(", ") { it.titleBn }.take(400)
    val newMin = uniqueServices.sumOf { it.estimatedMinBdt }.coerceIn(0L, 100000L)
    val newMax = uniqueServices.sumOf { it.estimatedMaxBdt }.coerceIn(newMin, 100000L)
    val allowedIds = newServiceIds.toSet()

    val prefsRepo = preferencesRepository
    val firebaseUser = Firebase.auth.currentUser
    if (firebaseUser == null || ownerUserId.startsWith("otp_")) {
      if (prefsRepo == null) {
        return Result.failure(IllegalStateException("Local storage unavailable for booking update."))
      }
      return runCatching {
        val updated = prefsRepo.updateLocalBookingServices(
          ownerUserId = ownerUserId,
          bookingId = bookingId,
          selectedServices = uniqueServices,
          isPrimaryProvider = true,
        )
        if (!updated) throw IllegalStateException("Booking not found.")
      }
    }

    val docRef = bookingsCollection(ownerUserId).document(bookingId)
    val dispatchRef = dispatchOrdersCollection().document(bookingId)
    return try {
      db.runTransaction { tx ->
        val bookingSnap = tx.get(docRef)
        val dispatchSnap = tx.get(dispatchRef)
        if (!bookingSnap.exists()) {
          throw IllegalStateException("Booking not found.")
        }
        val existing = bookingSnap.toObject(RepairBooking::class.java)
          ?: throw IllegalStateException("Booking data invalid.")
        if (BookingStatus.fromName(existing.status) == BookingStatus.CANCELLED) {
          throw IllegalStateException("Cancelled booking cannot have its services edited.")
        }
        val scopedItemBills = existing.serviceItemBillsBdt.filterKeys { it in allowedIds }
        val nextFinalBill =
          if (allowedIds != existing.serviceIds.toSet()) {
            scopedItemBills.values.filter { it > 0L }.sum().coerceIn(0L, 100000L)
          } else {
            existing.finalBillBdt
          }
        val updates = mapOf(
          "serviceIds" to newServiceIds,
          "serviceTitlesEn" to newTitlesEn,
          "serviceTitlesBn" to newTitlesBn,
          "estimatedMinBdt" to newMin,
          "estimatedMaxBdt" to newMax,
          "serviceItemBillsBdt" to scopedItemBills,
          "finalBillBdt" to nextFinalBill,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        tx.update(docRef, updates)
        if (dispatchSnap.exists()) {
          tx.update(dispatchRef, updates)
        }
        null
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateBookingVisitScheduleByPrimary(
    ownerUserId: String,
    bookingId: String,
    preferredDate: String,
    timeSlot: TimeSlot,
    isPrimaryProvider: Boolean,
  ): Result<Unit> {
    if (!isPrimaryProvider) {
      return Result.failure(SecurityException("Only primary technician Parvez Hossain can edit the visit schedule."))
    }
    val cleanDate = preferredDate.trim().take(40)
    if (cleanDate.length !in 4..40) {
      return Result.failure(IllegalArgumentException("Invalid preferred date."))
    }
    val prefsRepo = preferencesRepository
    val firebaseUser = Firebase.auth.currentUser
    if (firebaseUser == null || ownerUserId.startsWith("otp_")) {
      if (prefsRepo == null) {
        return Result.failure(IllegalStateException("Local storage unavailable for booking update."))
      }
      return runCatching {
        val updated = prefsRepo.updateLocalBookingVisitSchedule(
          ownerUserId = ownerUserId,
          bookingId = bookingId,
          preferredDate = cleanDate,
          timeSlot = timeSlot,
          isPrimaryProvider = true,
        )
        if (!updated) throw IllegalStateException("Booking not found.")
      }
    }

    val docRef = bookingsCollection(ownerUserId).document(bookingId)
    val dispatchRef = dispatchOrdersCollection().document(bookingId)
    return try {
      db.runTransaction { tx ->
        val bookingSnap = tx.get(docRef)
        val dispatchSnap = tx.get(dispatchRef)
        if (!bookingSnap.exists()) {
          throw IllegalStateException("Booking not found.")
        }
        val existing = bookingSnap.toObject(RepairBooking::class.java)
          ?: throw IllegalStateException("Booking data invalid.")
        if (BookingStatus.fromName(existing.status) == BookingStatus.CANCELLED) {
          throw IllegalStateException("Cancelled booking cannot have its visit schedule edited.")
        }
        val updates = mapOf(
          "preferredDate" to cleanDate,
          "timeSlot" to timeSlot.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        tx.update(docRef, updates)
        if (dispatchSnap.exists()) {
          tx.update(dispatchRef, updates)
        }
        null
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun rescheduleBooking(
    userId: String,
    bookingId: String,
    preferredDate: String,
    timeSlot: TimeSlot,
    phoneNumber: String,
    landmarkNote: String,
    issueNotes: String,
  ): Result<Unit> {
    requireUserId()
    if (useLocalStore(userId)) {
      return runCatching {
        preferencesRepository!!.rescheduleLocalBooking(
          userId = userId,
          bookingId = bookingId,
          preferredDate = preferredDate,
          timeSlot = timeSlot,
          phoneNumber = phoneNumber,
          landmarkNote = landmarkNote,
          issueNotes = issueNotes,
        )
      }
    }
    val docRef = bookingsCollection(userId).document(bookingId)
    val dispatchRef = dispatchOrdersCollection().document(bookingId)
    val updates = mapOf(
      "preferredDate" to preferredDate.trim().take(40),
      "timeSlot" to timeSlot.name,
      "phoneNumber" to phoneNumber.trim().take(30),
      "landmarkNote" to landmarkNote.trim().take(250),
      "issueNotes" to issueNotes.trim().take(500),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    return try {
      db.runTransaction { tx ->
        val dispatchSnap = tx.get(dispatchRef)
        tx.update(docRef, updates)
        if (dispatchSnap.exists()) {
          tx.update(dispatchRef, updates)
        }
        null
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  fun observeAllBookingsForProvider(
    isPrimaryProvider: Boolean = true,
    providerContactKey: String = "",
    technicianAliases: Set<String> = emptySet(),
  ): Flow<List<RepairBooking>> {
    val prefsRepo = preferencesRepository
    val firebaseUser = Firebase.auth.currentUser
    val effectiveAliases = buildEffectiveAliases(
      providerContactKey = providerContactKey,
      technicianAliases = technicianAliases,
      firebaseEmail = firebaseUser?.email,
    )
    if (firebaseUser == null) {
      return (prefsRepo?.observeAllLocalBookings() ?: flowOf(emptyList())).map { list ->
        list.filter { it.isVisibleToTechnician(isPrimaryProvider, effectiveAliases) }
      }
    }

    val cloudOrdersFlow: Flow<List<RepairBooking>> =
      if (isPrimaryProvider) {
        db.collectionGroup("bookings")
          .snapshots()
          .map { snapshot ->
            snapshot
              .toObjects(RepairBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
          }
          .catch { error ->
            val firestoreError = error.unwrapFirestoreException()
            if (firestoreError == null && error is CancellationException) throw error
            if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
              emit(emptyList())
              return@catch
            }
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && Firebase.auth.currentUser != null) {
              handleFirestoreError(exceptionToLog, OperationType.LIST, "collectionGroup/bookings")
            }
            throw error
          }
      } else {
        val cloudEmailKey = ParvezServiceCatalog.normalizePhoneKey(firebaseUser.email.orEmpty())
        val pendingDispatchFlow = dispatchOrdersCollection()
          .whereEqualTo("status", BookingStatus.PENDING.name)
          .snapshots()
          .map { snapshot ->
            snapshot.toObjects(RepairBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          }
          .catch { error ->
            val firestoreError = error.unwrapFirestoreException()
            if (firestoreError == null && error is CancellationException) throw error
            if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
              emit(emptyList())
              return@catch
            }
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && Firebase.auth.currentUser != null) {
              handleFirestoreError(exceptionToLog, OperationType.LIST, "$COLLECTION_DISPATCH_ORDERS/pending")
            }
            throw error
          }
        val ownClaimedDispatchFlow =
          if (cloudEmailKey.isBlank()) {
            flowOf(emptyList())
          } else {
            dispatchOrdersCollection()
              .whereEqualTo("assignedTechnicianKey", cloudEmailKey)
              .snapshots()
              .map { snapshot ->
                snapshot.toObjects(RepairBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              }
              .catch { error ->
                val firestoreError = error.unwrapFirestoreException()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                  emit(emptyList())
                  return@catch
                }
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && Firebase.auth.currentUser != null) {
                  handleFirestoreError(exceptionToLog, OperationType.LIST, "$COLLECTION_DISPATCH_ORDERS/assigned")
                }
                throw error
              }
          }
        combine(pendingDispatchFlow, ownClaimedDispatchFlow) { pending, claimed ->
          val claimedIds = claimed.map { it.bookingId }.toHashSet()
          val merged = claimed + pending.filterNot { it.bookingId in claimedIds }
          merged.filter { it.isVisibleToTechnician(false, effectiveAliases) }
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
      }

    if (prefsRepo == null) return cloudOrdersFlow
    return combine(cloudOrdersFlow, prefsRepo.observeAllLocalBookings()) { cloud, local ->
      val seenIds = cloud.map { it.bookingId }.toHashSet()
      val merged = cloud + local.filterNot { it.bookingId in seenIds }
      merged
        .filter { it.isVisibleToTechnician(isPrimaryProvider, effectiveAliases) }
        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
    }
  }

  fun observeBookingForProvider(
    ownerUserId: String,
    bookingId: String,
    isPrimaryProvider: Boolean = true,
    providerContactKey: String = "",
    technicianAliases: Set<String> = emptySet(),
  ): Flow<RepairBooking?> {
    val prefsRepo = preferencesRepository
    val firebaseUser = Firebase.auth.currentUser
    val effectiveAliases = buildEffectiveAliases(
      providerContactKey = providerContactKey,
      technicianAliases = technicianAliases,
      firebaseEmail = firebaseUser?.email,
    )
    if (firebaseUser == null || ownerUserId.startsWith("otp_")) {
      return (prefsRepo?.observeLocalBookingAnyUser(bookingId) ?: flowOf(null)).map { booking ->
        booking?.takeIf { it.isVisibleToTechnician(isPrimaryProvider, effectiveAliases) }
      }
    }
    val docRef = bookingsCollection(ownerUserId).document(bookingId)
    return docRef
      .snapshots()
      .map { snapshot ->
        if (snapshot.exists()) {
          snapshot.toObject(RepairBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.takeIf { it.isVisibleToTechnician(isPrimaryProvider, effectiveAliases) }
        } else {
          null
        }
      }
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          emit(null)
          return@catch
        }
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && Firebase.auth.currentUser != null) {
          handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
        }
        throw error
      }
  }

  suspend fun updateBookingStatusByProvider(
    ownerUserId: String,
    bookingId: String,
    nextStatus: BookingStatus,
    etaMinutes: Long? = null,
    technicianLat: Double? = null,
    technicianLng: Double? = null,
    technicianName: String? = null,
    technicianPhone: String? = null,
    technicianPhotoUrl: String? = null,
    actingTechnicianKey: String = "",
    isPrimaryProvider: Boolean = true,
  ): Result<Unit> {
    val resolvedTechName = technicianName?.trim()?.takeIf { it.isNotBlank() }?.take(100)
      ?: ParvezServiceCatalog.TECHNICIAN_NAME_EN
    val resolvedTechPhone = technicianPhone?.trim()?.takeIf { it.length >= 6 }?.take(30)
      ?: ParvezServiceCatalog.TECHNICIAN_PHONE
    val resolvedTechPhoto = technicianPhotoUrl?.trim()?.take(40_000)
    val safeTechCoords =
      if (technicianLat != null && technicianLng != null) {
        ParvezServiceCatalog.sanitizeTechnicianLocation(technicianLat, technicianLng)
      } else {
        null
      }
    val prefsRepo = preferencesRepository
    val firebaseUser = Firebase.auth.currentUser
    if (firebaseUser == null || ownerUserId.startsWith("otp_")) {
      if (prefsRepo == null) {
        return Result.failure(IllegalStateException("Local storage unavailable for booking update."))
      }
      return runCatching {
        val updated = prefsRepo.updateLocalBookingByProvider(
          ownerUserId = ownerUserId,
          bookingId = bookingId,
          nextStatus = nextStatus,
          etaMinutes = etaMinutes,
          technicianLat = safeTechCoords?.first,
          technicianLng = safeTechCoords?.second,
          technicianName = resolvedTechName,
          technicianPhone = resolvedTechPhone,
          technicianPhotoUrl = resolvedTechPhoto,
          actingTechnicianKey = actingTechnicianKey,
          isPrimaryProvider = isPrimaryProvider,
        )
        if (!updated) throw IllegalStateException("Booking not found.")
      }
    }

    val docRef = bookingsCollection(ownerUserId).document(bookingId)
    val dispatchRef = dispatchOrdersCollection().document(bookingId)
    val normalizedActingKey = ParvezServiceCatalog.normalizePhoneKey(
      actingTechnicianKey.ifBlank {
        if (isPrimaryProvider) ParvezServiceCatalog.PROVIDER_EMAIL else firebaseUser.email.orEmpty()
      }
    )

    return try {
      db.runTransaction { tx ->
        val bookingSnap = tx.get(docRef)
        val dispatchSnap = tx.get(dispatchRef)
        if (!bookingSnap.exists()) {
          throw IllegalStateException("Booking not found.")
        }
        val existing = bookingSnap.toObject(RepairBooking::class.java)
          ?: throw IllegalStateException("Booking data invalid.")
        val prevStatus = BookingStatus.fromName(existing.status)
        if (prevStatus == BookingStatus.COMPLETED || prevStatus == BookingStatus.CANCELLED) {
          throw IllegalStateException("Booking is already finalized.")
        }

        val existingKey = ParvezServiceCatalog.normalizePhoneKey(existing.assignedTechnicianKey)
        if (!isPrimaryProvider && prevStatus != BookingStatus.PENDING && existingKey != normalizedActingKey) {
          throw BookingAlreadyClaimedException()
        }

        val preserveAddedTechAttribution =
          isPrimaryProvider &&
            prevStatus != BookingStatus.PENDING &&
            existingKey.isNotBlank() &&
            !ParvezServiceCatalog.isPrimaryProviderContact(existingKey)

        val nextAssignedKey =
          when {
            prevStatus == BookingStatus.PENDING -> normalizedActingKey.ifBlank {
              if (isPrimaryProvider) ParvezServiceCatalog.PROVIDER_EMAIL else existingKey
            }
            existingKey.isNotBlank() -> existingKey
            else -> normalizedActingKey
          }
        val nowMillis = System.currentTimeMillis()
        val updates = buildMap<String, Any> {
          put("status", nextStatus.name)
          put(
            "technicianName",
            if (preserveAddedTechAttribution) existing.technicianName else resolvedTechName,
          )
          put(
            "technicianPhone",
            if (preserveAddedTechAttribution) existing.technicianPhone else resolvedTechPhone,
          )
          if (preserveAddedTechAttribution) {
            if (existing.technicianPhotoUrl.isNotBlank()) {
              put("technicianPhotoUrl", existing.technicianPhotoUrl)
            }
          } else if (!resolvedTechPhoto.isNullOrBlank()) {
            put("technicianPhotoUrl", resolvedTechPhoto)
          }
          if (nextAssignedKey.isNotBlank()) {
            put("assignedTechnicianKey", nextAssignedKey)
          }
          if (existing.receivedAtMillis == 0L && nextStatus != BookingStatus.PENDING && nextStatus != BookingStatus.CANCELLED) {
            put("receivedAtMillis", nowMillis)
          }
          if (nextStatus == BookingStatus.COMPLETED) {
            put("completedAtMillis", nowMillis)
          }
          if (etaMinutes != null) put("etaMinutes", etaMinutes.coerceIn(0L, 600L))
          if (safeTechCoords != null) {
            put("technicianLat", safeTechCoords.first)
            put("technicianLng", safeTechCoords.second)
          }
          put("updatedAt", FieldValue.serverTimestamp())
        }
        tx.update(docRef, updates)
        if (dispatchSnap.exists()) {
          tx.update(dispatchRef, updates)
        }
        null
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateBookingFinalBill(
    ownerUserId: String,
    bookingId: String,
    finalBillBdt: Long,
    serviceItemBillsBdt: Map<String, Long> = emptyMap(),
    isPrimaryProvider: Boolean,
  ): Result<Unit> {
    if (!isPrimaryProvider) {
      return Result.failure(SecurityException("Only primary technician Parvez Hossain can set or edit the final bill."))
    }
    val sanitizedItems = serviceItemBillsBdt.entries
      .mapNotNull { (key, value) ->
        val cleanKey = key.trim()
        if (cleanKey.isNotEmpty() && cleanKey.length <= 64 && value in 1L..100000L) {
          cleanKey to value
        } else {
          null
        }
      }
      .take(10)
      .toMap()
    val effectiveTotal =
      if (finalBillBdt > 0L) {
        finalBillBdt
      } else {
        sanitizedItems.values.sum()
      }
    if (effectiveTotal !in 0L..100000L) {
      return Result.failure(IllegalArgumentException("Final bill must be between 0 and 100000 BDT."))
    }
    val prefsRepo = preferencesRepository
    val firebaseUser = Firebase.auth.currentUser
    if (firebaseUser == null || ownerUserId.startsWith("otp_")) {
      if (prefsRepo == null) {
        return Result.failure(IllegalStateException("Local storage unavailable for booking bill update."))
      }
      return runCatching {
        val updated = prefsRepo.updateLocalBookingFinalBill(
          ownerUserId = ownerUserId,
          bookingId = bookingId,
          finalBillBdt = effectiveTotal,
          serviceItemBillsBdt = sanitizedItems,
          isPrimaryProvider = true,
        )
        if (!updated) throw IllegalStateException("Booking not found.")
      }
    }

    val docRef = bookingsCollection(ownerUserId).document(bookingId)
    val dispatchRef = dispatchOrdersCollection().document(bookingId)
    return try {
      db.runTransaction { tx ->
        val bookingSnap = tx.get(docRef)
        val dispatchSnap = tx.get(dispatchRef)
        if (!bookingSnap.exists()) {
          throw IllegalStateException("Booking not found.")
        }
        val existing = bookingSnap.toObject(RepairBooking::class.java)
          ?: throw IllegalStateException("Booking data invalid.")
        if (BookingStatus.fromName(existing.status) == BookingStatus.CANCELLED) {
          throw IllegalStateException("Cancelled booking cannot have its bill edited.")
        }
        val allowedIds = existing.serviceIds.toSet()
        val scopedItemBills = sanitizedItems.filterKeys { it in allowedIds }
        val resolvedItemBills =
          if (scopedItemBills.isNotEmpty()) {
            scopedItemBills
          } else if (existing.serviceIds.size == 1 && effectiveTotal > 0L) {
            mapOf(existing.serviceIds.first() to effectiveTotal)
          } else {
            emptyMap()
          }
        val updates = mapOf(
          "finalBillBdt" to effectiveTotal,
          "serviceItemBillsBdt" to resolvedItemBills,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        tx.update(docRef, updates)
        if (dispatchSnap.exists()) {
          tx.update(dispatchRef, updates)
        }
        null
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  private fun buildEffectiveAliases(
    providerContactKey: String,
    technicianAliases: Set<String>,
    firebaseEmail: String?,
  ): Set<String> =
    buildSet {
      addAll(technicianAliases)
      if (providerContactKey.isNotBlank()) add(providerContactKey)
      if (!firebaseEmail.isNullOrBlank()) add(firebaseEmail)
    }
      .map { ParvezServiceCatalog.normalizePhoneKey(it) }
      .filter { it.isNotBlank() }
      .toSet()

  companion object {
    const val COLLECTION_DISPATCH_ORDERS = "dispatch_orders"
  }
}
