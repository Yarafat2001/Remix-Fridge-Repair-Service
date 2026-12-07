package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BookingStatus
import com.example.data.model.ParvezServiceCatalog
import com.example.data.model.RepairBooking
import com.example.data.model.ServiceCatalogItem
import com.example.data.model.TimeSlot
import com.example.data.repository.AppPreferencesRepository
import com.example.data.repository.ApprovedTechnician
import com.example.data.repository.ApprovedTechnicianRepository
import com.example.data.repository.BookingAlreadyClaimedException
import com.example.data.repository.BookingRepository
import com.example.data.repository.unwrapFirestoreException
import com.example.location.TrackableBookingTarget
import com.example.notifications.BookingAlertSink
import com.example.notifications.StatefulBookingAlertSink
import com.example.ui.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private data class TechnicianActionIdentity(
  val assignedKey: String,
  val name: String,
  val phone: String,
  val photoUrl: String,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TechnicianViewModel(
  private val bookingRepository: BookingRepository,
  private val preferencesRepository: AppPreferencesRepository,
  private val approvedTechnicianRepository: ApprovedTechnicianRepository =
    ApprovedTechnicianRepository(preferencesRepository = preferencesRepository),
  private val isPrimaryTechnician: Boolean = true,
  private val providerDisplayName: String = "",
  private val providerContact: String = "",
  private val alertSink: BookingAlertSink = StatefulBookingAlertSink(),
) : ViewModel() {

  val isPrimaryOwner: Boolean
    get() = isPrimaryTechnician

  val approvedTechnicians: StateFlow<List<ApprovedTechnician>> =
    approvedTechnicianRepository
      .observeApprovedTechnicians(isPrimaryOwner = isPrimaryTechnician)
      .catch { emit(emptyList()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList(),
      )

  private val technicianAliasesFlow: Flow<Set<String>> =
    approvedTechnicians.map { list ->
      val baseKeys = listOfNotNull(
        providerContact.trim().takeIf { it.isNotBlank() },
        Firebase.auth.currentUser?.email?.trim()?.takeIf { it.isNotBlank() },
      )
        .map { ParvezServiceCatalog.normalizePhoneKey(it) }
        .filter { it.isNotBlank() }
        .toMutableSet()

      if (!isPrimaryTechnician && baseKeys.isNotEmpty()) {
        list.filter { tech ->
          val k = ParvezServiceCatalog.normalizePhoneKey(tech.contactKey)
          val r = ParvezServiceCatalog.normalizePhoneKey(tech.rawContact)
          val p = ParvezServiceCatalog.normalizePhoneKey(tech.resolvedPhoneNumber())
          k in baseKeys || r in baseKeys || p in baseKeys
        }.forEach { matched ->
          listOf(matched.contactKey, matched.rawContact, matched.resolvedPhoneNumber())
            .map { ParvezServiceCatalog.normalizePhoneKey(it) }
            .filter { it.isNotBlank() }
            .forEach { baseKeys.add(it) }
        }
      }
      baseKeys.toSet()
    }

  val ordersState: StateFlow<UiState<List<RepairBooking>>> =
    technicianAliasesFlow
      .flatMapLatest { aliases ->
        bookingRepository.observeAllBookingsForProvider(
          isPrimaryProvider = isPrimaryTechnician,
          providerContactKey = providerContact,
          technicianAliases = aliases,
        )
      }
      .map<List<RepairBooking>, UiState<List<RepairBooking>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing provider orders", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load orders"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UiState.Loading,
      )

  private val _isBengali = MutableStateFlow(true)
  private val _activeIncomingAlert = MutableStateFlow<RepairBooking?>(null)
  val activeIncomingAlert: StateFlow<RepairBooking?> = _activeIncomingAlert.asStateFlow()

  val isAlertRinging: StateFlow<Boolean> = alertSink.isRinging
  val lastPostedNotificationId: StateFlow<Int?> = alertSink.lastPostedNotificationId

  private val _actionMessage = MutableStateFlow<String?>(null)
  val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

  private val _accessMessage = MutableStateFlow<String?>(null)
  val accessMessage: StateFlow<String?> = _accessMessage.asStateFlow()

  private val _accessError = MutableStateFlow<String?>(null)
  val accessError: StateFlow<String?> = _accessError.asStateFlow()

  private val _isActionBusy = MutableStateFlow(false)
  val isActionBusy: StateFlow<Boolean> = _isActionBusy.asStateFlow()

  private val _outsideBangladeshGps = MutableStateFlow(false)
  val outsideBangladeshGps: StateFlow<Boolean> = _outsideBangladeshGps.asStateFlow()

  val activeTrackableTargetsState: StateFlow<List<TrackableBookingTarget>> =
    combine(ordersState, approvedTechnicians) { state, _ ->
      val bookings = (state as? UiState.Success)?.data ?: emptyList()
      bookings.filter { booking ->
        val status = BookingStatus.fromName(booking.status)
        booking.bookingId.isNotBlank() &&
          (status == BookingStatus.CONFIRMED || status == BookingStatus.ON_THE_WAY) &&
          isCurrentTechnicianAssignedTo(booking)
      }
    }
      .map { trackableBookings ->
        trackableBookings.map { booking ->
          val resolved = resolveActiveTechnicianIdentity(booking)
          val safeCustomer = booking.resolvedCustomerCoords()
          TrackableBookingTarget(
            ownerUserId = booking.userId,
            bookingId = booking.bookingId,
            statusName = booking.status,
            customerLat = safeCustomer.first,
            customerLng = safeCustomer.second,
            technicianName = resolved.name,
            technicianPhone = resolved.phone,
            technicianPhotoUrl = resolved.photoUrl,
            assignedTechnicianKey = resolved.assignedKey,
            isPrimaryProvider = isPrimaryTechnician,
          )
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList(),
      )

  init {
    viewModelScope.launch {
      combine(
        ordersState,
        preferencesRepository.acknowledgedBookingAlertIdsFlow,
        _isBengali,
      ) { state, acknowledgedIds, isBengali ->
        Triple(state, acknowledgedIds, isBengali)
      }.collect { (state, acknowledgedIds, isBengali) ->
        val bookings = (state as? UiState.Success)?.data ?: return@collect
        val previousAlertId = _activeIncomingAlert.value?.bookingId
        val nextPendingAlert = bookings.firstOrNull { booking ->
          booking.status == BookingStatus.PENDING.name &&
            booking.bookingId.isNotBlank() &&
            booking.bookingId !in acknowledgedIds
        }
        if (nextPendingAlert != null) {
          _activeIncomingAlert.value = nextPendingAlert
          alertSink.startAlert(nextPendingAlert, isBengali)
        } else {
          if (previousAlertId != null || alertSink.isRinging.value) {
            alertSink.stopAlert(previousAlertId)
          }
          _activeIncomingAlert.value = null
        }
      }
    }
  }

  fun setLanguage(language: AppLanguage) {
    _isBengali.value = (language == AppLanguage.BN)
  }

  fun receiveIncomingBookingAlert(
    booking: RepairBooking,
    receivedMessage: String,
    alreadyClaimedMessage: String = "",
    onReceived: () -> Unit = {},
  ) {
    if (booking.bookingId.isNotBlank()) {
      alertSink.stopAlert(booking.bookingId)
      if (_activeIncomingAlert.value?.bookingId == booking.bookingId) {
        _activeIncomingAlert.value = null
      }
      viewModelScope.launch {
        preferencesRepository.acknowledgeBookingAlert(booking.bookingId)
      }
    }
    if (BookingStatus.fromName(booking.status) == BookingStatus.PENDING) {
      updateOrderStatus(
        booking = booking,
        nextStatus = BookingStatus.CONFIRMED,
        successMessage = receivedMessage,
        alreadyClaimedMessage = alreadyClaimedMessage,
        onSuccess = onReceived,
      )
    } else {
      if (receivedMessage.isNotBlank()) {
        _actionMessage.value = receivedMessage
      }
      onReceived()
    }
  }

  fun dismissIncomingBookingAlert(
    bookingId: String,
    mutedMessage: String? = null,
  ) {
    val cleanId = bookingId.trim()
    if (cleanId.isNotBlank()) {
      alertSink.stopAlert(cleanId)
      if (_activeIncomingAlert.value?.bookingId == cleanId) {
        _activeIncomingAlert.value = null
      }
      viewModelScope.launch {
        preferencesRepository.acknowledgeBookingAlert(cleanId)
      }
    } else {
      alertSink.stopAlert(null)
      _activeIncomingAlert.value = null
    }
    if (!mutedMessage.isNullOrBlank()) {
      _actionMessage.value = mutedMessage
    }
  }

  fun observeSingleOrder(ownerUserId: String, bookingId: String): Flow<UiState<RepairBooking?>> =
    technicianAliasesFlow
      .flatMapLatest { aliases ->
        bookingRepository.observeBookingForProvider(
          ownerUserId = ownerUserId,
          bookingId = bookingId,
          isPrimaryProvider = isPrimaryTechnician,
          providerContactKey = providerContact,
          technicianAliases = aliases,
        )
      }
      .map<RepairBooking?, UiState<RepairBooking?>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing order $bookingId", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load order"))
      }

  fun isCurrentTechnicianAssignedTo(booking: RepairBooking): Boolean {
    if (isPrimaryTechnician) {
      return booking.isAssignedToPrimary()
    }
    val claimedKey = booking.resolvedAssignedTechnicianKey()
    val myContactKey = ParvezServiceCatalog.normalizePhoneKey(providerContact)
    val myEmailKey = ParvezServiceCatalog.normalizePhoneKey(Firebase.auth.currentUser?.email.orEmpty())
    val matched = approvedTechnicians.value.firstOrNull { tech ->
      val k = ParvezServiceCatalog.normalizePhoneKey(tech.contactKey)
      val r = ParvezServiceCatalog.normalizePhoneKey(tech.rawContact)
      val p = ParvezServiceCatalog.normalizePhoneKey(tech.resolvedPhoneNumber())
      (myContactKey.isNotBlank() && (k == myContactKey || r == myContactKey || p == myContactKey)) ||
        (myEmailKey.isNotBlank() && (k == myEmailKey || r == myEmailKey || p == myEmailKey))
    }
    val aliases = buildSet {
      if (myContactKey.isNotBlank()) add(myContactKey)
      if (myEmailKey.isNotBlank()) add(myEmailKey)
      if (matched != null) {
        add(ParvezServiceCatalog.normalizePhoneKey(matched.contactKey))
        add(ParvezServiceCatalog.normalizePhoneKey(matched.rawContact))
        add(ParvezServiceCatalog.normalizePhoneKey(matched.resolvedPhoneNumber()))
      }
    }
    return claimedKey in aliases
  }

  fun reportOutsideBangladeshGps() {
    _outsideBangladeshGps.value = true
  }

  fun syncActiveTrackableBookingsLocation(
    lat: Double,
    lng: Double,
  ) {
    if (!ParvezServiceCatalog.isWithinBangladesh(lat, lng)) {
      _outsideBangladeshGps.value = true
      return
    }
    _outsideBangladeshGps.value = false
    val bookings = (ordersState.value as? UiState.Success)?.data ?: return
    bookings
      .filter { booking ->
        val status = BookingStatus.fromName(booking.status)
        booking.bookingId.isNotBlank() &&
          (status == BookingStatus.CONFIRMED || status == BookingStatus.ON_THE_WAY) &&
          isCurrentTechnicianAssignedTo(booking)
      }
      .forEach { booking ->
        updateLiveTechnicianLocation(
          booking = booking,
          lat = lat,
          lng = lng,
        )
      }
  }

  fun updateLiveTechnicianLocation(
    booking: RepairBooking,
    lat: Double,
    lng: Double,
    successMessage: String = "",
    onUpdated: () -> Unit = {},
  ) {
    if (!ParvezServiceCatalog.isWithinBangladesh(lat, lng)) {
      _outsideBangladeshGps.value = true
      return
    }
    _outsideBangladeshGps.value = false
    val status = BookingStatus.fromName(booking.status)
    if (
      status != BookingStatus.CONFIRMED &&
      status != BookingStatus.ON_THE_WAY &&
      status != BookingStatus.IN_PROGRESS
    ) {
      return
    }
    val safeCustomer = booking.resolvedCustomerCoords()
    val distanceKm = ParvezServiceCatalog.haversineKm(lat, lng, safeCustomer.first, safeCustomer.second)
    val updatedEta =
      if (status == BookingStatus.IN_PROGRESS || status == BookingStatus.COMPLETED) {
        0L
      } else {
        ParvezServiceCatalog.estimateDhakaTravelMinutes(distanceKm)
      }

    viewModelScope.launch {
      val resolvedTechIdentity = resolveActiveTechnicianIdentity(booking)
      val result =
        bookingRepository.updateBookingStatusByProvider(
          ownerUserId = booking.userId,
          bookingId = booking.bookingId,
          nextStatus = status,
          etaMinutes = updatedEta,
          technicianLat = lat,
          technicianLng = lng,
          technicianName = resolvedTechIdentity.name,
          technicianPhone = resolvedTechIdentity.phone,
          technicianPhotoUrl = resolvedTechIdentity.photoUrl,
          actingTechnicianKey = resolvedTechIdentity.assignedKey,
          isPrimaryProvider = isPrimaryTechnician,
        )
      result.fold(
        onSuccess = {
          if (successMessage.isNotBlank()) {
            _actionMessage.value = successMessage
          }
          onUpdated()
        },
        onFailure = {
          Log.w(TAG, "Failed to update live technician GPS", it)
        },
      )
    }
  }

  fun updateOrderStatus(
    booking: RepairBooking,
    nextStatus: BookingStatus,
    successMessage: String,
    currentTechLat: Double? = null,
    currentTechLng: Double? = null,
    alreadyClaimedMessage: String = "",
    onSuccess: () -> Unit = {},
  ) {
    if (nextStatus != BookingStatus.PENDING && booking.bookingId.isNotBlank()) {
      alertSink.stopAlert(booking.bookingId)
      if (_activeIncomingAlert.value?.bookingId == booking.bookingId) {
        _activeIncomingAlert.value = null
      }
    }
    viewModelScope.launch {
      if (nextStatus != BookingStatus.PENDING && booking.bookingId.isNotBlank()) {
        preferencesRepository.acknowledgeBookingAlert(booking.bookingId)
      }
      _isActionBusy.value = true
      val safeCustomer = booking.resolvedCustomerCoords()
      val baseTech =
        if (
          currentTechLat != null &&
          currentTechLng != null &&
          ParvezServiceCatalog.isWithinBangladesh(currentTechLat, currentTechLng)
        ) {
          _outsideBangladeshGps.value = false
          currentTechLat to currentTechLng
        } else {
          booking.resolvedTechnicianCoords()
        }
      val techLat =
        if (nextStatus == BookingStatus.IN_PROGRESS || nextStatus == BookingStatus.COMPLETED) {
          safeCustomer.first
        } else {
          baseTech.first
        }
      val techLng =
        if (nextStatus == BookingStatus.IN_PROGRESS || nextStatus == BookingStatus.COMPLETED) {
          safeCustomer.second
        } else {
          baseTech.second
        }
      val distanceKm = ParvezServiceCatalog.haversineKm(
        techLat,
        techLng,
        safeCustomer.first,
        safeCustomer.second,
      )
      val updatedEta =
        when (nextStatus) {
          BookingStatus.CONFIRMED, BookingStatus.ON_THE_WAY ->
            ParvezServiceCatalog.estimateDhakaTravelMinutes(distanceKm)
          BookingStatus.IN_PROGRESS, BookingStatus.COMPLETED, BookingStatus.CANCELLED -> 0L
          BookingStatus.PENDING -> booking.etaMinutes
        }

      val resolvedTechIdentity = resolveActiveTechnicianIdentity(booking)
      val result =
        bookingRepository.updateBookingStatusByProvider(
          ownerUserId = booking.userId,
          bookingId = booking.bookingId,
          nextStatus = nextStatus,
          etaMinutes = updatedEta,
          technicianLat = techLat,
          technicianLng = techLng,
          technicianName = resolvedTechIdentity.name,
          technicianPhone = resolvedTechIdentity.phone,
          technicianPhotoUrl = resolvedTechIdentity.photoUrl,
          actingTechnicianKey = resolvedTechIdentity.assignedKey,
          isPrimaryProvider = isPrimaryTechnician,
        )
      _isActionBusy.value = false
      result.fold(
        onSuccess = {
          _actionMessage.value = successMessage
          onSuccess()
        },
        onFailure = { err ->
          val msg =
            if (err is BookingAlreadyClaimedException && alreadyClaimedMessage.isNotBlank()) {
              alreadyClaimedMessage
            } else {
              err.localizedMessage ?: "Failed to update booking status"
            }
          _actionMessage.value = msg
        },
      )
    }
  }

  fun updateBookingFinalBill(
    booking: RepairBooking,
    finalBillBdt: Long,
    serviceItemBillsBdt: Map<String, Long> = emptyMap(),
    successMessage: String,
    invalidAmountMessage: String = "",
    onSuccess: () -> Unit = {},
  ) {
    if (!isPrimaryTechnician) return
    val sanitizedItems = serviceItemBillsBdt.entries
      .mapNotNull { (key, value) ->
        val cleanKey = key.trim()
        if (cleanKey.isNotEmpty() && value in 1L..100000L) cleanKey to value else null
      }
      .toMap()
    val effectiveTotal =
      if (finalBillBdt > 0L) finalBillBdt else sanitizedItems.values.sum()
    if (effectiveTotal !in 1L..100000L) {
      if (invalidAmountMessage.isNotBlank()) {
        _actionMessage.value = invalidAmountMessage
      }
      return
    }
    viewModelScope.launch {
      _isActionBusy.value = true
      val result = bookingRepository.updateBookingFinalBill(
        ownerUserId = booking.userId,
        bookingId = booking.bookingId,
        finalBillBdt = effectiveTotal,
        serviceItemBillsBdt = sanitizedItems,
        isPrimaryProvider = isPrimaryTechnician,
      )
      _isActionBusy.value = false
      result.fold(
        onSuccess = {
          if (successMessage.isNotBlank()) {
            _actionMessage.value = successMessage
          }
          onSuccess()
        },
        onFailure = { err ->
          _actionMessage.value = err.localizedMessage ?: "Failed to update final bill"
        },
      )
    }
  }

  fun updateBookingServices(
    booking: RepairBooking,
    selectedServices: List<ServiceCatalogItem>,
    successMessage: String,
    invalidSelectionMessage: String = "",
    onSuccess: () -> Unit = {},
  ) {
    if (!isPrimaryTechnician) return
    val uniqueServices = selectedServices.distinctBy { it.id }.take(10)
    if (uniqueServices.isEmpty()) {
      if (invalidSelectionMessage.isNotBlank()) {
        _actionMessage.value = invalidSelectionMessage
      }
      return
    }
    viewModelScope.launch {
      _isActionBusy.value = true
      val result = bookingRepository.updateBookingServicesByPrimary(
        ownerUserId = booking.userId,
        bookingId = booking.bookingId,
        selectedServices = uniqueServices,
        isPrimaryProvider = true,
      )
      _isActionBusy.value = false
      result.fold(
        onSuccess = {
          if (successMessage.isNotBlank()) {
            _actionMessage.value = successMessage
          }
          onSuccess()
        },
        onFailure = { err ->
          _actionMessage.value = err.localizedMessage ?: "Failed to update booked services"
        },
      )
    }
  }

  fun updateBookingVisitSchedule(
    booking: RepairBooking,
    preferredDate: String,
    timeSlot: TimeSlot,
    successMessage: String,
    invalidDateMessage: String = "",
    onSuccess: () -> Unit = {},
  ) {
    if (!isPrimaryTechnician) return
    val cleanDate = preferredDate.trim()
    val isValidIsoDate = Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate) &&
      runCatching {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
          isLenient = false
        }.parse(cleanDate) != null
      }.getOrDefault(false)
    if (!isValidIsoDate) {
      if (invalidDateMessage.isNotBlank()) {
        _actionMessage.value = invalidDateMessage
      }
      return
    }
    viewModelScope.launch {
      _isActionBusy.value = true
      val result = bookingRepository.updateBookingVisitScheduleByPrimary(
        ownerUserId = booking.userId,
        bookingId = booking.bookingId,
        preferredDate = cleanDate,
        timeSlot = timeSlot,
        isPrimaryProvider = true,
      )
      _isActionBusy.value = false
      result.fold(
        onSuccess = {
          if (successMessage.isNotBlank()) {
            _actionMessage.value = successMessage
          }
          onSuccess()
        },
        onFailure = { err ->
          _actionMessage.value = err.localizedMessage ?: "Failed to update visit schedule"
        },
      )
    }
  }

  fun updateProviderPin(
    newPin: String,
    successMessage: String,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isActionBusy.value = true
      val result = runCatching { preferencesRepository.updateProviderPin(newPin) }
      _isActionBusy.value = false
      result.fold(
        onSuccess = {
          _actionMessage.value = successMessage
          onSuccess()
        },
        onFailure = {
          _actionMessage.value = it.localizedMessage ?: "Failed to update PIN"
        },
      )
    }
  }

  fun grantTechnicianAccess(
    displayName: String,
    rawContact: String,
    phoneNumber: String = "",
    photoUrl: String = "",
    successMessage: String,
    primaryAlreadyMessage: String,
    onSuccess: () -> Unit = {},
  ) {
    val cleanContact = rawContact.trim()
    if (ParvezServiceCatalog.isPrimaryProviderContact(cleanContact)) {
      _accessMessage.value = null
      _accessError.value = primaryAlreadyMessage
      return
    }
    viewModelScope.launch {
      _isActionBusy.value = true
      _accessError.value = null
      _accessMessage.value = null
      val result = approvedTechnicianRepository.grantTechnicianAccess(
        displayName = displayName,
        rawContact = cleanContact,
        phoneNumber = phoneNumber,
        photoUrl = photoUrl,
      )
      _isActionBusy.value = false
      result.fold(
        onSuccess = {
          _accessMessage.value = successMessage
          onSuccess()
        },
        onFailure = {
          _accessError.value = it.localizedMessage ?: "Failed to grant technician access"
        },
      )
    }
  }

  fun updateOwnTechnicianPhoto(
    photoUrl: String,
    successMessage: String = "",
  ) {
    val targetContact = providerContact.trim()
    if (isPrimaryTechnician || targetContact.isBlank()) return
    viewModelScope.launch {
      _isActionBusy.value = true
      val result = approvedTechnicianRepository.updateTechnicianPhoto(
        rawContact = targetContact,
        photoUrl = photoUrl,
        fallbackName = providerDisplayName,
      )
      _isActionBusy.value = false
      result.fold(
        onSuccess = {
          if (successMessage.isNotBlank()) {
            _actionMessage.value = successMessage
          }
        },
        onFailure = {
          _actionMessage.value = it.localizedMessage ?: "Failed to update photo"
        },
      )
    }
  }

  fun revokeTechnicianAccess(
    contactKey: String,
    successMessage: String,
  ) {
    viewModelScope.launch {
      _isActionBusy.value = true
      _accessError.value = null
      _accessMessage.value = null
      val result = approvedTechnicianRepository.revokeTechnicianAccess(contactKey)
      _isActionBusy.value = false
      result.fold(
        onSuccess = {
          _accessMessage.value = successMessage
        },
        onFailure = {
          _accessError.value = it.localizedMessage ?: "Failed to revoke technician access"
        },
      )
    }
  }

  fun clearActionMessage() {
    _actionMessage.value = null
  }

  fun clearAccessFeedback() {
    _accessMessage.value = null
    _accessError.value = null
  }

  private suspend fun resolveActiveTechnicianIdentity(
    existingBooking: RepairBooking? = null,
  ): TechnicianActionIdentity {
    if (existingBooking != null) {
      val prevStatus = BookingStatus.fromName(existingBooking.status)
      val existingKey = ParvezServiceCatalog.normalizePhoneKey(existingBooking.assignedTechnicianKey)
      if (
        isPrimaryTechnician &&
        prevStatus != BookingStatus.PENDING &&
        existingKey.isNotBlank() &&
        !ParvezServiceCatalog.isPrimaryProviderContact(existingKey)
      ) {
        return TechnicianActionIdentity(
          assignedKey = existingKey,
          name = existingBooking.technicianName.ifBlank { ParvezServiceCatalog.TECHNICIAN_NAME_EN },
          phone = existingBooking.technicianPhone.ifBlank { ParvezServiceCatalog.TECHNICIAN_PHONE },
          photoUrl = existingBooking.technicianPhotoUrl,
        )
      }
    }

    if (isPrimaryTechnician || providerContact.isBlank()) {
      return TechnicianActionIdentity(
        assignedKey = ParvezServiceCatalog.PROVIDER_EMAIL,
        name = ParvezServiceCatalog.TECHNICIAN_NAME_EN,
        phone = ParvezServiceCatalog.TECHNICIAN_PHONE,
        photoUrl = "",
      )
    }

    val matched = preferencesRepository.findApprovedTechnician(providerContact)
    val resolvedName = providerDisplayName.trim()
      .ifBlank { matched?.displayName.orEmpty() }
      .ifBlank { providerContact.trim() }
      .ifBlank { ParvezServiceCatalog.TECHNICIAN_NAME_EN }
    val resolvedPhone = matched?.resolvedPhoneNumber()?.takeIf { it.length >= 6 }
      ?: providerContact.trim().takeIf { !it.contains("@") && it.count { ch -> ch.isDigit() } >= 6 }
      ?: ParvezServiceCatalog.TECHNICIAN_PHONE
    val firebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val firebasePhotoUrl = firebaseUser?.photoUrl?.toString().orEmpty()
    val resolvedPhoto = matched?.photoUrl.orEmpty().ifBlank { firebasePhotoUrl }
    val canonicalKey = ParvezServiceCatalog.normalizePhoneKey(
      firebaseUser?.email?.takeIf { it.isNotBlank() }
        ?: matched?.contactKey?.takeIf { it.isNotBlank() }
        ?: providerContact
    )
    return TechnicianActionIdentity(
      assignedKey = canonicalKey,
      name = resolvedName,
      phone = resolvedPhone,
      photoUrl = resolvedPhoto,
    )
  }

  override fun onCleared() {
    super.onCleared()
    alertSink.release()
  }

  private companion object {
    const val TAG = "TechnicianVM"
  }
}
