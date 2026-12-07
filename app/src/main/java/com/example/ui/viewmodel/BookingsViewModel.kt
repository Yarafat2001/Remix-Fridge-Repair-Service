package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.RepairBooking
import com.example.data.model.TimeSlot
import com.example.data.model.UserProfile
import com.example.data.repository.ApprovedTechnician
import com.example.data.repository.ApprovedTechnicianRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.UserProfileRepository
import com.example.data.repository.unwrapFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BookingsViewModel(
  private val bookingRepository: BookingRepository,
  private val userProfileRepository: UserProfileRepository,
  private val currentUserId: String,
  private val approvedTechnicianRepository: ApprovedTechnicianRepository? = null,
) : ViewModel() {

  val approvedTechnicians: StateFlow<List<ApprovedTechnician>> =
    (approvedTechnicianRepository?.observeCustomerVisibleTechnicians() ?: flowOf(emptyList()))
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Error observing customer visible technicians", firestoreError ?: error)
        emit(emptyList())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  val bookingsState: StateFlow<UiState<List<RepairBooking>>> =
    bookingRepository
      .observeBookings(currentUserId)
      .map<List<RepairBooking>, UiState<List<RepairBooking>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing bookings", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load bookings"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val profileState: StateFlow<UiState<UserProfile?>> =
    userProfileRepository
      .observeUserProfile(currentUserId)
      .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing profile", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load profile"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  private val _actionMessage = MutableStateFlow<String?>(null)
  val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

  private val _isActionBusy = MutableStateFlow(false)
  val isActionBusy: StateFlow<Boolean> = _isActionBusy.asStateFlow()

  fun ensureUserProfile(displayName: String, email: String, phoneNumber: String = "") {
    viewModelScope.launch {
      userProfileRepository.ensureProfileExists(currentUserId, displayName, email, phoneNumber)
    }
  }

  fun observeSingleBooking(bookingId: String) =
    bookingRepository
      .observeBooking(currentUserId, bookingId)
      .map<RepairBooking?, UiState<RepairBooking?>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = error.unwrapFirestoreException()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing booking $bookingId", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load booking"))
      }

  fun cancelBooking(bookingId: String, onSuccess: () -> Unit = {}) {
    viewModelScope.launch {
      _isActionBusy.value = true
      val result = bookingRepository.cancelBooking(currentUserId, bookingId)
      _isActionBusy.value = false
      result.fold(
        onSuccess = { onSuccess() },
        onFailure = { _actionMessage.value = it.localizedMessage ?: "Cancel failed" },
      )
    }
  }

  fun rescheduleBooking(
    bookingId: String,
    preferredDate: String,
    timeSlot: TimeSlot,
    phoneNumber: String,
    landmarkNote: String,
    issueNotes: String,
    onSuccess: () -> Unit = {},
  ) {
    viewModelScope.launch {
      _isActionBusy.value = true
      val result =
        bookingRepository.rescheduleBooking(
          userId = currentUserId,
          bookingId = bookingId,
          preferredDate = preferredDate,
          timeSlot = timeSlot,
          phoneNumber = phoneNumber,
          landmarkNote = landmarkNote,
          issueNotes = issueNotes,
        )
      _isActionBusy.value = false
      result.fold(
        onSuccess = { onSuccess() },
        onFailure = { _actionMessage.value = it.localizedMessage ?: "Update failed" },
      )
    }
  }

  fun updateProfile(
    displayName: String,
    phoneNumber: String,
    defaultAddress: String,
    defaultLat: Double,
    defaultLng: Double,
    successMessage: String,
  ) {
    viewModelScope.launch {
      _isActionBusy.value = true
      val safeCoords = com.example.data.model.ParvezServiceCatalog.sanitizeCustomerLocation(defaultLat, defaultLng)
      val result =
        userProfileRepository.updateContactAndAddress(
          userId = currentUserId,
          displayName = displayName,
          phoneNumber = phoneNumber,
          defaultAddress = defaultAddress,
          defaultLat = safeCoords.first,
          defaultLng = safeCoords.second,
        )
      _isActionBusy.value = false
      result.fold(
        onSuccess = { _actionMessage.value = successMessage },
        onFailure = { _actionMessage.value = it.localizedMessage ?: "Profile update failed" },
      )
    }
  }

  fun clearActionMessage() {
    _actionMessage.value = null
  }

  private companion object {
    const val TAG = "BookingsVM"
    const val STOP_TIMEOUT_MILLIS = 0L
  }
}
